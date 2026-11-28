package com.vanvault.android.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vanvault.android.data.location.LocationService
import com.vanvault.android.domain.model.GeoPoint
import com.vanvault.android.domain.model.ServiceOrder
import com.vanvault.android.domain.model.ServiceStatus
import com.vanvault.android.domain.model.UserRole
import com.vanvault.android.domain.model.UserSettings
import com.vanvault.android.domain.repository.ServiceRepository
import com.vanvault.android.domain.repository.SettingsRepository
import com.vanvault.android.domain.repository.UserRepository
import com.vanvault.android.ui.util.NotificationHelper
import com.vanvault.android.ui.util.VanVaultNotificationType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import javax.inject.Inject
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class MapUiState(
    val isLoading: Boolean = true,
    val isMapReady: Boolean = false,
    val isCalculatingRoute: Boolean = false,
    val currentRole: UserRole = UserRole.CLIENT,
    val currentUid: String = "",
    val activeService: ServiceOrder? = null,
    val availableServices: List<ServiceOrder> = emptyList(),
    val clientLocation: GeoPoint? = null,
    val technicianLocation: GeoPoint? = null,
    val routeGeoJsonCoords: String? = null,
    val routeDistanceKm: Double? = null,
    val routeDurationMin: Int? = null,
    val isTrackingLive: Boolean = false,
    val followTechnician: Boolean = true,
    val mapError: String? = null,
    val statusMessage: String? = null
)

