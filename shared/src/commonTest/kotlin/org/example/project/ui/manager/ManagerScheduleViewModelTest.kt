package org.example.project.ui.manager

import kotlin.test.*
import org.example.project.domain.*
import org.example.project.domain.scheduling.*

class ManagerScheduleViewModelTest {
    private val model = ManagerScheduleViewModel(schedulingWeek(0L), autoPopulateDemo = false)
    private val state get() = model.state.value
    private val day = Weekday.Saturday
    private val bar = "OpenBar-1"
    private val person = "demo-staff-3"

    @Test
    fun publishingSurvivesInspectionButEditsReturnTheScheduleToDraft() {
        assertFalse(state.published)
        model.publishSchedule()
        model.selectSlot(day, bar)
        assertTrue(state.published)
        model.assignStaff(day, bar, person)
        assertFalse(state.published)
        model.publishSchedule()
        model.toggleLock(day, bar)
        assertFalse(state.published)
        model.publishSchedule()
        model.unassignSlot(day, bar)
        assertFalse(state.published)
        model.publishSchedule()
        model.toggleHoliday(day)
        assertFalse(state.published)
        model.publishSchedule()
        model.autoGenerate()
        assertFalse(state.published)
        model.publishSchedule()
        model.clearUnlocked()
        assertFalse(state.published)
        model.publishSchedule()
        model.unpublishSchedule()
        assertFalse(state.published)
    }

    @Test
    fun generationAndClearingRespectManualLocks() {
        val empty = state.schedule.unassignedCount
        assertEquals(97, empty)
        model.autoGenerate()
        assertTrue(state.schedule.unassignedCount < empty)
        model.assignStaff(day, bar, person)
        val locked = state.assignment(day, bar)
        assertTrue(locked.locked)
        assertNull(locked.unassignedReason)
        model.autoGenerate()
        assertEquals(locked, state.assignment(day, bar))
        model.clearUnlocked()
        assertEquals(empty - 1, state.schedule.unassignedCount)
        assertEquals(locked, state.assignment(day, bar))
        model.toggleLock(day, bar)
        model.clearUnlocked()
        assertEquals(empty, state.schedule.unassignedCount)
    }

    @Test
    fun overrideAndConflictingLocksAreSafeOnRegeneration() {
        model.selectSlot(day, bar)
        val missing = state.candidates.first { it.staffId !in state.submissions }
        assertEquals(CandidateTier.Conflicted, missing.tier)
        model.assignStaff(day, bar, missing.staffId, lock = false)
        assertFalse(state.assignment(day, bar).locked)
        model.autoGenerate()
        assertEquals(0, state.schedule.assignedShifts(missing.staffId))
        model.assignStaff(day, bar, person)
        model.assignStaff(day, "OpenBar-2", person)
        model.autoGenerate()
        assertEquals(person, state.assignment(day, bar).staffId)
        assertTrue(state.assignment(day, bar).locked)
        assertFalse(state.assignment(day, "OpenBar-2").locked)
        assertEquals(1, state.schedule.days.getValue(day).assignedShifts(person))
        assertContains(assertNotNull(state.bannerMessage), "قفل")
        model.dismissBanner()
        assertNull(state.bannerMessage)
    }

    @Test
    fun holidaysAndSalonRebuildOnlyMatchingSlotsAndRefreshTimes() {
        fun size() = state.schedule.days.getValue(day).assignments.size
        model.assignStaff(day, "Middle-1", person)
        model.toggleHoliday(day)
        assertEquals(17, size())
        assertTrue(day in state.schedule.holidays)
        assertEquals("۸:۰۰–۱۶:۰۰", state.assignment(day, "Middle-1").slot.timeLabel)
        assertEquals(person, state.assignment(day, "Middle-1").staffId)
        model.selectSlot(day, "Salon-2")
        model.toggleHoliday(day)
        assertEquals(13, size())
        assertNull(state.selectedSlot)
        assertTrue(state.candidates.isEmpty())
        assertTrue(state.assignment(day, "Middle-1").locked)
        assertEquals("۱۰:۰۰–۱۸:۰۰", state.assignment(day, "Middle-1").slot.timeLabel)
        model.toggleExtraSalon(day)
        assertEquals(14, size())
        model.autoGenerate()
        assertEquals(14, size())
        model.toggleExtraSalon(day)
        assertEquals(13, size())
    }

