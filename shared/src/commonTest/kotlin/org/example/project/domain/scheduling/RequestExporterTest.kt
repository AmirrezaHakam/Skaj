package org.example.project.domain.scheduling

import org.example.project.domain.*
import kotlin.test.*

class RequestExporterTest {
    private val week = schedulingWeekStartingAt(0L, 0L)
    private val expectedHeaders = listOf(
        "هفته", "نام پرسنل", "نقش", "ستاره", "هدف شیفت",
        "شنبه", "یکشنبه", "دوشنبه", "سه‌شنبه", "چهارشنبه", "پنجشنبه", "جمعه",
        "تعداد استراحت", "یادداشت‌ها",
    )

    @Test
    fun exportsBomHeadersSubmittedChoicesDefaultsAndUnsubmittedRows() {
        val roster = listOf(
            BranchStaffProfile("bar", "سارا", StaffRole.Barista, 4),
            BranchStaffProfile("pending", "علی", StaffRole.Barista, 3),
        )
        val draft = ScheduleDraft(
            staffId = "bar",
            target = 5,
            selections = mapOf(
                Weekday.Saturday to DaySelection(shifts = setOf(Shift.Morning, Shift.Night)),
                Weekday.Sunday to DaySelection(
                    shifts = setOf(Shift.Night),
                    note = "تعطیل, \"ویژه\"\nساعت ۱۰",
                ),
                Weekday.Monday to DaySelection(off = true),
            ),
        )
        val requestWeek = RequestWeek(week, mapOf("bar" to draft))
        val csv = exportRequestsCsv(
            weeks = listOf(requestWeek),
            roster = roster,
            staffIds = setOf("bar", "pending"),
            fromWeekStart = week.startsAtMillis,
            toWeekStart = week.startsAtMillis,
        )
        assertTrue(csv.startsWith('\uFEFF'))
        val lines = csv.drop(1).split("\r\n")
        assertEquals(3, lines.size)
        assertEquals(expectedHeaders.joinToString(","), lines[0])
        val quotedNote = "\"${Weekday.Sunday.label}: تعطیل, \"\"ویژه\"\" ساعت ۱۰\""
        val expectedBarRow = listOf(
            week.rangeLabel, "سارا", StaffRole.Barista.label, "۴★", "۵ شیفت",
            "صبح، شب", "شب", "استراحت", "—", "—", "پیش‌فرض: آزاد", "پیش‌فرض: آزاد", "۱ روز", quotedNote,
        ).joinToString(",")
        val expectedPendingRow = (
            listOf(week.rangeLabel, "علی", StaffRole.Barista.label, "۳★", "—") +
                List(7) { "ثبت نشده" } +
                listOf("—", "—")
            ).joinToString(",")
        assertEquals(listOf(expectedBarRow, expectedPendingRow), lines.drop(1))
    }

    @Test
    fun ordersSelectedWeeksThenRosterAndLimitsToRequestedStaff() {
        val roster = listOf(
            BranchStaffProfile("lead", "مریم", StaffRole.Manager, 5),
            BranchStaffProfile("bar", "سارا", StaffRole.Barista, 4),
            BranchStaffProfile("outside", "زهرا", StaffRole.Barista, 3),
        )
        val now = week.locksAtMillis + 1
        val old = week.shiftedByWeeks(-1, now)
        val future = week.shiftedByWeeks(1, now)
        val oldWeek = RequestWeek(old, mapOf("bar" to ScheduleDraft(staffId = "bar")))
        val futureWeek = RequestWeek(future, mapOf("lead" to ScheduleDraft(staffId = "lead")))
        val csv = exportRequestsCsv(
            weeks = listOf(futureWeek, oldWeek),
            roster = roster,
            staffIds = setOf("lead", "bar"),
            fromWeekStart = old.startsAtMillis,
            toWeekStart = future.startsAtMillis,
        )
        val rows = csv.drop(1).split("\r\n").drop(1)
        assertEquals(4, rows.size)
        val pendingLeadOld = (
            listOf(old.rangeLabel, "مریم", StaffRole.Manager.label, "۵★", "—") +
                List(7) { "ثبت نشده" } +
                listOf("—", "—")
            ).joinToString(",")
        assertEquals(pendingLeadOld, rows[0])
        assertTrue(rows[1].startsWith("${old.rangeLabel},سارا,${StaffRole.Barista.label},"))
        assertTrue(rows[2].startsWith("${future.rangeLabel},مریم,${StaffRole.Manager.label},"))
        val pendingBarFuture = (
            listOf(future.rangeLabel, "سارا", StaffRole.Barista.label, "۴★", "—") +
                List(7) { "ثبت نشده" } +
                listOf("—", "—")
            ).joinToString(",")
        assertEquals(pendingBarFuture, rows[3])

        val onlyBar = exportRequestsCsv(
            weeks = listOf(futureWeek, oldWeek),
            roster = roster,
            staffIds = setOf("bar"),
            fromWeekStart = old.startsAtMillis,
            toWeekStart = future.startsAtMillis,
        )
        assertFalse("مریم" in onlyBar)
        assertTrue(onlyBar.contains("سارا"))
    }

    @Test
    fun filenameCoversSelectedRangeAndFallsBackWhenEmpty() {
        val now = week.locksAtMillis + 1
        val old = week.shiftedByWeeks(-1, now)
        val future = week.shiftedByWeeks(1, now)
        val name = requestExportFileName(
            weeks = listOf(RequestWeek(future, emptyMap()), RequestWeek(old, emptyMap())),
            fromWeekStart = old.startsAtMillis,
            toWeekStart = future.startsAtMillis,
        )
        assertTrue(name.startsWith("skaj-requests-"))
        assertTrue("_to_" in name)
        assertTrue(name.endsWith(".csv"))
        assertEquals(
            "skaj-requests.csv",
            requestExportFileName(emptyList(), old.startsAtMillis, future.startsAtMillis),
        )
        val emptySelection = exportRequestsCsv(
            weeks = emptyList(),
            roster = emptyList(),
            staffIds = setOf("bar"),
            fromWeekStart = old.startsAtMillis,
            toWeekStart = future.startsAtMillis,
        )
        assertEquals("\uFEFF" + expectedHeaders.joinToString(","), emptySelection)
    }
}
