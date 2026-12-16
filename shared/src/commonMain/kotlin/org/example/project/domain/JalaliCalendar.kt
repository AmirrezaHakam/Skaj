package org.example.project.domain

private const val MinuteMillis = 60_000L
private const val HourMillis = 60 * MinuteMillis
private const val DayMillis = 24 * HourMillis
private const val TehranOffsetMillis = 3 * HourMillis + 30 * MinuteMillis

private val PersianMonths = listOf(
    "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
    "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند",
)

data class JalaliDate(val year: Int, val month: Int, val day: Int) {
    val label: String get() = "${day.persianDigits()} ${PersianMonths[month - 1]}"
}

data class SchedulingWeek(
    val startsAtMillis: Long,
    val locksAtMillis: Long,
    val dates: Map<ScheduleDay, JalaliDate>,
    val rangeLabel: String,
    val isLocked: Boolean,
    val statusLabel: String,
    val compactStatusLabel: String = statusLabel,
)

/** The Tehran Saturday–Friday cycle accepts submissions for the following Saturday. */
fun schedulingWeek(epochMillis: Long): SchedulingWeek {
    val localDay = epochMillis.floorDiv(DayMillis) +
        (epochMillis.mod(DayMillis) + TehranOffsetMillis) / DayMillis
    val daysSinceSaturday = (localDay + 5).mod(7)
    val nextSaturday = localDay - daysSinceSaturday + 7
    val startsAt = nextSaturday * DayMillis - TehranOffsetMillis
    return schedulingWeekStartingAt(startsAt, epochMillis)
}

/** Builds the Saturday–Friday week that starts at [startsAtMillis], using [nowMillis] for status. */
fun schedulingWeekStartingAt(startsAtMillis: Long, nowMillis: Long): SchedulingWeek {
    val saturdayEpochDay = (startsAtMillis + TehranOffsetMillis).floorDiv(DayMillis)
    // Thursday midnight is exclusive, so every millisecond of Wednesday is open.
    val locksAt = startsAtMillis - 2 * DayMillis
    val locked = nowMillis >= locksAt
    val dates = scheduleDays.mapIndexed { index, day -> day to jalaliFromEpochDay(saturdayEpochDay + index) }.toMap()
    val first = dates.getValue(Weekday.Saturday)
    val last = dates.getValue(WeekendDay.Friday)
    val range = when {
        first.year != last.year -> "${first.label} ${first.year.persianDigits()} تا ${last.label} ${last.year.persianDigits()}"
        first.month != last.month -> "${first.label} تا ${last.label}"
        else -> "${first.day.persianDigits()} تا ${last.label}"
    }
    val remaining = locksAt - nowMillis
    return SchedulingWeek(startsAtMillis, locksAt, dates, range, locked, deadlineLabel(remaining), deadlineLabel(remaining, compact = true))
}

/** Shifts a week by whole Saturday–Friday cycles and recalculates its deadline labels at [nowMillis]. */
fun SchedulingWeek.shiftedByWeeks(weeks: Int, nowMillis: Long): SchedulingWeek =
    schedulingWeekStartingAt(startsAtMillis + weeks * 7 * DayMillis, nowMillis)

private fun deadlineLabel(remaining: Long, compact: Boolean = false): String {
    if (remaining <= 0) return "مهلت ثبت به پایان رسید"
    val days = (remaining / DayMillis).toInt()
    val hours = (remaining % DayMillis / HourMillis).toInt()
    val minutes = (remaining / MinuteMillis).toInt()
    val duration = when {
        !compact && days > 0 && hours > 0 -> "${days.persianDigits()} روز و ${hours.persianDigits()} ساعت"
        days > 0 -> "${days.persianDigits()} روز"
        hours > 0 -> "${hours.persianDigits()} ساعت"
        minutes > 0 -> "${minutes.persianDigits()} دقیقه"
        else -> "کمتر از ۱ دقیقه"
    }
    return if (compact) "$duration مانده" else "$duration مانده تا چهارشنبه ۲۳:۵۹"
}

