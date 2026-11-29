package com.vanvault.android.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vanvault.android.data.location.LocationService
import com.vanvault.android.domain.model.ColombianPhoneValidator
import com.vanvault.android.domain.model.GeoPoint
import com.vanvault.android.domain.model.ServiceOrder
import com.vanvault.android.domain.model.ServiceStatus
import com.vanvault.android.domain.model.UserRole
import com.vanvault.android.domain.navigation.AddressGeocoder
import com.vanvault.android.domain.navigation.CalculatedRoute
import com.vanvault.android.domain.navigation.GeoMath
import com.vanvault.android.domain.navigation.InAppNavigationEngine
import com.vanvault.android.domain.navigation.NavigationSnapshot
import com.vanvault.android.domain.navigation.RouteProvider
import com.vanvault.android.domain.repository.ServiceRepository
import com.vanvault.android.domain.repository.UserRepository
import com.vanvault.android.ui.screens.map.MapTileLayer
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
import javax.inject.Inject
import kotlin.math.ceil

data class MapUiState(
    val isLoading: Boolean = true,
    val isMapReady: Boolean = false,
    val isCalculatingRoute: Boolean = false,
    val isNotifyingClient: Boolean = false,
    val currentRole: UserRole = UserRole.CLIENT,
    val currentUid: String = "",
    val currentDisplayName: String = "",
    val activeService: ServiceOrder? = null,
    val availableServices: List<ServiceOrder> = emptyList(),
    val clientLocation: GeoPoint? = null,
    val technicianLocation: GeoPoint? = null,
    val activeRoute: CalculatedRoute? = null,
    val routeDrawVersion: Int = 0,
    val shouldFitBoundsOnNextDraw: Boolean = true,
    val navigationSnapshot: NavigationSnapshot = NavigationSnapshot(),
    val selectedTileLayer: MapTileLayer = MapTileLayer.TRANSPORT,
    val isGeocodingAddress: Boolean = false,
    val routeDistanceKm: Double? = null,
    val routeDurationMin: Int? = null,
    val isTrackingLive: Boolean = false,
    val followTechnician: Boolean = true,
    val mapError: String? = null,
    val statusMessage: String? = null
) {
    val isTechnicianOrAdmin: Boolean
        get() = currentRole == UserRole.TECHNICIAN || currentRole == UserRole.ADMIN

    val canNotifyClient: Boolean
        get() = isTechnicianOrAdmin &&
            activeService != null &&
            activeService.status != ServiceStatus.ARRIVED &&
            activeService.status != ServiceStatus.COMPLETED &&
            activeService.status != ServiceStatus.CANCELLED &&
            (activeService.status == ServiceStatus.IN_TRANSIT || isTrackingLive) &&
            !isNotifyingClient

    val isClientNotified: Boolean
        get() = activeService?.status == ServiceStatus.ARRIVED

    val hasValidClientPhone: Boolean
        get() = ColombianPhoneValidator.isValid(activeService?.clientPhone)

    val technicianDisplayName: String
        get() = currentDisplayName.ifBlank { activeService?.technicianName.orEmpty() }
}

