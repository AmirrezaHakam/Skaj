@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package org.example.project

import js.array.jsArrayOf
import kotlin.js.js
import kotlin.js.toJsString
import kotlinx.coroutines.delay
import web.blob.Blob
import kotlinx.coroutines.delay
import web.blob.BlobPropertyBag
import web.dom.document
import web.html.HTMLAnchorElement
import web.url.URL

private val csvBlobPropertyBag: BlobPropertyBag = js("({ type: 'text/csv;charset=utf-8' })")

class WasmPlatform : Platform {
    override val name: String = "Web with Kotlin/Wasm"
}

actual fun getPlatform(): Platform = WasmPlatform()

actual suspend fun saveExportFile(fileName: String, content: String): ExportResult {
    return try {
        val blob = Blob(jsArrayOf(content.toJsString()), csvBlobPropertyBag)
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