/** Converts a proleptic Gregorian date using Borkowski's Jalali leap-year table. */
fun gregorianToJalali(year: Int, month: Int, day: Int): JalaliDate {
    require(year in 560..3798 && month in 1..12 && day in 1..31)
    val epochDay = gregorianEpochDay(year, month, day)
    val nextMonth = if (month == 12) gregorianEpochDay(year + 1, 1, 1) else gregorianEpochDay(year, month + 1, 1)
    require(epochDay < nextMonth) { "Invalid Gregorian day for the given month" }
    return jalaliFromEpochDay(epochDay)
}

// Gregorian ordinal conversion uses March as the first month of each 400-year cycle.
private fun gregorianEpochDay(year: Int, month: Int, day: Int): Long {
    val marchYear = year - if (month <= 2) 1 else 0
    val cycle = marchYear.floorDiv(400)
    val yearInCycle = marchYear.mod(400)
    val marchMonth = month + if (month > 2) -3 else 9
    return cycle * 146097L + 365 * yearInCycle + yearInCycle / 4 - yearInCycle / 100 +
        (153 * marchMonth + 2) / 5 + day - 1 - 719468
}

private fun jalaliFromEpochDay(epochDay: Long): JalaliDate {
    require(epochDay >= gregorianEpochDay(560, 3, 1) && epochDay < gregorianEpochDay(3799, 1, 1))
    val marchDay = epochDay + 719468
    val dayInCycle = marchDay.mod(146097)
    val yearInCycle = (dayInCycle - dayInCycle / 1460 + dayInCycle / 36524 - dayInCycle / 146096) / 365
    var jalaliYear = (marchDay.floorDiv(146097L) * 400 + yearInCycle).toInt() - 621
    // Farvardin 1 and Gregorian March 1 can be separated by several weeks.
    if (epochDay < farvardinStart(jalaliYear)) jalaliYear--
    else if (jalaliYear < 3177 && epochDay >= farvardinStart(jalaliYear + 1)) jalaliYear++

    val dayOfYear = (epochDay - farvardinStart(jalaliYear)).toInt()
    return if (dayOfYear < 186) {
        JalaliDate(jalaliYear, 1 + dayOfYear / 31, 1 + dayOfYear % 31)
    } else {
        val remaining = dayOfYear - 186
        JalaliDate(jalaliYear, 7 + remaining / 30, 1 + remaining % 30)
    }
}

// Borkowski (1996), The Persian Calendar for 3000 Years.
private val LeapCycleStarts = intArrayOf(
    -61, 9, 38, 199, 426, 686, 756, 818, 1111, 1181, 1210, 1635, 2060,
    2097, 2192, 2262, 2324, 2394, 2456, 3178,
)

private fun farvardinStart(year: Int): Long {
    require(year in -61..3177)
    var jalaliLeaps = -14
    var cycleStart = LeapCycleStarts.first()
    var cycleLength = 0
    for (nextStart in LeapCycleStarts.drop(1)) {
        cycleLength = nextStart - cycleStart
        if (year < nextStart) break
        jalaliLeaps += cycleLength / 33 * 8 + cycleLength % 33 / 4
        cycleStart = nextStart
    }
    val yearsIntoCycle = year - cycleStart
    jalaliLeaps += yearsIntoCycle / 33 * 8 + (yearsIntoCycle % 33 + 3) / 4
    if (cycleLength % 33 == 4 && cycleLength - yearsIntoCycle == 4) jalaliLeaps++
    val gregorianYear = year + 621
    val gregorianLeaps = gregorianYear / 4 - (gregorianYear / 100 + 1) * 3 / 4 - 150
    return gregorianEpochDay(gregorianYear, 3, 20 + jalaliLeaps - gregorianLeaps)
}