@HiltViewModel
class MapViewModel @Inject constructor(
    private val serviceRepository: ServiceRepository,
    private val userRepository: UserRepository,
    private val locationService: LocationService,
    private val routeProvider: RouteProvider,
    private val addressGeocoder: AddressGeocoder
) : ViewModel() {

    private val _uiState = MutableStateFlow(MapUiState())
    val uiState: StateFlow<MapUiState> = _uiState.asStateFlow()

    private val navigationEngine = InAppNavigationEngine()

    private var currentDisplayName: String = ""
    private var observedTechnicianUid: String? = null
    private var lastGeocodedOrderKey: String? = null

    private var loadJob: Job? = null
    private var techLocationObserverJob: Job? = null
    private var trackingJob: Job? = null
    private var routeJob: Job? = null
    private var geocodeJob: Job? = null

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
                                currentUid = profile.uid,
                                currentDisplayName = profile.displayName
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

                    val updatedDirectClientLoc = updatedActive?.clientLocation
                        ?.takeIf { GeoMath.isValidCoordinate(it) }

                    _uiState.update { state ->
                        state.copy(
                            availableServices = orders,
                            activeService = updatedActive ?: state.activeService,
                            clientLocation = updatedDirectClientLoc ?: state.clientLocation
                        )
                    }

                    if (updatedActive != null &&
                        updatedActive.technicianId.isNotBlank() &&
                        updatedActive.technicianId != observedTechnicianUid
                    ) {
                        startObservingTechnicianLocation(updatedActive.technicianId)
                    }

                    if (updatedActive != null &&
                        updatedDirectClientLoc == null &&
                        _uiState.value.clientLocation == null &&
                        updatedActive.fullAddress.isNotBlank()
                    ) {
                        launchGeocodeFallbackIfNeeded(updatedActive)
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
            val directClientLoc = resolvedOrder?.clientLocation?.takeIf { GeoMath.isValidCoordinate(it) }
            val isSameService = resolvedOrder != null && _uiState.value.activeService?.id == resolvedOrder.id

            if (!isSameService) {
                stopLiveTracking()
                routeJob?.cancel()
                geocodeJob?.cancel()
                lastGeocodedOrderKey = null
                navigationEngine.reset()
            }

            _uiState.update { state ->
                state.copy(
                    isLoading = false,
                    isNotifyingClient = if (isSameService) state.isNotifyingClient else false,
                    isTrackingLive = if (isSameService) state.isTrackingLive else false,
                    currentRole = role,
                    currentUid = uid,
                    currentDisplayName = currentDisplayName.ifBlank { state.currentDisplayName },
                    activeService = resolvedOrder,
                    clientLocation = directClientLoc ?: if (isSameService) state.clientLocation else null,
                    technicianLocation = if (isSameService) state.technicianLocation else null,
                    activeRoute = if (isSameService) state.activeRoute else null,
                    routeDrawVersion = if (isSameService) state.routeDrawVersion else state.routeDrawVersion + 1,
                    shouldFitBoundsOnNextDraw = true,
                    navigationSnapshot = if (isSameService) state.navigationSnapshot else navigationEngine.currentSnapshot(),
                    routeDistanceKm = if (isSameService) state.routeDistanceKm else null,
                    routeDurationMin = if (isSameService) state.routeDurationMin else null
                )
            }

            // Fallback de geocodificación cuando la orden no tiene coordenadas válidas
            var effectiveClientLoc = _uiState.value.clientLocation
            if (effectiveClientLoc == null &&
                resolvedOrder != null &&
                resolvedOrder.fullAddress.isNotBlank()
            ) {
                effectiveClientLoc = geocodeOrderAddress(resolvedOrder)
                if (GeoMath.isValidCoordinate(effectiveClientLoc)) {
                    _uiState.update { it.copy(clientLocation = effectiveClientLoc) }
                }
            }

            if (resolvedOrder != null && resolvedOrder.technicianId.isNotBlank()) {
                startObservingTechnicianLocation(resolvedOrder.technicianId)
            } else {
                techLocationObserverJob?.cancel()
                observedTechnicianUid = null
            }

            val isTechnicianOrAdmin = role == UserRole.TECHNICIAN || role == UserRole.ADMIN
            if (isTechnicianOrAdmin && locationService.hasLocationPermission()) {
                val deviceLocation = locationService.getCurrentLocation()
                if (deviceLocation != null && GeoMath.isValidCoordinate(deviceLocation)) {
                    _uiState.update { it.copy(technicianLocation = deviceLocation) }
                    if (effectiveClientLoc != null && GeoMath.isValidCoordinate(effectiveClientLoc)) {
                        calculateInAppRoute(
                            origin = deviceLocation,
                            destination = effectiveClientLoc,
                            isReroute = false
                        )
                    }
                }
            } else {
                val currentTech = _uiState.value.technicianLocation
                if (currentTech != null &&
                    GeoMath.isValidCoordinate(currentTech) &&
                    effectiveClientLoc != null &&
                    GeoMath.isValidCoordinate(effectiveClientLoc)
                ) {
                    calculateInAppRoute(
                        origin = currentTech,
                        destination = effectiveClientLoc,
                        isReroute = false
                    )
                }
            }

            if (resolvedOrder != null &&
                isTechnicianOrAdmin &&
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
    ): ServiceOrder? {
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

            if (role == UserRole.CLIENT) {
                if (uid.isBlank()) return null
                orders.firstOrNull {
                    it.clientId == uid &&
                        (it.status == ServiceStatus.IN_TRANSIT || it.status == ServiceStatus.ARRIVED)
                }?.let { return it }

                orders.firstOrNull { it.clientId == uid && it.status in activeStatuses }
                    ?.let { return it }

                return orders.firstOrNull { it.clientId == uid }
            }

            orders.firstOrNull { it.status in activeStatuses }?.let { return it }
            orders.firstOrNull()?.let { return it }
        }

        return null
    }

    private fun launchGeocodeFallbackIfNeeded(order: ServiceOrder) {
        val key = "${order.id}|${order.fullAddress}"
        if (lastGeocodedOrderKey == key || geocodeJob?.isActive == true) return

        geocodeJob = viewModelScope.launch {
            val geocoded = geocodeOrderAddress(order)
            if (geocoded != null && GeoMath.isValidCoordinate(geocoded)) {
                _uiState.update { it.copy(clientLocation = geocoded) }
                val origin = _uiState.value.technicianLocation
                if (origin != null &&
                    GeoMath.isValidCoordinate(origin) &&
                    !_uiState.value.isCalculatingRoute
                ) {
                    calculateInAppRoute(origin, geocoded, isReroute = false)
                }
            }
        }
    }

    private suspend fun geocodeOrderAddress(order: ServiceOrder): GeoPoint? {
        if (order.fullAddress.isBlank()) return null
        val key = "${order.id}|${order.fullAddress}"
        lastGeocodedOrderKey = key

        _uiState.update { it.copy(isGeocodingAddress = true) }
        return try {
            withContext(Dispatchers.IO) {
                addressGeocoder.geocodeColombiaAddress(
                    address = order.address,
                    neighborhood = order.neighborhood
                )
            }?.takeIf { GeoMath.isValidCoordinate(it) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        } finally {
            _uiState.update { it.copy(isGeocodingAddress = false) }
        }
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
                    if (point == null || !GeoMath.isValidCoordinate(point)) return@collect

                    _uiState.update { it.copy(technicianLocation = point) }
                    processTechnicianLocationForNavigation(point)
                }
        }
    }

    fun onStartOnTheWay() {
        val state = _uiState.value
        val order = state.activeService ?: return
        if (!state.isTechnicianOrAdmin) return

        val uid = state.currentUid.ifBlank { order.technicianId }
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
                followTechnician = true,
                mapError = null
            )
        }

        viewModelScope.launch {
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

        val currentOrigin = _uiState.value.technicianLocation
        val currentDestination = _uiState.value.clientLocation
        if (_uiState.value.activeRoute == null &&
            currentOrigin != null &&
            currentDestination != null &&
            GeoMath.isValidCoordinate(currentOrigin) &&
            GeoMath.isValidCoordinate(currentDestination)
        ) {
            calculateInAppRoute(currentOrigin, currentDestination, isReroute = false)
        }

        if (locationService.hasLocationPermission()) {
            startLiveLocationUpdates(uid)
        }
    }

    private fun startLiveLocationUpdates(uid: String) {
        trackingJob?.cancel()
        trackingJob = viewModelScope.launch {
            val immediate = locationService.getCurrentLocation()
            if (immediate != null && GeoMath.isValidCoordinate(immediate)) {
                handleTechnicianGpsFix(uid, immediate)
            }

            locationService.startLocationUpdates(LIVE_TRACKING_INTERVAL_MS)
                .catch { /* Ignorar errores transitorios del proveedor de ubicación */ }
                .collect { point ->
                    if (GeoMath.isValidCoordinate(point)) {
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

        processTechnicianLocationForNavigation(point)
    }

    private fun processTechnicianLocationForNavigation(point: GeoPoint) {
        val state = _uiState.value
        val destination = state.clientLocation

        if (state.activeRoute == null) {
            if (destination != null &&
                GeoMath.isValidCoordinate(destination) &&
                !state.isCalculatingRoute
            ) {
                calculateInAppRoute(
                    origin = point,
                    destination = destination,
                    isReroute = false
                )
            }
            return
        }

        val nowMs = System.currentTimeMillis()
        val snapshot = navigationEngine.onLocationUpdate(point, nowMs)

        val liveDistanceKm = snapshot.remainingDistanceMeters
            ?.takeIf { it.isFinite() && it >= 0.0 }
            ?.div(1000.0)
        val liveDurationMin = snapshot.remainingDurationSeconds
            ?.takeIf { it >= 0 }
            ?.let { secondsToDisplayMinutes(it.toDouble()) }

        _uiState.update { current ->
            current.copy(
                navigationSnapshot = snapshot,
                routeDistanceKm = liveDistanceKm ?: current.routeDistanceKm,
                routeDurationMin = liveDurationMin ?: current.routeDurationMin
            )
        }

        val isTechnicianOrAdmin =
            state.currentRole == UserRole.TECHNICIAN || state.currentRole == UserRole.ADMIN
        if (snapshot.shouldTriggerReroute &&
            isTechnicianOrAdmin &&
            destination != null &&
            GeoMath.isValidCoordinate(destination) &&
            !_uiState.value.isCalculatingRoute
        ) {
            val reroutingSnapshot = navigationEngine.markRerouteTriggered(nowMs)
            _uiState.update { it.copy(navigationSnapshot = reroutingSnapshot) }
            calculateInAppRoute(
                origin = point,
                destination = destination,
                isReroute = true
            )
        }
    }

    fun onNotifyClientArrival(successMessage: String = DEFAULT_CLIENT_NOTIFIED_MSG) {
        val state = _uiState.value
        val order = state.activeService ?: return
        if (!state.isTechnicianOrAdmin) return
        if (state.isNotifyingClient || order.status == ServiceStatus.ARRIVED) return

        stopLiveTracking()

        val uid = state.currentUid.ifBlank { order.technicianId }
        val techName = currentDisplayName.ifBlank { order.technicianName }

        _uiState.update {
            it.copy(
                isNotifyingClient = true,
                isTrackingLive = false,
                mapError = null
            )
        }

        viewModelScope.launch {
            val result = serviceRepository.notifyClientArrival(
                serviceId = order.id,
                technicianId = uid.takeIf { it.isNotBlank() },
                technicianName = techName.takeIf { it.isNotBlank() }
            )
            result.onSuccess {
                val now = System.currentTimeMillis()
                _uiState.update { current ->
                    val latestOrder = current.activeService ?: order
                    current.copy(
                        activeService = latestOrder.copy(
                            status = ServiceStatus.ARRIVED,
                            technicianId = uid.ifBlank { latestOrder.technicianId },
                            technicianName = techName.ifBlank { latestOrder.technicianName },
                            arrivedNotifiedAt = now
                        ),
                        isNotifyingClient = false,
                        isTrackingLive = false,
                        statusMessage = successMessage
                    )
                }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        isNotifyingClient = false,
                        statusMessage = error.localizedMessage ?: DEFAULT_STATUS_UPDATE_ERROR
                    )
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

    fun onSelectTileLayer(layer: MapTileLayer) {
        _uiState.update { it.copy(selectedTileLayer = layer) }
    }

    fun onTileLayerSyncedFromJs(jsKey: String) {
        val resolved = MapTileLayer.fromJsKey(jsKey)
        _uiState.update { it.copy(selectedTileLayer = resolved) }
    }

    fun onUserMapDragged() {
        _uiState.update { state ->
            if (state.followTechnician) state.copy(followTechnician = false) else state
        }
    }

    fun onRecenterAndFollow() {
        _uiState.update { it.copy(followTechnician = true) }
    }

    fun onToggleFollow() {
        _uiState.update { it.copy(followTechnician = !it.followTechnician) }
    }

    fun onRequestInAppRoute() {
        val state = _uiState.value
        val origin = state.technicianLocation
        val destination = state.clientLocation

        if (origin != null &&
            destination != null &&
            GeoMath.isValidCoordinate(origin) &&
            GeoMath.isValidCoordinate(destination)
        ) {
            calculateInAppRoute(
                origin = origin,
                destination = destination,
                isReroute = false
            )
            return
        }

        viewModelScope.launch {
            var resolvedOrigin = _uiState.value.technicianLocation
            var resolvedDestination = _uiState.value.clientLocation

            val isTechnicianOrAdmin =
                _uiState.value.currentRole == UserRole.TECHNICIAN ||
                    _uiState.value.currentRole == UserRole.ADMIN

            if (!GeoMath.isValidCoordinate(resolvedOrigin) &&
                isTechnicianOrAdmin &&
                locationService.hasLocationPermission()
            ) {
                val deviceLocation = locationService.getCurrentLocation()
                if (deviceLocation != null && GeoMath.isValidCoordinate(deviceLocation)) {
                    resolvedOrigin = deviceLocation
                    _uiState.update { it.copy(technicianLocation = deviceLocation) }
                }
            }

            if (!GeoMath.isValidCoordinate(resolvedDestination)) {
                val order = _uiState.value.activeService
                if (order != null && order.fullAddress.isNotBlank()) {
                    val geocoded = geocodeOrderAddress(order)
                    if (geocoded != null && GeoMath.isValidCoordinate(geocoded)) {
                        resolvedDestination = geocoded
                        _uiState.update { it.copy(clientLocation = geocoded) }
                    }
                }
            }

            val finalOrigin = resolvedOrigin
            val finalDestination = resolvedDestination
            if (finalOrigin != null &&
                finalDestination != null &&
                GeoMath.isValidCoordinate(finalOrigin) &&
                GeoMath.isValidCoordinate(finalDestination)
            ) {
                calculateInAppRoute(
                    origin = finalOrigin,
                    destination = finalDestination,
                    isReroute = false
                )
            }
        }
    }

    fun recalculateRoute() {
        onRequestInAppRoute()
    }

    fun onLocationPermissionGranted() {
        viewModelScope.launch {
            val role = _uiState.value.currentRole
            val isTechnicianOrAdmin = role == UserRole.TECHNICIAN || role == UserRole.ADMIN
            if (!isTechnicianOrAdmin) return@launch

            val location = locationService.getCurrentLocation()
            if (location != null && GeoMath.isValidCoordinate(location)) {
                _uiState.update { it.copy(technicianLocation = location) }

                val uid = _uiState.value.currentUid
                if (_uiState.value.isTrackingLive && uid.isNotBlank()) {
                    serviceRepository.updateUserLocation(uid, location.lat, location.lng)
                }

                val destination = _uiState.value.clientLocation
                if (destination != null && GeoMath.isValidCoordinate(destination)) {
                    calculateInAppRoute(
                        origin = location,
                        destination = destination,
                        isReroute = false
                    )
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

    fun onReportMessage(message: String) {
        if (message.isNotBlank()) {
            _uiState.update { it.copy(statusMessage = message) }
        }
    }

    fun onClearMessage() {
        _uiState.update { it.copy(statusMessage = null, mapError = null) }
    }

    private fun calculateInAppRoute(
        origin: GeoPoint,
        destination: GeoPoint,
        isReroute: Boolean
    ) {
        if (!GeoMath.isValidCoordinate(origin) || !GeoMath.isValidCoordinate(destination)) return

        routeJob?.cancel()
        routeJob = viewModelScope.launch {
            val calculatingSnapshot = navigationEngine.onRouteCalculating(isReroute)
            _uiState.update {
                it.copy(
                    isCalculatingRoute = true,
                    navigationSnapshot = calculatingSnapshot
                )
            }

            val calculatedRoute = try {
                withContext(Dispatchers.IO) {
                    routeProvider.calculateRoute(origin, destination)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }

            if (calculatedRoute != null) {
                val loadedSnapshot = navigationEngine.onRouteLoaded(
                    route = calculatedRoute,
                    nowMs = System.currentTimeMillis()
                )
                val totalDistanceMeters = loadedSnapshot.remainingDistanceMeters
                    ?: calculatedRoute.totalDistanceMeters
                val totalDurationSeconds = loadedSnapshot.remainingDurationSeconds?.toDouble()
                    ?: calculatedRoute.totalDurationSeconds

                val distanceKm = totalDistanceMeters
                    .takeIf { it.isFinite() && it >= 0.0 }
                    ?.div(1000.0)
                val durationMin = totalDurationSeconds
                    .takeIf { it.isFinite() && it >= 0.0 }
                    ?.let { secondsToDisplayMinutes(it) }

                _uiState.update { state ->
                    state.copy(
                        isCalculatingRoute = false,
                        activeRoute = calculatedRoute,
                        routeDrawVersion = state.routeDrawVersion + 1,
                        shouldFitBoundsOnNextDraw = !isReroute,
                        navigationSnapshot = loadedSnapshot,
                        routeDistanceKm = distanceKm,
                        routeDurationMin = durationMin,
                        mapError = null
                    )
                }
            } else {
                _uiState.update { state ->
                    state.copy(
                        isCalculatingRoute = false,
                        navigationSnapshot = navigationEngine.currentSnapshot()
                    )
                }
            }
        }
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
        geocodeJob?.cancel()
        super.onCleared()
    }

    companion object {
        private const val LIVE_TRACKING_INTERVAL_MS = 4_000L
        private const val SERVICES_LOAD_TIMEOUT_MS = 4_000L

        private const val DEFAULT_CLIENT_NOTIFIED_MSG = "Cliente notificado de tu llegada"
        private const val DEFAULT_STATUS_UPDATE_ERROR = "No se pudo sincronizar el estado del servicio."

        private fun secondsToDisplayMinutes(seconds: Double): Int {
            if (!seconds.isFinite() || seconds <= 0.0) return 0
            return ceil(seconds / 60.0).toInt().coerceAtLeast(1)
        }
    }
}
