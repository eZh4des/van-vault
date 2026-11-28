package com.vanvault.android.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vanvault.android.domain.model.UserRole
import com.vanvault.android.domain.usecase.ObserveUserProfileUseCase
import com.vanvault.android.domain.usecase.SignOutUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ViewModel para [com.vanvault.android.ui.screens.ProfileScreen].
 *
 * Observa reactivamente el perfil del usuario actual para exponer su rol
 * ([UserRole]) y condición de Super Admin, además de coordinar el cierre de sesión.
 *
 * DI: Hilt provee [ObserveUserProfileUseCase] y [SignOutUseCase].
 */
@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val observeProfile: ObserveUserProfileUseCase,
    private val signOut: SignOutUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProfileUiState())
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    init {
        observeUserRole()
    }

    private fun observeUserRole() {
        viewModelScope.launch {
            observeProfile()
                .catch { /* Ignorar cancelaciones/errores de RTDB al cerrar sesión */ }
                .collect { profile ->
                    _uiState.update { state ->
                        state.copy(
                            userRole = profile?.role ?: UserRole.CLIENT,
                            isSuperAdmin = profile?.isSuperAdmin ?: false
                        )
                    }
                }
        }
    }

    fun onLogout() {
        _uiState.update { it.copy(isLoggingOut = true) }
        viewModelScope.launch {
            signOut()
            _uiState.update { it.copy(isLoggingOut = false, loggedOut = true) }
        }
    }

    /** Llamado después de navegar a login para limpiar el estado. */
    fun onLogoutHandled() {
        _uiState.update { it.copy(loggedOut = false) }
    }
}

data class ProfileUiState(
    val userRole: UserRole = UserRole.CLIENT,
    val isSuperAdmin: Boolean = false,
    val isLoggingOut: Boolean = false,
    val loggedOut: Boolean = false
)
