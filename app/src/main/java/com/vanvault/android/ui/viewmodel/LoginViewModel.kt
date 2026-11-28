package com.vanvault.android.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vanvault.android.domain.usecase.LoginUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ViewModel para [com.vanvault.android.ui.screens.LoginScreen].
 *
 * UDF: [uiState] inmutable + [effects] one-shot.
 *
 * DI: Hilt provee [LoginUseCase].
 */
@HiltViewModel
class LoginViewModel @Inject constructor(
    private val loginUseCase: LoginUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<LoginEffect>(extraBufferCapacity = 2)
    val effects: SharedFlow<LoginEffect> = _effects.asSharedFlow()

    fun onEmailChange(v: String) = _uiState.update {
        it.copy(email = v, emailError = null, errorMessage = null)
    }

    fun onPasswordChange(v: String) = _uiState.update {
        it.copy(password = v, passwordError = null, errorMessage = null)
    }

    fun onTogglePasswordVisibility() {
        _uiState.update { it.copy(passwordVisible = !it.passwordVisible) }
    }

    fun onErrorShown() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun onLogin() {
        val s = _uiState.value
        if (s.isSubmitting) return

        val trimmedEmail = s.email.trim()
        val emailErr = when {
            trimmedEmail.isBlank() -> "Ingresa tu correo electrónico."
            !EMAIL_REGEX.matches(trimmedEmail) -> "Ingresa una dirección de correo electrónico válida."
            else -> null
        }
        val passwordErr = when {
            s.password.isBlank() -> "Ingresa tu contraseña."
            s.password.length < LoginUseCase.MIN_PASSWORD_LENGTH ->
                "La contraseña debe tener al menos ${LoginUseCase.MIN_PASSWORD_LENGTH} caracteres."
            else -> null
        }

        if (emailErr != null || passwordErr != null) {
            _uiState.update {
                it.copy(
                    emailError = emailErr,
                    passwordError = passwordErr,
                    errorMessage = null
                )
            }
            return
        }

        _uiState.update {
            it.copy(
                isSubmitting = true,
                emailError = null,
                passwordError = null,
                errorMessage = null
            )
        }
        viewModelScope.launch {
            val result = loginUseCase(trimmedEmail, s.password)
            _uiState.update { it.copy(isSubmitting = false) }
            result
                .onSuccess { profile ->
                    if (profile.isEmailVerified) {
                        _effects.tryEmit(LoginEffect.Success(profile))
                    } else {
                        _uiState.update {
                            it.copy(errorMessage = "Verifica tu correo electrónico primero.")
                        }
                    }
                }
                .onFailure { e ->
                    val msg = mapFirebaseError(e.message)
                    _uiState.update { it.copy(errorMessage = msg) }
                }
        }
    }

    /**
     * Mapea errores de Firebase a mensajes amigables en español.
     */
    private fun mapFirebaseError(raw: String?): String {
        val m = raw.orEmpty().lowercase()
        return when {
            "no user record" in m || "user not found" in m ->
                "No existe una cuenta con este correo electrónico."
            "password is invalid" in m || "wrong password" in m ->
                "Contraseña incorrecta."
            "network" in m || "timeout" in m ->
                "Sin conexión. Verifica tu red."
            "too many requests" in m ->
                "Demasiados intentos. Intenta más tarde."
            else -> raw ?: "Error desconocido al iniciar sesión."
        }
    }

    companion object {
        private val EMAIL_REGEX = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    }
}

data class LoginUiState(
    val email: String = "",
    val password: String = "",
    val passwordVisible: Boolean = false,
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val emailError: String? = null,
    val passwordError: String? = null
)

sealed interface LoginEffect {
    data class Success(val profile: com.vanvault.android.domain.model.UserProfile) : LoginEffect
}