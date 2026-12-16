package org.example.project.ui.staff

import org.example.project.domain.ScheduleDay
import org.example.project.domain.ScheduleDraft
import org.example.project.domain.Shift
import org.example.project.domain.WeekendDay
import org.example.project.domain.scheduleDays
import org.example.project.domain.staffShiftChoices

internal fun ScheduleDraft.isDefault(day: ScheduleDay) = day is WeekendDay && !this[day].specialConditions

// Count explicit availability choices. The target is a preference for assigned shifts.
internal fun ScheduleDraft.activeShifts(day: ScheduleDay): Set<Shift> =
    if (isDefault(day) || this[day].off) emptySet()
    else this[day].shifts.filterTo(linkedSetOf()) { it in staffShiftChoices }

internal val ScheduleDraft.selectedCount: Int
    get() = scheduleDays.sumOf { activeShifts(it).size }

internal const val TehranDeadline = "چهارشنبه \u2066۲۳:۵۹\u2069 تهران"
