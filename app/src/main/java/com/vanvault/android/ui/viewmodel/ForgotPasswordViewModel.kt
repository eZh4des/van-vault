package com.vanvault.android.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

/**
 * ViewModel para [com.vanvault.android.ui.screens.ForgotPasswordScreen].
 *
 * UDF: expone [ForgotPasswordUiState] como única fuente de verdad (SSOT) para que la UI
 * muestre errores en línea ([ForgotPasswordUiState.emailError]) y diálogos M3
 * ([ForgotPasswordUiState.errorMessage] vía `VanVaultDialog`) en lugar de `Toast`.
 *
 * DI: Hilt inyecta [FirebaseAuth] desde [com.vanvault.android.di.FirebaseModule].
 */
@HiltViewModel
class ForgotPasswordViewModel @Inject constructor(
    private val auth: FirebaseAuth
) : ViewModel() {

    private val _uiState = MutableStateFlow(ForgotPasswordUiState())
    val uiState: StateFlow<ForgotPasswordUiState> = _uiState.asStateFlow()

    fun onEmailChange(v: String) {
        _uiState.update {
            it.copy(
                email = v,
                emailError = null,
                errorMessage = null
            )
        }
    }

    fun onErrorDismissed() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun onSendResetEmail() {
        val current = _uiState.value
        if (current.isLoading) return

        val trimmedEmail = current.email.trim()
        val validationError = validateEmail(trimmedEmail)
        if (validationError != null) {
            _uiState.update {
                it.copy(
                    emailError = validationError,
                    errorMessage = null
                )
            }
            return
        }

        _uiState.update {
            it.copy(
                isLoading = true,
                emailError = null,
                errorMessage = null
            )
        }

        viewModelScope.launch {
            try {
                auth.sendPasswordResetEmail(trimmedEmail).await()
                _uiState.update {
                    it.copy(
                        email = trimmedEmail,
                        isLoading = false,
                        isSent = true,
                        emailError = null,
                        errorMessage = null
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = mapFirebaseError(e)
                    )
                }
            }
        }
    }

    private fun validateEmail(email: String): String? = when {
        email.isBlank() ->
            "Ingresa tu correo electrónico para recibir el enlace de recuperación."
        email.length > MAX_EMAIL_LENGTH ->
            "El correo electrónico es demasiado largo."
        !EMAIL_REGEX.matches(email) ->
            "Ingresa un correo electrónico válido (ej. nombre@dominio.com)."
        else -> null
    }

    private fun mapFirebaseError(error: Exception): String {
        val raw = error.message.orEmpty().lowercase()
        return when {
            error is FirebaseNetworkException || "network" in raw || "timeout" in raw ->
                "Sin conexión a internet. Verifica tu red e intenta nuevamente."
            error is FirebaseTooManyRequestsException || "too many requests" in raw ->
                "Demasiados intentos en poco tiempo. Espera unos minutos e intenta más tarde."
            error is FirebaseAuthInvalidCredentialsException ||
                "badly formatted" in raw || "invalid email" in raw ->
                "El formato del correo electrónico no es válido."
            error is FirebaseAuthInvalidUserException ||
                "no user record" in raw || "user not found" in raw ->
                "No encontramos una cuenta registrada con este correo electrónico."
            else ->
                "No se pudo enviar el correo de recuperación. Intenta nuevamente más tarde."
        }
    }

    companion object {
        private const val MAX_EMAIL_LENGTH = 254
        private val EMAIL_REGEX = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    }
}

data class ForgotPasswordUiState(
    val email: String = "",
    val isLoading: Boolean = false,
    val isSent: Boolean = false,
    val errorMessage: String? = null,
    val emailError: String? = null
) {
    val canSubmit: Boolean
        get() = email.isNotBlank() && !isLoading
}
