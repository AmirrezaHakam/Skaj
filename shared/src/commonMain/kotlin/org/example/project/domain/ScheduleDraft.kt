package org.example.project.domain

val scheduleDays: List<ScheduleDay> = Weekday.entries + WeekendDay.entries
val shiftTargets = 4..6

data class DaySelection(
    val shifts: Set<Shift> = emptySet(),
    val off: Boolean = false,
    val note: String = "",
    val specialConditions: Boolean = false,
) {
    val hasEnoughShifts: Boolean get() = Shift.Open in shifts || shifts.size >= 2
}

enum class Violation { OffQuota, MissingNote, TooFewShifts }

data class ScheduleError(val day: ScheduleDay, val violation: Violation)

data class ScheduleDraft(
    val target: Int = 5,
    private val selections: Map<ScheduleDay, DaySelection> = emptyMap(),
) {
    init { require(target in shiftTargets) }

    operator fun get(day: ScheduleDay): DaySelection = selections[day] ?: DaySelection()

    private fun editable(day: ScheduleDay) = day is Weekday || this[day].specialConditions

    val offQuota: Int get() = scheduleDays.size - target
    val offDays: List<ScheduleDay> get() = scheduleDays.filter { editable(it) && this[it].off }

    private fun change(day: ScheduleDay, transform: (DaySelection) -> DaySelection) =
        copy(selections = selections + (day to transform(this[day])))

    fun setOff(day: ScheduleDay, off: Boolean) =
        if (editable(day)) change(day) { it.copy(off = off) } else this

    fun setShift(day: ScheduleDay, shift: Shift, selected: Boolean): ScheduleDraft {
        if (!editable(day) || this[day].off) return this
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
            if (!selection.off && !selection.hasEnoughShifts) add(ScheduleError(day, Violation.TooFewShifts))
        }
    }
}
