package org.example.project

import kotlin.test.*
import org.example.project.domain.scheduling.DemoBranchFixture
import web.storage.localStorage

class BrowserRosterStorageTest {
    @Test
    fun rosterSurvivesASecondBrowserStorageInstance() {
        val key = "skaj.test.roster.${kotlin.random.Random.nextLong()}"
        try {
            val roster = DemoBranchFixture.roster
            assertTrue(BrowserRosterStorage(key).saveRoster(roster))
            assertEquals(roster, BrowserRosterStorage(key).loadSavedRoster())
        } finally {
            localStorage.removeItem(key)
        }
    }
}
