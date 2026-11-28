package com.vanvault.android.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vanvault.android.domain.model.UserProfile
import com.vanvault.android.domain.model.UserRole
import com.vanvault.android.domain.repository.UserRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ViewModel para la gestión administrativa de usuarios (CRUD) y la transferencia
 * del rol de Super Admin (Feature 5).
 *
 * Observa en tiempo real:
 *  - Perfil del usuario autenticado (`observeCurrentProfile`)
 *  - Catálogo completo de usuarios (`observeAllUsers`)
 *  - UID del Super Admin actual (`observeSuperAdminUid`)
 *  - Transferencia de Super Admin pendiente (`observePendingTransfer`)
 */
@HiltViewModel
class UserManagementViewModel @Inject constructor(
    private val userRepository: UserRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(UserManagementUiState())
    val uiState: StateFlow<UserManagementUiState> = _uiState.asStateFlow()

    init {
        observeProfile()
        observeUsers()
        observeSuperAdmin()
        observeTransfer()
    }

    private fun observeProfile() {
        viewModelScope.launch {
            userRepository.observeCurrentProfile()
                .catch { emit(null) }
                .collect { profile ->
                    _uiState.update { it.copy(currentProfile = profile) }
                }
        }
    }

    private fun observeUsers() {
        viewModelScope.launch {
            userRepository.observeAllUsers()
                .catch { emit(emptyList()) }
                .collect { users ->
                    _uiState.update { it.copy(users = users, isLoading = false) }
                }
        }
    }

    private fun observeSuperAdmin() {
        viewModelScope.launch {
            userRepository.observeSuperAdminUid()
                .catch { emit(null) }
                .collect { superUid ->
                    _uiState.update { it.copy(superAdminUid = superUid) }
                }
        }
    }

    private fun observeTransfer() {
        viewModelScope.launch {
            userRepository.observePendingTransfer()
                .catch { emit(null) }
                .collect { transfer ->
                    val activeTransfer = transfer?.takeIf { map ->
                        val status = (map["status"] as? String)?.trim()?.lowercase()
                        status == null || status == "pending"
                    }
                    _uiState.update { it.copy(pendingTransfer = activeTransfer) }
                }
        }
    }

    fun onSearchQueryChange(q: String) {
        _uiState.update { it.copy(searchQuery = q) }
    }

    fun onRoleFilterChange(role: UserRole?) {
        _uiState.update { it.copy(selectedRoleFilter = role) }
    }

    fun onCreateUser(
        name: String,
        email: String,
        phone: String?,
        role: UserRole
    ) {
        if (_uiState.value.isSubmitting) return

        val cleanName = name.trim()
        val cleanEmail = email.trim().lowercase()
        val cleanPhone = phone?.trim()?.takeIf { it.isNotBlank() }

        when {
            cleanName.isBlank() -> {
                _uiState.update {
                    it.copy(errorMessage = "El nombre completo es obligatorio.")
                }
                return
            }
            cleanName.length > MAX_NAME_LENGTH -> {
                _uiState.update {
                    it.copy(errorMessage = "El nombre no puede superar $MAX_NAME_LENGTH caracteres.")
                }
                return
            }
            !EMAIL_REGEX.matches(cleanEmail) -> {
                _uiState.update {
                    it.copy(errorMessage = "Ingresa un correo electrónico con formato válido.")
                }
                return
            }
            cleanPhone != null && cleanPhone.length > MAX_PHONE_LENGTH -> {
                _uiState.update {
                    it.copy(errorMessage = "El teléfono no puede superar $MAX_PHONE_LENGTH caracteres.")
                }
                return
            }
            role != UserRole.TECHNICIAN && role != UserRole.ADMIN -> {
                _uiState.update {
                    it.copy(errorMessage = "Solo puedes crear cuentas con rol Técnico o Administrador.")
                }
                return
            }
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(isSubmitting = true, errorMessage = null, successMessage = null)
            }
            userRepository.createUserAsAdmin(
                name = cleanName,
                email = cleanEmail,
                phone = cleanPhone,
                role = role
            ).onSuccess {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        successMessage = "Usuario creado. Se envió un enlace a $cleanEmail para establecer su contraseña."
                    )
                }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        errorMessage = resolveErrorMessage(
                            error = error,
                            fallback = "No se pudo crear el usuario. Inténtalo nuevamente."
                        )
                    )
                }
            }
        }
    }

    fun onUpdateUser(
        uid: String,
        name: String,
        phone: String?,
        role: UserRole
    ) {
        if (_uiState.value.isSubmitting) return

        val currentState = _uiState.value
        val cleanName = name.trim()
        val cleanPhone = phone?.trim()?.takeIf { it.isNotBlank() }

        when {
            uid.isBlank() -> {
                _uiState.update { it.copy(errorMessage = "Usuario inválido.") }
                return
            }
            cleanName.isBlank() -> {
                _uiState.update { it.copy(errorMessage = "El nombre completo es obligatorio.") }
                return
            }
            cleanName.length > MAX_NAME_LENGTH -> {
                _uiState.update {
                    it.copy(errorMessage = "El nombre no puede superar $MAX_NAME_LENGTH caracteres.")
                }
                return
            }
            cleanPhone != null && cleanPhone.length > MAX_PHONE_LENGTH -> {
                _uiState.update {
                    it.copy(errorMessage = "El teléfono no puede superar $MAX_PHONE_LENGTH caracteres.")
                }
                return
            }
            currentState.isSuperAdmin(uid) && role != UserRole.ADMIN -> {
                _uiState.update {
                    it.copy(
                        errorMessage = "No se puede cambiar el rol del Super Admin sin transferir sus permisos primero."
                    )
                }
                return
            }
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(isSubmitting = true, errorMessage = null, successMessage = null)
            }
            userRepository.updateUserAsAdmin(
                uid = uid,
                name = cleanName,
                phone = cleanPhone,
                role = role
            ).onSuccess {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        successMessage = "Usuario actualizado correctamente."
                    )
                }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        errorMessage = resolveErrorMessage(
                            error = error,
                            fallback = "No se pudo actualizar el usuario."
                        )
                    )
                }
            }
        }
    }

    fun onDeleteUser(uid: String) {
        if (_uiState.value.isSubmitting) return

        val currentState = _uiState.value
        if (uid.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Usuario inválido.") }
            return
        }
        if (currentState.isSuperAdmin(uid)) {
            _uiState.update {
                it.copy(errorMessage = "No se puede eliminar al Super Admin de la plataforma.")
            }
            return
        }
        if (uid == currentState.currentProfile?.uid) {
            _uiState.update {
                it.copy(errorMessage = "No puedes eliminar tu propia cuenta.")
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(isSubmitting = true, errorMessage = null, successMessage = null)
            }
            userRepository.deleteUserAsAdmin(uid)
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            successMessage = "Usuario eliminado correctamente."
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            errorMessage = resolveErrorMessage(
                                error = error,
                                fallback = "No se pudo eliminar el usuario."
                            )
                        )
                    }
                }
        }
    }

    fun onRequestSuperAdminTransfer(targetAdminUid: String) {
        if (_uiState.value.isSubmitting) return

        val currentState = _uiState.value
        if (!currentState.isCurrentUserSuperAdmin) {
            _uiState.update {
                it.copy(errorMessage = "Solo el Super Admin actual puede iniciar la transferencia.")
            }
            return
        }
        if (targetAdminUid.isBlank() ||
            currentState.eligibleSuperAdminTargets.none { it.uid == targetAdminUid }
        ) {
            _uiState.update {
                it.copy(
                    errorMessage = "Selecciona un administrador elegible creado por ti."
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(isSubmitting = true, errorMessage = null, successMessage = null)
            }
            userRepository.requestSuperAdminTransfer(targetAdminUid)
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            successMessage = "Solicitud enviada. Ambos administradores deben confirmar el traspaso."
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            errorMessage = resolveErrorMessage(
                                error = error,
                                fallback = "No se pudo iniciar la transferencia de Super Admin."
                            )
                        )
                    }
                }
        }
    }

    fun onConfirmSuperAdminTransfer(transferId: String, currentPassword: String) {
        if (_uiState.value.isSubmitting) return

        if (transferId.isBlank()) {
            _uiState.update {
                it.copy(errorMessage = "No se encontró una transferencia activa válida.")
            }
            return
        }
        if (currentPassword.isBlank()) {
            _uiState.update {
                it.copy(errorMessage = "Ingresa tu contraseña actual para confirmar tu identidad.")
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(isSubmitting = true, errorMessage = null, successMessage = null)
            }
            userRepository.confirmSuperAdminTransfer(transferId, currentPassword)
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            successMessage = "Confirmación registrada correctamente."
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            errorMessage = resolveErrorMessage(
                                error = error,
                                fallback = "No se pudo confirmar la transferencia. Verifica tu contraseña."
                            )
                        )
                    }
                }
        }
    }

    fun onClearMessages() {
        _uiState.update { it.copy(errorMessage = null, successMessage = null) }
    }

    private fun resolveErrorMessage(error: Throwable, fallback: String): String {
        val raw = error.localizedMessage ?: error.message ?: return fallback
        val normalized = raw.lowercase()
        return when {
            normalized.contains("email-already-in-use") ||
                normalized.contains("already in use") -> {
                "Este correo electrónico ya se encuentra registrado en VanVault."
            }
            normalized.contains("permission_denied") ||
                normalized.contains("permission denied") -> {
                "No tienes permisos suficientes para realizar esta acción."
            }
            normalized.contains("wrong_password") ||
                normalized.contains("invalid_login_credentials") ||
                normalized.contains("invalid-credential") ||
                normalized.contains("password is invalid") -> {
                "La contraseña ingresada es incorrecta. Verifícala e inténtalo de nuevo."
            }
            normalized.contains("too-many-requests") -> {
                "Demasiados intentos. Espera unos minutos antes de intentar nuevamente."
            }
            normalized.contains("network") || normalized.contains("unavailable") -> {
                "Sin conexión con el servidor. Verifica tu conexión a internet e inténtalo de nuevo."
            }
            raw.isNotBlank() -> raw
            else -> fallback
        }
    }

    companion object {
        private const val MAX_NAME_LENGTH = 120
        private const val MAX_PHONE_LENGTH = 40
        private val EMAIL_REGEX = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    }
}

