package org.example.project

import kotlinx.coroutines.delay
import web.blob.Blob
import kotlinx.coroutines.delay
import web.blob.BlobPropertyBag
import web.dom.document
import web.html.HTMLAnchorElement
import web.navigator.navigator
import web.url.URL

class JsPlatform : Platform {
    private val userAgent = navigator.userAgent
    private val browserList = listOf("Chrome", "Firefox", "Safari", "Edge")

    override val name: String = userAgent.findAnyOf(browserList, ignoreCase = true)
        ?.let { (startIndex) -> userAgent.substring(startIndex).substringBefore(" ") }
        ?: "Unknown"
}

actual fun getPlatform(): Platform = JsPlatform()

actual suspend fun saveExportFile(fileName: String, content: String): ExportResult {
    return try {
        val blob = Blob(arrayOf(content), BlobPropertyBag(type = "text/csv;charset=utf-8"))
        val url = URL.createObjectURL(blob)
        val anchor = document.createElement("a") as HTMLAnchorElement
        anchor.href = url
        anchor.download = fileName
        anchor.style.display = "none"
        document.body.appendChild(anchor)
        anchor.click()
        anchor.remove()
        delay(1_000)
        URL.revokeObjectURL(url)
        ExportResult(true, "فایل «$fileName» آماده دانلود شد.")
    } catch (error: Throwable) {
        ExportResult(false, "ذخیره فایل ممکن نشد: ${error.message ?: "خطای ناشناخته"}")
    }
}
