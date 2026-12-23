package org.example.project

import androidx.compose.runtime.Composable
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardOpenOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class JVMPlatform : Platform {
    override val name: String = "Java ${System.getProperty("java.version")}"
}

actual fun getPlatform(): Platform = JVMPlatform()

actual suspend fun saveExportFile(fileName: String, content: String): ExportResult {
    return try {
        val home = File(System.getProperty("user.home") ?: ".")
        val downloads = File(home, "Downloads")
        val directory = if (downloads.isDirectory) downloads else home
        val safeName = fileName.substringAfterLast('/').substringAfterLast('\\')
            .ifBlank { "skaj-requests.csv" }
        val target = File(directory, safeName)
        target.writeText(content, Charsets.UTF_8)
        ExportResult(true, "فایل در مسیر ${target.absolutePath} ذخیره شد.", target.absolutePath)
    } catch (error: Exception) {
        ExportResult(false, "ذخیره فایل ممکن نشد: ${error.message ?: "خطای ناشناخته"}")
    }
}

@Composable
internal actual fun workbookSaver(): WorkbookSaver = { name, bytes ->
    withContext(Dispatchers.IO) {
        val home = File(System.getProperty("user.home"))
        val directory = File(home, "Downloads").takeIf { it.isDirectory } ?: home
        val target = File(directory, name)
        try {
            Files.write(target.toPath(), bytes, StandardOpenOption.CREATE_NEW)
            ExportResult(true, "ذخیره شد · ⁦${target.absolutePath}⁩", target.absolutePath)
        } catch (exists: java.nio.file.FileAlreadyExistsException) {
            val copy = Files.createTempFile(directory.toPath(), name.removeSuffix(".xlsx") + "-", ".xlsx")
            Files.write(copy, bytes)
            ExportResult(true, "ذخیره شد · ⁦$copy⁩", copy.toString())
        }
    }
}
