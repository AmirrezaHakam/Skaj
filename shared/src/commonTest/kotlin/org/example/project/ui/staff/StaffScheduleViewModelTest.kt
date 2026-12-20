package org.example.project.ui.staff

import org.example.project.ScheduleRepository
import org.example.project.domain.Shift
import org.example.project.domain.StaffPolicyConfig
import org.example.project.domain.Violation
import org.example.project.domain.Weekday
import org.example.project.ui.manager.MemoryRosterStorage
import kotlin.test.*
import kotlin.time.Instant

class StaffScheduleViewModelTest {
    private var time = Instant.parse("2026-12-09T20:29:59Z").toEpochMilliseconds()
    private val model = StaffScheduleViewModel(now = { time })
    private val weekStart = model.state.value.week.startsAtMillis

    @Test fun reviewReturnsToTheSameDraftAndOnlyConfirmationConsumesASubmission() {
        model.review(weekStart)
        assertFalse(model.state.value.reviewing)
        selectOpenForWeekdays()
        val draft = model.state.value.draft

        model.review(weekStart)
        assertTrue(model.state.value.reviewing)
        assertEquals(0, model.state.value.submitCount)
        model.returnToEditor()
        model.confirm(weekStart)
        assertFalse(model.state.value.reviewing)
        assertEquals(draft, model.state.value.draft)
        assertEquals(0, model.state.value.submitCount)

        model.review(weekStart)
        model.confirm(weekStart)
        assertFalse(model.state.value.reviewing)
        assertEquals(draft, model.state.value.submittedDraft)
        assertEquals(1, model.state.value.submitCount)
        assertEquals(1, model.state.value.remainingEdits)
        model.edit(weekStart) { it.setNote(Weekday.Monday, "تغییر") }
        model.review(weekStart)
        assertTrue(model.state.value.reviewing)
        model.confirm(weekStart)
        model.confirm(weekStart)
        assertFalse(model.state.value.reviewing)
        assertEquals(2, model.state.value.submitCount)
        assertEquals(0, model.state.value.remainingEdits)
        assertTrue(model.state.value.isLockedByEditLimit)
    }

    @Test fun cutoffDuringReviewReturnsToEditorWithoutSubmitting() {
        selectOpenForWeekdays()
        model.review(weekStart)
        time += 1000
        model.confirm(weekStart)
        assertFalse(model.state.value.reviewing)
        assertTrue(model.state.value.week.isLocked)
        assertEquals(0, model.state.value.submitCount)
    }

    @Test fun submittedDraftCanBeEditedAndResubmittedBeforeDeadline() {
        selectOpenForWeekdays()
        val firstSubmission = model.state.value.draft
        assertNull(model.submit(weekStart))
        assertEquals(firstSubmission, model.state.value.submittedDraft)

        model.edit(weekStart) { it.setNote(Weekday.Saturday, "یادداشت") }
        val updated = model.state.value.draft
        assertNotEquals(firstSubmission, updated)
        assertEquals(firstSubmission, model.state.value.submittedDraft)
        assertNull(model.submit(weekStart))
        assertEquals(updated, model.state.value.submittedDraft)
    }

    @Test fun deadlineIsCheckedOnActionEvenWithoutATimerTick() {
        selectOpenForWeekdays()
        val draft = model.state.value.draft
        time++
        assertFalse(model.state.value.week.isLocked)
        time += 999
        model.edit(weekStart) { it.copy(target = 6) }
        assertTrue(model.state.value.week.isLocked)
        assertEquals(draft, model.state.value.draft)
        model.submit(weekStart)
        assertNull(model.state.value.submittedDraft)
    }

    @Test fun defaultPolicyAllowsOnePostSubmitEditThenLocks() {
        val model = StaffScheduleViewModel(now = { time })
        val weekStart = model.state.value.week.startsAtMillis
        for (day in Weekday.entries) {
            model.edit(weekStart) { it.setShift(day, if (day == Weekday.Wednesday) Shift.Mid else Shift.Open, true) }
        }

        assertEquals(1, model.state.value.allowedEdits)
        assertEquals(1, model.state.value.remainingEdits)
        assertTrue(model.state.value.canEdit)
        assertNull(model.submit(weekStart))
        assertEquals(1, model.state.value.submitCount)
        assertFalse(model.state.value.isLockedByEditLimit)
        assertTrue(model.state.value.canEdit)

        model.edit(weekStart) { it.setNote(Weekday.Saturday, "یادداشت") }
        val edited = model.state.value.draft
        assertNull(model.submit(weekStart))
        assertEquals(2, model.state.value.submitCount)
        assertEquals(edited, model.state.value.submittedDraft)
        assertTrue(model.state.value.isLockedByEditLimit)
        assertFalse(model.state.value.canEdit)

        model.edit(weekStart) { it.copy(target = 6) }
        assertEquals(edited, model.state.value.draft)
    }

