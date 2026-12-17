package org.example.project.domain

import kotlin.test.*

class ScheduleDraftTest {
    private val saturday = Weekday.Saturday
    private val valid = Weekday.entries.fold(ScheduleDraft()) { draft, day ->
        draft.setShift(day, if (day == Weekday.Sunday) Shift.Mid else Shift.Open, true)
    }

    @Test fun targetsAndQuotas() {
        val policy = StaffPolicyConfig()
        for (target in -1..8) {
            if (target in 4..6) {
                assertEquals(policy.offDaysForTarget(target), ScheduleDraft(target).offQuota)
            } else {
                assertFailsWith<IllegalArgumentException> { ScheduleDraft(target) }
            }
        }
        assertFailsWith<IllegalArgumentException> { valid.copy(target = 7) }
    }

    @Test fun allShiftCombinationsOnAnActiveDay() {
        for (mask in 0 until (1 shl Shift.entries.size)) {
            val selected = Shift.entries.filterIndexed { index, _ -> mask and (1 shl index) != 0 }
            val draft = selected.fold(valid.setShift(saturday, Shift.Open, false)) { acc, shift ->
                acc.setShift(saturday, shift, true)
            }
            val allowed = selected.isNotEmpty()
            assertEquals(allowed, draft.errors().isEmpty(), "Selected $selected")
        }
    }

    @Test fun openAndIndividualSelectionsReplaceEachOther() {
        for (shift in listOf(Shift.Morning, Shift.Mid, Shift.Night)) {
            val individual = valid.setShift(saturday, shift, true)
            assertEquals(setOf(shift), individual[saturday].shifts)
            assertTrue(individual.errors().isEmpty())
            val allIndividuals = individual.setShift(saturday, Shift.Morning, true)
                .setShift(saturday, Shift.Mid, true).setShift(saturday, Shift.Night, true)
            val open = allIndividuals.setShift(saturday, Shift.Open, true)
            assertEquals(setOf(Shift.Open), open[saturday].shifts)
            assertTrue(open.errors().isEmpty())
            assertEquals(open, open.setShift(saturday, shift, false))
            val empty = open.setShift(saturday, Shift.Open, false)
            assertTrue(empty[saturday].shifts.isEmpty())
            assertEquals(listOf(ScheduleError(saturday, Violation.TooFewShifts)), empty.errors())
        }
    }

    @Test fun quotaBoundariesAndTargetChangesPreserveChoices() {
        for (target in 4..6) {
            var draft = valid.copy(target = target)
            for ((index, day) in Weekday.entries.withIndex()) {
                draft = draft.setOff(day, true)
                assertEquals(index + 1, draft.offDays.size)
                assertEquals(
                    (index + 1 - draft.offQuota).coerceAtLeast(0),
                    draft.errors().count { it.violation == Violation.OffQuota },
                )
            }
        }
        val draft = valid.copy(target = 4).setOff(saturday, true).setOff(Weekday.Monday, true)
        val over = draft.copy(target = 6)
        assertEquals(listOf(ScheduleError(Weekday.Monday, Violation.OffQuota)), over.errors())
        assertEquals(draft, over.copy(target = 4))
        assertTrue(over.setOff(saturday, false).errors().isEmpty())
    }

    @Test fun offDaySkipsShiftValidationAndRetainsDraft() {
        val one = valid.setShift(saturday, Shift.Open, false).setShift(saturday, Shift.Morning, true)
            .setNote(saturday, "یادداشت")
        val off = one.setOff(saturday, true)
        assertTrue(off.errors().isEmpty())
        assertEquals(off, off.setShift(saturday, Shift.Night, true))
        assertEquals(one, off.setOff(saturday, false))
    }

    @Test fun lockedWeekendIgnoresEditsAndRestoresPriorExceptions() {
        for (day in WeekendDay.entries) {
            assertEquals(valid, valid.setOff(day, true).setNote(day, "x").setShift(day, Shift.Open, true))
            val exception = valid.setSpecialConditions(day, true).setOff(day, true).setNote(day, "دلیل")
            assertEquals(listOf(day), exception.offDays)
            assertTrue(exception.errors().isEmpty())
            val locked = exception.setSpecialConditions(day, false)
            assertTrue(locked.offDays.isEmpty())
            assertTrue(locked.errors().isEmpty())
            assertEquals(exception, locked.setSpecialConditions(day, true))
        }
    }

