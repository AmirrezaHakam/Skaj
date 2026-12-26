package org.example.project.domain.scheduling

import org.example.project.domain.*

val RequestWeekOffsets = listOf(-2, -1, 0, 1)

data class RequestWeek(
    val week: SchedulingWeek,
    val submissions: Map<String, ScheduleDraft>,
)

object DemoBranchFixture {
    // Saturday 28 Azar 1405, 00:00 Tehran.
    const val liveWeekStart = 1_797_625_800_000L
    val holidays = setOf<ScheduleDay>(WeekendDay.Friday)
    val extraSalonDays = setOf<ScheduleDay>(WeekendDay.Friday)

    // Saturday through Friday. O = open, M = morning, N = night, - = rest.
    private val team = listOf(
        BranchStaffProfile("demo-manager-1", "مدیر نمونه", StaffRole.Manager, 5, canBakerOpen = false, canCashier = false, canFloor = false, defaultTargetShifts = 4) to null,
        BranchStaffProfile("assistant", "معاون نمونه", StaffRole.AssistantManager, 5, canBakerOpen = false, canCashier = false, canFloor = false, defaultTargetShifts = 4) to null,
        BranchStaffProfile("demo-staff-5", "باریستای نمونه ۱", StaffRole.Barista, 3, canBakerOpen = false, defaultTargetShifts = 5) to "O--OOOO",
        BranchStaffProfile("demo-staff-7", "باریستای نمونه ۲", StaffRole.Barista, 3, canBakerOpen = false, defaultTargetShifts = 6) to "OOOOOOO",
        BranchStaffProfile("demo-staff-1", "باریستای نمونه ۳", StaffRole.Barista, 3, canBakerOpen = true, defaultTargetShifts = 6) to "NOOOOOO",
        BranchStaffProfile("demo-staff-8", "باریستای نمونه ۴", StaffRole.Barista, 4, canBakerOpen = false, defaultTargetShifts = 5) to "-MNN-OO",
        BranchStaffProfile("demo-staff-9", "باریستای نمونه ۵", StaffRole.Barista, 3, canBakerOpen = false, defaultTargetShifts = 4) to "-OOO-OO",
        BranchStaffProfile("demo-staff-4", "سرپرست نمونه ۱", StaffRole.ShiftSupervisor, 5, canBakerOpen = false, defaultTargetShifts = 5) to "O-NOOON",
        BranchStaffProfile("lead-1", "باریستای نمونه ۶", StaffRole.Barista, 3, canBakerOpen = true, defaultTargetShifts = 6) to "OOOOOOO",
        BranchStaffProfile("demo-staff-2", "باریستای نمونه ۷", StaffRole.Barista, 3, canBakerOpen = false, defaultTargetShifts = 6) to "-OMOMOO",
        BranchStaffProfile("demo-staff-3", "باریستای نمونه ۸", StaffRole.Barista, 4, canBakerOpen = true, defaultTargetShifts = 5) to "OON-OOO",
        BranchStaffProfile("lead-2", "باریستای نمونه ۹", StaffRole.Barista, 3, canBakerOpen = false, defaultTargetShifts = 5) to "O-OOOOO",
        BranchStaffProfile("demo-staff-10", "باریستای نمونه ۱۰", StaffRole.Barista, 2, canBakerOpen = false, defaultTargetShifts = 4) to "MO-M-O-",
        BranchStaffProfile("demo-staff-11", "باریستای نمونه ۱۱", StaffRole.Barista, 4, canBakerOpen = false, defaultTargetShifts = 4) to "NOOOMOO",
        BranchStaffProfile("demo-staff-12", "سرپرست نمونه ۲", StaffRole.ShiftSupervisor, 5, canBakerOpen = true, defaultTargetShifts = 5) to "OOOOO-O",
        BranchStaffProfile("demo-staff-6", "باریستای نمونه ۱۲", StaffRole.Barista, 1, canBakerOpen = false, defaultTargetShifts = 5) to "-OOOO-O",
    )
    val roster = team.map { it.first }

    // Demo requests include warning cases that exercise the weekly review.
    val submissions = team.mapNotNull { (person, choices) ->
        if (choices == null) return@mapNotNull null
        val selections = scheduleDays.zip(choices.toList()).associate { (day, choice) ->
            val special = day is WeekendDay && choice != 'O'
            val shift = when (choice) {
                'M' -> Shift.Morning
                'N' -> Shift.Night
                'O' -> Shift.Open
                else -> null
            }
            day to DaySelection(
                shifts = setOfNotNull(shift),
                off = choice == '-',
                specialConditions = special,
                note = if (special) "درخواست ویژه آخر هفته" else "",
            )
        }
        val draft = ScheduleDraft(person.defaultTargetShifts, selections, staffId = person.id)
        val excess = draft.offDays.getOrNull(draft.offQuota)
        if (excess == null) draft else draft.setNote(excess, "تست: استراحت ثبت‌شده بیش از سهمیه مجاز")
    }

    /** Four deterministic weeks for the Requests tab; the current week reuses its live submissions. */
    fun requestWeeks(
        activeWeek: SchedulingWeek,
        activeSubmissions: Map<String, ScheduleDraft>,
    ): List<RequestWeek> {
        val now = activeWeek.locksAtMillis + 1
        return RequestWeekOffsets.map { offset ->
            if (offset == 0) {
                RequestWeek(activeWeek, activeSubmissions)
            } else {
                val week = activeWeek.shiftedByWeeks(offset, now)
                val count = when (offset) {
                    -2 -> 15
                    -1 -> 16
                    else -> 5
                }
                RequestWeek(week, seededSubmissions(roster.take(count), offset * 7))
            }
        }
    }

    private fun seededSubmissions(
        staff: List<BranchStaffProfile>,
        seed: Int,
    ): Map<String, ScheduleDraft> = staff.associate { person ->
        val index = roster.indexOf(person)
        val target = person.defaultTargetShifts
        val quota = StaffPolicyConfig().offDaysForTarget(target)
        val restStart = (index + seed).mod(Weekday.entries.size)
        val restDays = (0 until quota).map {
            Weekday.entries[(restStart + it * 2) % Weekday.entries.size]
        }.toSet()
        val activeDays = Weekday.entries.filter { it !in restDays }
        val midDay = activeDays[(index + seed).mod(activeDays.size)]
        var previousNight = false
        val selections = Weekday.entries.associateWith { day ->
            if (day in restDays) {
                previousNight = false
                DaySelection(off = true)
            } else {
                var shifts = when ((index + seed + day.ordinal).mod(3)) {
                    0, 1 -> setOf(Shift.Morning, Shift.Night)
                    else -> setOf(Shift.Open)
                }
                if (day == midDay) {
                    shifts = if (Shift.Open in shifts) setOf(Shift.Mid) else shifts + Shift.Mid
                }
                if (previousNight && Shift.Morning in shifts) {
                    shifts = if (day == midDay) setOf(Shift.Mid, Shift.Night) else setOf(Shift.Open)
                }
                previousNight = Shift.Night in shifts
                val note = if ((index + seed).mod(4) == 0 && day == Weekday.Tuesday) "هماهنگی مرخصی" else ""
                DaySelection(shifts = shifts, note = note)
            }
        }
        person.id to ScheduleDraft(
            target = target,
            selections = selections.entries.associate { (day, selection) -> day as ScheduleDay to selection },
            staffId = person.id,
        )
    }
}
