package org.example.project.ui.auth

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.example.project.domain.AuthRepository
import org.example.project.domain.AuthenticatedUser
import org.example.project.domain.DemoAuthRepository
import org.example.project.domain.InvalidCredentialsException
import org.example.project.domain.UserRole
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AuthFlowTest {

    @Test
    fun coldLoadResolvesMissingSessionToStaffLoginAndSupportsDemoStaffEntryAndLogout() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val vm = AuthViewModel(
                repository = DemoAuthRepository(actionDelayMs = 20L),
                minSplashDurationMs = 30L,
                sessionTimeoutMs = 500L,
                externalScope = scope,
            )

            assertIs<AuthUiState.Loading>(vm.state.value)

            val loginState = withTimeout(1_000L) {
                vm.state.first { it is AuthUiState.Login }
            } as AuthUiState.Login
            assertEquals(UserRole.Staff, loginState.form.selectedRole)
            assertFalse(loginState.form.isSigningIn)

            // Rapid double-tap on 1-tap demo button should only trigger once and disable while signing in.
            vm.signInDemoStaff()
            val signingIn = vm.state.value as AuthUiState.Login
            assertTrue(signingIn.form.isSigningIn)
            assertEquals(SigningInAction.StaffDemo, signingIn.form.signingInAction)
            vm.signInDemoStaff()

            val authed = withTimeout(1_000L) {
                vm.state.first { it is AuthUiState.Authenticated }
            } as AuthUiState.Authenticated
            assertEquals(UserRole.Staff, authed.user.role)
            assertTrue(authed.user.isDemo)

            vm.logout()
            val afterLogout = withTimeout(1_000L) {
                vm.state.first { it is AuthUiState.Login }
            } as AuthUiState.Login
            assertEquals(UserRole.Staff, afterLogout.form.selectedRole)
            assertNull(afterLogout.form.errorMessage)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun slowSessionRestoreTimesOutCleanlyToLoginScreen() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val hangingRepo = object : AuthRepository by DemoAuthRepository(actionDelayMs = 0L) {
                override suspend fun restoreSession(): AuthenticatedUser? {
                    delay(5_000L)
                    return DemoAuthRepository.DemoStaffUser
                }
            }
            val vm = AuthViewModel(
                repository = hangingRepo,
                minSplashDurationMs = 0L,
                sessionTimeoutMs = 40L,
                externalScope = scope,
            )

            val loginState = withTimeout(1_000L) {
                vm.state.first { it is AuthUiState.Login }
            } as AuthUiState.Login
            assertEquals(UserRole.Staff, loginState.form.selectedRole)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun managerLoginValidatesInvalidCredentialsAndAcceptsPersianDigits() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val vm = AuthViewModel(
                repository = DemoAuthRepository(actionDelayMs = 15L),
                minSplashDurationMs = 0L,
                externalScope = scope,
            )

            withTimeout(1_000L) { vm.state.first { it is AuthUiState.Login } }

            vm.selectRole(UserRole.Manager)
            vm.submitManagerLogin()
            val emptyError = (vm.state.value as AuthUiState.Login).form.errorMessage
            assertNotNull(emptyError)

            vm.updateManagerIdentifier("manager@skaj.cafe")
            vm.updateManagerPassword("wrong-pass")
            vm.submitManagerLogin()

            val failedState = withTimeout(1_000L) {
                vm.state.first { it is AuthUiState.Login && !it.form.isSigningIn && it.form.errorMessage != null }
            } as AuthUiState.Login
            assertEquals("نام کاربری یا رمز عبور مدیر نادرست است.", failedState.form.errorMessage)

            // Persian digits should be normalized and accepted seamlessly.
            vm.updateManagerPassword("۱۲۳۴۵۶")
            vm.submitManagerLogin()

            val authed = withTimeout(1_000L) {
                vm.state.first { it is AuthUiState.Authenticated }
            } as AuthUiState.Authenticated
            assertEquals(UserRole.Manager, authed.user.role)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun preventsDuplicateSignInAndRecoversOnSignInTimeout() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            var signInCalls = 0
            val gate = CompletableDeferred<Unit>()
            val slowRepo = object : AuthRepository by DemoAuthRepository(actionDelayMs = 0L) {
                override suspend fun signInDemoStaff(): AuthenticatedUser {
                    signInCalls++
                    gate.await()
                    return DemoAuthRepository.DemoStaffUser
                }

                override suspend fun signInManager(identifier: String, password: String): Result<AuthenticatedUser> {
                    delay(5_000L)
                    return Result.failure(InvalidCredentialsException("unreachable"))
                }
            }
            val vm = AuthViewModel(
                repository = slowRepo,
                minSplashDurationMs = 0L,
                signInTimeoutMs = 40L,
                externalScope = scope,
            )

            withTimeout(1_000L) { vm.state.first { it is AuthUiState.Login } }

            vm.signInDemoStaff()
            vm.signInDemoStaff()
            assertEquals(1, signInCalls)
            gate.complete(Unit)

            withTimeout(1_000L) { vm.state.first { it is AuthUiState.Authenticated } }
            vm.logout()
            withTimeout(1_000L) { vm.state.first { it is AuthUiState.Login } }

            vm.selectRole(UserRole.Manager)
            vm.updateManagerIdentifier("manager@skaj.cafe")
            vm.updateManagerPassword("123456")
            vm.submitManagerLogin()

            val timedOut = withTimeout(1_000L) {
                vm.state.first { it is AuthUiState.Login && !it.form.isSigningIn && it.form.errorMessage != null }
            } as AuthUiState.Login
            assertEquals("پاسخی از سرور دریافت نشد. دوباره تلاش کنید.", timedOut.form.errorMessage)
        } finally {
            scope.cancel()
        }
    }
}
