package org.example.project.ui.manager

import kotlin.test.*
import org.example.project.RosterStorage
import org.example.project.domain.scheduling.*
import org.example.project.domain.schedulingWeek
import org.example.project.saveRoster

internal class MemoryRosterStorage(var json: String? = null) : RosterStorage {
    override fun read(): String? = json
    override fun write(json: String): Boolean {
        this.json = json
        return true
    }
}

class RosterPersistenceTest {
    @Test
    fun rejectedWriteReturnsFalseAndDisplaysTheExistingSaveError() {
        val denied = object : RosterStorage {
            override fun read(): String? = null
            override fun write(json: String) = false
        }
        assertFalse(denied.saveRoster(DemoBranchFixture.roster))
        val manager = ManagerScheduleViewModel(schedulingWeek(0L), denied, autoPopulateDemo = false)
        manager.updateStaff("demo-staff-3", 2, false)
        assertContains(assertNotNull(manager.state.value.bannerMessage), "ذخیره روی دستگاه ممکن نشد")
    }

    private val week = schedulingWeek(0L)
    private val demo = DemoBranchFixture.roster

    @Test
    fun missingEmptyOrCorruptSnapshotsFallBackWithoutOverwritingStorage() {
        val storage = MemoryRosterStorage()
        val person = demo.first()
        assertTrue(storage.saveRoster(listOf(person)))
        val valid = assertNotNull(storage.json)
        assertTrue(storage.saveRoster(listOf(person, person)))
        val duplicateIds = storage.json
        for (invalid in listOf(null, "", "  ", "null", "[]", "{}", "[{", "[{}]", duplicateIds,
            valid.replace("Manager", "UnknownRole"),
            valid.replace("\"starRating\":5", "\"starRating\":1"),
            valid.replace("\"canFloor\":false", "\"canFloor\":\"false\""))) {
            storage.json = invalid
            val state = ManagerScheduleViewModel(week, storage).state.value
            assertEquals(demo, state.roster)
            assertEquals(invalid, storage.json)
        }
    }

    @Test
    fun bothProfileEditorsSaveImmediatelyAndResetSurvivesRecreation() {
        val storage = MemoryRosterStorage()
        fun launch() = ManagerScheduleViewModel(week, storage)
        val id = "demo-staff-3"
        val first = launch()
        first.updateStaff(id, starRating = 2, canBakerOpen = true)
        val second = launch()
        assertEquals(first.state.value.roster, second.state.value.roster)
        assertEquals(2, second.state.value.roster.single { it.id == id }.starRating)
        assertTrue(second.state.value.roster.single { it.id == id }.canBakerOpen)

        second.updateStaffProfile(id, StaffRole.AssistantManager, 3, false, false, true)
        val restored = launch()
        val state = restored.state.value
        assertEquals(second.state.value.roster, state.roster)
        val edited = state.roster.single { it.id == id }
        assertEquals(StaffRole.AssistantManager, edited.role)
        assertEquals(4, edited.defaultTargetShifts)
        assertFalse(edited.canCashier)
        assertFalse(edited.canFloor)
        assertEquals(BranchScheduleSolver.generate(week, state.roster, state.submissions, state.holidays, state.extraSalonDays), state.schedule)

        restored.resetRosterToDemo()
        assertEquals(demo, restored.state.value.roster)
        assertEquals(demo, launch().state.value.roster)
    }

    @Test
    fun deniedStorageLeavesEditsUsableInMemoryAndReportsTheFailure() {
        val denied = object : RosterStorage {
            override fun read(): String? = error("Storage unavailable")
            override fun write(json: String): Boolean = error("Storage unavailable")
        }
        val manager = ManagerScheduleViewModel(week, denied, autoPopulateDemo = false)
        assertEquals(demo, manager.state.value.roster)
        manager.updateStaff("demo-staff-3", 2, true)
        val state = manager.state.value
        assertEquals(2, state.roster.single { it.id == "demo-staff-3" }.starRating)
        assertContains(assertNotNull(state.bannerMessage), "ذخیره روی دستگاه ممکن نشد")
    }
}
