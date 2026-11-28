package com.vanvault.android.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vanvault.android.domain.model.DashboardSnapshot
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
 *  - Órdenes de servicio vía [ServiceRepository] con fallback automático a
 *    [ServiceRepository.sampleOrdersForDemo] cuando RTDB está vacío o sin conexión.
 *  - Resumen de usuarios vía [UserRepository.observeAllUsers] (solo cuando el rol es ADMIN).
 *  - Snapshot de métricas vía [GetDashboardSnapshotUseCase].
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val observeUserProfile: ObserveUserProfileUseCase,
    private val serviceRepository: ServiceRepository,
    private val userRepository: UserRepository,
    private val getDashboardSnapshot: GetDashboardSnapshotUseCase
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
                }
        }
    }

    private fun observeServicesStream() {
        viewModelScope.launch {
            serviceRepository.observeServices()
                .catch { emit(ServiceRepository.sampleOrdersForDemo()) }
                .collect { orders ->
                    servicesFlow.value = orders.ifEmpty {
                        ServiceRepository.sampleOrdersForDemo()
                    }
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
                    .ifEmpty { ServiceRepository.sampleOrdersForDemo() }
                    .map { order -> overrides[order.id] ?: order }

                val uid = profile?.uid.orEmpty()

                // Pendientes: ordenados del más antiguo al más reciente (createdAt ascendente)
                val pendingJobs = effectiveOrders
                    .filter { order ->
                        order.status in ACTIVE_PENDING_STATUSES && (
                            order.status == ServiceStatus.PENDING ||
                                order.technicianId.isBlank() ||
                                order.technicianId == uid ||
                                order.id.startsWith(DEMO_ORDER_PREFIX)
                            )
                    }
                    .sortedBy { it.createdAt }

                // Realizados: historial completado ordenado del más reciente al más antiguo
                val allCompleted = effectiveOrders.filter { it.status == ServiceStatus.COMPLETED }
                val ownCompleted = if (uid.isNotBlank()) {
                    allCompleted.filter { it.technicianId == uid }
                } else {
                    emptyList()
                }
                val completedJobs = (if (ownCompleted.isNotEmpty()) ownCompleted else allCompleted)
                    .sortedByDescending { it.createdAt }

                // Contratados/pagados para el cliente
                val nonCancelled = effectiveOrders.filter { it.status != ServiceStatus.CANCELLED }
                val ownClientJobs = if (uid.isNotBlank()) {
                    nonCancelled.filter { it.clientId == uid }
                } else {
                    emptyList()
                }
                val contractedJobs = (if (ownClientJobs.isNotEmpty()) ownClientJobs else nonCancelled)
                    .sortedByDescending { it.createdAt }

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
                servicesFlow.value = ServiceRepository.sampleOrdersForDemo()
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

            val updatedOrder = order.copy(
                status = ServiceStatus.ACCEPTED,
                technicianId = profile?.uid ?: order.technicianId,
                technicianName = profile?.displayName ?: order.technicianName
            )

            if (result.isSuccess || order.id.startsWith(DEMO_ORDER_PREFIX)) {
                if (result.isSuccess) {
                    localOrderOverrides.update { it - order.id }
                } else {
                    localOrderOverrides.update { it + (order.id to updatedOrder) }
                }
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

            val cancelledOrder = order.copy(status = ServiceStatus.CANCELLED)

            if (result.isSuccess || order.id.startsWith(DEMO_ORDER_PREFIX)) {
                if (result.isSuccess) {
                    localOrderOverrides.update { it - order.id }
                } else {
                    localOrderOverrides.update { it + (order.id to cancelledOrder) }
                }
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
        private const val DEMO_ORDER_PREFIX = "srv-demo-"
        private const val OFFLINE_FALLBACK_TIMEOUT_MS = 1_500L

        private val ACTIVE_PENDING_STATUSES = setOf(
            ServiceStatus.PENDING,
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
