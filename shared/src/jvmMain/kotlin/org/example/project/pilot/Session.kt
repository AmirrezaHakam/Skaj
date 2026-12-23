package org.example.project.pilot

private var session: String? = null
internal actual fun storedSession() = session
internal actual fun storeSession(value: String?) { session = value }
