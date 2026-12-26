package org.example.project

import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import android.content.Intent
import android.os.Build
import androidx.core.content.FileProvider
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AndroidPlatform : Platform {
    override val name: String = "Android ${Build.VERSION.SDK_INT}"
}

actual fun getPlatform(): Platform = AndroidPlatform()

internal var applicationContext: Context? = null
    private set

fun initAndroidPlatform(context: Context) {
    applicationContext = context.applicationContext
}

internal actual val platformRosterStorage: RosterStorage = PreferencesStorage(ROSTER_KEY)
internal actual fun platformScheduleStorage(key: String): RosterStorage = PreferencesStorage(key)

private val preferenceWrites = Dispatchers.IO.limitedParallelism(1)
private class PreferenceWrite(val key: String? = null, val previous: String? = null)
@Volatile private var preferenceWrite = PreferenceWrite()

private class PreferencesStorage(private val key: String) : RosterStorage {
    private val preferences
        get() = checkNotNull(applicationContext).getSharedPreferences("skaj", Context.MODE_PRIVATE)

    override fun read(): String? {
        while (true) {
            val write = preferenceWrite
            if (write.key == key) return write.previous
            val value = preferences.getString(key, null)
            if (write === preferenceWrite) return value
        }
    }

    override suspend fun <T> withWriteContext(action: () -> T): T =
        withContext(preferenceWrites) { action() }

    override fun write(json: String): Boolean {
        val preferences = preferences
        val previous = preferences.getString(key, null)
        // SharedPreferences can expose the new in-memory value before commit returns.
        preferenceWrite = PreferenceWrite(key, previous)
        try {
            if (preferences.edit().putString(key, json).commit()) return true
            // Restore the in-process value even if disk remains unavailable.
            preferences.edit().putString(key, previous).commit()
            return false
        } finally {
            preferenceWrite = PreferenceWrite()
        }
    }
}

actual suspend fun saveExportFile(fileName: String, content: String): ExportResult {
    val context = applicationContext
        ?: return ExportResult(false, "برنامه هنوز برای ذخیره فایل آماده نشده است.")
    return try {
        val directory = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeName = fileName.substringAfterLast('/').substringAfterLast('\\')
            .ifBlank { "skaj-requests.csv" }
        val file = File(directory, safeName)
        file.writeText(content, Charsets.UTF_8)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val share = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, safeName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(share, "ذخیره یا اشتراک فایل").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
        ExportResult(true, "فایل آماده شد؛ برنامه مقصد را برای ذخیره انتخاب کنید.", file.absolutePath)
    } catch (error: Exception) {
        ExportResult(false, "ذخیره فایل ممکن نشد: ${error.message ?: "خطای ناشناخته"}")
    }
}

interface WorkbookDestination {
    suspend fun createDocument(name: String, mime: String): Uri?
}

@Composable
internal actual fun workbookSaver(): WorkbookSaver {
    val context = LocalContext.current
    val picker = generateSequence(context) { (it as? ContextWrapper)?.baseContext }
        .filterIsInstance<WorkbookDestination>().firstOrNull()
    return save@{ name, bytes ->
        val uri = checkNotNull(picker).createDocument(name, WorkbookMime)
            ?: return@save ExportResult(false, "ذخیره لغو شد.")
        withContext(Dispatchers.IO) {
            checkNotNull(context.contentResolver.openOutputStream(uri, "wt")).use { it.write(bytes) }
        }
        ExportResult(true, "فایل اکسل ذخیره شد.")
    }
}
