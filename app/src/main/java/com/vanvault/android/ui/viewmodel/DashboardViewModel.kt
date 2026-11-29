package com.vanvault.android.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vanvault.android.data.migration.InventoryOneTimeNormalizer
import com.vanvault.android.domain.model.DashboardSnapshot
import com.vanvault.android.domain.model.GeoPoint
import com.vanvault.android.domain.model.ServiceOrder
import com.vanvault.android.domain.model.ServiceStatus
import com.vanvault.android.domain.model.UserProfile
import com.vanvault.android.domain.model.UserRole
import com.vanvault.android.domain.repository.ServiceRepository
import com.vanvault.android.domain.repository.UserRepository
import com.vanvault.android.domain.usecase.GetDashboardSnapshotUseCase
import com.vanvault.android.domain.usecase.ObserveUserProfileUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ViewModel principal de [com.vanvault.android.ui.screens.DashboardScreen].
 *
 * Orquesta los datos reactivos para los 3 paneles por rol (Técnico, Administrador y Cliente):
 *  - Perfil autenticado y bandera `isSuperAdmin` vía [ObserveUserProfileUseCase].
 *  - Órdenes de servicio reales vía [ServiceRepository] (sin datos ficticios/demo).
 *  - Resumen de usuarios vía [UserRepository.observeAllUsers] (solo cuando el rol es ADMIN).
 *  - Snapshot de métricas vía [GetDashboardSnapshotUseCase].
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val observeUserProfile: ObserveUserProfileUseCase,
    private val serviceRepository: ServiceRepository,
    private val userRepository: UserRepository,
    private val getDashboardSnapshot: GetDashboardSnapshotUseCase,
    private val inventoryOneTimeNormalizer: InventoryOneTimeNormalizer
) : ViewModel() {

    private val _uiState = MutableStateFlow(DashboardUiState())
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    private val profileFlow = MutableStateFlow<UserProfile?>(null)
    private val profileLoadedFlow = MutableStateFlow(false)
    private val servicesFlow = MutableStateFlow<List<ServiceOrder>>(emptyList())
    private val servicesLoadedFlow = MutableStateFlow(false)
    private val allUsersFlow = MutableStateFlow<List<UserProfile>>(emptyList())
    private val adminUsersLoadedFlow = MutableStateFlow(false)
    private val localOrderOverrides = MutableStateFlow<Map<String, ServiceOrder>>(emptyMap())

    init {
        observeProfileStream()
        observeServicesStream()
        observeAdminUsersStream()
        combineDashboardState()
        onRefresh()
        ensureOfflineFallback()
    }

    private fun observeProfileStream() {
        viewModelScope.launch {
            observeUserProfile()
                .catch { emit(null) }
                .collect { profile ->
                    profileFlow.value = profile
                    profileLoadedFlow.value = true
                    if (profile?.role?.canManageInventory == true) {
                        viewModelScope.launch {
                            inventoryOneTimeNormalizer.runIfNeeded()
                        }
                    }
                }
        }
    }

    private fun observeServicesStream() {
        viewModelScope.launch {
            serviceRepository.observeServices()
                .catch { emit(emptyList()) }
                .collect { orders ->
                    servicesFlow.value = orders
                    servicesLoadedFlow.value = true
                }
        }
    }

    private fun observeAdminUsersStream() {
        viewModelScope.launch {
            profileFlow
                .map { it?.role == UserRole.ADMIN }
                .distinctUntilChanged()
                .flatMapLatest { isAdmin ->
                    if (isAdmin) {
                        adminUsersLoadedFlow.value = false
                        userRepository.observeAllUsers().catch { emit(emptyList()) }
                    } else {
                        adminUsersLoadedFlow.value = true
                        flowOf(emptyList())
                    }
                }
                .collect { users ->
                    allUsersFlow.value = users
                    adminUsersLoadedFlow.value = true
                }
        }
    }

    private fun combineDashboardState() {
        viewModelScope.launch {
            combine(
                combine(profileFlow, profileLoadedFlow) { profile, loaded -> profile to loaded },
                combine(servicesFlow, servicesLoadedFlow) { services, loaded -> services to loaded },
                combine(allUsersFlow, adminUsersLoadedFlow) { users, loaded -> users to loaded },
                localOrderOverrides
            ) { (profile, profileLoaded), (rawServices, servicesLoaded), (users, adminUsersLoaded), overrides ->
                val effectiveOrders = rawServices
                    .map { order -> overrides[order.id] ?: order }

                val uid = profile?.uid.orEmpty()

                // Pendientes reales: ordenados del más antiguo al más reciente (createdAt ascendente)
                val pendingJobs = effectiveOrders
                    .filter { order ->
                        order.status in ACTIVE_PENDING_STATUSES && (
                            order.status == ServiceStatus.PENDING ||
                                order.status == ServiceStatus.PENDING_QUOTE ||
                                order.technicianId.isBlank() ||
                                (uid.isNotBlank() && order.technicianId == uid)
                            )
                    }
                    .sortedBy { it.createdAt }

                // Realizados reales del técnico autenticado
                val completedJobs = if (uid.isNotBlank()) {
                    effectiveOrders
                        .filter { it.status == ServiceStatus.COMPLETED && it.technicianId == uid }
                        .sortedByDescending { it.createdAt }
                } else {
                    emptyList()
                }

                // Contratados/pagados reales del cliente autenticado
                val contractedJobs = if (uid.isNotBlank()) {
                    effectiveOrders
                        .filter { it.status != ServiceStatus.CANCELLED && it.clientId == uid }
                        .sortedByDescending { it.createdAt }
                } else {
                    emptyList()
                }

                val isAdminReady = profile?.role != UserRole.ADMIN || adminUsersLoaded

                DerivedDashboardData(
                    isLoading = !(profileLoaded && servicesLoaded && isAdminReady),
                    profile = profile,
                    pendingJobs = pendingJobs,
                    completedJobs = completedJobs,
                    contractedJobs = contractedJobs,
                    allUsers = users
                )
            }.collect { derived ->
                _uiState.update { current ->
                    val updatedSelection = current.selectedJobForDetail?.let { selected ->
                        derived.pendingJobs.firstOrNull { it.id == selected.id }
                    }
                    current.copy(
                        isLoading = derived.isLoading,
                        currentProfile = derived.profile,
                        currentRole = derived.profile?.role ?: UserRole.CLIENT,
                        isSuperAdmin = derived.profile?.isSuperAdmin ?: false,
                        pendingJobs = derived.pendingJobs,
                        completedJobs = derived.completedJobs,
                        contractedJobs = derived.contractedJobs,
                        allUsers = derived.allUsers,
                        selectedJobForDetail = updatedSelection
                    )
                }
            }
        }
    }

    /**
     * Evita quedarse indefinidamente en skeleton si el dispositivo inicia sin conexión
     * y RTDB no tiene caché previa en disco.
     */
    private fun ensureOfflineFallback() {
        viewModelScope.launch {
            delay(OFFLINE_FALLBACK_TIMEOUT_MS)
            if (!servicesLoadedFlow.value) {
                servicesFlow.value = emptyList()
                servicesLoadedFlow.value = true
            }
            if (!profileLoadedFlow.value) {
                profileFlow.value = runCatching { userRepository.getCurrentProfile() }.getOrNull()
                profileLoadedFlow.value = true
            }
            if (!adminUsersLoadedFlow.value) {
                adminUsersLoadedFlow.value = true
            }
        }
    }

    fun onSelectJob(order: ServiceOrder) {
        _uiState.update { it.copy(selectedJobForDetail = order) }
    }

    fun onDismissJobDetail() {
        _uiState.update { it.copy(selectedJobForDetail = null) }
    }

    fun onAcceptJob(
        order: ServiceOrder,
        onAcceptedNavigateToMap: (String) -> Unit
    ) {
        if (_uiState.value.isUpdatingJob) return
        val profile = _uiState.value.currentProfile
        _uiState.update { it.copy(isUpdatingJob = true) }

        viewModelScope.launch {
            val result = serviceRepository.updateServiceStatus(
                serviceId = order.id,
                status = ServiceStatus.ACCEPTED,
                technicianId = profile?.uid,
                technicianName = profile?.displayName
            )

            if (result.isSuccess) {
                localOrderOverrides.update { it - order.id }
                _uiState.update {
                    it.copy(
                        isUpdatingJob = false,
                        selectedJobForDetail = null,
                        actionMessage = "Trabajo aceptado. Abriendo ruta en el mapa..."
                    )
                }
                onAcceptedNavigateToMap(order.id)
            } else {
                _uiState.update {
                    it.copy(
                        isUpdatingJob = false,
                        actionMessage = result.exceptionOrNull()?.localizedMessage
                            ?: "No se pudo aceptar el trabajo. Intenta de nuevo."
                    )
                }
            }
        }
    }

    fun onCancelJob(order: ServiceOrder) {
        if (_uiState.value.isUpdatingJob) return
        val profile = _uiState.value.currentProfile
        _uiState.update { it.copy(isUpdatingJob = true) }

        viewModelScope.launch {
            val result = serviceRepository.updateServiceStatus(
                serviceId = order.id,
                status = ServiceStatus.CANCELLED,
                technicianId = profile?.uid,
                technicianName = profile?.displayName
            )

            if (result.isSuccess) {
                localOrderOverrides.update { it - order.id }
                _uiState.update {
                    it.copy(
                        isUpdatingJob = false,
                        selectedJobForDetail = null,
                        actionMessage = "Orden de servicio cancelada."
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isUpdatingJob = false,
                        selectedJobForDetail = null,
                        actionMessage = result.exceptionOrNull()?.localizedMessage
                            ?: "No se pudo cancelar el trabajo. Intenta de nuevo."
                    )
                }
            }
        }
    }

    fun onRespondToQuote(
        order: ServiceOrder,
        accepted: Boolean,
        address: String = "",
        neighborhood: String = "",
        clientLocation: GeoPoint? = null
    ) {
        if (_uiState.value.isUpdatingJob) return
        if (accepted && (address.isBlank() || neighborhood.isBlank())) {
            _uiState.update {
                it.copy(actionMessage = "Ingresa la dirección y el barrio o condominio para aceptar la cotización.")
            }
            return
        }
        _uiState.update { it.copy(isUpdatingJob = true) }
        viewModelScope.launch {
            val result = serviceRepository.respondToQuote(
                serviceId = order.id,
                accepted = accepted,
                address = address.trim(),
                neighborhood = neighborhood.trim(),
                clientLocation = clientLocation
            )
            if (result.isSuccess) {
                _uiState.update {
                    it.copy(
                        isUpdatingJob = false,
                        actionMessage = if (accepted) {
                            "Cotización aceptada. Tu técnico ya puede iniciar la ruta hacia tu dirección."
                        } else {
                            "Cotización rechazada."
                        }
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isUpdatingJob = false,
                        actionMessage = result.exceptionOrNull()?.localizedMessage
                            ?: "No se pudo registrar tu respuesta. Intenta de nuevo."
                    )
                }
            }
        }
    }

    fun onRefresh() {
        _uiState.update { it.copy(isRefreshing = true) }
        viewModelScope.launch {
            val snapshot = runCatching { getDashboardSnapshot() }.getOrNull()
            if (!profileLoadedFlow.value) {
                val fetchedProfile = runCatching { userRepository.getCurrentProfile() }.getOrNull()
                if (fetchedProfile != null) {
                    profileFlow.value = fetchedProfile
                    profileLoadedFlow.value = true
                }
            }
            _uiState.update {
                it.copy(
                    isRefreshing = false,
                    snapshot = snapshot ?: it.snapshot
                )
            }
        }
    }

    fun onMessageShown() {
        _uiState.update { it.copy(actionMessage = null) }
    }

    private data class DerivedDashboardData(
        val isLoading: Boolean,
        val profile: UserProfile?,
        val pendingJobs: List<ServiceOrder>,
        val completedJobs: List<ServiceOrder>,
        val contractedJobs: List<ServiceOrder>,
        val allUsers: List<UserProfile>
    )

    companion object {
        private const val OFFLINE_FALLBACK_TIMEOUT_MS = 1_500L

        private val ACTIVE_PENDING_STATUSES = setOf(
            ServiceStatus.PENDING,
            ServiceStatus.PENDING_QUOTE,
            ServiceStatus.QUOTED,
            ServiceStatus.ACCEPTED,
            ServiceStatus.IN_TRANSIT,
            ServiceStatus.ARRIVED
        )
    }
}

data class DashboardUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isUpdatingJob: Boolean = false,
    val currentProfile: UserProfile? = null,
    val currentRole: UserRole = UserRole.CLIENT,
    val isSuperAdmin: Boolean = false,
    val pendingJobs: List<ServiceOrder> = emptyList(),
    val completedJobs: List<ServiceOrder> = emptyList(),
    val contractedJobs: List<ServiceOrder> = emptyList(),
    val allUsers: List<UserProfile> = emptyList(),
    val selectedJobForDetail: ServiceOrder? = null,
    val actionMessage: String? = null,
    val snapshot: DashboardSnapshot? = null
)
