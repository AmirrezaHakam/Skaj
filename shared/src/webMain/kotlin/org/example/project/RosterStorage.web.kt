package org.example.project

import web.storage.localStorage

// JS and Wasm share the same origin and key. Access the browser property only
// inside read/write so even a denied getter is caught by loadSavedRoster/saveRoster.
internal actual val platformRosterStorage: RosterStorage = BrowserRosterStorage(ROSTER_KEY)
internal actual fun platformScheduleStorage(key: String): RosterStorage = BrowserRosterStorage(key)

internal class BrowserRosterStorage(private val key: String) : RosterStorage {
    override fun read(): String? = localStorage.getItem(key)

    override fun write(json: String): Boolean {
        localStorage.setItem(key, json)
        return true
    }
}
