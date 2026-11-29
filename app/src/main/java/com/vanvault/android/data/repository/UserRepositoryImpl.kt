package com.vanvault.android.data.repository

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuth.AuthStateListener
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.vanvault.android.domain.model.ColombianPhoneValidator
import com.vanvault.android.domain.model.UserProfile
import com.vanvault.android.domain.model.UserRole
import com.vanvault.android.domain.repository.UserPhoneSnapshot
import com.vanvault.android.domain.repository.UserRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Implementación 100% Firebase Spark ($0, sin Cloud Functions ni facturación) de [UserRepository].
 *
 * Estrategia Spark:
 *  - **Creación de usuarios por admin**: instancia secundaria temporal de [FirebaseApp] para
 *    crear la cuenta en Firebase Auth y disparar el correo de establecer contraseña sin cerrar
 *    la sesión del administrador principal; luego el admin escribe `/users/{uid}` en RTDB.
 *  - **Actualización y bloqueo lógico**: escritura directa en `/users/{uid}` protegida en
 *    servidor por `database.rules.json` (`isActive = false`, `deleted = true`), bloqueando
 *    login y lectura/escritura a cuentas desactivadas.
 *  - **Traspaso bilateral de Super Admin**: validación en servidor vía `database.rules.json`
 *    exigiendo re-autenticación y confirmación independiente de `fromUid` y `toUid` antes
 *    de permitir la actualización atómica de `/superAdmin/uid`.
 */
