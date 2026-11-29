package com.vanvault.android.domain.usecase

import com.vanvault.android.domain.model.UserProfile
import com.vanvault.android.domain.model.UserRole
import com.vanvault.android.domain.repository.UserPhoneSnapshot
import com.vanvault.android.domain.repository.UserRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * Fake (test double) de [UserRepository] para tests unitarios.
 */
class FakeUserRepository : UserRepository {
    // Estado capturado para assertions
    var lastRegisteredEmail: String? = null
    var lastRegisteredDisplayName: String? = null
    var lastRegisteredRole: UserRole? = null
    var lastRegisteredPhone: String? = null
    var lastLoginEmail: String? = null
    var lastTwoFactorEnabled: Boolean? = null
    var lastTwoFactorSecret: String? = null
    var lastCreatedAdminUserEmail: String? = null
    var lastCreatedAdminUserRole: UserRole? = null
    var lastUpdatedAdminUid: String? = null
    var lastDeletedAdminUid: String? = null
    var lastRequestedTransferTargetUid: String? = null
    var lastConfirmedTransferId: String? = null
    var lastUpdatedPhoneUid: String? = null
    var lastUpdatedPhone: String? = null

    // Control de respuesta
    var registerResult: Result<UserProfile> = Result.success(
        UserProfile(uid = "fake-uid", displayName = "Fake", email = "fake@x.com")
    )
    var loginResult: Result<UserProfile> = Result.success(
        UserProfile(uid = "fake-uid", displayName = "Fake", email = "fake@x.com")
    )
    var allUsers: List<UserProfile> = emptyList()
    var superAdminUid: String? = null
    var pendingTransfer: Map<String, Any>? = null
    var adminActionResult: Result<Unit> = Result.success(Unit)
    var phoneSnapshot: UserPhoneSnapshot = UserPhoneSnapshot.SignedOut
    var updateCurrentUserPhoneResult: Result<Unit> = Result.success(Unit)

    override fun observeCurrentProfile(): Flow<UserProfile?> = flowOf(null)

    override suspend fun getCurrentProfile(): UserProfile? = null

    override suspend fun registerUser(
        email: String,
        password: String,
        displayName: String,
        phone: String?,
        role: UserRole
    ): Result<UserProfile> {
        lastRegisteredEmail = email
        lastRegisteredDisplayName = displayName
        lastRegisteredRole = role
        lastRegisteredPhone = phone
        return registerResult
    }

    override suspend fun loginUser(email: String, password: String): Result<UserProfile> {
        lastLoginEmail = email
        return loginResult
    }

    override suspend fun updateProfile(displayName: String, phone: String?): Result<Unit> =
        Result.success(Unit)

    override suspend fun signOut(): Result<Unit> = Result.success(Unit)

    override fun observeAllUsers(): Flow<List<UserProfile>> = flowOf(allUsers)

    override fun observeSuperAdminUid(): Flow<String?> = flowOf(superAdminUid)

    override suspend fun saveTwoFactor(enabled: Boolean, secret: String?): Result<Unit> {
        lastTwoFactorEnabled = enabled
        lastTwoFactorSecret = secret
        return adminActionResult
    }

    override suspend fun createUserAsAdmin(
        name: String,
        email: String,
        phone: String?,
        role: UserRole
    ): Result<Unit> {
        lastCreatedAdminUserEmail = email
        lastCreatedAdminUserRole = role
        return adminActionResult
    }

    override suspend fun updateUserAsAdmin(
        uid: String,
        name: String,
        phone: String?,
        role: UserRole
    ): Result<Unit> {
        lastUpdatedAdminUid = uid
        return adminActionResult
    }

    override suspend fun deleteUserAsAdmin(uid: String): Result<Unit> {
        lastDeletedAdminUid = uid
        return adminActionResult
    }

    override suspend fun requestSuperAdminTransfer(targetAdminUid: String): Result<Unit> {
        lastRequestedTransferTargetUid = targetAdminUid
        return adminActionResult
    }

    override suspend fun confirmSuperAdminTransfer(
        transferId: String,
        currentPassword: String
    ): Result<Unit> {
        lastConfirmedTransferId = transferId
        return adminActionResult
    }

    override fun observePendingTransfer(): Flow<Map<String, Any>?> = flowOf(pendingTransfer)

    override fun observeCurrentUserPhoneSnapshot(): Flow<UserPhoneSnapshot> = flowOf(phoneSnapshot)

    override suspend fun updateCurrentUserPhone(uid: String, normalizedPhone: String): Result<Unit> {
        lastUpdatedPhoneUid = uid
        lastUpdatedPhone = normalizedPhone
        return updateCurrentUserPhoneResult
    }
}