    @Test
    fun rosterChangesImmediatelyRefreshRecommendationsAndInvalidateObsoleteLocks() {
        val baker = "BakerOpen-1"
        model.selectSlot(day, baker)
        fun candidate() = state.candidates.single { it.staffId == person }
        assertEquals(CandidateTier.Conflicted, candidate().tier)
        model.updateStaff(person, 3, true)
        assertNotEquals(CandidateTier.Conflicted, candidate().tier)
        assertEquals(3, candidate().staff.starRating)
        model.assignStaff(day, baker, person)
        model.autoGenerate()
        assertEquals(person, state.assignment(day, baker).staffId)
        model.updateStaff(person, 4, false)
        assertEquals(CandidateTier.Conflicted, candidate().tier)
        assertNull(state.assignment(day, baker).staffId)
        assertFalse(state.assignment(day, baker).locked)
        assertTrue(scheduleDays.all { scheduleDay -> state.assignment(scheduleDay, baker).staffId != person })
        assertEquals("پروفایل ذخیره شد · ۳ جایگاه ناسازگار خالی شد", state.bannerMessage)
        model.autoGenerate()
        assertNotEquals(person, state.assignment(day, baker).staffId)
        model.updateStaff("lead-1", 1, false)
        assertEquals(5, state.roster.single { it.id == "lead-1" }.starRating)
    }

    @Test
    fun manualChangesRefreshDiagnosticsAndPolicyEditsAccumulate() {
        model.assignStaff(day, "OpenSupervisor-1", "lead-1")
        model.assignStaff(day, bar, person)
        assertEquals(ShiftStrengthStatus.Strong, state.diagnostic(day, Shift.Morning).status)
        model.updateStaff(person, 3, false)
        assertEquals(ShiftStrengthStatus.Understaffed, state.diagnostic(day, Shift.Morning).status)
        model.unassignSlot(day, bar)
        assertNull(state.assignment(day, bar).staffId)
        assertFalse(state.assignment(day, bar).locked)
        repeat(2) { model.grantBonusEdit(person) }
        model.updateGlobalOffDayRule(5, 2)
        assertEquals(2, state.policy.staffOverrides.getValue(person).bonusEdits)
        assertEquals(2, state.policy.offDaysForTarget(5))
        assertEquals(1, state.policy.allowedEditsFor("lead-1"))
    }

    @Test
    fun profileEditsNormalizeLeadershipAndRefreshCapabilityConflicts() {
        model.publishSchedule()
        assertTrue(state.published)
        model.updateStaffProfile(
            staffId = person,
            role = StaffRole.ShiftSupervisor,
            starRating = 3,
            canBakerOpen = true,
            canCashier = false,
            canFloor = false,
        )
        var updated = state.roster.single { it.id == person }
        assertEquals(StaffRole.ShiftSupervisor, updated.role)
        assertEquals(5, updated.starRating)
        assertEquals(5, updated.defaultTargetShifts)
        assertTrue(updated.canBakerOpen)
        assertFalse(updated.canCashier)
        assertFalse(updated.canFloor)
        assertFalse(state.published)
        model.selectSlot(day, "MorningCashier-1")
        var candidate = state.candidates.single { it.staffId == person }
        assertEquals(CandidateTier.Conflicted, candidate.tier)
        assertEquals("مجوز صندوق ندارد.", candidate.conflictReason)
        model.selectSlot(day, "Salon-1")
        candidate = state.candidates.single { it.staffId == person }
        assertEquals(CandidateTier.Conflicted, candidate.tier)
        assertEquals("مجوز سالن ندارد.", candidate.conflictReason)

        model.updateStaffProfile(
            staffId = person,
            role = StaffRole.Barista,
            starRating = 4,
            canBakerOpen = false,
            canCashier = true,
            canFloor = true,
        )
        updated = state.roster.single { it.id == person }
        assertEquals(StaffRole.Barista, updated.role)
        assertEquals(4, updated.starRating)
        assertFalse(updated.canBakerOpen)
        assertTrue(updated.canCashier)
        assertTrue(updated.canFloor)

        model.updateStaffProfile(person, StaffRole.AssistantManager, 3, true, true, true)
        updated = state.roster.single { it.id == person }
        assertEquals(StaffRole.AssistantManager, updated.role)
        assertEquals(5, updated.starRating)
        assertEquals(4, updated.defaultTargetShifts)
    }

    @Test
    fun requestWeeksIncludeLiveWeekSeededHistoryAndExplicitMidShifts() {
        val active = state.week
        val weeks = state.requestWeeks
        assertEquals(4, weeks.size)
        val weekMillis = 7 * 24 * 60 * 60 * 1000L
        assertEquals(
            listOf(-2, -1, 0, 1),
            weeks.map { ((it.week.startsAtMillis - active.startsAtMillis) / weekMillis).toInt() },
        )
        assertEquals(listOf(15, 16, 14, 5), weeks.map { it.submissions.size })
        assertEquals(listOf(true, true, true, false), weeks.map { it.week.isLocked })
        assertEquals(active, weeks[2].week)
        assertEquals(state.submissions, weeks[2].submissions)
        assertTrue(weeks.all { requestWeek ->
            requestWeek.submissions.values.all { draft ->
                Weekday.entries.any { day -> !draft[day].off && Shift.Mid in draft[day].shifts } &&
                    draft.errors().isEmpty()
            }
        })
        val custom = mapOf(person to ScheduleDraft(staffId = person, target = 4))
        val customState = state.copy(submissions = custom)
        assertEquals(
            custom,
            customState.requestWeeks.single { it.week.startsAtMillis == active.startsAtMillis }.submissions,
        )
    }

