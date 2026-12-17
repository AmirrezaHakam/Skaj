package org.example.project.domain.scheduling

import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertTrue
import org.example.project.domain.DaySelection
import org.example.project.domain.ScheduleDraft
import org.example.project.domain.Shift
import org.example.project.domain.Weekday
import org.example.project.domain.schedulingWeek

class RequestExporterMissingSubmissionsTest {
    private val week = schedulingWeek(0L)
    private val missing = BranchStaffProfile("missing", "سارا", StaffRole.Barista, 3)
    private val partial = BranchStaffProfile("partial", "بهار", StaffRole.Barista, 4)

    @Test
    fun exportsAWeekWithNoSubmissions() {
        val weeks = listOf(RequestWeek(week, emptyMap()))
        val start = week.startsAtMillis
        val csv = exportRequestsCsv(weeks, listOf(missing), setOf(missing.id), start, start)
        assertTrue(csv.removePrefix("\uFEFF").isNotBlank())
        assertTrue(requestExportFileName(weeks, start, start).isNotBlank())
    }

    @Test
    fun exportsAPartialDraftAlongsideAnUnsubmittedWorker() {
        val draft = ScheduleDraft(
            staffId = partial.id,
            selections = mapOf(Weekday.Saturday to DaySelection(setOf(Shift.Morning))),
        )
        val csv = exportRequestsCsv(
            weeks = listOf(RequestWeek(week, mapOf(partial.id to draft))),
            roster = listOf(missing, partial),
            staffIds = setOf(missing.id, partial.id),
            fromWeekStart = week.startsAtMillis,
            toWeekStart = week.startsAtMillis,
        )
        assertContains(csv, partial.displayName)
    }
}
