package org.example.project

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.FileProvider
import java.io.File

class AndroidPlatform : Platform {
    override val name: String = "Android ${Build.VERSION.SDK_INT}"
}

actual fun getPlatform(): Platform = AndroidPlatform()

private var applicationContext: Context? = null

fun initAndroidPlatform(context: Context) {
    applicationContext = context.applicationContext
}

internal actual val platformRosterStorage: RosterStorage = object : RosterStorage {
    private val preferences
        get() = checkNotNull(applicationContext).getSharedPreferences("skaj", Context.MODE_PRIVATE)

    override fun read(): String? = preferences.getString(ROSTER_KEY, null)

    override fun write(json: String) {
        preferences.edit().putString(ROSTER_KEY, json).apply()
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
