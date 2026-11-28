package com.vanvault.android.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vanvault.android.domain.model.UserProfile
import com.vanvault.android.domain.usecase.GetUserProfileUseCase
import com.vanvault.android.domain.usecase.ObserveUserProfileUseCase
import com.vanvault.android.domain.usecase.SaveTwoFactorUseCase
import com.vanvault.android.domain.usecase.SignOutUseCase
import com.vanvault.android.domain.usecase.UpdateUserProfileUseCase
import com.vanvault.android.ui.util.TotpHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ViewModel para [com.vanvault.android.ui.screens.MyAccountScreen].
 *
 * Exposición:
 *  - [uiState]: estado unidireccional de perfil, mensajes one-shot y flujo completo
 *    de inscripción/desactivación de autenticación en dos pasos (2FA TOTP).
 *
 * DI: Hilt provee los 5 UseCases automáticamente.
 */
@HiltViewModel
class MyAccountViewModel @Inject constructor(
    private val observeProfile: ObserveUserProfileUseCase,
    private val getProfile: GetUserProfileUseCase,
    private val updateProfile: UpdateUserProfileUseCase,
    private val signOut: SignOutUseCase,
    private val saveTwoFactor: SaveTwoFactorUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(MyAccountUiState())
    val uiState: StateFlow<MyAccountUiState> = _uiState.asStateFlow()

    init {
        loadProfile()
        observeProfileChanges()
    }

    /**
     * Carga inicial del perfil y se suscribe a cambios reactivos.
     */
    private fun loadProfile() {
        viewModelScope.launch {
            val profile = getProfile()
            _uiState.update { it.copy(isLoading = false, profile = profile) }
        }
    }

    private fun observeProfileChanges() {
        viewModelScope.launch {
            observeProfile()
                .catch {
                    _uiState.update { s -> s.copy(isLoading = false) }
                }
                .collect { profile ->
                    _uiState.update { it.copy(isLoading = false, profile = profile) }
                }
        }
    }

    fun onUpdateProfile(displayName: String, phone: String?) {
        viewModelScope.launch {
            val result = updateProfile(displayName, phone)
            result.onSuccess {
                _uiState.update { it.copy(message = "Perfil actualizado") }
            }.onFailure { error ->
                _uiState.update { it.copy(message = error.message ?: "Error al actualizar perfil") }
            }
        }
    }

    /**
     * Inicia la inscripción de 2FA generando un secreto Base32 criptográfico y el URI
     * `otpauth://totp/...` compatible con Google Authenticator.
     */
    fun onStartTwoFactorSetup() {
        val email = _uiState.value.profile?.email?.takeIf { it.isNotBlank() } ?: "user@vanvault.com"
        val secret = TotpHelper.generateSecret()
        val uri = TotpHelper.buildOtpAuthUri(email = email, secret = secret)
        _uiState.update {
            it.copy(
                showTwoFactorSetup = true,
                pendingSecret = secret,
                pendingOtpAuthUri = uri,
                totpCodeInput = "",
                totpError = null,
                isSavingTwoFactor = false
            )
        }
    }

    /** Cancela el diálogo de configuración 2FA y limpia el secreto temporal de memoria. */
    fun onCancelTwoFactorSetup() {
        _uiState.update {
            it.copy(
                showTwoFactorSetup = false,
                pendingSecret = "",
                pendingOtpAuthUri = "",
                totpCodeInput = "",
                totpError = null,
                isSavingTwoFactor = false
            )
        }
    }

    /** Actualiza el código TOTP ingresado filtrando solo dígitos hasta un máximo de 6. */
    fun onTotpCodeChange(code: String) {
        val filtered = code.filter { it.isDigit() }.take(6)
        _uiState.update { it.copy(totpCodeInput = filtered, totpError = null) }
    }

    /**
     * Verifica el código de 6 dígitos con [TotpHelper.verifyCode]; si es válido persiste
     * el 2FA habilitado en Firebase RTDB mediante [SaveTwoFactorUseCase].
     */
    fun onVerifyAndEnableTwoFactor(invalidMsg: String, successMsg: String) {
        val current = _uiState.value
        if (current.isSavingTwoFactor) return

        val isValid = TotpHelper.verifyCode(
            secret = current.pendingSecret,
            code = current.totpCodeInput
        )
        if (!isValid) {
            _uiState.update { it.copy(totpError = invalidMsg) }
            return
        }

        _uiState.update { it.copy(isSavingTwoFactor = true, totpError = null) }
        val secretToSave = current.pendingSecret
        viewModelScope.launch {
            val result = saveTwoFactor(enabled = true, secret = secretToSave)
            result.onSuccess {
                _uiState.update { state ->
                    state.copy(
                        showTwoFactorSetup = false,
                        pendingSecret = "",
                        pendingOtpAuthUri = "",
                        totpCodeInput = "",
                        totpError = null,
                        isSavingTwoFactor = false,
                        profile = state.profile?.copy(
                            twoFactorEnabled = true,
                            twoFactorSecret = secretToSave
                        ),
                        message = successMsg
                    )
                }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        isSavingTwoFactor = false,
                        totpError = error.message ?: invalidMsg
                    )
                }
            }
        }
    }

    /** Desactiva el 2FA y elimina el secreto almacenado en Firebase RTDB. */
    fun onDisableTwoFactor(successMsg: String) {
        if (_uiState.value.isSavingTwoFactor) return
        _uiState.update { it.copy(isSavingTwoFactor = true) }
        viewModelScope.launch {
            val result = saveTwoFactor(enabled = false, secret = null)
            result.onSuccess {
                _uiState.update { state ->
                    state.copy(
                        isSavingTwoFactor = false,
                        profile = state.profile?.copy(
                            twoFactorEnabled = false,
                            twoFactorSecret = null
                        ),
                        message = successMsg
                    )
                }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        isSavingTwoFactor = false,
                        message = error.message ?: "Error"
                    )
                }
            }
        }
    }

    fun onSignOut() {
        if (_uiState.value.isSigningOut) return
        _uiState.update { it.copy(isSigningOut = true) }
        viewModelScope.launch {
            signOut()
            _uiState.update { it.copy(isSigningOut = false, loggedOut = true) }
        }
    }

    fun onLogoutHandled() {
        _uiState.update { it.copy(loggedOut = false) }
    }

    fun onMessageShown() {
        _uiState.update { it.copy(message = null) }
    }
}

data class MyAccountUiState(
    val isLoading: Boolean = true,
    val profile: UserProfile? = null,
    val message: String? = null,
    val showTwoFactorSetup: Boolean = false,
    val pendingSecret: String = "",
    val pendingOtpAuthUri: String = "",
    val totpCodeInput: String = "",
    val totpError: String? = null,
    val isSavingTwoFactor: Boolean = false,
    val isSigningOut: Boolean = false,
    val loggedOut: Boolean = false
)
