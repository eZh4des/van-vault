package com.vanvault.android.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vanvault.android.data.sync.PendingPhoneSyncManager
import com.vanvault.android.domain.model.ColombianPhoneValidator
import com.vanvault.android.domain.repository.UserPhoneSnapshot
import com.vanvault.android.domain.repository.UserRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ViewModel global encargado de verificar si el usuario autenticado posee un celular
 * colombiano válido (+57, 10 dígitos iniciando por 3).
 *
 * Combina el snapshot remoto en RTDB ([UserRepository.observeCurrentUserPhoneSnapshot])
 * con la cola local silenciosa ([PendingPhoneSyncManager.pendingRecord]) para:
 *  - Evitar parpadeos mientras carga la sesión o RTDB ([UserPhoneSnapshot.Loading]/[UserPhoneSnapshot.SignedOut]).
 *  - Cerrar el modal inmediatamente al guardar un número válido, incluso offline, mientras
 *    se sincroniza en segundo plano sin bloquear la UI.
 */
@HiltViewModel
class PhoneComplianceViewModel @Inject constructor(
    private val userRepository: UserRepository,
    private val pendingPhoneSyncManager: PendingPhoneSyncManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(PhoneComplianceUiState())
    val uiState: StateFlow<PhoneComplianceUiState> = _uiState.asStateFlow()

    init {
        observePhoneCompliance()
    }

    private fun observePhoneCompliance() {
        viewModelScope.launch {
            combine(
                userRepository.observeCurrentUserPhoneSnapshot(),
                pendingPhoneSyncManager.pendingRecord,
                pendingPhoneSyncManager.isHydrated
            ) { snapshot, pending, isHydrated ->
                Triple(snapshot, pending, isHydrated)
            }
                .catch {
                    _uiState.update { it.copy(shouldShowModal = false) }
                }
                .collect { (snapshot, pending, isHydrated) ->
                    if (!isHydrated) {
                        _uiState.update { it.copy(shouldShowModal = false) }
                        return@collect
                    }
                    when (snapshot) {
                        is UserPhoneSnapshot.Loaded -> {
                            val hasValidRemote = ColombianPhoneValidator.isValid(snapshot.phone)
                            val hasPendingLocal = pending?.uid == snapshot.uid &&
                                ColombianPhoneValidator.isValid(pending.phone)
                            val shouldShowModal = !hasValidRemote && !hasPendingLocal

                            _uiState.update { current ->
                                val uidChanged = current.uid != snapshot.uid
                                current.copy(
                                    shouldShowModal = shouldShowModal,
                                    uid = snapshot.uid,
                                    displayName = snapshot.displayName,
                                    phoneInput = if (uidChanged) "" else current.phoneInput,
                                    phoneError = if (uidChanged) null else current.phoneError
                                )
                            }
                        }

                        UserPhoneSnapshot.Loading -> {
                            _uiState.update { it.copy(shouldShowModal = false) }
                        }

                        UserPhoneSnapshot.SignedOut -> {
                            _uiState.update { PhoneComplianceUiState(shouldShowModal = false) }
                        }
                    }
                }
        }
    }

    fun onPhoneInputChange(raw: String) {
        _uiState.update {
            it.copy(
                phoneInput = ColombianPhoneValidator.sanitizeInput(raw),
                phoneError = null
            )
        }
    }

    fun onSubmitPhone(isEnglish: Boolean = false) {
        val state = _uiState.value
        val error = ColombianPhoneValidator.validateErrorMessage(state.phoneInput, isEnglish)
        if (error != null) {
            _uiState.update { it.copy(phoneError = error) }
            return
        }

        if (state.uid.isBlank()) return

        val accepted = pendingPhoneSyncManager.enqueueAndSyncSilently(state.uid, state.phoneInput)
        if (accepted) {
            _uiState.update {
                it.copy(
                    shouldShowModal = false,
                    phoneInput = "",
                    phoneError = null
                )
            }
        } else {
            _uiState.update {
                it.copy(
                    phoneError = if (isEnglish) {
                        "Enter a valid 10-digit Colombian mobile number (e.g. ${ColombianPhoneValidator.EXAMPLE_NUMBER})."
                    } else {
                        "Ingresa un número celular colombiano válido de 10 dígitos (ej. ${ColombianPhoneValidator.EXAMPLE_NUMBER})."
                    }
                )
            }
        }
    }
}

data class PhoneComplianceUiState(
    val shouldShowModal: Boolean = false,
    val uid: String = "",
    val displayName: String = "",
    val phoneInput: String = "",
    val phoneError: String? = null
)
