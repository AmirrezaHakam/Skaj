package org.example.project.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.example.project.domain.AuthRepository
import org.example.project.domain.AuthenticatedUser
import org.example.project.domain.DemoAuthRepository
import org.example.project.domain.UserRole
import org.example.project.domain.currentEpochMillis

enum class SigningInAction {
    None,
    StaffDemo,
    StaffCredentials,
    ManagerCredentials,
    ManagerDemo,
}

data class LoginFormState(
    val selectedRole: UserRole = UserRole.Staff,
    val staffIdentifier: String = "",
    val staffPassword: String = "",
    val managerIdentifier: String = "",
    val managerPassword: String = "",
    val signingInAction: SigningInAction = SigningInAction.None,
    val errorMessage: String? = null,
) {
    val isSigningIn: Boolean get() = signingInAction != SigningInAction.None
}

sealed interface AuthUiState {
    data object Loading : AuthUiState
    data class Login(val form: LoginFormState = LoginFormState()) : AuthUiState
    data class Authenticated(val user: AuthenticatedUser) : AuthUiState
}

class AuthViewModel(
    private val repository: AuthRepository = DemoAuthRepository(),
    private val minSplashDurationMs: Long = 750L,
    private val sessionTimeoutMs: Long = 2_500L,
    private val signInTimeoutMs: Long = 8_000L,
    private val nowMs: () -> Long = ::currentEpochMillis,
    private val externalScope: CoroutineScope? = null,
    startImmediately: Boolean = true,
) : ViewModel() {

    private val mutableState = MutableStateFlow<AuthUiState>(AuthUiState.Loading)
    val state = mutableState.asStateFlow()

    private val scope: CoroutineScope
        get() = externalScope ?: viewModelScope

    private var activeJob: Job? = null

    init {
        if (startImmediately) {
            resolveInitialSession()
        }
    }

    fun resolveInitialSession() {
        activeJob?.cancel()
        mutableState.value = AuthUiState.Loading
        activeJob = scope.launch {
            val startedAt = nowMs()
            val restored = try {
                withTimeoutOrNull(sessionTimeoutMs) {
                    repository.restoreSession()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                null
            }
            val elapsed = (nowMs() - startedAt).coerceAtLeast(0L)
            val remainingSplash = (minSplashDurationMs - elapsed).coerceAtLeast(0L)
            if (remainingSplash > 0L) delay(remainingSplash)
            mutableState.value = if (restored != null) {
                AuthUiState.Authenticated(restored)
            } else {
                AuthUiState.Login()
            }
        }
    }

    fun selectRole(role: UserRole) {
        updateLoginForm { form ->
            if (form.isSigningIn || form.selectedRole == role) form
            else form.copy(selectedRole = role, errorMessage = null)
        }
    }

    fun updateStaffIdentifier(value: String) {
        updateLoginForm { form ->
            if (form.isSigningIn) form
            else form.copy(staffIdentifier = value, errorMessage = null)
        }
    }

    fun updateStaffPassword(value: String) {
        updateLoginForm { form ->
            if (form.isSigningIn) form
            else form.copy(staffPassword = value, errorMessage = null)
        }
    }

    fun updateManagerIdentifier(value: String) {
        updateLoginForm { form ->
            if (form.isSigningIn) form
            else form.copy(managerIdentifier = value, errorMessage = null)
        }
    }

    fun updateManagerPassword(value: String) {
        updateLoginForm { form ->
            if (form.isSigningIn) form
            else form.copy(managerPassword = value, errorMessage = null)
        }
    }

    fun signInDemoStaff() {
        launchSignIn(SigningInAction.StaffDemo) {
            Result.success(repository.signInDemoStaff())
        }
    }

    fun signInDemoManager() {
        launchSignIn(SigningInAction.ManagerDemo) {
            Result.success(repository.signInDemoManager())
        }
    }

    fun submitStaffLogin() {
        val current = (mutableState.value as? AuthUiState.Login)?.form ?: return
        if (current.isSigningIn) return
        if (current.staffIdentifier.isBlank() || current.staffPassword.isBlank()) {
            updateLoginForm {
                it.copy(errorMessage = "لطفاً کد پرسنلی یا شماره موبایل و رمز عبور را وارد کنید.")
            }
            return
        }
        launchSignIn(SigningInAction.StaffCredentials) {
            repository.signInStaff(current.staffIdentifier, current.staffPassword)
        }
    }

    fun submitManagerLogin() {
        val current = (mutableState.value as? AuthUiState.Login)?.form ?: return
        if (current.isSigningIn) return
        if (current.managerIdentifier.isBlank() || current.managerPassword.isBlank()) {
            updateLoginForm {
                it.copy(errorMessage = "لطفاً ایمیل یا نام کاربری و رمز عبور را وارد کنید.")
            }
            return
        }
        launchSignIn(SigningInAction.ManagerCredentials) {
            repository.signInManager(current.managerIdentifier, current.managerPassword)
        }
    }

    fun logout() {
        activeJob?.cancel()
        activeJob = scope.launch {
            try {
                repository.signOut()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                // Always clear local UI session on logout.
            }
            mutableState.value = AuthUiState.Login()
        }
    }

    private fun launchSignIn(
        action: SigningInAction,
        block: suspend () -> Result<AuthenticatedUser>,
    ) {
        if (!tryStartSigningIn(action)) return
        activeJob = scope.launch {
            val outcome = try {
                withTimeoutOrNull(signInTimeoutMs) {
                    block()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                Result.failure(t)
            }

            if (outcome == null) {
                updateLoginForm {
                    it.copy(
                        signingInAction = SigningInAction.None,
                        errorMessage = "پاسخی از سرور دریافت نشد. دوباره تلاش کنید.",
                    )
                }
                return@launch
            }

            outcome.fold(
                onSuccess = { user ->
                    mutableState.value = AuthUiState.Authenticated(user)
                },
                onFailure = { error ->
                    updateLoginForm {
                        it.copy(
                            signingInAction = SigningInAction.None,
                            errorMessage = error.message?.takeIf { msg -> msg.isNotBlank() }
                                ?: "ورود ناموفق بود. دوباره تلاش کنید.",
                        )
                    }
                },
            )
        }
    }

    private fun tryStartSigningIn(action: SigningInAction): Boolean {
        while (true) {
            val current = mutableState.value
            if (current !is AuthUiState.Login || current.form.isSigningIn) return false
            val updated = current.copy(
                form = current.form.copy(
                    signingInAction = action,
                    errorMessage = null,
                ),
            )
            if (mutableState.compareAndSet(current, updated)) return true
        }
    }

    private inline fun updateLoginForm(transform: (LoginFormState) -> LoginFormState) {
        mutableState.update { current ->
            if (current is AuthUiState.Login) current.copy(form = transform(current.form))
            else current
        }
    }
}
