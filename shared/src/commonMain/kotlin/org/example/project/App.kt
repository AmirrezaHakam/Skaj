package org.example.project

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.Alignment
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import org.example.project.domain.UserRole
import org.example.project.ui.auth.AuthUiState
import org.example.project.ui.auth.AuthViewModel
import org.example.project.ui.auth.LaunchLoaderScreen
import org.example.project.ui.auth.LoginScreen
import org.example.project.ui.manager.ManagerDashboardScreen
import org.example.project.ui.staff.StaffScheduleFlow
import org.example.project.ui.staff.StaffScheduleViewModel
import org.example.project.ui.theme.CafeTheme
import org.example.project.pilot.PilotScreen
import org.example.project.pilot.DemoPilotWorkspace
import org.example.project.pilot.demoRoleForQuery
import org.example.project.pilot.pilotOrigin

@Composable
fun App(
    onDarkThemeChanged: ((Boolean) -> Unit)? = null,
    authViewModel: AuthViewModel? = null,
    demoQuery: String = "",
) {
    var darkTheme by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(darkTheme, onDarkThemeChanged) {
        onDarkThemeChanged?.invoke(darkTheme)
    }

    CafeTheme(darkTheme = darkTheme) {
        val colors = MaterialTheme.colorScheme

        Surface(
            modifier = Modifier.fillMaxSize(),
            color = colors.background,
            contentColor = colors.onBackground,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
        ) {
            if (pilotOrigin.isNotBlank()) {
                PilotScreen(darkTheme) { darkTheme = !darkTheme }
                return@Surface
            }
            var demoRole by rememberSaveable { mutableStateOf(demoRoleForQuery(pilotOrigin, demoQuery)) }
            demoRole?.let { role ->
                DemoPilotWorkspace(role, darkTheme, { darkTheme = !darkTheme }) { demoRole = null }
                return@Surface
            }
            val demo = authViewModel ?: viewModel { AuthViewModel() }
            val authState by demo.state.collectAsStateWithLifecycle()
            AnimatedContent(
                targetState = authState,
                contentKey = { state ->
                    when (state) {
                        AuthUiState.Loading -> "loading"
                        is AuthUiState.Login -> "login"
                        is AuthUiState.Authenticated -> "auth:${state.user.id}"
                    }
                },
                transitionSpec = {
                    fadeIn(animationSpec = tween(220)) togetherWith fadeOut(animationSpec = tween(180))
                },
                label = "app_auth_flow",
            ) { state ->
                val contentModifier = Modifier.safeDrawingPadding().imePadding()
                when (state) {
                    AuthUiState.Loading -> LaunchLoaderScreen(modifier = contentModifier)
                    is AuthUiState.Login -> LoginScreen(
                        form = state.form,
                        onRoleSelected = demo::selectRole,
                        onStaffIdentifierChange = demo::updateStaffIdentifier,
                        onStaffPasswordChange = demo::updateStaffPassword,
                        onSubmitStaffLogin = demo::submitStaffLogin,
                        onDemoStaffLogin = { demoRole = UserRole.Staff },
                        onManagerIdentifierChange = demo::updateManagerIdentifier,
                        onManagerPasswordChange = demo::updateManagerPassword,
                        onSubmitManagerLogin = demo::submitManagerLogin,
                        onDemoManagerLogin = { demoRole = UserRole.Manager },
                        modifier = contentModifier,
                    )
                    is AuthUiState.Authenticated -> when (state.user.role) {
                        UserRole.Staff -> {
                            val staffModel: StaffScheduleViewModel = viewModel(key = state.user.id) {
                                // The credential fixture and the branch roster use different IDs for this profile.
                                val rosterId = if (state.user.id == "staff-101") "demo-staff-2" else state.user.id
                                StaffScheduleViewModel(staffId = rosterId, isDemo = state.user.isDemo)
                            }
                            BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                                StaffScheduleFlow(
                                    darkTheme = darkTheme,
                                    onThemeToggle = { darkTheme = !darkTheme },
                                    onLogout = demo::logout,
                                    user = state.user,
                                    model = staffModel,
                                    modifier = contentModifier.widthIn(max = if (maxWidth >= 680.dp) 1080.dp else 430.dp),
                                )
                            }
                        }
                        UserRole.Manager -> ManagerDashboardScreen(
                            user = state.user,
                            darkTheme = darkTheme,
                            onThemeToggle = { darkTheme = !darkTheme },
                            onLogout = demo::logout,
                            modifier = contentModifier,
                        )
                    }
                }
            }
        }
    }
}

@Preview
@Composable
private fun AppPreview() {
    App()
}
