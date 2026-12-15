package org.example.project.domain.scheduling

import org.example.project.domain.DaySelection
import org.example.project.domain.ScheduleDraft
import org.example.project.domain.Shift
import org.example.project.domain.Weekday

object DemoBranchFixture {
    val roster = listOf(
        BranchStaffProfile("demo-manager-1", "امیرحسین رضایی", StaffRole.Manager, 5),
        BranchStaffProfile("assistant", "مریم کاظمی", StaffRole.AssistantManager, 5),
        BranchStaffProfile("lead-1", "نیما کریمی", StaffRole.ShiftSupervisor, 5),
        BranchStaffProfile("lead-2", "مهسا احمدی", StaffRole.ShiftSupervisor, 5),
        BranchStaffProfile("demo-staff-1", "سارا محمدی", StaffRole.Barista, 4, canBakerOpen = true),
        BranchStaffProfile("demo-staff-2", "پارسا نادری", StaffRole.Barista, 3),
        BranchStaffProfile("demo-staff-3", "الهام مرادی", StaffRole.Barista, 4),
        BranchStaffProfile("demo-staff-4", "علی موسوی", StaffRole.Barista, 3, canBakerOpen = true),
        BranchStaffProfile("demo-staff-5", "بهار شریفی", StaffRole.Barista, 4),
        BranchStaffProfile("demo-staff-6", "آرمان صادقی", StaffRole.Barista, 3),
        BranchStaffProfile("demo-staff-7", "نازنین حسینی", StaffRole.Barista, 4, canBakerOpen = true),
        BranchStaffProfile("demo-staff-8", "رامین امینی", StaffRole.Barista, 3),
        BranchStaffProfile("demo-staff-9", "نرگس جعفری", StaffRole.Barista, 4),
        BranchStaffProfile("demo-staff-10", "سامان اکبری", StaffRole.Barista, 3, canBakerOpen = true),
        BranchStaffProfile("demo-staff-11", "لیلا زمانی", StaffRole.Barista, 4),
        BranchStaffProfile("demo-staff-12", "کیان صالحی", StaffRole.Barista, 3),
    )

    // Two team members have yet to submit. Unrestricted weekends use the draft defaults.
    val submissions: List<ScheduleDraft> = roster.dropLast(2).mapIndexed { index, staff ->
        val availability = when (index % 3) {
            0 -> setOf(Shift.Morning, Shift.Mid)
            1 -> setOf(Shift.Mid, Shift.Night)
            else -> setOf(Shift.Open)
        }
        val restDay = Weekday.entries[index % Weekday.entries.size]
        ScheduleDraft(
            staffId = staff.id,
            target = staff.defaultTargetShifts,
            selections = Weekday.entries.associateWith { day ->
                if (day == restDay) DaySelection(off = true) else DaySelection(shifts = availability)
            },
        )
    }
}
