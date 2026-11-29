package com.vanvault.android.data.sync

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.vanvault.android.domain.model.ColombianPhoneValidator
import com.vanvault.android.domain.repository.UserPhoneSnapshot
import com.vanvault.android.domain.repository.UserRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton

private val Context.pendingPhoneDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "pending_phone_sync"
)

data class PendingPhoneRecord(
    val uid: String,
    val phone: String
)

/**
 * Gestor de sincronización silenciosa (offline-first) para el número celular colombiano.
 *
 * - Persiste en DataStore dedicado (`pending_phone_sync`) el par `(uid, phone)` mientras
 *   esté pendiente de llegar a Firebase RTDB (`/users/{uid}/phone`).
 * - Actualiza inmediatamente [pendingRecord] en memoria para desbloquear la UI sin latencia.
 * - Reintenta en segundo plano de manera totalmente silenciosa cuando vuelve la conectividad
 *   o cuando se observa un [UserPhoneSnapshot.Loaded] para ese usuario.
 */
@Singleton
class PendingPhoneSyncManager @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val userRepository: UserRepository
) {
    private object Keys {
        val PENDING_UID = stringPreferencesKey("pending_uid")
        val PENDING_PHONE = stringPreferencesKey("pending_phone")
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val syncMutex = Mutex()

    private val _pendingRecord = MutableStateFlow<PendingPhoneRecord?>(null)
    val pendingRecord: StateFlow<PendingPhoneRecord?> = _pendingRecord.asStateFlow()

    private val _isHydrated = MutableStateFlow(false)
    val isHydrated: StateFlow<Boolean> = _isHydrated.asStateFlow()

    init {
        registerNetworkCallback()
        scope.launch {
            loadPersistedPendingRecord()
            _isHydrated.value = true
            if (_pendingRecord.value != null) {
                triggerBackgroundSync()
            }
            userRepository.observeCurrentUserPhoneSnapshot().collect { snapshot ->
                if (snapshot is UserPhoneSnapshot.Loaded) {
                    val pending = _pendingRecord.value
                    if (pending != null && pending.uid == snapshot.uid) {
                        if (ColombianPhoneValidator.normalizeOrNull(snapshot.phone) == pending.phone) {
                            clearPendingIfMatching(pending.uid, pending.phone)
                        } else {
                            triggerBackgroundSync()
                        }
                    }
                }
            }
        }
    }

    /**
     * Valida y encola el teléfono inmediatamente en memoria (sincrónico, no bloqueante),
     * lo persiste en DataStore y dispara un intento silencioso de subida a RTDB.
     */
    fun enqueueAndSyncSilently(uid: String, rawPhone: String): Boolean {
        if (uid.isBlank()) return false
        val normalized = ColombianPhoneValidator.normalizeOrNull(rawPhone) ?: return false

        _pendingRecord.value = PendingPhoneRecord(uid = uid, phone = normalized)
        scope.launch {
            persistPendingRecord(uid, normalized)
            attemptSilentUpload(uid, normalized)
        }
        return true
    }

    /**
     * Lanza un reintento silencioso en segundo plano si existe un registro pendiente.
     */
    fun triggerBackgroundSync() {
        val pending = _pendingRecord.value ?: return
        scope.launch {
            attemptSilentUpload(pending.uid, pending.phone)
        }
    }

    /**
     * Devuelve el teléfono efectivo a mostrar/evaluar para [uid]:
     * prioriza el pendiente local aún no sincronizado, y de lo contrario usa [remotePhone].
     */
    fun effectivePhoneFor(uid: String, remotePhone: String?): String? {
        val pending = _pendingRecord.value
        if (pending != null && pending.uid == uid) {
            return pending.phone
        }
        return remotePhone?.takeIf { it.isNotBlank() }
    }

    fun isPendingFor(uid: String): Boolean = _pendingRecord.value?.uid == uid

    private suspend fun loadPersistedPendingRecord() {
        runCatching {
            val prefs = context.pendingPhoneDataStore.data.first()
            val uid = prefs[Keys.PENDING_UID].orEmpty()
            val phone = prefs[Keys.PENDING_PHONE]
            val normalized = ColombianPhoneValidator.normalizeOrNull(phone)
            if (uid.isNotBlank() && normalized != null && _pendingRecord.value == null) {
                _pendingRecord.value = PendingPhoneRecord(uid = uid, phone = normalized)
            }
        }
    }

    private suspend fun persistPendingRecord(uid: String, normalizedPhone: String) {
        val expected = PendingPhoneRecord(uid = uid, phone = normalizedPhone)
        runCatching {
            context.pendingPhoneDataStore.edit { prefs ->
                if (_pendingRecord.value == expected) {
                    prefs[Keys.PENDING_UID] = uid
                    prefs[Keys.PENDING_PHONE] = normalizedPhone
                }
            }
        }
    }

    private suspend fun clearPendingIfMatching(uid: String, normalizedPhone: String) {
        val expected = PendingPhoneRecord(uid = uid, phone = normalizedPhone)
        if (_pendingRecord.value != expected) return
        runCatching {
            context.pendingPhoneDataStore.edit { prefs ->
                if (_pendingRecord.value == expected) {
                    prefs.remove(Keys.PENDING_UID)
                    prefs.remove(Keys.PENDING_PHONE)
                }
            }
        }
        _pendingRecord.compareAndSet(expected, null)
    }

    private suspend fun attemptSilentUpload(uid: String, normalizedPhone: String) {
        syncMutex.withLock {
            val current = _pendingRecord.value ?: return
            if (current.uid != uid || current.phone != normalizedPhone) return
            if (!isNetworkCurrentlyAvailable()) return

            try {
                val result = withTimeoutOrNull(UPLOAD_TIMEOUT_MS) {
                    userRepository.updateCurrentUserPhone(uid, normalizedPhone)
                }
                if (result?.isSuccess == true) {
                    clearPendingIfMatching(uid, normalizedPhone)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                // Mantiene el registro persistido en DataStore para reintento automático silencioso
            }
        }
    }

    private fun registerNetworkCallback() {
        runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return
            cm.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    triggerBackgroundSync()
                }

                override fun onCapabilitiesChanged(
                    network: Network,
                    networkCapabilities: NetworkCapabilities
                ) {
                    val hasInternet = networkCapabilities.hasCapability(
                        NetworkCapabilities.NET_CAPABILITY_INTERNET
                    )
                    val isValidated = networkCapabilities.hasCapability(
                        NetworkCapabilities.NET_CAPABILITY_VALIDATED
                    )
                    if (hasInternet && isValidated) {
                        triggerBackgroundSync()
                    } else if (hasInternet) {
                        triggerBackgroundSync()
                    }
                }
            })
        }
    }

    private fun isNetworkCurrentlyAvailable(): Boolean = runCatching {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return@runCatching false
        val activeNetwork = cm.activeNetwork ?: return@runCatching false
        val capabilities = cm.getNetworkCapabilities(activeNetwork) ?: return@runCatching false
        capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }.getOrDefault(false)

    companion object {
        private const val UPLOAD_TIMEOUT_MS = 8_000L
    }
}
