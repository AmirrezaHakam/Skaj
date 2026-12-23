package org.example.project.domain.scheduling

import org.example.project.domain.*

import kotlin.test.*

class ScheduleExportTest {
    private val roster = listOf(
        BranchStaffProfile("lead", "مریم", StaffRole.Manager, 5),
        BranchStaffProfile("four", "سارا", StaffRole.Barista, 4),
        BranchStaffProfile("a", "علی", StaffRole.Barista, 3, canBakerOpen = true),
        BranchStaffProfile("b", "بهار", StaffRole.Barista, 3),
        BranchStaffProfile("third", "نمونه", StaffRole.Barista, 3),
        BranchStaffProfile("unused", "کیان", StaffRole.Barista, 3),
    )
    private val schedule = BranchWeekSchedule(schedulingWeek(0L), days = scheduleDays.associateWith { day ->
        val assigned = when (day) {
            Weekday.Saturday, WeekendDay.Friday -> mapOf(
                "OpenSupervisor-1" to "lead", "OpenBar-1" to "four", "BakerOpen-1" to "a", "OpenBar-2" to "b")
            Weekday.Sunday -> mapOf("Middle-1" to "four")
            WeekendDay.Thursday -> mapOf("Middle-2" to "b")
            else -> emptyMap()
        } + if (day == WeekendDay.Friday) mapOf("MorningCashier-1" to "third") else emptyMap()
        DaySchedule(DayDemandTemplate.forDay(day).slots.map { SlotAssignment(it, assigned[it.id]) })
    })

    @Test
    fun summaryCountsVacanciesWarningsAndAllStaffIncludingZeroLoad() {
        val summary = SchedulePublishSummary(schedule, roster, mapOf("four" to ScheduleDraft(target = 6)))
        assertEquals(97, summary.totalSlots)
        assertEquals(11, summary.filledSlots)
        assertEquals(86, summary.unassignedCount)
        assertEquals(12, summary.understaffedBlocks.size)
        val (day, diagnostic) = summary.fallbackBlocks.single()
        assertEquals(WeekendDay.Friday, day)
        assertEquals(Shift.Morning, diagnostic.shift)
        assertEquals(roster, summary.staffLoadDeviation.map { it.staff })
        assertEquals(listOf(2, 3, 2, 3, 1, 0), summary.staffLoadDeviation.map { it.assignedShifts })
        assertEquals(listOf(4, 6, 5, 5, 5, 5), summary.staffLoadDeviation.map { it.targetShifts })
        assertEquals(-5, summary.staffLoadDeviation.last().deviation)
    }

    @Test
    fun csvUsesTheWeeklyStationOrderAndMatchesMiddleByTime() {
        val csv = formatAsCsv(schedule, roster)
        assertTrue(csv.startsWith('\uFEFF'))
        val rows = csv.drop(1).lines().map { it.split(',') }
        assertEquals(8, rows.size)
        assertTrue(rows.all { it.size == 19 })
        assertEquals(scheduleDays.map { it.label }, rows.drop(1).map { it.first() })
        assertEquals(listOf("مریم", "سارا", "علی", "بهار", "؟"), rows[1].subList(2, 7))
        assertEquals(listOf("—", "—", "سارا", "—"), rows[2].subList(7, 11))
        assertEquals(listOf("؟", "—", "بهار", "؟"), rows[6].subList(7, 11))
        assertEquals(listOf("؟", "—"), rows[1].takeLast(2))
        assertTrue("—" !in rows.last())
        assertEquals("سالن ۲", rows.first().last())
    }

    @Test
    fun csvEscapesNamesWithoutChangingTheNumberOfLines() {
        val csv = formatAsCsv(schedule, roster.map {
            if (it.id == "lead") it.copy(displayName = "مریم, \"الف\"\nب") else it
        })
        assertContains(csv, "\"مریم, \"\"الف\"\" ب\"")
        assertEquals(8, csv.lines().size)
    }

    @Test
    fun messageContainsAllDaysAndOnlyAssignedStaff() {
        val message = formatAsTelegramSummary(schedule, roster)
        scheduleDays.forEach { assertContains(message, "\n\n${it.label} ") }
        roster.dropLast(1).forEach { assertContains(message, it.displayName) }
        assertFalse(message.contains(roster.last().displayName))
        assertContains(message, "۱۰:۰۰–۱۸:۰۰ بهار")
    }
}
