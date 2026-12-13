package org.example.project.domain

import kotlin.test.*

class StaffPolicyConfigTest {
    @Test fun defaultOffDayMapping() {
        val policy = StaffPolicyConfig()
        assertEquals(2, policy.offDaysForTarget(4))
        assertEquals(1, policy.offDaysForTarget(5))
        assertEquals(1, policy.offDaysForTarget(6))
    }

    @Test fun globalOffDayRuleAdjustsEveryStaffMember() {
        val policy = StaffPolicyConfig().withGlobalOffDayRule(4, 3)
        assertEquals(3, policy.offDaysForTarget(4))
        assertEquals(3, policy.offDaysForTarget(4, "staff-1"))
        assertEquals(1, policy.offDaysForTarget(5))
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
