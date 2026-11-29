package com.vanvault.android.domain.repository

import com.vanvault.android.domain.model.UserProfile
import com.vanvault.android.domain.model.UserRole
import kotlinx.coroutines.flow.Flow

/**
 * Snapshot explícito del teléfono del usuario autenticado para distinguir
 * carga inicial de RTDB frente a ausencia real de teléfono.
 */
sealed interface UserPhoneSnapshot {
    data object Loading : UserPhoneSnapshot
    data object SignedOut : UserPhoneSnapshot
    data class Loaded(
        val uid: String,
        val displayName: String,
        val phone: String?
    ) : UserPhoneSnapshot
}

/**
 * Repositorio de Usuario (Auth + Profile + Administración + 2FA + SuperAdmin).
 *
 * 100% compatible con Firebase Spark ($0, sin Cloud Functions):
 *  - FirebaseAuth (sesión, registro, instancia secundaria para creación por admin, re-autenticación)
 *  - Realtime Database (`/users/{uid}`, `/superAdmin/uid`, `/superAdminTransfer`) protegido con `database.rules.json`
 */
interface UserRepository {
    /** Devuelve el perfil actual o null si no hay sesión. Cold flow. */
    fun observeCurrentProfile(): Flow<UserProfile?>

    /** Snapshot del perfil actual. */
    suspend fun getCurrentProfile(): UserProfile?

    /**
     * Registra un nuevo usuario en Auth + `/users/{uid}` y envía correo de verificación.
     */
    suspend fun registerUser(
        email: String,
        password: String,
        displayName: String,
        phone: String?,
        role: UserRole
    ): Result<UserProfile>

    /**
     * Inicia sesión con email + contraseña y lee el perfil/rol real desde RTDB.
     */
    suspend fun loginUser(email: String, password: String): Result<UserProfile>

    /** Actualiza los datos del perfil del usuario actual. */
    suspend fun updateProfile(displayName: String, phone: String?): Result<Unit>

    /** Cierra la sesión del usuario actual. */
    suspend fun signOut(): Result<Unit>

    /** Observa la lista completa de usuarios registrados en `/users`. */
    fun observeAllUsers(): Flow<List<UserProfile>>

    /** Observa en tiempo real el UID del SuperAdmin desde `/superAdmin/uid`. */
    fun observeSuperAdminUid(): Flow<String?>

    /** Persiste la configuración 2FA (TOTP) del usuario actual en `/users/{uid}`. */
    suspend fun saveTwoFactor(enabled: Boolean, secret: String?): Result<Unit>

    /** Crea un usuario como administrador usando FirebaseApp secundaria + RTDB (plan Spark). */
    suspend fun createUserAsAdmin(
        name: String,
        email: String,
        phone: String?,
        role: UserRole
    ): Result<Unit>

    /**
     * Actualiza un usuario como administrador en RTDB (protegido por `database.rules.json`).
     */
    suspend fun updateUserAsAdmin(
        uid: String,
        name: String,
        phone: String?,
        role: UserRole
    ): Result<Unit>

    /** Desactiva y bloquea lógicamente a un usuario en RTDB (plan Spark). */
    suspend fun deleteUserAsAdmin(uid: String): Result<Unit>

    /**
     * Solicita transferencia de rol SuperAdmin en RTDB (`/superAdminTransfer`)
     * y dispara verificación de identidad con Firebase Auth.
     */
    suspend fun requestSuperAdminTransfer(targetAdminUid: String): Result<Unit>

    /**
     * Re-autentica al usuario actual con su contraseña y confirma la transferencia bilateral;
     * al confirmar ambas partes actualiza `/superAdmin/uid` atómicamente (validado en `database.rules.json`).
     */
    suspend fun confirmSuperAdminTransfer(
        transferId: String,
        currentPassword: String
    ): Result<Unit>

    /** Observa una transferencia de SuperAdmin pendiente desde `/superAdminTransfer`. */
    fun observePendingTransfer(): Flow<Map<String, Any>?>

    /**
     * Observa el snapshot de teléfono del usuario actual diferenciando sesión cerrada,
     * carga inicial de RTDB y datos reales cargados desde `/users/{uid}`.
     */
    fun observeCurrentUserPhoneSnapshot(): Flow<UserPhoneSnapshot>

    /**
     * Actualiza únicamente el campo `phone` del usuario actual en `/users/{uid}`
     * mediante `updateChildren` tras validar y normalizar el número colombiano.
     */
    suspend fun updateCurrentUserPhone(uid: String, normalizedPhone: String): Result<Unit>
}
