package org.example.project

import java.nio.file.Files
import kotlin.test.*
import org.example.project.domain.scheduling.DemoBranchFixture

class FileRosterStorageTest {
    @Test
    fun writesAndReplacesUtf8RosterInAnIsolatedDirectory() {
        val root = Files.createTempDirectory("skaj-test-")
        val directory = root.resolve(".skaj")
        try {
            val storage = FileRosterStorage(directory)
            assertNull(storage.loadSavedRoster())
            val demo = DemoBranchFixture.roster
            assertTrue(storage.saveRoster(demo))
            assertEquals(demo, FileRosterStorage(directory).loadSavedRoster())
            val changed = listOf(demo.first().copy(displayName = "سارا \"باریستا\"\nکافه"))
            assertTrue(storage.saveRoster(changed))
            assertEquals(changed, FileRosterStorage(directory).loadSavedRoster())
        } finally {
            Files.deleteIfExists(directory.resolve("roster-v3.json"))
            Files.deleteIfExists(directory)
            Files.deleteIfExists(root)
        }
    }
}