    @Test fun unlockedWeekendRequiresNonblankNoteEvenWhenOff() {
        for (day in WeekendDay.entries) {
            val unlocked = valid.setSpecialConditions(day, true)
            for (note in listOf("", "  \n\t")) {
                val draft = unlocked.setNote(day, note)
                assertEquals(listOf(Violation.MissingNote, Violation.TooFewShifts), draft.errors().map { it.violation })
                assertEquals(listOf(ScheduleError(day, Violation.MissingNote)), draft.setOff(day, true).errors())
            }
            val noted = unlocked.setNote(day, "دلیل")
            assertEquals(listOf(ScheduleError(day, Violation.TooFewShifts)), noted.errors())
            assertTrue(noted.setShift(day, Shift.Open, true).errors().isEmpty())
            assertTrue(noted.setShift(day, Shift.Morning, true).errors().isEmpty())
        }
    }

    @Test fun weeklyMidShiftIsRequiredAcrossActiveDays() {
        val noMid = Weekday.entries.fold(ScheduleDraft()) { draft, day ->
            draft.setShift(day, Shift.Open, true)
        }
        assertEquals(listOf(ScheduleError(saturday, Violation.MissingMidShift)), noMid.errors())

        val midOnRestOnly = noMid.setShift(Weekday.Wednesday, Shift.Mid, true).setOff(Weekday.Wednesday, true)
        assertEquals(listOf(ScheduleError(saturday, Violation.MissingMidShift)), midOnRestOnly.errors())

        val midOnActiveDay = noMid.setShift(Weekday.Wednesday, Shift.Mid, true)
        assertTrue(midOnActiveDay.errors().isEmpty())

        val midOnSpecialWeekend = noMid.setSpecialConditions(WeekendDay.Thursday, true)
            .setNote(WeekendDay.Thursday, "شرایط خاص")
            .setShift(WeekendDay.Thursday, Shift.Mid, true)
        assertTrue(midOnSpecialWeekend.errors().isEmpty())
    }

    @Test fun errorsFollowVisibleDayOrderIncludingWeekendOffQuota() {
        val draft = valid.copy(target = 6).setOff(saturday, true)
            .setShift(Weekday.Wednesday, Shift.Open, false)
            .setSpecialConditions(WeekendDay.Friday, true).setOff(WeekendDay.Friday, true)
        assertEquals(listOf(
            ScheduleError(Weekday.Wednesday, Violation.TooFewShifts),
            ScheduleError(WeekendDay.Friday, Violation.OffQuota),
            ScheduleError(WeekendDay.Friday, Violation.MissingNote),
        ), draft.errors())
    }

    @Test fun nightBeforeBlocksMorningForEveryAdjacentDayPair() {
        for ((previous, next) in scheduleDays.zipWithNext()) {
            var draft = ScheduleDraft()
            if (previous is WeekendDay) draft = draft.setSpecialConditions(previous, true)
            if (next is WeekendDay) draft = draft.setSpecialConditions(next, true)
            draft = draft.setShift(previous, Shift.Night, true)

            assertTrue(draft.isMorningBlocked(next), "$previous -> $next")
            val attempted = draft.setShift(next, Shift.Morning, true)
            assertFalse(Shift.Morning in attempted[next].shifts, "$previous -> $next")

            val resting = draft.setOff(previous, true)
            assertFalse(resting.isMorningBlocked(next), "Off day should reset the block for $previous -> $next")
            assertTrue(Shift.Morning in resting.setShift(next, Shift.Morning, true)[next].shifts)
        }
    }

    @Test fun morningAfterNightSurfacesViolationWhenNightIsAddedSecond() {
        for ((previous, next) in scheduleDays.zipWithNext()) {
            var draft = ScheduleDraft()
            if (previous is WeekendDay) draft = draft.setSpecialConditions(previous, true)
            if (next is WeekendDay) draft = draft.setSpecialConditions(next, true)
            draft = draft.setShift(next, Shift.Morning, true)
            assertTrue(Shift.Morning in draft[next].shifts)

            draft = draft.setShift(previous, Shift.Night, true)
            assertTrue(
                draft.errors().any { it == ScheduleError(next, Violation.MorningAfterNight) },
                "$previous -> $next",
            )
            assertTrue(draft.setShift(next, Shift.Morning, false)[next].shifts.isEmpty())
        }
    }

    @Test fun staffPolicyOverrideChangesQuota() {
        val policy = StaffPolicyConfig().withStaffOffDayRule("staff-1", 4, 3)
        assertEquals(3, ScheduleDraft(target = 4, policy = policy, staffId = "staff-1").offQuota)
        assertEquals(2, ScheduleDraft(target = 4, policy = policy, staffId = "staff-2").offQuota)
    }
}
