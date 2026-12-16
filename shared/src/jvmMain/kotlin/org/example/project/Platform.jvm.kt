package org.example.project

import java.io.File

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
