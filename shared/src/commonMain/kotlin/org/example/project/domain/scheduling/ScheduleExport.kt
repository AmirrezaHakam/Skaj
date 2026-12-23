package org.example.project.domain.scheduling

import org.example.project.domain.*

// A middle slot's ordinal changes by day. Its time identifies the weekly column.
internal val weeklyColumns = DayDemandTemplate.fridayOrHoliday().slots.toMutableList().apply {
    // The branch sheet places the baker between the two opening bar stations.
    add(2, removeAt(indexOfFirst { it.station == StationType.BakerOpen }))
}.toList()

internal fun DaySchedule.slotFor(column: StationSlot) = assignments.firstOrNull {
    if (column.station == StationType.Middle) it.slot.station == column.station && it.slot.timeLabel == column.timeLabel
    else it.slot.id == column.id
}

internal fun StationSlot.stationLabel() = when (station) {
    StationType.OpenBar, StationType.CloseBar, StationType.Salon -> "${station.label} ${index.persianDigits()}"
    else -> station.label
}

data class StaffLoadSummary(
    val staff: BranchStaffProfile,
    val assignedShifts: Int,
    val targetShifts: Int,
) {
    val deviation: Int get() = assignedShifts - targetShifts
}

data class ScheduleConflict(
    val day: ScheduleDay,
    val slot: StationSlot,
    val staffName: String,
    val reason: String,
)

/** Check both sides of overlaps, and flag only the assignments beyond each weekly limit. */
internal fun BranchWeekSchedule.hardConflicts(
    roster: List<BranchStaffProfile>,
    submissions: Map<String, ScheduleDraft>,
): List<ScheduleConflict> = buildList {
    val profiles = roster.associateBy { it.id }
    val assignments = days.mapValues { (_, day) -> day.assignments.groupBy { it.staffId } }
    val counts = mutableMapOf<String, Int>()
    for (day in scheduleDays) {
        for (entry in days[day]?.assignments.orEmpty()) {
            val id = entry.staffId ?: continue
            val person = profiles[id]
            val count = counts.getOrElse(id) { 0 } + 1
            counts[id] = count
            val station = entry.slot.station
            val duplicate = assignments[day]?.get(id).orEmpty().size > 1
            val reason = if (person == null) {
                "این فرد در فهرست پرسنل نیست."
            } else {
                person.stationConflict(station)
                    ?: shiftConflict(day, station.shift, duplicate, continuity.conflict(id, day, station.shift)) { date, shift ->
                        assignments[date]?.get(id).orEmpty().any { it.slot.station.shift == shift }
                    }
                    ?: if (count > person.target(submissions[id])) "از سقف شیفت هفتگی عبور کرده است." else null
            }
            if (reason != null) add(ScheduleConflict(day, entry.slot, person?.displayName ?: id, reason))
        }
    }
}

class SchedulePublishSummary(
    schedule: BranchWeekSchedule,
    roster: List<BranchStaffProfile>,
    submissions: Map<String, ScheduleDraft> = emptyMap(),
) {
    val totalSlots = schedule.days.values.sumOf { it.assignments.size }
    val unassignedCount = schedule.unassignedCount
    val filledSlots = totalSlots - unassignedCount
    val hardConflicts = schedule.hardConflicts(roster, submissions)
    private val blocks = scheduleDays.flatMap { day ->
        listOf(Shift.Morning, Shift.Night).map { shift ->
            day to evaluateShiftBlock(shift, day is WeekendDay || day in schedule.holidays,
                schedule.days[day]?.assignments.orEmpty(), roster)
        }
    }
    val understaffedBlocks = blocks.filter { it.second.status == ShiftStrengthStatus.Understaffed }
    val fallbackBlocks = blocks.filter { it.second.status == ShiftStrengthStatus.FallbackWarning }
    val staffLoadDeviation = roster.map {
        StaffLoadSummary(it, schedule.assignedShifts(it.id), it.target(submissions[it.id]))
    }
}

private fun csvRow(fields: List<String>) = fields.joinToString(",") { field ->
    val value = field.replace('\n', ' ').replace('\r', ' ')
    if (',' in value || '"' in value) "\"${value.replace("\"", "\"\"")}\"" else value
}

fun formatAsCsv(schedule: BranchWeekSchedule, roster: List<BranchStaffProfile>): String {
    val names = roster.associate { it.id to it.displayName }
    val headers = weeklyColumns.map {
        if (it.station == StationType.Middle) "میانی ${it.timeLabel}" else it.stationLabel()
    }
    return buildString {
        append('\uFEFF')
        append(csvRow(listOf("روز", "تاریخ") + headers))
        for (day in scheduleDays) {
            val row = weeklyColumns.map { column ->
                val assignment = schedule.days[day]?.slotFor(column)
                if (assignment == null) "—" else names[assignment.staffId] ?: "؟"
            }
            append("\r\n")
            append(csvRow(listOf(day.label, schedule.week.dates.getValue(day).label) + row))
        }
    }
}

fun formatAsTelegramSummary(schedule: BranchWeekSchedule, roster: List<BranchStaffProfile>): String {
    val names = roster.associate { it.id to it.displayName }
    return buildString {
        append("برنامه شیفت‌ها · ${schedule.week.rangeLabel}")
        for (day in scheduleDays) {
            append("\n\n${day.label} ${schedule.week.dates.getValue(day).label}")
            if (day in schedule.holidays) append(" · تعطیل رسمی")
            val entries = schedule.days[day]?.assignments.orEmpty()
            for ((shift, block) in entries.groupBy { it.slot.station.shift }) {
                append("\n${shift.label} | ")
                append(block.groupBy { it.slot.station }.entries.joinToString(" · ") { (station, slots) ->
                    val label = when (station) {
                        StationType.OpenSupervisor, StationType.CloseSupervisor -> "سرپرست"
                        StationType.OpenBar, StationType.CloseBar -> "بار"
                        StationType.MorningCashier, StationType.NightCashier -> "صندوق"
                        StationType.Middle -> ""
                        else -> station.label
                    }
                    val staff = slots.joinToString("، ") {
                        val name = names[it.staffId] ?: "؟"
                        if (shift == Shift.Mid) "${it.slot.timeLabel} $name" else name
                    }
                    if (label.isEmpty()) staff else "$label $staff"
                })
            }
        }
    }
}