    @Test fun perStaffBonusEditsAllowExtraResubmissions() {
        val policy = StaffPolicyConfig().withStaffBonusEdits("staff-1", 1)
        val storage = MemoryRosterStorage()
        val model = StaffScheduleViewModel(
            now = { time }, policy = policy, staffId = "staff-1", isDemo = false,
            repository = ScheduleRepository { storage },
        )
        val weekStart = model.state.value.week.startsAtMillis
        for (day in Weekday.entries) {
            model.edit(weekStart) { it.setShift(day, if (day == Weekday.Wednesday) Shift.Mid else Shift.Open, true) }
        }

        assertEquals(2, model.state.value.allowedEdits)
        assertEquals(2, model.state.value.remainingEdits)
        assertNull(model.submit(weekStart))
        model.edit(weekStart) { it.setNote(Weekday.Saturday, "اول") }
        assertNull(model.submit(weekStart))
        assertEquals(2, model.state.value.submitCount)
        assertFalse(model.state.value.isLockedByEditLimit)
        assertTrue(model.state.value.canEdit)
        assertEquals(1, model.state.value.remainingEdits)

        model.edit(weekStart) { it.setNote(Weekday.Saturday, "دوم") }
        assertNull(model.submit(weekStart))
        assertEquals(3, model.state.value.submitCount)
        assertTrue(model.state.value.isLockedByEditLimit)
        assertFalse(model.state.value.canEdit)
    }

    @Test fun simulationPreservesDraftAndNewWeekIgnoresOldUiActions() {
        selectOpenForWeekdays()
        val draft = model.state.value.draft
        model.setSimulatedLock(true)
        assertTrue(model.state.value.week.isLocked)
        model.edit(weekStart) { it.copy(target = 6) }
        assertEquals(draft, model.state.value.draft)
        model.setSimulatedLock(false)
        assertFalse(model.state.value.week.isLocked)
        assertEquals(draft, model.state.value.draft)

        time = weekStart
        model.edit(weekStart) { it.copy(target = 6) }
        assertNotEquals(weekStart, model.state.value.week.startsAtMillis)
        assertEquals(5, model.state.value.draft.target)
        assertTrue(model.state.value.draft[Weekday.Saturday].shifts.isEmpty())
    }

    @Test fun submitWithoutMidShiftReturnsMissingMidShiftError() {
        for (day in Weekday.entries) model.edit(weekStart) { it.setShift(day, Shift.Open, true) }
        val error = model.submit(weekStart)
        assertEquals(Violation.MissingMidShift, error?.violation)
        assertNull(model.state.value.submittedDraft)
    }

    @Test fun demoModeIgnoresRealTimeDeadlineWhileKeepingSimulatedLockWorking() {
        val afterCutoff = Instant.parse("2026-12-10T10:00:00Z").toEpochMilliseconds()

        val regularModel = StaffScheduleViewModel(now = { afterCutoff }, isDemo = false)
        assertTrue(regularModel.state.value.week.isLocked)
        assertFalse(regularModel.state.value.canEdit)
        regularModel.refreshClock()
        assertTrue(regularModel.state.value.week.isLocked)
        assertFalse(regularModel.state.value.canEdit)

        val demoModel = StaffScheduleViewModel(now = { afterCutoff }, isDemo = true)
        assertFalse(demoModel.state.value.week.isLocked)
        assertTrue(demoModel.state.value.canEdit)
        demoModel.refreshClock()
        assertFalse(demoModel.state.value.week.isLocked)
        assertTrue(demoModel.state.value.canEdit)

        demoModel.setSimulatedLock(true)
        assertTrue(demoModel.state.value.week.isLocked)
        assertFalse(demoModel.state.value.canEdit)

        demoModel.setSimulatedLock(false)
        assertFalse(demoModel.state.value.week.isLocked)
        assertTrue(demoModel.state.value.canEdit)
    }

    private fun selectOpenForWeekdays() {
        for (day in Weekday.entries) {
            model.edit(weekStart) { it.setShift(day, if (day == Weekday.Wednesday) Shift.Mid else Shift.Open, true) }
        }
    }
}
