package org.example.project.domain.scheduling

import org.example.project.domain.*

internal enum class Match(val points: Int) { Specific(50), Open(15), Unavailable(0) }

internal fun BranchStaffProfile.target(draft: ScheduleDraft?): Int =
    if (role.hasFixedFourShiftCap) 4 else draft?.target ?: defaultTargetShifts

internal fun BranchStaffProfile.match(draft: ScheduleDraft?, day: ScheduleDay, shift: Shift): Match {
    if (draft == null) return if (role.isLeadership) Match.Open else Match.Unavailable
    val selection = draft[day]
    return when {
        selection.off -> Match.Unavailable
        day is WeekendDay && !selection.specialConditions -> Match.Open
        shift in selection.shifts -> Match.Specific
        Shift.Open in selection.shifts -> Match.Open
        shift == Shift.Mid && (Shift.Morning in selection.shifts || Shift.Night in selection.shifts) -> Match.Specific
        else -> Match.Unavailable
    }
}

/** Quota is deliberately separate: hard for generation, a warning for manual edits. */
internal inline fun BranchStaffProfile.conflict(
    draft: ScheduleDraft?,
    day: ScheduleDay,
    station: StationType,
    working: (ScheduleDay) -> Shift?,
): String? {
    val index = scheduleDays.indexOf(day)
    return when {
        station.isSupervisor && !role.isLeadership -> "این جایگاه به سرپرست نیاز دارد."
        station == StationType.BakerOpen && !canBakerOpen -> "مهارت بیکر-اوپن ندارد."
        (station == StationType.MorningCashier || station == StationType.NightCashier) && !canCashier ->
            "مجوز صندوق ندارد."
        station == StationType.Salon && !canFloor -> "مجوز سالن ندارد."
        draft == null && !role.isLeadership -> "درخواست هفتگی ثبت نشده است."
        draft?.get(day)?.off == true -> "برای این روز استراحت ثبت کرده است."
        station.shift == Shift.Morning && index > 0 && working(scheduleDays[index - 1]) == Shift.Night ->
            "شب قبل شیفت دارد و نمی‌تواند صبح کار کند."
        station.shift == Shift.Night && index < scheduleDays.lastIndex && working(scheduleDays[index + 1]) == Shift.Morning ->
            "صبح روز بعد شیفت دارد و نمی‌تواند شب کار کند."
        working(day) != null -> "در این روز شیفت دیگری دارد."
        match(draft, day, station.shift) == Match.Unavailable -> "این شیفت در درخواست ثبت‌شده نیست."
        else -> null
    }
}
