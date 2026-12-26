package org.example.project.domain.scheduling

import org.example.project.domain.*

data class WorkTail(val workedDays: Int, val consecutiveDays: Int, val consecutiveNights: Int)

/** Calculated only from occupied seats in adjacent publications. Zero denotes an empty baseline. */
data class WeekContinuity(
    val previousVersion: Long = 0,
    val tails: Map<String, WorkTail> = emptyMap(),
    val nextOpeners: Set<String> = emptySet(),
    val available: Boolean = true,
) {
    fun closedFriday(id: String) = (tails[id]?.consecutiveNights ?: 0) > 0

    fun conflict(id: String, day: ScheduleDay, shift: Shift): String? = when {
        !available -> "برنامهٔ هفته‌های مجاور در دسترس نیست. دوباره به‌روزرسانی کنید."
        day == Weekday.Saturday && shift == Shift.Morning && closedFriday(id) ->
            "به‌دلیل شیفت شب جمعهٔ قبل، صبح شنبه مجاز نیست."
        day == WeekendDay.Friday && shift == Shift.Night && id in nextOpeners ->
            "به‌دلیل شیفت صبح شنبهٔ بعد، شب جمعه مجاز نیست."
        else -> null
    }

    companion object {
        fun from(
            previous: BranchWeekSchedule?,
            next: BranchWeekSchedule? = null,
            version: Long = if (previous == null) 0 else 1,
        ): WeekContinuity {
            val shifts = scheduleDays.map { day ->
                previous?.days?.get(day)?.assignments.orEmpty().mapNotNull { seat ->
                    seat.staffId?.let { it to seat.slot.station.shift }
                }.toMap()
            }
            val tails = shifts.flatMap { it.keys }.distinct().associateWith { id ->
                WorkTail(shifts.count { id in it }, shifts.takeLastWhile { id in it }.size,
                    shifts.takeLastWhile { it[id] == Shift.Night }.size)
            }
            val openers = next?.days?.get(Weekday.Saturday)?.assignments.orEmpty()
                .filter { it.slot.station.shift == Shift.Morning }.mapNotNull { it.staffId }.toSet()
            return WeekContinuity(version, tails, openers)
        }
    }
}

internal fun BranchWeekSchedule.continuityNotes(person: BranchStaffProfile): List<String> = buildList {
    if (!continuity.available) return@buildList
    val id = person.id
    continuity.conflict(id, Weekday.Saturday, Shift.Morning)?.let { add(it) }
    continuity.conflict(id, WeekendDay.Friday, Shift.Night)?.let { add(it) }
    val tail = continuity.tails[id] ?: return@buildList
    val start = scheduleDays.takeWhile { (days[it]?.assignedShifts(id) ?: 0) > 0 }.size
    if (start > 0 && tail.consecutiveDays > 0) {
        add("${(start + tail.consecutiveDays).persianDigits()} روز کار متوالی از هفتهٔ قبل")
    }
}
