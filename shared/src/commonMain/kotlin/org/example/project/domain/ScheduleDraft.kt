package org.example.project.domain

val scheduleDays: List<ScheduleDay> = Weekday.entries + WeekendDay.entries
val shiftTargets = 4..6
internal const val REQUIRED_SHIFTS_PER_DAY = 1

data class DaySelection(
    val shifts: Set<Shift> = emptySet(),
    val off: Boolean = false,
    val note: String = "",
    val specialConditions: Boolean = false,
) {
    internal val shiftRequirementProgress: Int
        get() = if (Shift.Open in shifts) REQUIRED_SHIFTS_PER_DAY else shifts.size.coerceAtMost(REQUIRED_SHIFTS_PER_DAY)

    val hasEnoughShifts: Boolean get() = shiftRequirementProgress == REQUIRED_SHIFTS_PER_DAY
}

enum class Violation { OffQuota, MissingNote, MorningAfterNight, TooFewShifts, MissingMidShift }

data class ScheduleError(val day: ScheduleDay, val violation: Violation)

data class ScheduleDraft(
    val target: Int = 5,
    internal val selections: Map<ScheduleDay, DaySelection> = emptyMap(),
    val policy: StaffPolicyConfig = StaffPolicyConfig(),
    val staffId: String? = null,
    val closedPreviousFriday: Boolean = false,
) {
    init { require(target in shiftTargets) }

    operator fun get(day: ScheduleDay): DaySelection = selections[day] ?: DaySelection()

    private fun editable(day: ScheduleDay) = day is Weekday || this[day].specialConditions

    val offQuota: Int get() = policy.offDaysForTarget(target, staffId)
    val offDays: List<ScheduleDay> get() = scheduleDays.filter { editable(it) && this[it].off }

    private fun change(day: ScheduleDay, transform: (DaySelection) -> DaySelection) =
        copy(selections = selections + (day to transform(this[day])))

    private fun previousDay(day: ScheduleDay): ScheduleDay? {
        val index = scheduleDays.indexOf(day)
        return if (index <= 0) null else scheduleDays[index - 1]
    }

    /** True when the immediately preceding day already has a Night shift. */
    fun isMorningBlocked(day: ScheduleDay): Boolean {
        if (day == Weekday.Saturday) return closedPreviousFriday
        val previous = previousDay(day) ?: return false
        val selection = this[previous]
        return editable(previous) && !selection.off && Shift.Night in selection.shifts
    }

    fun setOff(day: ScheduleDay, off: Boolean) =
        if (editable(day)) change(day) { it.copy(off = off) } else this

    fun setShift(day: ScheduleDay, shift: Shift, selected: Boolean): ScheduleDraft {
        if (!editable(day) || this[day].off) return this
        if (selected && shift == Shift.Morning && isMorningBlocked(day)) return this
        return change(day) { selection ->
            val shifts = when {
                !selected -> selection.shifts - shift
                shift == Shift.Open -> setOf(Shift.Open)
                else -> selection.shifts - Shift.Open + shift
            }
            selection.copy(shifts = shifts)
        }
    }

    fun setNote(day: ScheduleDay, note: String) =
        if (editable(day)) change(day) { it.copy(note = note) } else this

    fun setSpecialConditions(day: WeekendDay, enabled: Boolean) =
        change(day) { it.copy(specialConditions = enabled) }

    fun errors(): List<ScheduleError> = buildList {
        val excessDays = offDays.drop(offQuota)
        for (day in scheduleDays) {
            if (!editable(day)) continue
            val selection = this@ScheduleDraft[day]
            if (day in excessDays) add(ScheduleError(day, Violation.OffQuota))
            if (day is WeekendDay && selection.note.isBlank()) add(ScheduleError(day, Violation.MissingNote))
            if (!selection.off && isMorningBlocked(day) && Shift.Morning in selection.shifts) {
                add(ScheduleError(day, Violation.MorningAfterNight))
            }
            if (!selection.off && !selection.hasEnoughShifts) add(ScheduleError(day, Violation.TooFewShifts))
        }
        val hasMidShift = scheduleDays.any { day ->
            editable(day) && !this@ScheduleDraft[day].off && Shift.Mid in this@ScheduleDraft[day].shifts
        }
        if (!hasMidShift) {
            val anchorDay = scheduleDays.firstOrNull { editable(it) && !this@ScheduleDraft[it].off } ?: Weekday.Saturday
            add(ScheduleError(anchorDay, Violation.MissingMidShift))
        }
    }
}
