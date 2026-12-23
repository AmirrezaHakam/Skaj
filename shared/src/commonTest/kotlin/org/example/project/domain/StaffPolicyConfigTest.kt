package org.example.project.domain

import kotlin.test.*
import org.example.project.domain.scheduling.*

class StaffPolicyConfigTest {
    @Test fun defaultOffDayMapping() {
        val policy = StaffPolicyConfig()
        assertEquals(2, policy.offDaysForTarget(4))
        assertEquals(2, policy.offDaysForTarget(5))
        assertEquals(1, policy.offDaysForTarget(6))
    }

    @Test fun fiveShiftStaffCanUseBothOffDaysAndStillWorkFiveShifts() {
        val draft = draftWithTwoOffDays(target = 5)
        val person = BranchStaffProfile("worker", "Sample", StaffRole.Barista, 3)
        val week = schedulingWeek(0L)
        val submissions = mapOf(person.id to draft)
        assertEquals(listOf(Weekday.Saturday, Weekday.Sunday), draft.offDays)
        assertTrue(draft.errors().isEmpty())

        val schedule = BranchScheduleSolver.generate(week, listOf(person), submissions)
        assertEquals(5, schedule.assignedShifts(person.id))
        for (day in draft.offDays) assertEquals(0, schedule.days.getValue(day).assignedShifts(person.id))

        val csv = exportRequestsCsv(listOf(RequestWeek(week, submissions)), listOf(person),
            setOf(person.id), week.startsAtMillis, week.startsAtMillis)
        assertContains(csv, "۲ روز")
    }

    @Test fun fiveShiftStaffCannotSubmitAThirdOffDay() {
        val draft = draftWithTwoOffDays(target = 5).setOff(Weekday.Tuesday, true)
        assertEquals(listOf(ScheduleError(Weekday.Tuesday, Violation.OffQuota)), draft.errors())
    }

    @Test fun fourShiftStaffStillHaveExactlyTwoSelectableOffDays() {
        val draft = draftWithTwoOffDays(target = 4)
        assertEquals(2, draft.offQuota)
        assertTrue(draft.errors().isEmpty())
        assertEquals(listOf(ScheduleError(Weekday.Tuesday, Violation.OffQuota)),
            draft.setOff(Weekday.Tuesday, true).errors())
    }

    private fun draftWithTwoOffDays(target: Int): ScheduleDraft =
        Weekday.entries.fold(ScheduleDraft(target = target)) { draft, day ->
            draft.setShift(day, if (day == Weekday.Monday) Shift.Mid else Shift.Open, true)
        }.setOff(Weekday.Saturday, true).setOff(Weekday.Sunday, true)

    @Test fun globalOffDayRuleAdjustsEveryStaffMember() {
        val policy = StaffPolicyConfig().withGlobalOffDayRule(4, 3)
        assertEquals(3, policy.offDaysForTarget(4))
        assertEquals(3, policy.offDaysForTarget(4, "staff-1"))
        assertEquals(2, policy.offDaysForTarget(5))
    }

    @Test fun perStaffOffDayOverrideWinsOverGlobalRule() {
        val policy = StaffPolicyConfig()
            .withGlobalOffDayRule(4, 3)
            .withStaffOffDayRule("staff-1", 4, 0)
        assertEquals(0, policy.offDaysForTarget(4, "staff-1"))
        assertEquals(3, policy.offDaysForTarget(4, "staff-2"))
        assertEquals(3, policy.offDaysForTarget(4))

        val cleared = policy.clearStaffOffDayRule("staff-1", 4)
        assertEquals(3, cleared.offDaysForTarget(4, "staff-1"))
    }

    @Test fun defaultPolicyAllowsOneEditAfterInitialSubmission() {
        val policy = StaffPolicyConfig()
        assertEquals(1, policy.allowedEditsFor())
        assertEquals(2, policy.maxSubmissions())
        assertFalse(policy.isLockedByEditLimit(submitCount = 0))
        assertFalse(policy.isLockedByEditLimit(submitCount = 1))
        assertTrue(policy.isLockedByEditLimit(submitCount = 2))
        assertEquals(1, policy.remainingEdits(submitCount = 0))
        assertEquals(1, policy.remainingEdits(submitCount = 1))
        assertEquals(0, policy.remainingEdits(submitCount = 2))
    }

    @Test fun perStaffBonusEditsExtendTheLimit() {
        val policy = StaffPolicyConfig().withStaffBonusEdits("staff-1", 2)
        assertEquals(1, policy.allowedEditsFor("staff-2"))
        assertEquals(3, policy.allowedEditsFor("staff-1"))
        assertEquals(4, policy.maxSubmissions("staff-1"))
        assertFalse(policy.isLockedByEditLimit(submitCount = 3, staffId = "staff-1"))
        assertTrue(policy.isLockedByEditLimit(submitCount = 4, staffId = "staff-1"))
        assertEquals(2, policy.remainingEdits(submitCount = 2, staffId = "staff-1"))
        assertEquals(0, policy.remainingEdits(submitCount = 2, staffId = "staff-2"))
    }
}
