package org.example.project.ui.manager

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import org.example.project.ExportResult
import org.example.project.domain.scheduling.ScheduleWorkbook
import org.example.project.workbookSaver

@Composable
internal fun WorkbookButton(snapshot: ScheduleWorkbook, enabled: Boolean) {
    val scope = rememberCoroutineScope()
    val save = workbookSaver()
    var busy by remember { mutableStateOf(false) }
    var result by remember(snapshot) { mutableStateOf<ExportResult?>(null) }
    OutlinedButton(modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = enabled && !busy, onClick = {
        if (busy || !enabled) return@OutlinedButton
        busy = true
        result = null
        scope.launch {
            try {
                val bytes = withContext(Dispatchers.Default) { snapshot.bytes() }
                result = save(snapshot.fileName, bytes)
            } catch (failure: Exception) {
                currentCoroutineContext().ensureActive()
                result = ExportResult(false, "ساخت یا ذخیرهٔ فایل اکسل انجام نشد. دوباره تلاش کنید.")
            } finally {
                busy = false
            }
        }
    }) {
        Text(if (busy) "در حال آماده‌سازی فایل…" else "خروجی اکسل برنامهٔ هفتگی")
    }
    result?.let { Text(it.message, style = MaterialTheme.typography.bodyMedium) }
}
