package org.example.project.ui.manager

import kotlin.test.*
import org.example.project.domain.*
import org.example.project.domain.scheduling.*

class ManagerScheduleViewModelTest {
    private val model = ManagerScheduleViewModel(schedulingWeek(0L))
    private val state get() = model.state.value
    private val day = Weekday.Saturday
    private val bar = "OpenBar-1"
    private val person = "demo-staff-3"

    @Test
    fun publishingSurvivesInspectionButEditsReturnTheScheduleToDraft() {
        assertFalse(state.published)
        model.publishSchedule()
        model.selectSlot(day, bar)
        assertTrue(state.published)
        model.assignStaff(day, bar, person)
        assertFalse(state.published)
        model.publishSchedule()
        model.toggleLock(day, bar)
        assertFalse(state.published)
        model.publishSchedule()
        model.unassignSlot(day, bar)
        assertFalse(state.published)
        model.publishSchedule()
        model.toggleHoliday(day)
        assertFalse(state.published)
        model.publishSchedule()
        model.autoGenerate()
        assertFalse(state.published)
        model.publishSchedule()
        model.clearUnlocked()
        assertFalse(state.published)
        model.publishSchedule()
        model.unpublishSchedule()
        assertFalse(state.published)
    }

    @Test
    fun generationAndClearingRespectManualLocks() {
        val empty = state.schedule.unassignedCount
        assertEquals(97, empty)
        model.autoGenerate()
        assertTrue(state.schedule.unassignedCount < empty)
        model.assignStaff(day, bar, person)
        val locked = state.assignment(day, bar)
        assertTrue(locked.locked)
        assertNull(locked.unassignedReason)
        model.autoGenerate()
        assertEquals(locked, state.assignment(day, bar))
        model.clearUnlocked()
        assertEquals(empty - 1, state.schedule.unassignedCount)
        assertEquals(locked, state.assignment(day, bar))
        model.toggleLock(day, bar)
        model.clearUnlocked()
        assertEquals(empty, state.schedule.unassignedCount)
    }

    @Test
    fun overrideAndConflictingLocksAreSafeOnRegeneration() {
        model.selectSlot(day, bar)
        val missing = state.candidates.first { it.staffId !in state.submissions }
        assertEquals(CandidateTier.Conflicted, missing.tier)
        model.assignStaff(day, bar, missing.staffId, lock = false)
        assertFalse(state.assignment(day, bar).locked)
        model.autoGenerate()
        assertEquals(0, state.schedule.assignedShifts(missing.staffId))
        model.assignStaff(day, bar, person)
        model.assignStaff(day, "OpenBar-2", person)
        model.autoGenerate()
        assertEquals(person, state.assignment(day, bar).staffId)
        assertTrue(state.assignment(day, bar).locked)
        assertFalse(state.assignment(day, "OpenBar-2").locked)
        assertEquals(1, state.schedule.days.getValue(day).assignedShifts(person))
        assertContains(assertNotNull(state.bannerMessage), "قفل")
        model.dismissBanner()
        assertNull(state.bannerMessage)
    }

    @Test
    fun holidaysAndSalonRebuildOnlyMatchingSlotsAndRefreshTimes() {
        fun size() = state.schedule.days.getValue(day).assignments.size
        model.assignStaff(day, "Middle-1", person)
        model.toggleHoliday(day)
        assertEquals(17, size())
        assertTrue(day in state.schedule.holidays)
        assertEquals("۸:۰۰–۱۶:۰۰", state.assignment(day, "Middle-1").slot.timeLabel)
        assertEquals(person, state.assignment(day, "Middle-1").staffId)
        model.selectSlot(day, "Salon-2")
        model.toggleHoliday(day)
        assertEquals(13, size())
        assertNull(state.selectedSlot)
        assertTrue(state.candidates.isEmpty())
        assertTrue(state.assignment(day, "Middle-1").locked)
        assertEquals("۱۰:۰۰–۱۸:۰۰", state.assignment(day, "Middle-1").slot.timeLabel)
        model.toggleExtraSalon(day)
        assertEquals(14, size())
        model.autoGenerate()
        assertEquals(14, size())
        model.toggleExtraSalon(day)
        assertEquals(13, size())
    }

    @Test
    fun rosterChangesImmediatelyRefreshRecommendationsAndInvalidateObsoleteLocks() {
        val baker = "BakerOpen-1"
        model.selectSlot(day, baker)
        fun candidate() = state.candidates.single { it.staffId == person }
        assertEquals(CandidateTier.Conflicted, candidate().tier)
        model.updateStaff(person, 3, true)
        assertNotEquals(CandidateTier.Conflicted, candidate().tier)
        assertEquals(3, candidate().staff.starRating)
        model.assignStaff(day, baker, person)
        model.autoGenerate()
        assertEquals(person, state.assignment(day, baker).staffId)
        model.updateStaff(person, 4, false)
        assertEquals(CandidateTier.Conflicted, candidate().tier)
        model.autoGenerate()
        assertNotEquals(person, state.assignment(day, baker).staffId)
        assertContains(assertNotNull(state.bannerMessage), "قفل")
        model.updateStaff("lead-1", 1, false)
        assertEquals(5, state.roster.single { it.id == "lead-1" }.starRating)
    }

    @Test
    fun manualChangesRefreshDiagnosticsAndPolicyEditsAccumulate() {
        model.assignStaff(day, "OpenSupervisor-1", "lead-1")
        model.assignStaff(day, bar, person)
        assertEquals(ShiftStrengthStatus.Strong, state.diagnostic(day, Shift.Morning).status)
        model.updateStaff(person, 3, false)
        assertEquals(ShiftStrengthStatus.Understaffed, state.diagnostic(day, Shift.Morning).status)
        model.unassignSlot(day, bar)
        assertNull(state.assignment(day, bar).staffId)
        assertFalse(state.assignment(day, bar).locked)
        repeat(2) { model.grantBonusEdit(person) }
        model.updateGlobalOffDayRule(5, 2)
        assertEquals(2, state.policy.staffOverrides.getValue(person).bonusEdits)
        assertEquals(2, state.policy.offDaysForTarget(5))
        assertEquals(1, state.policy.allowedEditsFor("lead-1"))
    }
}
