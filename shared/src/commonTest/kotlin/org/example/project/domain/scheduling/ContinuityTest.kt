package org.example.project.domain.scheduling

import kotlin.test.*
import org.example.project.domain.*

class ContinuityTest {
    private val week = schedulingWeek(0)
    private val saturday = Weekday.Saturday
    private val friday = WeekendDay.Friday
    private val worker = BranchStaffProfile("a", "نمونه", StaffRole.Barista, 4, canBakerOpen = true)
    private val open = ScheduleDraft().setShift(saturday, Shift.Open, true)

    private fun history(station: StationType): WeekContinuity {
        val prior = week.shiftedByWeeks(-1, 0)
        val days = scheduleDays.associateWith { day ->
            val slot = DayDemandTemplate.forDay(day).slots.first { it.station == station }
            DaySchedule(listOf(SlotAssignment(slot, if (day == saturday) null else worker.id)))
        }
        return WeekContinuity.from(BranchWeekSchedule(prior, days = days), version = 7)
    }

    private fun generate(context: WeekContinuity, lock: String? = null) =
        BranchScheduleSolver.generate(week, listOf(worker), mapOf(worker.id to open),
            lockedAssignments = if (lock == null) emptyMap() else mapOf(saturday to mapOf(lock to worker.id)),
            continuity = context)

    @Test fun fridaySalonBlocksAutomaticAndLockedMorningEvenWithOpenAvailability() {
        for (station in StationType.entries.filter { it.shift == Shift.Night }) {
            val context = history(station)
            assertEquals(7L, context.previousVersion)
            assertEquals(WorkTail(6, 6, 6), context.tails[worker.id])
            val schedule = generate(context)
            val morning = schedule.days.getValue(saturday).assignments.filter { it.slot.station.shift == Shift.Morning }
            assertTrue(morning.all { it.staffId == null })
            val error = assertFailsWith<IllegalArgumentException> { generate(context, "OpenBar-1") }
            assertContains(error.message.orEmpty(), "جمعه")
            for (slot in listOf("Middle-1", "CloseBar-1")) {
                val locked = generate(context, slot).days.getValue(saturday).assignments.single { it.locked }
                assertEquals(worker.id, locked.staffId)
            }
        }
        val blocked = open.copy(closedPreviousFriday = true)
        assertEquals(blocked, blocked.setShift(saturday, Shift.Morning, true))
        assertTrue(blocked.isMorningBlocked(saturday))
    }

    @Test fun midAndEmptyHistoryAllowOpeningAndNextSaturdayProtectsFriday() {
        val empty = WeekContinuity.from(null)
        assertEquals(WeekContinuity(), empty)
        for (context in listOf(empty, history(StationType.Middle))) {
            val schedule = generate(context, "OpenBar-1")
            assertEquals(worker.id, schedule.days.getValue(saturday).assignments.single { it.locked }.staffId)
            val before = WeekContinuity.from(null, schedule)
            assertNotNull(before.conflict(worker.id, friday, Shift.Night))
            assertNull(before.conflict(worker.id, friday, Shift.Mid))
        }
    }

    @Test fun missingHistoryAndReadFailureAreDifferentAcrossYearRollover() {
        val newYear = schedulingWeekStartingAt(1_774_038_600_000L, 0)
        val prior = newYear.shiftedByWeeks(-1, 0)
        assertEquals(1405, newYear.dates.getValue(saturday).year)
        assertEquals(1404, prior.dates.getValue(friday).year)
        assertEquals(newYear, prior.shiftedByWeeks(1, 0))
        assertTrue(WeekContinuity.from(null).available)
        assertFailsWith<IllegalArgumentException> { generate(WeekContinuity(available = false)) }
    }

    @Test fun equallyLoadedWorkersGetABreakAfterAStreak() {
        val second = worker.copy(id = "b")
        val roster = listOf(worker, second)
        val draft = ScheduleDraft().setShift(saturday, Shift.Morning, true)
        fun baker(context: WeekContinuity) = BranchScheduleSolver.generate(week, roster,
            roster.associate { it.id to draft }, continuity = context)
            .days.getValue(saturday).assignments.single { it.slot.station == StationType.BakerOpen }.staffId
        assertEquals("a", baker(WeekContinuity()))
        val prior = history(StationType.Middle)
        assertEquals("b", baker(prior.copy(tails = prior.tails + ("b" to WorkTail(6, 0, 0)))))
        assertEquals("b", baker(WeekContinuity(tails = mapOf("a" to WorkTail(5, 0, 0)))))
    }
}
