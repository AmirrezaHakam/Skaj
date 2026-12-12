package org.example.project

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.safeContentPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import org.example.project.ui.theme.CafeTheme
import org.example.project.ui.staff.StaffScheduleScreen
import org.example.project.ui.staff.StaffScheduleViewModel

@Composable
fun App(onDarkThemeChanged: ((Boolean) -> Unit)? = null) {
    val scheduleModel = viewModel { StaffScheduleViewModel() }
    val scheduleState by scheduleModel.state.collectAsStateWithLifecycle()
    val systemDarkTheme = isSystemInDarkTheme()
    var darkThemeOverride by rememberSaveable { mutableStateOf<Boolean?>(null) }
    val darkTheme = darkThemeOverride ?: systemDarkTheme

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
            Column(
                modifier = Modifier
                    .safeContentPadding()
                    .imePadding(),
            ) {
                FlowRow {
                    TextButton(
                        onClick = { darkThemeOverride = !darkTheme },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.heightIn(min = 38.dp),
                        colors = ButtonDefaults.textButtonColors(contentColor = colors.onSurface),
                    ) { Text(if (darkTheme) "حالت روشن" else "حالت تیره") }
                    TextButton(
                        onClick = { scheduleModel.setSimulatedLock(!scheduleState.simulateLock) },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.heightIn(min = 38.dp),
                        colors = ButtonDefaults.textButtonColors(contentColor = colors.onSurface),
                    ) {
                        Text(if (scheduleState.simulateLock) "پایان شبیه‌سازی قفل" else "شبیه‌سازی قفل چهارشنبه")
                    }
                }
                StaffScheduleScreen(model = scheduleModel)
            }
        }
    }
}

@Preview
@Composable
private fun AppPreview() {
    App()
}
