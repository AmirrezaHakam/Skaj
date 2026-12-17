package org.example.project.domain.scheduling

import org.example.project.domain.*

val RequestWeekOffsets = listOf(-2, -1, 0, 1)

data class RequestWeek(
    val week: SchedulingWeek,
    val submissions: Map<String, ScheduleDraft>,
)

object DemoBranchFixture {
    val roster = listOf(
        BranchStaffProfile("demo-manager-1", "نسرین یزدان پرست", StaffRole.Manager, 5, canBakerOpen = true),
        BranchStaffProfile("assistant", "صدرا طریقی", StaffRole.AssistantManager, 5, canBakerOpen = true),
        BranchStaffProfile("lead-1", "رها بیگدلی", StaffRole.ShiftSupervisor, 5),
        BranchStaffProfile("lead-2", "غزل دهقانی", StaffRole.ShiftSupervisor, 5, canBakerOpen = true),
        BranchStaffProfile("demo-staff-1", "معصومه ابادی", StaffRole.Barista, 4),
        BranchStaffProfile("demo-staff-2", "مهدی راهپیما", StaffRole.Barista, 4, canBakerOpen = true),
        BranchStaffProfile("demo-staff-3", "ماهان جانمحمدی", StaffRole.Barista, 4),
        BranchStaffProfile("demo-staff-4", "شایان جهان منش", StaffRole.Barista, 4),
        BranchStaffProfile("demo-staff-5", "فریبرز عشاقی", StaffRole.Barista, 4),
        BranchStaffProfile("demo-staff-6", "هستی جهانگیری", StaffRole.Barista, 3),
        BranchStaffProfile("demo-staff-7", "علی ابراهیمی", StaffRole.Barista, 4),
        BranchStaffProfile("demo-staff-8", "امیررضا حکم", StaffRole.Barista, 3),
        BranchStaffProfile("demo-staff-9", "پارمیدا جان‌فشان", StaffRole.Barista, 2),
        BranchStaffProfile("demo-staff-10", "سام ثابت", StaffRole.Barista, 1),
        BranchStaffProfile("demo-staff-11", "کیان سیادتی", StaffRole.Barista, 2),
        BranchStaffProfile("demo-staff-12", "علیرضا میرجمالی", StaffRole.Barista, 1),
    )

    // Two team members have yet to submit. Unrestricted weekends use the draft defaults.
    val submissions: List<ScheduleDraft> = roster.dropLast(2).mapIndexed { index, staff ->
        val availability = when (index % 3) {
            0, 1 -> setOf(Shift.Morning, Shift.Night)
            else -> setOf(Shift.Open)
        }
        val restDay = Weekday.entries[index % Weekday.entries.size]
        val midDay = Weekday.entries[(index + 1) % Weekday.entries.size]
        var previousNight = false
        ScheduleDraft(
            staffId = staff.id,
            target = staff.defaultTargetShifts,
            selections = Weekday.entries.associateWith { day ->
                if (day == restDay) {
                    previousNight = false
                    DaySelection(off = true)
                } else {
                    var shifts = when {
                        day == midDay && Shift.Open in availability -> setOf(Shift.Mid)
                        day == midDay -> availability + Shift.Mid
                        else -> availability
                    }
                    if (previousNight && Shift.Morning in shifts) {
                        shifts = if (day == midDay) setOf(Shift.Mid, Shift.Night) else setOf(Shift.Open)
                    }
                    previousNight = Shift.Night in shifts
                    DaySelection(shifts = shifts)
                }
            },
        )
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
