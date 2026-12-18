package org.example.project.domain.scheduling

import kotlin.test.*
import org.example.project.domain.*

class BranchSchedulingModelsTest {
    @Test
    fun templatesMatchBranchDemand() {
        val standard = listOf("۱۰:۰۰–۱۸:۰۰")
        val thursday = listOf("۸:۰۰–۱۶:۰۰", "۱۰:۰۰–۱۸:۰۰", "۱۴:۰۰–۲۲:۰۰")
        val holiday = listOf("۸:۰۰–۱۶:۰۰", "۹:۰۰–۱۷:۰۰", "۱۰:۰۰–۱۸:۰۰", "۱۴:۰۰–۲۲:۰۰")

        fun verify(template: DayDemandTemplate, total: Int, middle: List<String>, salon: Int) {
            val slots = template.slots
            assertEquals(total, slots.size)
            assertEquals(total, slots.distinctBy { it.id }.size)
            assertEquals(middle.size > 1, template.isPeakDay)
            assertEquals(if (template.isPeakDay) 2 else 1, template.requiredFourStars)
            assertEquals(middle, slots.filter { it.station.shift == Shift.Mid }.map { it.timeLabel })
            assertEquals(5, slots.count { it.station.shift == Shift.Morning })
            assertEquals(6 + salon, slots.count { it.station.shift == Shift.Night })
            StationType.entries.forEach { station ->
                val count = when (station) {
                    StationType.OpenBar -> 2
                    StationType.CloseBar -> 4
                    StationType.Middle -> middle.size
                    StationType.Salon -> salon
                    else -> 1
                }
                assertEquals((1..count).toList(), slots.filter { it.station == station }.map { it.index })
            }
        }

        verify(DayDemandTemplate.weekday(), 13, standard, 1)
        verify(DayDemandTemplate.weekday(extraSalon = true), 14, standard, 2)
        verify(DayDemandTemplate.forDay(WeekendDay.Thursday), 15, thursday, 1)
        verify(DayDemandTemplate.forDay(WeekendDay.Thursday, extraSalon = true), 16, thursday, 2)
        verify(DayDemandTemplate.forDay(WeekendDay.Friday), 17, holiday, 2)
        verify(DayDemandTemplate.forDay(Weekday.Monday, isHoliday = true), 17, holiday, 2)
        verify(DayDemandTemplate.forDay(WeekendDay.Thursday, isHoliday = true), 17, holiday, 2)
    }

    @Test
    fun staffRatingsAndTargetsRespectRole() {
        val oneStar = BranchStaffProfile("staff", "سارا", StaffRole.Barista, 1)
        assertEquals(5, oneStar.defaultTargetShifts)
        assertFalse(oneStar.role.isLeadership)
        assertFalse(oneStar.canBakerOpen)
        assertFalse(oneStar.canCashier)
        assertFalse(oneStar.canFloor)
        assertFailsWith<IllegalArgumentException> { oneStar.copy(starRating = 0) }
        assertFailsWith<IllegalArgumentException> { oneStar.copy(starRating = 6) }

        val twoStar = BranchStaffProfile("staff-2", "مینا", StaffRole.Barista, 2)
        assertFalse(twoStar.canBakerOpen)
        assertTrue(twoStar.canCashier)
        assertTrue(twoStar.canFloor)

        for (role in listOf(StaffRole.Manager, StaffRole.AssistantManager, StaffRole.ShiftSupervisor)) {
            assertTrue(role.isLeadership)
            val leader = BranchStaffProfile("lead", "نیما", role, 5)
            assertFailsWith<IllegalArgumentException> { leader.copy(starRating = 4) }
            if (role == StaffRole.ShiftSupervisor) {
                assertEquals(5, leader.defaultTargetShifts)
            } else {
                assertEquals(4, leader.defaultTargetShifts)
                assertFailsWith<IllegalArgumentException> { leader.copy(defaultTargetShifts = 5) }
            }
        }
    }

    @Test
    fun liveSubmissionsPreserveSoftViolationsAndWeekendExceptions() {
        val roster = DemoBranchFixture.roster
        val staff = roster.associateBy { it.id }
        assertEquals(16, roster.size)
        assertEquals(16, staff.size)
        assertEquals(listOf(1, 1, 2, 12), StaffRole.entries.map { role -> roster.count { it.role == role } })
        assertEquals(4, roster.count { it.canBakerOpen })
        assertEquals(setOf(1, 2, 3, 4), roster.filter { it.role == StaffRole.Barista }.map { it.starRating }.toSet())
        roster.filter { it.starRating == 1 }.forEach { junior ->
            assertFalse(junior.canBakerOpen)
            assertFalse(junior.canCashier)
            assertFalse(junior.canFloor)
        }
        val drafts = DemoBranchFixture.submissions
        assertEquals(14, drafts.size)
        assertEquals(drafts.size, drafts.distinctBy { it.staffId }.size)
        drafts.forEach { draft ->
            val profile = staff.getValue(assertNotNull(draft.staffId))
            assertEquals(profile.defaultTargetShifts, draft.target)
            assertTrue(draft.errors().any { it.violation == Violation.MissingMidShift })
            assertFalse(profile.role.hasFixedFourShiftCap)
        }
        assertEquals(4, drafts.count { it.offDays.size > it.offQuota })
        assertEquals(4, drafts.count { d -> scheduleDays.any { "بیش از سهمیه" in d[it].note } })
        assertEquals(4, drafts.sumOf { d -> WeekendDay.entries.count { d[it].specialConditions } })
    }

    @Test
    fun weeklyCountsIncludeLockedAssignmentsAndVacantSlots() {
        val slots = DayDemandTemplate.weekday().slots
        val day = DaySchedule(listOf(
            SlotAssignment(slots[0], "lead", locked = true),
            SlotAssignment(slots[1], "staff"),
            SlotAssignment(slots[2], unassignedReason = "کمبود نیرو"),
        ))
        val schedule = BranchWeekSchedule(
            schedulingWeek(0L),
            days = mapOf(Weekday.Saturday to day, Weekday.Sunday to day),
        )
        assertEquals(2, schedule.assignedShifts("lead"))
        assertEquals(0, schedule.assignedShifts("absent"))
        assertEquals(2, schedule.unassignedCount)
    }
}
