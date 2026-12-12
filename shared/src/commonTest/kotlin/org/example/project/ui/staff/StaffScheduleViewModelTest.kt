package org.example.project.ui.staff

import org.example.project.domain.Shift
import org.example.project.domain.Weekday
import kotlin.test.*
import kotlin.time.Instant

class StaffScheduleViewModelTest {
    private var time = Instant.parse("2026-12-09T20:29:59Z").toEpochMilliseconds()
    private val model = StaffScheduleViewModel { time }
    private val weekStart = model.state.value.week.startsAtMillis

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

    private fun selectOpenForWeekdays() {
        for (day in Weekday.entries) model.edit(weekStart) { it.setShift(day, Shift.Open, true) }
    }
}