/**
 * Estado inmutable de la gestión de usuarios y transferencia de Super Admin.
 */
data class UserManagementUiState(
    val isLoading: Boolean = true,
    val currentProfile: UserProfile? = null,
    val superAdminUid: String? = null,
    val users: List<UserProfile> = emptyList(),
    val searchQuery: String = "",
    val selectedRoleFilter: UserRole? = null,
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null,
    val pendingTransfer: Map<String, Any>? = null
) {
    /** Usuarios filtrados por rol seleccionado y texto de búsqueda. */
    val filteredUsers: List<UserProfile>
        get() {
            val query = searchQuery.trim().lowercase()
            return users.filter { user ->
                val matchesRole = selectedRoleFilter == null || user.role == selectedRoleFilter
                val matchesQuery = query.isEmpty() ||
                    user.displayName.lowercase().contains(query) ||
                    user.email.lowercase().contains(query) ||
                    (user.phone?.lowercase()?.contains(query) == true) ||
                    user.role.displayName.lowercase().contains(query) ||
                    user.role.shortLabel.lowercase().contains(query)
                matchesRole && matchesQuery
            }
        }

    /** UID efectivo del Super Admin actual. */
    val effectiveSuperAdminUid: String?
        get() = superAdminUid?.takeIf { it.isNotBlank() }
            ?: users.firstOrNull { it.isSuperAdmin }?.uid
            ?: currentProfile?.takeIf { it.isSuperAdmin }?.uid

    /** Verdadero si el usuario actual es el Super Admin de la plataforma. */
    val isCurrentUserSuperAdmin: Boolean
        get() {
            val currentUid = currentProfile?.uid ?: return false
            val resolvedSuperUid = effectiveSuperAdminUid
            return if (resolvedSuperUid != null) {
                currentUid == resolvedSuperUid
            } else {
                currentProfile.isSuperAdmin
            }
        }

    /**
     * Administradores elegibles para recibir el rol de Super Admin:
     * cuentas activas con rol ADMIN creadas por el Super Admin actual, excluyéndose a sí mismo.
     */
    val eligibleSuperAdminTargets: List<UserProfile>
        get() {
            val currentUid = currentProfile?.uid ?: return emptyList()
            if (!isCurrentUserSuperAdmin) return emptyList()
            return users.filter { user ->
                user.uid != currentUid &&
                    user.role == UserRole.ADMIN &&
                    user.isActive &&
                    user.createdBy == currentUid
            }
        }

    /** Verdadero si el [uid] corresponde al Super Admin actual. */
    fun isSuperAdmin(uid: String): Boolean {
        val resolvedSuperUid = effectiveSuperAdminUid
        return if (resolvedSuperUid != null) {
            uid == resolvedSuperUid
        } else {
            users.any { it.uid == uid && it.isSuperAdmin }
        }
    }
}
