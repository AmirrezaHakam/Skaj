package org.example.project.domain.scheduling

import org.example.project.domain.*

internal enum class Match(val points: Int) { Specific(50), Open(15), Unavailable(0) }

internal fun BranchStaffProfile.target(draft: ScheduleDraft?): Int =
    if (role.hasFixedFourShiftCap) 4 else draft?.target ?: defaultTargetShifts

internal fun DaySelection.isDefaultWeekend(day: ScheduleDay) = day is WeekendDay && !specialConditions

internal fun BranchStaffProfile.match(draft: ScheduleDraft?, day: ScheduleDay, shift: Shift): Match {
    if (draft == null) return if (role.isLeadership) Match.Open else Match.Unavailable
    val selection = draft[day]
    return when {
        selection.isDefaultWeekend(day) -> Match.Open
        selection.off -> Match.Unavailable
        shift in selection.shifts -> Match.Specific
        Shift.Open in selection.shifts -> Match.Open
        else -> Match.Unavailable
    }
}

internal fun StaffRole.forbidsStation(station: StationType): Boolean =
    hasFixedFourShiftCap && (station == StationType.Salon ||
        station == StationType.MorningCashier || station == StationType.NightCashier)

internal fun BranchStaffProfile.stationConflict(station: StationType): String? =
    when {
        role.forbidsStation(station) -> "مدیر و دستیار مدیر نمی‌توانند در سالن یا صندوق کار کنند."
        station.isSupervisor && !role.isLeadership -> "این جایگاه به سرپرست نیاز دارد."
        station == StationType.BakerOpen && !canBakerOpen -> "مهارت بیکر-اوپن ندارد."
        (station == StationType.MorningCashier || station == StationType.NightCashier) && !canCashier ->
            "مجوز صندوق ندارد."
        station == StationType.Salon && !canFloor -> "مجوز سالن ندارد."
        else -> null
    }

internal inline fun shiftConflict(
    day: ScheduleDay,
    shift: Shift,
    alreadyWorking: Boolean,
    boundaryConflict: String? = null,
    works: (ScheduleDay, Shift) -> Boolean,
): String? {
    val index = scheduleDays.indexOf(day)
    return when {
        boundaryConflict != null -> boundaryConflict
        shift == Shift.Morning && index > 0 && works(scheduleDays[index - 1], Shift.Night) ->
            "شب قبل شیفت دارد و نمی‌تواند صبح کار کند."
        shift == Shift.Night && index < scheduleDays.lastIndex && works(scheduleDays[index + 1], Shift.Morning) ->
            "صبح روز بعد شیفت دارد و نمی‌تواند شب کار کند."
        alreadyWorking -> "در این روز شیفت دیگری دارد."
        else -> null
    }
}

/** Generation and publication enforce the quota separately. Manual edits can override availability. */
internal inline fun BranchStaffProfile.conflict(
    draft: ScheduleDraft?,
    day: ScheduleDay,
    station: StationType,
    continuity: WeekContinuity = WeekContinuity(),
    working: (ScheduleDay) -> Shift?,
): String? {
    stationConflict(station)?.let { return it }
    if (draft == null && !role.isLeadership) return "درخواست هفتگی ثبت نشده است."
    val selection = draft?.get(day)
    if (selection != null && !selection.isDefaultWeekend(day) && selection.off) {
        return "برای این روز استراحت ثبت کرده است."
    }
    shiftConflict(day, station.shift, working(day) != null, continuity.conflict(id, day, station.shift)) { date, shift ->
        working(date) == shift
    }
        ?.let { return it }
    return if (match(draft, day, station.shift) == Match.Unavailable) "این شیفت در درخواست ثبت‌شده نیست." else null
}
