package org.example.project

import androidx.compose.runtime.Composable
import kotlin.io.encoding.Base64

// A string crosses the JS/Wasm interop boundary without changing arbitrary ZIP bytes.
private fun download(name: String, data: String, mime: String): Boolean = js("""
    (() => {
        try {
            const bytes = Uint8Array.from(atob(data), c => c.charCodeAt(0));
            const anchor = document.createElement('a');
            const url = URL.createObjectURL(new Blob([bytes], {type: mime}));
            try {
                anchor.href = url;
                anchor.download = name;
                document.body.appendChild(anchor);
                anchor.click();
                return true;
            } finally {
                anchor.remove();
                setTimeout(() => URL.revokeObjectURL(url), 1000);
            }
        } catch (error) {
            return false;
        }
    })()
""")

@Composable
internal actual fun workbookSaver(): WorkbookSaver = { name, bytes ->
    if (download(name, Base64.encode(bytes), WorkbookMime)) ExportResult(true, "دانلود فایل اکسل آغاز شد.")
    else ExportResult(false, "دانلود انجام نشد. دوباره تلاش کنید.")
}
