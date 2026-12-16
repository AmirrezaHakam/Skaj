package org.example.project.domain

import kotlinx.coroutines.delay

enum class UserRole(val label: String) {
    Staff("کارمند / پرسنل"),
    Manager("مدیر"),
}

data class AuthenticatedUser(
    val id: String,
    val displayName: String,
    val role: UserRole,
    val username: String,
    val isDemo: Boolean = false,
)

class InvalidCredentialsException(message: String) : Exception(message)

interface AuthRepository {
    suspend fun restoreSession(): AuthenticatedUser?
    suspend fun signInDemoStaff(): AuthenticatedUser
    suspend fun signInDemoManager(): AuthenticatedUser
    suspend fun signInStaff(identifier: String, password: String): Result<AuthenticatedUser>
    suspend fun signInManager(identifier: String, password: String): Result<AuthenticatedUser>
    suspend fun signOut()
}

class DemoAuthRepository(
    private val actionDelayMs: Long = 450L,
    initialSession: AuthenticatedUser? = null,
) : AuthRepository {
    private var currentSession: AuthenticatedUser? = initialSession

    override suspend fun restoreSession(): AuthenticatedUser? = currentSession

    override suspend fun signInDemoStaff(): AuthenticatedUser {
        if (actionDelayMs > 0L) delay(actionDelayMs)
        return DemoStaffUser.also { currentSession = it }
    }

    override suspend fun signInDemoManager(): AuthenticatedUser {
        if (actionDelayMs > 0L) delay(actionDelayMs)
        return DemoManagerUser.also { currentSession = it }
    }

    override suspend fun signInStaff(identifier: String, password: String): Result<AuthenticatedUser> {
        if (actionDelayMs > 0L) delay(actionDelayMs)
        val normalizedId = identifier.trim().normalizeDigits().lowercase()
        val normalizedPass = password.trim().normalizeDigits()
        return if (normalizedId in ValidStaffIdentifiers && normalizedPass in ValidStaffPasswords) {
            val user = AuthenticatedUser(
                id = "staff-101",
                displayName = "مهدی راهپیما",
                role = UserRole.Staff,
                username = normalizedId,
                isDemo = false,
            )
            currentSession = user
            Result.success(user)
        } else {
            Result.failure(InvalidCredentialsException("کد پرسنلی یا رمز عبور نادرست است."))
        }
    }

    override suspend fun signInManager(identifier: String, password: String): Result<AuthenticatedUser> {
        if (actionDelayMs > 0L) delay(actionDelayMs)
        val normalizedId = identifier.trim().normalizeDigits().lowercase()
        val normalizedPass = password.trim().normalizeDigits()
        return if (normalizedId in ValidManagerIdentifiers && normalizedPass in ValidManagerPasswords) {
            val user = AuthenticatedUser(
                id = "manager-1",
                displayName = "نسرین یزدان پرست",
                role = UserRole.Manager,
                username = normalizedId,
                isDemo = false,
            )
            currentSession = user
            Result.success(user)
        } else {
            Result.failure(InvalidCredentialsException("نام کاربری یا رمز عبور مدیر نادرست است."))
        }
    }

    override suspend fun signOut() {
        currentSession = null
    }

    companion object {
        val DemoStaffUser = AuthenticatedUser(
            id = "demo-staff-1",
            displayName = "معصومه ابادی (دمو)",
            role = UserRole.Staff,
            username = "09123456789",
            isDemo = true,
        )
        val DemoManagerUser = AuthenticatedUser(
            id = "demo-manager-1",
            displayName = "نسرین یزدان پرست (مدیر دمو)",
            role = UserRole.Manager,
            username = "manager@skaj.cafe",
            isDemo = true,
        )

        private val ValidStaffIdentifiers = setOf("09123456789", "staff@skaj.cafe", "101")
        private val ValidStaffPasswords = setOf("1234", "123456")
        private val ValidManagerIdentifiers = setOf("manager@skaj.cafe", "admin", "مدیر")
        private val ValidManagerPasswords = setOf("123456", "skaj1405")
    }
}
