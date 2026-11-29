package com.vanvault.android.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vanvault.android.domain.model.ColombianPhoneValidator
import com.vanvault.android.domain.usecase.RegisterUseCase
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
 * ViewModel para [com.vanvault.android.ui.screens.RegisterScreen].
 *
 * UDF: expone [uiState] (inmutable) + [effects] (one-shot).
 *
 * DI: Hilt provee [RegisterUseCase].
 */
@HiltViewModel
class RegisterViewModel @Inject constructor(
    private val registerUseCase: RegisterUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(RegisterUiState())
    val uiState: StateFlow<RegisterUiState> = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<RegisterEffect>(extraBufferCapacity = 2)
    val effects: SharedFlow<RegisterEffect> = _effects.asSharedFlow()

    /**
     * Cambia el nombre y limpia el error en línea del campo.
     */
    fun onNameChange(v: String) = _uiState.update {
        it.copy(name = v, nameError = null, errorMessage = null)
    }

    fun onPhoneChange(v: String) = _uiState.update {
        it.copy(
            phone = ColombianPhoneValidator.sanitizeInput(v),
            phoneError = null,
            errorMessage = null
        )
    }

    fun onEmailChange(v: String) = _uiState.update {
        it.copy(email = v, emailError = null, errorMessage = null)
    }

    fun onPasswordChange(v: String) = _uiState.update {
        it.copy(password = v, passwordError = null, confirmPasswordError = null, errorMessage = null)
    }

    fun onConfirmPasswordChange(v: String) = _uiState.update {
        it.copy(confirmPassword = v, confirmPasswordError = null, errorMessage = null)
    }

    /**
     * Llamado por la UI tras mostrar el diálogo de error para limpiar el state.
     */
    fun onErrorShown() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun onRegister() {
        val s = _uiState.value
        if (s.isSubmitting) return

        val trimmedName = s.name.trim()
        val trimmedEmail = s.email.trim().lowercase()

        val nameErr = when {
            trimmedName.isBlank() -> "El nombre es obligatorio."
            trimmedName.length < 3 -> "El nombre debe tener al menos 3 caracteres."
            else -> null
        }

        val phoneErr = ColombianPhoneValidator.validateErrorMessage(s.phone)

        val emailErr = when {
            trimmedEmail.isBlank() -> "El correo electrónico es obligatorio."
            trimmedEmail.length > MAX_EMAIL_LENGTH -> "El correo electrónico es demasiado largo."
            !EMAIL_REGEX.matches(trimmedEmail) -> "El correo debe ser una dirección válida."
            else -> null
        }

        val passwordErr = when {
            s.password.isBlank() -> "La contraseña es obligatoria."
            !PASSWORD_REGEX.matches(s.password) ->
                "La contraseña debe tener al menos 8 caracteres, una mayúscula, una minúscula y un número."
            else -> null
        }

        val confirmPasswordErr = when {
            s.confirmPassword.isBlank() -> "Confirma tu contraseña."
            s.password != s.confirmPassword -> "Las contraseñas no coinciden."
            else -> null
        }

        if (nameErr != null || phoneErr != null || emailErr != null || passwordErr != null || confirmPasswordErr != null) {
            _uiState.update {
                it.copy(
                    nameError = nameErr,
                    phoneError = phoneErr,
                    emailError = emailErr,
                    passwordError = passwordErr,
                    confirmPasswordError = confirmPasswordErr,
                    errorMessage = null
                )
            }
            return
        }

        _uiState.update {
            it.copy(
                isSubmitting = true,
                nameError = null,
                phoneError = null,
                emailError = null,
                passwordError = null,
                confirmPasswordError = null,
                errorMessage = null
            )
        }
        viewModelScope.launch {
            val result = registerUseCase(
                name = trimmedName,
                email = trimmedEmail,
                password = s.password,
                confirmPassword = s.confirmPassword,
                phone = ColombianPhoneValidator.normalizeOrNull(s.phone)
            )
            _uiState.update { it.copy(isSubmitting = false) }
            result
                .onSuccess { profile ->
                    _effects.tryEmit(RegisterEffect.Success(profile.email))
                }
                .onFailure { e ->
                    val msg = e.message ?: "Error desconocido al registrar."
                    _uiState.update { it.copy(errorMessage = msg) }
                }
        }
    }

    companion object {
        private const val MAX_EMAIL_LENGTH = 254
        private val EMAIL_REGEX = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
        private val PASSWORD_REGEX = Regex("^(?=.*[0-9])(?=.*[a-z])(?=.*[A-Z]).{8,}$")
    }
}

data class RegisterUiState(
    val name: String = "",
    val phone: String = "",
    val email: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val passwordVisible: Boolean = false,
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val nameError: String? = null,
    val phoneError: String? = null,
    val emailError: String? = null,
    val passwordError: String? = null,
    val confirmPasswordError: String? = null
)

sealed interface RegisterEffect {
    data class Success(val email: String) : RegisterEffect
}