@Singleton
class UserRepositoryImpl @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val auth: FirebaseAuth,
    private val database: FirebaseDatabase
) : UserRepository {

    override fun observeCurrentProfile(): Flow<UserProfile?> = channelFlow {
        var latestUser: FirebaseUser? = null
        var latestProfileSnap: DataSnapshot? = null
        var latestSuperAdminUid: String? = null
        var activeUid: String? = null
        var activeProfileListener: ValueEventListener? = null

        fun emitCurrent() {
            val user = latestUser
            if (user == null) {
                trySend(null)
            } else {
                val isDeleted = (latestProfileSnap?.child("deleted")?.value as? Boolean) == true
                val isActive = (latestProfileSnap?.child("isActive")?.value as? Boolean) ?: true
                if (latestProfileSnap != null && (isDeleted || !isActive)) {
                    // Si un administrador desactivó esta cuenta, cerrar sesión inmediatamente
                    auth.signOut()
                    trySend(null)
                } else {
                    trySend(snapshotToProfile(user, latestProfileSnap, latestSuperAdminUid))
                }
            }
        }

        fun detachProfileListener() {
            val uid = activeUid
            val listener = activeProfileListener
            if (uid != null && listener != null) {
                database.getReference(USER_PATH).child(uid).removeEventListener(listener)
            }
            activeUid = null
            activeProfileListener = null
        }

        val superAdminRef = database.getReference(SUPER_ADMIN_PATH)
        val superAdminListener = superAdminRef.addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                latestSuperAdminUid = snapshot.readSuperAdminUid()
                if (latestUser != null) emitCurrent()
            }

            override fun onCancelled(error: DatabaseError) {
                // Mantiene último valor conocido de superAdminUid sin romper el flujo
            }
        })

        val authListener = AuthStateListener { firebaseAuth ->
            val user = firebaseAuth.currentUser
            if (user == null) {
                detachProfileListener()
                latestUser = null
                latestProfileSnap = null
                trySend(null)
            } else {
                latestUser = user
                if (activeUid == user.uid && activeProfileListener != null) {
                    emitCurrent()
                    return@AuthStateListener
                }
                detachProfileListener()
                latestProfileSnap = null
                activeUid = user.uid

                val profileRef = database.getReference(USER_PATH).child(user.uid)
                val valueListener = profileRef.addValueEventListener(object : ValueEventListener {
                    override fun onDataChange(snapshot: DataSnapshot) {
                        latestProfileSnap = snapshot
                        emitCurrent()
                    }

                    override fun onCancelled(error: DatabaseError) {
                        emitCurrent()
                    }
                })
                activeProfileListener = valueListener
                emitCurrent()
            }
        }

        auth.addAuthStateListener(authListener)
        awaitClose {
            auth.removeAuthStateListener(authListener)
            superAdminRef.removeEventListener(superAdminListener)
            detachProfileListener()
        }
    }

    override suspend fun getCurrentProfile(): UserProfile? {
        val user = auth.currentUser ?: return null
        val userSnap = runCatching {
            database.getReference(USER_PATH).child(user.uid).get().await()
        }.getOrNull()
        val superAdminUid = runCatching {
            database.getReference(SUPER_ADMIN_PATH).get().await().readSuperAdminUid()
        }.getOrNull()
        return snapshotToProfile(user, userSnap, superAdminUid)
    }

    override suspend fun registerUser(
        email: String,
        password: String,
        displayName: String,
        phone: String?,
        role: UserRole
    ): Result<UserProfile> = runCatching {
        val cleanPhone = ColombianPhoneValidator.normalizeOrNull(phone)
            ?: throw IllegalArgumentException(
                ColombianPhoneValidator.validateErrorMessage(phone)
                    ?: "Teléfono colombiano inválido"
            )

        val authResult = auth.createUserWithEmailAndPassword(email, password).await()
        val user = authResult.user ?: throw IllegalStateException("Auth devolvió user null")

        val profileUpdates = UserProfileChangeRequest.Builder()
            .setDisplayName(displayName)
            .build()
        user.updateProfile(profileUpdates).await()

        val now = System.currentTimeMillis()
        val updates = mapOf<String, Any>(
            "name" to displayName,
            "email" to email,
            "phone" to cleanPhone,
            "role" to role.key,
            "createdAt" to now,
            "createdBy" to "self",
            "twoFactorEnabled" to false,
            "isActive" to true,
            "deleted" to false
        )
        database.getReference(USER_PATH).child(user.uid).updateChildren(updates).await()

        user.sendEmailVerification().await()

        val superAdminUid = runCatching {
            database.getReference(SUPER_ADMIN_PATH).get().await().readSuperAdminUid()
        }.getOrNull()

        UserProfile(
            uid = user.uid,
            displayName = displayName,
            email = email,
            phone = cleanPhone,
            isEmailVerified = user.isEmailVerified,
            role = role,
            createdBy = "self",
            createdAt = now,
            isSuperAdmin = resolveIsSuperAdmin(user.uid, email, null, superAdminUid),
            twoFactorEnabled = false,
            twoFactorSecret = null,
            isActive = true
        )
    }

    override suspend fun loginUser(email: String, password: String): Result<UserProfile> = runCatching {
        val authResult = auth.signInWithEmailAndPassword(email, password).await()
        val firebaseUser = authResult.user ?: throw IllegalStateException("Auth devolvió user null")

        val userSnap = runCatching {
            database.getReference(USER_PATH).child(firebaseUser.uid).get().await()
        }.getOrNull()

        val isDeleted = (userSnap?.child("deleted")?.value as? Boolean) == true
        val isActive = (userSnap?.child("isActive")?.value as? Boolean) ?: true
        if (isDeleted || !isActive) {
            auth.signOut()
            throw IllegalStateException("Tu cuenta ha sido desactivada por un administrador.")
        }

        val superAdminUid = runCatching {
            database.getReference(SUPER_ADMIN_PATH).get().await().readSuperAdminUid()
        }.getOrNull()

        snapshotToProfile(firebaseUser, userSnap, superAdminUid)
    }

    override suspend fun updateProfile(displayName: String, phone: String?): Result<Unit> = runCatching {
        val user = auth.currentUser ?: throw IllegalStateException("No hay sesión activa")
        val cleanPhone = ColombianPhoneValidator.normalizeOrNull(phone)
            ?: throw IllegalArgumentException(
                ColombianPhoneValidator.validateErrorMessage(phone)
                    ?: "Teléfono colombiano inválido"
            )
        val updates = mapOf<String, Any>(
            "name" to displayName,
            "phone" to cleanPhone
        )
        database.getReference(USER_PATH).child(user.uid).updateChildren(updates).await()
        val profileUpdates = UserProfileChangeRequest.Builder()
            .setDisplayName(displayName)
            .build()
        user.updateProfile(profileUpdates).await()
        Unit
    }

    override suspend fun signOut(): Result<Unit> = runCatching {
        auth.signOut()
    }

    override fun observeAllUsers(): Flow<List<UserProfile>> = channelFlow {
        var latestUsersSnap: DataSnapshot? = null
        var latestSuperAdminUid: String? = null

        fun emitUsers() {
            val snap = latestUsersSnap ?: return
            val users = snap.children
                .filterNot { (it.child("deleted").value as? Boolean) == true }
                .mapNotNull { it.toUserProfileOrNull(latestSuperAdminUid) }
                .sortedWith(
                    compareByDescending<UserProfile> { it.isSuperAdmin }
                        .thenBy { it.displayName.lowercase() }
                )
            trySend(users)
        }

        val superAdminRef = database.getReference(SUPER_ADMIN_PATH)
        val superAdminListener = superAdminRef.addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                latestSuperAdminUid = snapshot.readSuperAdminUid()
                emitUsers()
            }

            override fun onCancelled(error: DatabaseError) {
                // Sin interrupción del flujo de usuarios
            }
        })

        val usersRef = database.getReference(USER_PATH)
        val usersListener = usersRef.addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                latestUsersSnap = snapshot
                emitUsers()
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(emptyList())
            }
        })

        awaitClose {
            usersRef.removeEventListener(usersListener)
            superAdminRef.removeEventListener(superAdminListener)
        }
    }

    override fun observeSuperAdminUid(): Flow<String?> = callbackFlow {
        val ref = database.getReference(SUPER_ADMIN_PATH)
        val listener = ref.addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                trySend(snapshot.readSuperAdminUid())
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(null)
            }
        })
        awaitClose { ref.removeEventListener(listener) }
    }

    override suspend fun saveTwoFactor(enabled: Boolean, secret: String?): Result<Unit> = runCatching {
        val user = auth.currentUser ?: throw IllegalStateException("No hay sesión activa")
        val updates = mapOf<String, Any?>(
            "twoFactorEnabled" to enabled,
            "twoFactorSecret" to if (enabled) secret else null
        )
        database.getReference(USER_PATH).child(user.uid).updateChildren(updates).await()
        Unit
    }

    /**
     * Crea un usuario (técnico o admin) en plan Spark usando una instancia secundaria
     * de [FirebaseApp] para no cerrar la sesión del administrador actual.
     */
    override suspend fun createUserAsAdmin(
        name: String,
        email: String,
        phone: String?,
        role: UserRole
    ): Result<Unit> = runCatching {
        val caller = auth.currentUser ?: throw IllegalStateException("No hay sesión activa")
        requireAdminCaller(caller)

        val cleanName = name.trim()
        val normalizedEmail = email.trim().lowercase()
        val cleanPhone = ColombianPhoneValidator.normalizeOrNull(phone)
            ?: throw IllegalArgumentException(
                ColombianPhoneValidator.validateErrorMessage(phone)
                    ?: "Teléfono colombiano inválido"
            )
        require(cleanName.length >= 2) { "Ingresa un nombre válido." }
        require(normalizedEmail.contains("@")) { "Ingresa un correo electrónico válido." }
        require(role == UserRole.TECHNICIAN || role == UserRole.ADMIN) {
            "El rol debe ser técnico o administrador."
        }

        val secondaryAuth = getSecondaryAuth()
        val tempPassword = generateTemporaryPassword()
        try {
            val authResult = secondaryAuth
                .createUserWithEmailAndPassword(normalizedEmail, tempPassword)
                .await()
            val newUser = authResult.user
                ?: throw IllegalStateException("No se pudo crear el usuario en Firebase Auth.")
            val newUid = newUser.uid

            runCatching {
                val updates = UserProfileChangeRequest.Builder()
                    .setDisplayName(cleanName)
                    .build()
                newUser.updateProfile(updates).await()
            }

            val userData = mapOf<String, Any>(
                "name" to cleanName,
                "email" to normalizedEmail,
                "phone" to cleanPhone,
                "role" to role.key,
                "createdBy" to caller.uid,
                "createdAt" to System.currentTimeMillis(),
                "isActive" to true,
                "deleted" to false,
                "twoFactorEnabled" to false
            )

            try {
                // Escrito con updateChildren para evaluar las reglas .write granulares por campo en /users/$uid/*
                database.getReference(USER_PATH).child(newUid).updateChildren(userData).await()
            } catch (dbError: Exception) {
                // Rollback del usuario Auth recién creado si RTDB rechaza la escritura
                runCatching { newUser.delete().await() }
                throw dbError
            }

            // Envía el correo oficial de Firebase Auth para que el usuario fije su contraseña
            secondaryAuth.sendPasswordResetEmail(normalizedEmail).await()
        } finally {
            runCatching { secondaryAuth.signOut() }
        }
        Unit
    }

    override suspend fun updateUserAsAdmin(
        uid: String,
        name: String,
        phone: String?,
        role: UserRole
    ): Result<Unit> = runCatching {
        val caller = auth.currentUser ?: throw IllegalStateException("No hay sesión activa")
        requireAdminCaller(caller)

        val cleanPhone = ColombianPhoneValidator.normalizeOrNull(phone)
            ?: throw IllegalArgumentException(
                ColombianPhoneValidator.validateErrorMessage(phone)
                    ?: "Teléfono colombiano inválido"
            )

        val superAdminUid = database.getReference(SUPER_ADMIN_PATH).get().await().readSuperAdminUid()
        if (uid == superAdminUid && caller.uid != superAdminUid) {
            throw SecurityException("Solo el Super Administrador puede modificar su propia cuenta.")
        }
        if (uid == superAdminUid && role != UserRole.ADMIN) {
            throw IllegalArgumentException("No se puede degradar el rol del Super Administrador activo.")
        }

        val rtdbUpdates = mapOf<String, Any>(
            "name" to name.trim(),
            "phone" to cleanPhone,
            "role" to role.key
        )
        database.getReference(USER_PATH).child(uid).updateChildren(rtdbUpdates).await()
        Unit
    }

    /**
     * Eliminación lógica + bloqueo inmediato en RTDB y login (100% Spark).
     * Protegido en cliente y en `database.rules.json` contra borrado propio o del Super Admin.
     */
    override suspend fun deleteUserAsAdmin(uid: String): Result<Unit> = runCatching {
        val caller = auth.currentUser ?: throw IllegalStateException("No hay sesión activa")
        requireAdminCaller(caller)

        if (uid == caller.uid) {
            throw IllegalArgumentException("No puedes eliminar tu propia cuenta.")
        }
        val superAdminUid = database.getReference(SUPER_ADMIN_PATH).get().await().readSuperAdminUid()
        if (uid == superAdminUid) {
            throw SecurityException("No se puede eliminar la cuenta del Super Administrador.")
        }

        val updates = mapOf<String, Any>(
            "isActive" to false,
            "deleted" to true,
            "deletedAt" to System.currentTimeMillis(),
            "deletedBy" to caller.uid
        )
        database.getReference(USER_PATH).child(uid).updateChildren(updates).await()
        Unit
    }

    override suspend fun requestSuperAdminTransfer(targetAdminUid: String): Result<Unit> = runCatching {
        val currentUser = auth.currentUser ?: throw IllegalStateException("No hay sesión activa")
        val superAdminUid = database.getReference(SUPER_ADMIN_PATH).get().await().readSuperAdminUid()
        val isCallerSuperAdmin = if (!superAdminUid.isNullOrBlank()) {
            currentUser.uid == superAdminUid
        } else {
            currentUser.email.equals(UserRole.PLATFORM_ADMIN_EMAIL, ignoreCase = true)
        }
        if (!isCallerSuperAdmin) {
            throw SecurityException("Solo el Super Administrador actual puede iniciar el traspaso.")
        }
        if (targetAdminUid == currentUser.uid) {
            throw IllegalArgumentException("Debes seleccionar un administrador distinto.")
        }

        val targetSnap = database.getReference(USER_PATH).child(targetAdminUid).get().await()
        if (!targetSnap.exists()) {
            throw IllegalArgumentException("El administrador seleccionado no existe.")
        }
        val targetRole = readRole(targetSnap, targetSnap.child("email").value as? String)
        val targetCreatedBy = targetSnap.child("createdBy").value as? String
        val targetDeleted = (targetSnap.child("deleted").value as? Boolean) == true
        val targetActive = (targetSnap.child("isActive").value as? Boolean) ?: true
        if (targetRole != UserRole.ADMIN || targetDeleted || !targetActive) {
            throw IllegalArgumentException("El usuario destino debe ser un administrador activo.")
        }
        if (targetCreatedBy != currentUser.uid) {
            throw SecurityException("Solo puedes transferir permisos a un administrador creado por ti.")
        }

        val targetEmail = (targetSnap.child("email").value as? String).orEmpty()
        val transferPayload = mapOf<String, Any>(
            "transferId" to UUID.randomUUID().toString(),
            "fromUid" to currentUser.uid,
            "toUid" to targetAdminUid,
            "fromEmail" to currentUser.email.orEmpty(),
            "toEmail" to targetEmail,
            "fromConfirmed" to false,
            "toConfirmed" to false,
            "status" to "pending",
            "createdAt" to System.currentTimeMillis()
        )
        database.getReference(SUPER_ADMIN_TRANSFER_PATH).setValue(transferPayload).await()
        // Verificación adicional de identidad por correo en Firebase Auth
        runCatching { currentUser.sendEmailVerification().await() }
        Unit
    }

    override suspend fun confirmSuperAdminTransfer(
        transferId: String,
        currentPassword: String
    ): Result<Unit> = runCatching {
        val currentUser = auth.currentUser ?: throw IllegalStateException("No hay sesión activa")
        val email = currentUser.email?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("El usuario actual no tiene correo asociado.")

        // 1. Re-autenticación obligatoria con Firebase Auth
        val credential = EmailAuthProvider.getCredential(email, currentPassword)
        currentUser.reauthenticate(credential).await()

        // 2. Verificar estado actual de la transferencia pendiente
        val transferRef = database.getReference(SUPER_ADMIN_TRANSFER_PATH)
        val snap = transferRef.get().await()
        val status = snap.child("status").value as? String
        val activeTransferId = snap.child("transferId").value as? String
        val fromUid = snap.child("fromUid").value as? String
        val toUid = snap.child("toUid").value as? String

        if (!snap.exists() || status != "pending" || activeTransferId != transferId || toUid.isNullOrBlank()) {
            throw IllegalStateException("No existe una solicitud de traspaso pendiente válida.")
        }

        val confirmKey = when (currentUser.uid) {
            fromUid -> "fromConfirmed"
            toUid -> "toConfirmed"
            else -> throw SecurityException("No estás autorizado para confirmar este traspaso.")
        }

        // 3. Paso A: registrar confirmación individual (validada por database.rules.json)
        transferRef.child(confirmKey).setValue(true).await()

        // 4. Paso B: si ambas partes ya confirmaron, ejecutar el cambio atómico de superAdmin/uid
        val updatedSnap = transferRef.get().await()
        val bothConfirmed = (updatedSnap.child("fromConfirmed").value as? Boolean) == true &&
            (updatedSnap.child("toConfirmed").value as? Boolean) == true
        if (bothConfirmed) {
            val atomicSwitch = mapOf<String, Any>(
                "$SUPER_ADMIN_PATH/uid" to toUid,
                "$SUPER_ADMIN_TRANSFER_PATH/status" to "completed",
                "$SUPER_ADMIN_TRANSFER_PATH/completedAt" to System.currentTimeMillis()
            )
            database.getReference().updateChildren(atomicSwitch).await()
        }
        Unit
    }

    override fun observePendingTransfer(): Flow<Map<String, Any>?> = callbackFlow {
        val ref = database.getReference(SUPER_ADMIN_TRANSFER_PATH)
        val listener = ref.addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (!snapshot.exists()) {
                    trySend(null)
                    return
                }
                val rawMap = snapshot.value as? Map<*, *>
                if (rawMap == null || rawMap.isEmpty()) {
                    trySend(null)
                    return
                }
                val cleaned = buildMap<String, Any> {
                    for ((key, value) in rawMap) {
                        if (key is String && value != null) {
                            put(key, value)
                        }
                    }
                }
                trySend(cleaned.ifEmpty { null })
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(null)
            }
        })
        awaitClose { ref.removeEventListener(listener) }
    }

    override fun observeCurrentUserPhoneSnapshot(): Flow<UserPhoneSnapshot> = channelFlow {
        var activeUid: String? = null
        var activeProfileListener: ValueEventListener? = null

        fun detachProfileListener() {
            val uid = activeUid
            val listener = activeProfileListener
            if (uid != null && listener != null) {
                database.getReference(USER_PATH).child(uid).removeEventListener(listener)
            }
            activeUid = null
            activeProfileListener = null
        }

        val authListener = AuthStateListener { firebaseAuth ->
            val user = firebaseAuth.currentUser
            if (user == null) {
                detachProfileListener()
                trySend(UserPhoneSnapshot.SignedOut)
            } else {
                if (activeUid == user.uid && activeProfileListener != null) {
                    return@AuthStateListener
                }
                detachProfileListener()
                activeUid = user.uid
                trySend(UserPhoneSnapshot.Loading)

                val profileRef = database.getReference(USER_PATH).child(user.uid)
                val valueListener = profileRef.addValueEventListener(object : ValueEventListener {
                    override fun onDataChange(snapshot: DataSnapshot) {
                        if (activeUid != user.uid) return
                        val isDeleted = (snapshot.child("deleted").value as? Boolean) == true
                        val isActive = (snapshot.child("isActive").value as? Boolean) ?: true
                        if (isDeleted || !isActive) {
                            trySend(UserPhoneSnapshot.SignedOut)
                            return
                        }
                        val email = user.email.orEmpty()
                        val rtdbName = (snapshot.child("name").value as? String)?.takeIf { it.isNotBlank() }
                        val displayName = rtdbName
                            ?: user.displayName?.takeIf { it.isNotBlank() }
                            ?: email.substringBefore("@").ifBlank { "Usuario" }
                        val phone = (snapshot.child("phone").value as? String)?.takeIf { it.isNotBlank() }
                        trySend(
                            UserPhoneSnapshot.Loaded(
                                uid = user.uid,
                                displayName = displayName,
                                phone = phone
                            )
                        )
                    }

                    override fun onCancelled(error: DatabaseError) {
                        // Evita emitir Loaded con phone = null ante error/cancelación de RTDB
                    }
                })
                activeProfileListener = valueListener
            }
        }

        auth.addAuthStateListener(authListener)
        awaitClose {
            auth.removeAuthStateListener(authListener)
            detachProfileListener()
        }
    }

    override suspend fun updateCurrentUserPhone(
        uid: String,
        normalizedPhone: String
    ): Result<Unit> = runCatching {
        val cleanPhone = ColombianPhoneValidator.normalizeOrNull(normalizedPhone)
            ?: throw IllegalArgumentException(
                ColombianPhoneValidator.validateErrorMessage(normalizedPhone)
                    ?: "Teléfono colombiano inválido"
            )
        val user = auth.currentUser ?: throw IllegalStateException("No hay sesión activa")
        require(user.uid == uid) { "Solo puedes actualizar tu propio número de teléfono." }

        database.getReference(USER_PATH)
            .child(uid)
            .updateChildren(mapOf<String, Any>("phone" to cleanPhone))
            .await()
        Unit
    }

    private suspend fun requireAdminCaller(caller: FirebaseUser) {
        val callerProfile = getCurrentProfile()
        val isAdmin = callerProfile?.role == UserRole.ADMIN ||
            caller.email.equals(UserRole.PLATFORM_ADMIN_EMAIL, ignoreCase = true)
        if (!isAdmin) {
            throw SecurityException("Solo un administrador puede realizar esta operación.")
        }
    }

    private fun getSecondaryAuth(): FirebaseAuth {
        val defaultApp = FirebaseApp.getInstance()
        val secondaryApp = FirebaseApp.getApps(context)
            .firstOrNull { it.name == SECONDARY_APP_NAME }
            ?: FirebaseApp.initializeApp(context, defaultApp.options, SECONDARY_APP_NAME)
        return FirebaseAuth.getInstance(secondaryApp)
    }

    private fun generateTemporaryPassword(): String {
        val upper = "ABCDEFGHJKLMNPQRSTUVWXYZ"
        val lower = "abcdefghijkmnopqrstuvwxyz"
        val digits = "23456789"
        val symbols = "!@#\$%&*?"
        val all = upper + lower + digits + symbols
        val rng = SecureRandom()
        val chars = CharArray(24)
        chars[0] = upper[rng.nextInt(upper.length)]
        chars[1] = lower[rng.nextInt(lower.length)]
        chars[2] = digits[rng.nextInt(digits.length)]
        chars[3] = symbols[rng.nextInt(symbols.length)]
        for (i in 4 until chars.size) {
            chars[i] = all[rng.nextInt(all.length)]
        }
        return String(chars)
    }

    private fun readRole(snapshot: DataSnapshot?, email: String?): UserRole {
        val persisted = (snapshot?.child("role")?.value as? String)?.trim()
        return if (persisted.isNullOrBlank()) {
            UserRole.fromEmail(email.orEmpty())
        } else {
            UserRole.fromKey(persisted)
        }
    }

    private fun DataSnapshot.readSuperAdminUid(): String? {
        val nested = (child("uid").value as? String)?.takeIf { it.isNotBlank() }
        if (nested != null) return nested
        return (value as? String)?.takeIf { it.isNotBlank() }
    }

    private fun resolveIsSuperAdmin(
        uid: String,
        email: String,
        snapshot: DataSnapshot?,
        superAdminUid: String?
    ): Boolean = if (!superAdminUid.isNullOrBlank()) {
        uid == superAdminUid
    } else {
        (snapshot?.child("isSuperAdmin")?.value as? Boolean) == true ||
            email.equals(UserRole.PLATFORM_ADMIN_EMAIL, ignoreCase = true)
    }

    private fun snapshotToProfile(
        user: FirebaseUser,
        snapshot: DataSnapshot?,
        superAdminUid: String?
    ): UserProfile {
        val email = user.email.orEmpty()
        val rtdbName = (snapshot?.child("name")?.value as? String)?.takeIf { it.isNotBlank() }
        val name = rtdbName
            ?: user.displayName?.takeIf { it.isNotBlank() }
            ?: email.substringBefore("@").ifBlank { "Usuario" }
        val phone = (snapshot?.child("phone")?.value as? String)?.takeIf { it.isNotBlank() }
        val role = readRole(snapshot, email)
        val createdBy = (snapshot?.child("createdBy")?.value as? String)?.takeIf { it.isNotBlank() }
        val createdAt = (snapshot?.child("createdAt")?.value as? Number)?.toLong() ?: 0L
        val twoFactorEnabled = (snapshot?.child("twoFactorEnabled")?.value as? Boolean) ?: false
        val twoFactorSecret =
            (snapshot?.child("twoFactorSecret")?.value as? String)?.takeIf { it.isNotBlank() }
        val isActive = (snapshot?.child("isActive")?.value as? Boolean) ?: true
        val isSuperAdmin = resolveIsSuperAdmin(user.uid, email, snapshot, superAdminUid)

        return UserProfile(
            uid = user.uid,
            displayName = name,
            email = email,
            phone = phone,
            isEmailVerified = user.isEmailVerified,
            role = role,
            createdBy = createdBy,
            createdAt = createdAt,
            isSuperAdmin = isSuperAdmin,
            twoFactorEnabled = twoFactorEnabled,
            twoFactorSecret = twoFactorSecret,
            isActive = isActive
        )
    }

    private fun DataSnapshot.toUserProfileOrNull(superAdminUid: String?): UserProfile? {
        val uid = key?.takeIf { it.isNotBlank() } ?: return null
        val email = (child("email").value as? String).orEmpty()
        val rtdbName = (child("name").value as? String)?.takeIf { it.isNotBlank() }
        val displayName = rtdbName ?: email.substringBefore("@").ifBlank { "Usuario" }
        val phone = (child("phone").value as? String)?.takeIf { it.isNotBlank() }
        val role = readRole(this, email)
        val createdBy = (child("createdBy").value as? String)?.takeIf { it.isNotBlank() }
        val createdAt = (child("createdAt").value as? Number)?.toLong() ?: 0L
        val twoFactorEnabled = (child("twoFactorEnabled").value as? Boolean) ?: false
        val twoFactorSecret =
            (child("twoFactorSecret").value as? String)?.takeIf { it.isNotBlank() }
        val isActive = (child("isActive").value as? Boolean) ?: true
        val isSuperAdmin = resolveIsSuperAdmin(uid, email, this, superAdminUid)

        return UserProfile(
            uid = uid,
            displayName = displayName,
            email = email,
            phone = phone,
            isEmailVerified = (child("isEmailVerified").value as? Boolean) ?: false,
            role = role,
            createdBy = createdBy,
            createdAt = createdAt,
            isSuperAdmin = isSuperAdmin,
            twoFactorEnabled = twoFactorEnabled,
            twoFactorSecret = twoFactorSecret,
            isActive = isActive
        )
    }

    companion object {
        const val USER_PATH = "users"
        const val SUPER_ADMIN_PATH = "superAdmin"
        const val SUPER_ADMIN_TRANSFER_PATH = "superAdminTransfer"
        private const val SECONDARY_APP_NAME = "vanvault_admin_creator"
    }
}
