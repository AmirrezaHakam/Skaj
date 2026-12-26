package org.example.project

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import androidx.activity.result.contract.ActivityResultContracts
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.suspendCancellableCoroutine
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

class MainActivity : ComponentActivity(), WorkbookDestination {
    private var pending: CancellableContinuation<Uri?>? = null
    private val destination = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val request = pending
        pending = null
        request?.resume(if (result.resultCode == RESULT_OK) result.data?.data else null)
    }

    override suspend fun createDocument(name: String, mime: String): Uri? =
        suspendCancellableCoroutine { request ->
            check(pending == null)
            pending = request
            try {
                destination.launch(Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = mime
                    putExtra(Intent.EXTRA_TITLE, name)
                })
            } catch (failure: Exception) {
                pending = null
                throw failure
            }
        }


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
