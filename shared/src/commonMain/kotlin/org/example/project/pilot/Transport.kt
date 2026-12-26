package org.example.project.pilot

internal class HttpResult(val status: Int, val body: String)
internal fun interface Transport {
    suspend fun send(path: String, method: String, token: String?, body: String?, requestId: String?): HttpResult
}

internal expect val pilotTransport: Transport
internal expect fun storedSession(): String?
internal expect fun storeSession(value: String?)
