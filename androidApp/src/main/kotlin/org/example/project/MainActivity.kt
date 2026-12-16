package org.example.project

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.tooling.preview.Preview
import org.example.project.ui.theme.DarkBackground
import org.example.project.ui.theme.LightBackground

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        initAndroidPlatform(applicationContext)

        setContent {
            App(onDarkThemeChanged = ::updateSystemBarStyle)
        }
    }

    private fun updateSystemBarStyle(darkTheme: Boolean) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) {
                darkTheme
            },
            navigationBarStyle = SystemBarStyle.auto(
                lightScrim = LightBackground.toArgb(),
                darkScrim = DarkBackground.toArgb(),
            ) { darkTheme },
        )
    }
}

@Preview
@Composable
fun AppAndroidPreview() {
    App()
}
