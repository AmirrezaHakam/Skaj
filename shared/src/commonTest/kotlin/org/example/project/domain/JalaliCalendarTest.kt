package org.example.project.domain

import kotlin.test.*
import kotlin.time.Instant

class JalaliCalendarTest {
    @Test fun gregorianReferencesIncludeLeapDaysAndMonthTransitions() {
        assertEquals(JalaliDate(1348, 10, 11), gregorianToJalali(1970, 1, 1))
        assertEquals(JalaliDate(1395, 1, 23), gregorianToJalali(2016, 4, 11))
        assertEquals(JalaliDate(1402, 12, 10), gregorianToJalali(2024, 2, 29))
        assertFailsWith<IllegalArgumentException> { gregorianToJalali(2023, 2, 29) }
        assertEquals(JalaliDate(1402, 12, 29), gregorianToJalali(2024, 3, 19))
        assertEquals(JalaliDate(1403, 1, 1), gregorianToJalali(2024, 3, 20))
        assertEquals(JalaliDate(1403, 6, 31), gregorianToJalali(2024, 9, 21))
        assertEquals(JalaliDate(1403, 7, 1), gregorianToJalali(2024, 9, 22))
        assertEquals(JalaliDate(1403, 12, 30), gregorianToJalali(2025, 3, 20))
        assertEquals(JalaliDate(1404, 1, 1), gregorianToJalali(2025, 3, 21))
    }

    @Test fun cutoffIsExactlyThursdayMidnightAtFixedTehranOffset() {
        val lastSecond = week("2026-12-09T20:29:59Z")
        val lastMillisecond = week("2026-12-09T20:29:59.999Z")
        val midnight = week("2026-12-09T20:30:00Z")
        assertFalse(lastSecond.isLocked)
        assertFalse(lastMillisecond.isLocked)
        assertEquals("کمتر از ۱ دقیقه مانده تا چهارشنبه ۲۳:۵۹", lastSecond.statusLabel)
        assertTrue(midnight.isLocked)
        assertEquals("مهلت ثبت به پایان رسید", midnight.statusLabel)
        assertEquals(epoch("2026-12-09T20:30:00Z"), midnight.locksAtMillis)
        assertEquals(lastSecond.dates, midnight.dates)

        // The fixed offset also applies in summer, independent of historical daylight saving.
        assertFalse(week("2026-07-08T20:29:59Z").isLocked)
        assertTrue(week("2026-07-08T20:30:00Z").isLocked)
    }

    @Test fun generatesSevenOrderedDaysAndCountsDownToWednesday() {
        val upcoming = week("2026-12-07T16:00:00Z")
        assertEquals("۲ روز و ۴ ساعت مانده تا چهارشنبه ۲۳:۵۹", upcoming.statusLabel)
        assertEquals("۲۱ تا ۲۷ آذر", upcoming.rangeLabel)
        assertEquals(epoch("2026-12-11T20:30:00Z"), upcoming.startsAtMillis)
        assertEquals(scheduleDays, upcoming.dates.keys.toList())
        assertEquals(
            listOf("۲۱ آذر", "۲۲ آذر", "۲۳ آذر", "۲۴ آذر", "۲۵ آذر", "۲۶ آذر", "۲۷ آذر"),
            upcoming.dates.values.map { it.label },
        )
    }

    @Test fun fridayStaysLockedUntilTheNewSubmissionCycleWithCrossMonthDates() {
        val friday = week("2026-12-11T20:29:59.999Z")
        val saturday = week("2026-12-11T20:30:00Z")
        assertTrue(friday.isLocked)
        assertFalse(saturday.isLocked)
        assertEquals("۲۱ تا ۲۷ آذر", friday.rangeLabel)
        assertEquals("۲۸ آذر تا ۴ دی", saturday.rangeLabel)
        assertEquals("۱ دی", saturday.dates.getValue(Weekday.Tuesday).label)
        assertEquals("۵ روز مانده تا چهارشنبه ۲۳:۵۹", saturday.statusLabel)
    }

    @Test fun rangeAcrossNowruzShowsBothYears() {
        val upcoming = week("2024-03-11T12:00:00Z")
        assertEquals("۲۶ اسفند ۱۴۰۲ تا ۳ فروردین ۱۴۰۳", upcoming.rangeLabel)
        assertEquals(JalaliDate(1403, 1, 1), upcoming.dates.getValue(Weekday.Wednesday))
    }

    @Test fun weekStartingAtPreservesDatesAndShiftingRecalculatesStatus() {
        val now = epoch("2026-12-07T16:00:00Z")
        val upcoming = schedulingWeekStartingAt(epoch("2026-12-11T20:30:00Z"), now)
        assertEquals(upcoming, week("2026-12-07T16:00:00Z"))
        val next = upcoming.shiftedByWeeks(1, now)
        assertEquals(upcoming.startsAtMillis + 7 * 24 * 60 * 60 * 1000L, next.startsAtMillis)
        assertEquals("۲۸ آذر تا ۴ دی", next.rangeLabel)
        assertEquals(epoch("2026-12-16T20:30:00Z"), next.locksAtMillis)
        assertFalse(next.isLocked)
        assertEquals("۹ روز و ۴ ساعت مانده تا چهارشنبه ۲۳:۵۹", next.statusLabel)
        val previous = next.shiftedByWeeks(-2, now)
        assertEquals("۱۴ تا ۲۰ آذر", previous.rangeLabel)
        assertTrue(previous.isLocked)
        assertEquals("مهلت ثبت به پایان رسید", previous.statusLabel)
    }

    private fun week(utc: String) = schedulingWeek(epoch(utc))
    private fun epoch(utc: String) = Instant.parse(utc).toEpochMilliseconds()
}