    @Test
    fun demoViewModelPrePopulatesRealisticScheduleWithoutBanner() {
        val demoModel = ManagerScheduleViewModel(schedulingWeek(0L))
        val demoState = demoModel.state.value
        assertFalse(demoState.published)
        assertNull(demoState.bannerMessage)
        assertTrue(demoState.schedule.unassignedCount < 97)
    }

    @Test
    fun profileRevalidationClearsIncompatibleSlotsWithoutTouchingUnrelatedAssignments() {
        val sunday = Weekday.Sunday
        val monday = Weekday.Monday
        val cashier = "MorningCashier-1"
        val supervisor = "OpenSupervisor-1"
        val unrelatedBar = "OpenBar-2"
        val lead = "lead-1"

        model.assignStaff(day, cashier, person)
        model.assignStaff(sunday, bar, person)
        model.assignStaff(day, supervisor, lead)
        model.assignStaff(monday, unrelatedBar, lead)
        model.publishSchedule()
        assertTrue(state.published)

        // Removing canCashier clears only the cashier slot for person.
        model.updateStaffProfile(
            staffId = person,
            role = StaffRole.Barista,
            starRating = 4,
            canBakerOpen = false,
            canCashier = false,
            canFloor = true,
        )
        assertFalse(state.published)
        assertEquals("پروفایل ذخیره شد · ۱ جایگاه ناسازگار خالی شد", state.bannerMessage)
        assertNull(state.assignment(day, cashier).staffId)
        assertFalse(state.assignment(day, cashier).locked)
        assertEquals(person, state.assignment(sunday, bar).staffId)
        assertTrue(state.assignment(sunday, bar).locked)
        assertEquals(lead, state.assignment(day, supervisor).staffId)
        assertEquals(lead, state.assignment(monday, unrelatedBar).staffId)

        // Demoting a supervisor clears their supervisor slot while keeping unrelated slots intact.
        model.publishSchedule()
        model.updateStaffProfile(
            staffId = lead,
            role = StaffRole.Barista,
            starRating = 4,
            canBakerOpen = false,
            canCashier = true,
            canFloor = true,
        )
        assertFalse(state.published)
        assertEquals("پروفایل ذخیره شد · ۱ جایگاه ناسازگار خالی شد", state.bannerMessage)
        assertNull(state.assignment(day, supervisor).staffId)
        assertFalse(state.assignment(day, supervisor).locked)
        assertEquals(lead, state.assignment(monday, unrelatedBar).staffId)
        assertTrue(state.assignment(monday, unrelatedBar).locked)
        assertEquals(person, state.assignment(sunday, bar).staffId)

        // Saving a compatible edit keeps all remaining assignments and reports a clean banner.
        model.updateStaff(person, 3, false)
        assertEquals("پروفایل ذخیره شد", state.bannerMessage)
        assertEquals(person, state.assignment(sunday, bar).staffId)

        // Updating to 2★ and 1★ preserves compatible slots and clears newly revoked stations.
        model.updateStaffProfile(
            staffId = person,
            role = StaffRole.Barista,
            starRating = 2,
            canBakerOpen = false,
            canCashier = true,
            canFloor = true,
        )
        assertEquals(2, state.roster.single { it.id == person }.starRating)
        assertEquals(person, state.assignment(sunday, bar).staffId)

        model.assignStaff(day, "Salon-1", person)
        model.updateStaffProfile(
            staffId = person,
            role = StaffRole.Barista,
            starRating = 1,
            canBakerOpen = false,
            canCashier = false,
            canFloor = false,
        )
        val oneStar = state.roster.single { it.id == person }
        assertEquals(1, oneStar.starRating)
        assertFalse(oneStar.canBakerOpen)
        assertFalse(oneStar.canCashier)
        assertFalse(oneStar.canFloor)
        assertNull(state.assignment(day, "Salon-1").staffId)
        assertEquals(person, state.assignment(sunday, bar).staffId)
        assertEquals("پروفایل ذخیره شد · ۱ جایگاه ناسازگار خالی شد", state.bannerMessage)
    }
}