@HiltViewModel
class MapViewModel @Inject constructor(
    private val serviceRepository: ServiceRepository,
    private val userRepository: UserRepository,
    private val settingsRepository: SettingsRepository,
    private val locationService: LocationService
) : ViewModel() {

    private val _uiState = MutableStateFlow(MapUiState())
    val uiState: StateFlow<MapUiState> = _uiState.asStateFlow()

    private var currentDisplayName: String = ""
    private var observedTechnicianUid: String? = null
    private var lastRouteOrigin: GeoPoint? = null

    private var loadJob: Job? = null
    private var techLocationObserverJob: Job? = null
    private var trackingJob: Job? = null
    private var routeJob: Job? = null

    init {
        observeCurrentUserProfile()
        observeAvailableServices()
    }

    private fun observeCurrentUserProfile() {
        viewModelScope.launch {
            userRepository.observeCurrentProfile()
                .catch { /* Mantener estado actual si falla la escucha de perfil */ }
                .collect { profile ->
                    if (profile != null) {
                        currentDisplayName = profile.displayName
                        _uiState.update {
                            it.copy(
                                currentRole = profile.role,
                                currentUid = profile.uid
                            )
                        }
                    }
                }
        }
    }

    private fun observeAvailableServices() {
        viewModelScope.launch {
            serviceRepository.observeServices()
                .catch { /* Mantener estado actual si falla la escucha de servicios */ }
                .collect { orders ->
                    val currentActive = _uiState.value.activeService
                    val updatedActive = currentActive?.let { active ->
                        orders.firstOrNull { it.id == active.id }
                    }

                    _uiState.update { state ->
                        state.copy(
                            availableServices = orders,
                            activeService = updatedActive ?: state.activeService,
                            clientLocation = updatedActive?.clientLocation?.takeIf { it.isValidCoord() }
                                ?: state.clientLocation
                        )
                    }

                    if (updatedActive != null &&
                        updatedActive.technicianId.isNotBlank() &&
                        updatedActive.technicianId != observedTechnicianUid
                    ) {
                        startObservingTechnicianLocation(updatedActive.technicianId)
                    }
                }
        }
    }

    fun loadService(serviceId: String?) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, mapError = null) }

            val profile = userRepository.getCurrentProfile()
            val role = profile?.role ?: _uiState.value.currentRole
            val uid = profile?.uid ?: _uiState.value.currentUid
            if (profile != null) {
                currentDisplayName = profile.displayName
            }

            val resolvedOrder = resolveServiceOrder(serviceId, role, uid)
            val clientLoc = resolvedOrder.clientLocation.takeIf { it.isValidCoord() }
            val isSameService = _uiState.value.activeService?.id == resolvedOrder.id

            if (!isSameService) {
                lastRouteOrigin = null
            }

            _uiState.update { state ->
                state.copy(
                    isLoading = false,
                    currentRole = role,
                    currentUid = uid,
                    activeService = resolvedOrder,
                    clientLocation = clientLoc,
                    technicianLocation = if (isSameService) state.technicianLocation else null,
                    routeGeoJsonCoords = if (isSameService) state.routeGeoJsonCoords else null,
                    routeDistanceKm = if (isSameService) state.routeDistanceKm else null,
                    routeDurationMin = if (isSameService) state.routeDurationMin else null
                )
            }

            if (resolvedOrder.technicianId.isNotBlank()) {
                startObservingTechnicianLocation(resolvedOrder.technicianId)
            } else {
                techLocationObserverJob?.cancel()
                observedTechnicianUid = null
            }

            val isTechnicianOrAdmin = role == UserRole.TECHNICIAN || role == UserRole.ADMIN
            if (isTechnicianOrAdmin && locationService.hasLocationPermission()) {
                val deviceLocation = locationService.getCurrentLocation()
                if (deviceLocation != null && deviceLocation.isValidCoord()) {
                    _uiState.update { it.copy(technicianLocation = deviceLocation) }
                    if (clientLoc != null) {
                        fetchOsrmRoute(deviceLocation, clientLoc)
                    }
                }
            } else {
                val currentTech = _uiState.value.technicianLocation
                if (currentTech != null && currentTech.isValidCoord() && clientLoc != null) {
                    fetchOsrmRoute(currentTech, clientLoc)
                }
            }

            if (isTechnicianOrAdmin &&
                resolvedOrder.status == ServiceStatus.IN_TRANSIT &&
                (resolvedOrder.technicianId.isBlank() || resolvedOrder.technicianId == uid)
            ) {
                _uiState.update { it.copy(isTrackingLive = true) }
                if (locationService.hasLocationPermission()) {
                    startLiveLocationUpdates(uid.ifBlank { resolvedOrder.technicianId })
                }
            }
        }
    }

    private suspend fun resolveServiceOrder(
        serviceId: String?,
        role: UserRole,
        uid: String
    ): ServiceOrder {
        if (!serviceId.isNullOrBlank()) {
            serviceRepository.getServiceById(serviceId)?.let { return it }
        }

        val orders = _uiState.value.availableServices.ifEmpty {
            withTimeoutOrNull(SERVICES_LOAD_TIMEOUT_MS) {
                serviceRepository.observeServices()
                    .catch { emit(emptyList()) }
                    .firstOrNull()
            }.orEmpty()
        }

        if (orders.isNotEmpty()) {
            val activeStatuses = setOf(
                ServiceStatus.IN_TRANSIT,
                ServiceStatus.ARRIVED,
                ServiceStatus.ACCEPTED,
                ServiceStatus.PENDING
            )

            if (role == UserRole.CLIENT && uid.isNotBlank()) {
                orders.firstOrNull {
                    it.clientId == uid &&
                        (it.status == ServiceStatus.IN_TRANSIT || it.status == ServiceStatus.ARRIVED)
                }?.let { return it }

                orders.firstOrNull { it.clientId == uid && it.status in activeStatuses }
                    ?.let { return it }

                orders.firstOrNull { it.clientId == uid }?.let { return it }
            }

            if (role == UserRole.CLIENT) {
                orders.firstOrNull {
                    it.status == ServiceStatus.IN_TRANSIT || it.status == ServiceStatus.ARRIVED
                }?.let { return it }
            }

            orders.firstOrNull { it.status in activeStatuses }?.let { return it }
            orders.firstOrNull()?.let { return it }
        }

        return ServiceRepository.sampleOrdersForDemo().first()
    }

    private fun startObservingTechnicianLocation(technicianUid: String) {
        if (technicianUid.isBlank()) return
        if (observedTechnicianUid == technicianUid && techLocationObserverJob?.isActive == true) {
            return
        }

        observedTechnicianUid = technicianUid
        techLocationObserverJob?.cancel()
        techLocationObserverJob = viewModelScope.launch {
            serviceRepository.observeUserLocation(technicianUid)
                .catch { /* Mantener última ubicación conocida si falla RTDB */ }
                .collect { point ->
                    if (point == null || !point.isValidCoord()) return@collect

                    _uiState.update { it.copy(technicianLocation = point) }

                    val destination = _uiState.value.clientLocation
                    if (destination != null && destination.isValidCoord() && shouldRecalculateRoute(point)) {
                        fetchOsrmRoute(point, destination)
                    }
                }
        }
    }

    fun onStartOnTheWay(
        context: Context,
        notificationTitle: String = DEFAULT_ON_WAY_TITLE,
        notificationBody: String? = null
    ) {
        val order = _uiState.value.activeService ?: return
        val uid = _uiState.value.currentUid.ifBlank { order.technicianId }
        val techName = currentDisplayName.ifBlank { order.technicianName }
        val updatedOrder = order.copy(
            status = ServiceStatus.IN_TRANSIT,
            technicianId = uid.ifBlank { order.technicianId },
            technicianName = techName.ifBlank { order.technicianName }
        )

        _uiState.update {
            it.copy(
                activeService = updatedOrder,
                isTrackingLive = true,
                mapError = null
            )
        }

        val resolvedBody = notificationBody ?: buildString {
            append(DEFAULT_ON_WAY_BODY)
            if (order.address.isNotBlank()) {
                append(" · ")
                append(order.address)
            }
        }
        val appContext = context.applicationContext

        viewModelScope.launch {
            val prefs = settingsRepository.settings
                .catch { emit(UserSettings()) }
                .firstOrNull()
            if (prefs?.isNotificationsEnabled != false && prefs?.notifyTechOnWay != false) {
                NotificationHelper.showNotification(
                    context = appContext,
                    type = VanVaultNotificationType.TECHNICIAN_ON_WAY,
                    title = notificationTitle,
                    body = resolvedBody
                )
            }

            val result = serviceRepository.updateServiceStatus(
                serviceId = order.id,
                status = ServiceStatus.IN_TRANSIT,
                technicianId = uid.takeIf { it.isNotBlank() },
                technicianName = techName.takeIf { it.isNotBlank() }
            )
            result.onFailure { error ->
                _uiState.update {
                    it.copy(statusMessage = error.localizedMessage ?: DEFAULT_STATUS_UPDATE_ERROR)
                }
            }
        }

        if (locationService.hasLocationPermission()) {
            startLiveLocationUpdates(uid)
        }
    }

    private fun startLiveLocationUpdates(uid: String) {
        trackingJob?.cancel()
        trackingJob = viewModelScope.launch {
            val immediate = locationService.getCurrentLocation()
            if (immediate != null && immediate.isValidCoord()) {
                handleTechnicianGpsFix(uid, immediate)
            }

            locationService.startLocationUpdates(LIVE_TRACKING_INTERVAL_MS)
                .catch { /* Ignorar errores transitorios del proveedor de ubicación */ }
                .collect { point ->
                    if (point.isValidCoord()) {
                        handleTechnicianGpsFix(uid, point)
                    }
                }
        }
    }

    private suspend fun handleTechnicianGpsFix(uid: String, point: GeoPoint) {
        _uiState.update {
            it.copy(
                technicianLocation = point,
                isTrackingLive = true
            )
        }

        if (uid.isNotBlank()) {
            serviceRepository.updateUserLocation(uid, point.lat, point.lng)
        }

        val destination = _uiState.value.clientLocation
        if (destination != null && destination.isValidCoord() && shouldRecalculateRoute(point)) {
            fetchOsrmRoute(point, destination)
        }
    }

    fun onMarkArrived(
        context: Context,
        notificationTitle: String = DEFAULT_ARRIVED_TITLE,
        notificationBody: String? = null
    ) {
        val order = _uiState.value.activeService ?: return
        stopLiveTracking()

        _uiState.update {
            it.copy(
                activeService = order.copy(status = ServiceStatus.ARRIVED),
                isTrackingLive = false,
                mapError = null
            )
        }

        val resolvedBody = notificationBody ?: buildString {
            append(DEFAULT_ARRIVED_BODY)
            if (order.address.isNotBlank()) {
                append(" · ")
                append(order.address)
            }
        }
        val appContext = context.applicationContext

        viewModelScope.launch {
            val prefs = settingsRepository.settings
                .catch { emit(UserSettings()) }
                .firstOrNull()
            if (prefs?.isNotificationsEnabled != false && prefs?.notifyTechArrived != false) {
                NotificationHelper.showNotification(
                    context = appContext,
                    type = VanVaultNotificationType.TECHNICIAN_ARRIVED,
                    title = notificationTitle,
                    body = resolvedBody
                )
            }

            val result = serviceRepository.updateServiceStatus(
                serviceId = order.id,
                status = ServiceStatus.ARRIVED
            )
            result.onFailure { error ->
                _uiState.update {
                    it.copy(statusMessage = error.localizedMessage ?: DEFAULT_STATUS_UPDATE_ERROR)
                }
            }
        }
    }

    fun onCompleteJob() {
        val order = _uiState.value.activeService ?: return
        stopLiveTracking()

        _uiState.update {
            it.copy(
                activeService = order.copy(status = ServiceStatus.COMPLETED),
                isTrackingLive = false,
                mapError = null
            )
        }

        viewModelScope.launch {
            val result = serviceRepository.updateServiceStatus(
                serviceId = order.id,
                status = ServiceStatus.COMPLETED
            )
            result.onFailure { error ->
                _uiState.update {
                    it.copy(statusMessage = error.localizedMessage ?: DEFAULT_STATUS_UPDATE_ERROR)
                }
            }
        }
    }

    fun onMapReady() {
        _uiState.update { it.copy(isMapReady = true, mapError = null) }
    }

    fun onMapError(msg: String) {
        _uiState.update { it.copy(mapError = msg.ifBlank { null }) }
    }

    fun onRouteCalculatedFromJs(distMeters: Double, durSeconds: Double) {
        if (!distMeters.isFinite() || !durSeconds.isFinite() || distMeters <= 0.0) return
        val distanceKm = distMeters / 1000.0
        val durationMin = ceil(durSeconds / 60.0).toInt().coerceAtLeast(1)
        _uiState.update {
            it.copy(
                isCalculatingRoute = false,
                routeDistanceKm = distanceKm,
                routeDurationMin = durationMin
            )
        }
    }

    fun onToggleFollow() {
        _uiState.update { it.copy(followTechnician = !it.followTechnician) }
    }

    fun onLocationPermissionGranted() {
        viewModelScope.launch {
            val role = _uiState.value.currentRole
            val isTechnicianOrAdmin = role == UserRole.TECHNICIAN || role == UserRole.ADMIN
            if (!isTechnicianOrAdmin) return@launch

            val location = locationService.getCurrentLocation()
            if (location != null && location.isValidCoord()) {
                _uiState.update { it.copy(technicianLocation = location) }

                val uid = _uiState.value.currentUid
                if (_uiState.value.isTrackingLive && uid.isNotBlank()) {
                    serviceRepository.updateUserLocation(uid, location.lat, location.lng)
                }

                val destination = _uiState.value.clientLocation
                if (destination != null && destination.isValidCoord()) {
                    fetchOsrmRoute(location, destination)
                }
            }

            if (_uiState.value.isTrackingLive && trackingJob?.isActive != true) {
                val uid = _uiState.value.currentUid.ifBlank {
                    _uiState.value.activeService?.technicianId.orEmpty()
                }
                startLiveLocationUpdates(uid)
            }
        }
    }

    fun recalculateRoute() {
        val origin = _uiState.value.technicianLocation
        val destination = _uiState.value.clientLocation
        if (origin != null && destination != null && origin.isValidCoord() && destination.isValidCoord()) {
            lastRouteOrigin = null
            fetchOsrmRoute(origin, destination)
        }
    }

    fun onClearMessage() {
        _uiState.update { it.copy(statusMessage = null, mapError = null) }
    }

    private fun fetchOsrmRoute(origin: GeoPoint, destination: GeoPoint) {
        if (!origin.isValidCoord() || !destination.isValidCoord()) return

        lastRouteOrigin = origin
        routeJob?.cancel()
        routeJob = viewModelScope.launch {
            _uiState.update { it.copy(isCalculatingRoute = true) }

            val parsedRoute = try {
                withContext(Dispatchers.IO) {
                    requestOsrmDrivingRoute(origin, destination)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }

            if (parsedRoute != null) {
                _uiState.update {
                    it.copy(
                        isCalculatingRoute = false,
                        routeGeoJsonCoords = parsedRoute.coordinatesJson,
                        routeDistanceKm = parsedRoute.distanceKm,
                        routeDurationMin = parsedRoute.durationMin,
                        mapError = null
                    )
                }
            } else {
                // Fallback limpio: deja routeGeoJsonCoords = null para que MapScreen invoque window.drawRoute(...)
                _uiState.update {
                    it.copy(
                        isCalculatingRoute = false,
                        routeGeoJsonCoords = null
                    )
                }
            }
        }
    }

    private fun requestOsrmDrivingRoute(origin: GeoPoint, destination: GeoPoint): OsrmRouteResult? {
        val urlString = String.format(
            Locale.US,
            "%s/%.6f,%.6f;%.6f,%.6f?overview=full&geometries=geojson",
            OSRM_BASE_URL,
            origin.lng,
            origin.lat,
            destination.lng,
            destination.lat
        )

        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = OSRM_TIMEOUT_MS
                readTimeout = OSRM_TIMEOUT_MS
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "VanVaultAndroid/1.0")
            }

            if (connection.responseCode !in 200..299) {
                return null
            }

            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val routes = json.optJSONArray("routes") ?: return null
            if (routes.length() == 0) return null

            val firstRoute = routes.optJSONObject(0) ?: return null
            val distanceMeters = firstRoute.optDouble("distance", Double.NaN)
            val durationSeconds = firstRoute.optDouble("duration", Double.NaN)
            val geometry = firstRoute.optJSONObject("geometry") ?: return null
            val coords = geometry.optJSONArray("coordinates") ?: return null
            if (coords.length() < 2) return null

            val distanceKm = if (distanceMeters.isFinite() && distanceMeters >= 0.0) {
                distanceMeters / 1000.0
            } else {
                null
            }
            val durationMin = if (durationSeconds.isFinite() && durationSeconds >= 0.0) {
                ceil(durationSeconds / 60.0).toInt().coerceAtLeast(1)
            } else {
                null
            }

            OsrmRouteResult(
                coordinatesJson = coords.toString(),
                distanceKm = distanceKm,
                durationMin = durationMin
            )
        } catch (_: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }

    private fun shouldRecalculateRoute(newOrigin: GeoPoint): Boolean {
        val previous = lastRouteOrigin ?: return true
        if (_uiState.value.routeGeoJsonCoords.isNullOrBlank()) return true
        return haversineMeters(previous, newOrigin) >= RECALCULATE_DISTANCE_METERS
    }

    private fun stopLiveTracking() {
        trackingJob?.cancel()
        trackingJob = null
    }

    override fun onCleared() {
        loadJob?.cancel()
        techLocationObserverJob?.cancel()
        trackingJob?.cancel()
        routeJob?.cancel()
        super.onCleared()
    }

    private data class OsrmRouteResult(
        val coordinatesJson: String,
        val distanceKm: Double?,
        val durationMin: Int?
    )

    companion object {
        private const val OSRM_BASE_URL = "https://router.project-osrm.org/route/v1/driving"
        private const val OSRM_TIMEOUT_MS = 8_000
        private const val LIVE_TRACKING_INTERVAL_MS = 10_000L
        private const val SERVICES_LOAD_TIMEOUT_MS = 4_000L
        private const val RECALCULATE_DISTANCE_METERS = 150.0
        private const val EARTH_RADIUS_METERS = 6_371_000.0

        private const val DEFAULT_ON_WAY_TITLE = "Técnico en camino"
        private const val DEFAULT_ON_WAY_BODY = "El técnico asignado ya se dirige a tu ubicación."
        private const val DEFAULT_ARRIVED_TITLE = "El técnico ha llegado"
        private const val DEFAULT_ARRIVED_BODY = "Tu técnico asignado se encuentra en el punto de servicio."
        private const val DEFAULT_STATUS_UPDATE_ERROR = "No se pudo sincronizar el estado del servicio."

        private fun GeoPoint.isValidCoord(): Boolean =
            lat.isFinite() &&
                lng.isFinite() &&
                lat in -90.0..90.0 &&
                lng in -180.0..180.0 &&
                !(lat == 0.0 && lng == 0.0)

        private fun haversineMeters(a: GeoPoint, b: GeoPoint): Double {
            val dLat = Math.toRadians(b.lat - a.lat)
            val dLng = Math.toRadians(b.lng - a.lng)
            val lat1 = Math.toRadians(a.lat)
            val lat2 = Math.toRadians(b.lat)
            val h = sin(dLat / 2.0).pow(2) + cos(lat1) * cos(lat2) * sin(dLng / 2.0).pow(2)
            return 2.0 * EARTH_RADIUS_METERS * atan2(sqrt(h), sqrt(1.0 - h))
        }
    }
}
