package org.example.project.pilot

import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.*
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

internal actual val pilotTransport = Transport { path, method, token, body, requestId ->
    withContext(Dispatchers.IO) {
        suspendCancellableCoroutine { continuation ->
            val connection = URL(pilotOrigin + path).openConnection() as HttpURLConnection
            continuation.invokeOnCancellation { connection.disconnect() }
            try {
                connection.instanceFollowRedirects = false
                connection.useCaches = false
                connection.connectTimeout = 10000
                connection.readTimeout = 15000
                connection.requestMethod = method
                connection.setRequestProperty("apikey", pilotKey)
                connection.setRequestProperty("Content-Type", "application/json")
                token?.let { connection.setRequestProperty("Authorization", "Bearer $it") }
                requestId?.let { connection.setRequestProperty("Idempotency-Key", it) }
                if (body != null) {
                    connection.doOutput = true
                    connection.outputStream.use { it.write(body.toByteArray()) }
                }
                val status = connection.responseCode
                val output = ByteArrayOutputStream()
                if (status in 200..299) connection.inputStream.use { stream ->
                    val buffer = ByteArray(8192)
                    while (continuation.isActive) {
                        val count = stream.read(buffer)
                        if (count < 0) break
                        check(output.size() + count <= 4_194_304)
                        output.write(buffer, 0, count)
                    }
                }
                continuation.resume(HttpResult(status, output.toString("UTF-8")))
            } catch (failure: Exception) {
                continuation.resumeWithException(failure)
            } finally {
                connection.disconnect()
            }
        }
    }
}
