package org.example.project.ui.manager

import kotlin.test.*
import org.example.project.domain.*
import org.example.project.domain.scheduling.*

class ManagerScheduleViewModelTest {
    private val storage = MemoryRosterStorage()
    private val model = ManagerScheduleViewModel(schedulingWeek(0L), storage, autoPopulateDemo = false)
    private val state get() = model.state.value
    private val day = Weekday.Saturday
    private val bar = "OpenBar-1"
    private val person = "demo-staff-3"

    @Test
    fun profileEditAndPublicationUseTheSubmittedTargetUntilTheRoleHasAFixedCap() {
        val staff = BranchStaffProfile("six", "سارا", StaffRole.Barista, 3)
        assertEquals(5, staff.defaultTargetShifts)
        val draft = ScheduleDraft(target = 6, staffId = staff.id, selections = Weekday.entries.associateWith {
            DaySelection(setOf(if (it == day) Shift.Mid else Shift.Open))
        })
        assertTrue(draft.errors().isEmpty())
        val manager = ManagerScheduleViewModel(ManagerScheduleState(
            state.week, roster = listOf(staff), submissions = mapOf(staff.id to draft),
        ), storage)
        manager.assignStaff(day, "Middle-1", staff.id)
        scheduleDays.drop(1).take(5).forEach { manager.assignStaff(it, bar, staff.id) }
        val before = manager.state.value.schedule
        assertEquals(6, before.assignedShifts(staff.id))
        manager.updateStaffProfile(staff.id, StaffRole.Barista, 4, false, true, true)
        assertEquals(before, manager.state.value.schedule)
        manager.publishSchedule()
        assertTrue(manager.state.value.published)

        manager.assignStaff(WeekendDay.Friday, bar, staff.id, lock = false)
        manager.publishSchedule()
        assertFalse(manager.state.value.published)
        val excess = manager.state.value.run { SchedulePublishSummary(schedule, roster, submissions) }
        assertEquals(WeekendDay.Friday, excess.hardConflicts.single().day)
        manager.updateStaffProfile(staff.id, StaffRole.AssistantManager, 5, false, true, true)
        assertEquals(4, manager.state.value.schedule.assignedShifts(staff.id))
    }

    @Test
    fun manualOverridesBlockPublicationUntilBothOverlapsAndStationConflictsAreFixed() {
        fun conflicts() = SchedulePublishSummary(state.schedule, state.roster, state.submissions)
            .hardConflicts.map { it.day to it.slot.id }.toSet()
        model.assignStaff(day, "CloseBar-1", person)
        model.assignStaff(day, bar, person, lock = false)
        model.assignStaff(Weekday.Sunday, bar, person, lock = false)
        assertEquals(setOf(day to "CloseBar-1", day to bar, Weekday.Sunday to bar), conflicts())
        model.publishSchedule()
        assertFalse(state.published)
        model.unassignSlot(day, bar)
        assertEquals(setOf(day to "CloseBar-1", Weekday.Sunday to bar), conflicts())
        model.publishSchedule()
        assertFalse(state.published)
        model.unassignSlot(day, "CloseBar-1")
        model.unassignSlot(Weekday.Sunday, bar)

        model.updateStaffProfile(person, StaffRole.Barista, 3, false, false, false)
        for (id in listOf("OpenSupervisor-1", "CloseSupervisor-1", "BakerOpen-1",
            "MorningCashier-1", "NightCashier-1", "Salon-1")) {
            model.assignStaff(day, id, person, lock = false)
            assertEquals(setOf(day to id), conflicts())
            model.publishSchedule()
            assertFalse(state.published)
            model.unassignSlot(day, id)
        }
        assertTrue(conflicts().isEmpty())
        model.assignStaff(day, bar, person)
        model.publishSchedule()
        assertTrue(state.published)
    }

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
        val missingId = "demo-staff-6"
        val initial = state.copy(submissions = state.submissions - missingId)
        val model = ManagerScheduleViewModel(initial, storage)
        fun current() = model.state.value
        model.selectSlot(day, bar)
        val missing = current().candidates.single { it.staffId == missingId }
        assertEquals(CandidateTier.Conflicted, missing.tier)
        model.assignStaff(day, bar, missing.staffId, lock = false)
        assertFalse(current().assignment(day, bar).locked)
        model.autoGenerate()
        assertEquals(0, current().schedule.assignedShifts(missing.staffId))
        model.assignStaff(day, bar, person)
        model.assignStaff(day, "OpenBar-2", person)
        model.autoGenerate()
        assertEquals(person, current().assignment(day, bar).staffId)
        assertTrue(current().assignment(day, bar).locked)
        assertFalse(current().assignment(day, "OpenBar-2").locked)
        assertEquals(1, current().schedule.days.getValue(day).assignedShifts(person))
        assertContains(assertNotNull(current().bannerMessage), "قفل")
        model.dismissBanner()
        assertNull(current().bannerMessage)
    }

    @Test
    fun holidaysAndSalonRebuildOnlyMatchingSlotsAndRefreshTimes() {
        fun size() = state.schedule.days.getValue(day).assignments.size
        model.assignStaff(day, "Middle-1", person)
        assertTrue(state.assignment(day, "Middle-1").locked)
        model.toggleHoliday(day)
        assertEquals(17, size())
        assertTrue(day in state.schedule.holidays)
        assertEquals("۸:۰۰–۱۶:۰۰", state.assignment(day, "Middle-1").slot.timeLabel)
        assertNull(state.assignment(day, "Middle-1").staffId)
        assertFalse(state.assignment(day, "Middle-1").locked)
        // The old hours now belong to a different slot ID. The lock must not follow them.
        assertNull(state.assignment(day, "Middle-3").staffId)
        assertFalse(state.assignment(day, "Middle-3").locked)
        model.assignStaff(day, "Middle-1", person, lock = false)
        assertEquals(person, state.assignment(day, "Middle-1").staffId)
        model.selectSlot(day, "Salon-2")
        model.toggleHoliday(day)
        assertEquals(13, size())
        assertNull(state.selectedSlot)
        assertTrue(state.candidates.isEmpty())
        assertNull(state.assignment(day, "Middle-1").staffId)
        assertFalse(state.assignment(day, "Middle-1").locked)
        assertEquals("۱۰:۰۰–۱۸:۰۰", state.assignment(day, "Middle-1").slot.timeLabel)
        model.assignStaff(day, "Middle-1", person)
        val unchanged = state.assignment(day, "Middle-1")
        model.toggleExtraSalon(day)
        assertEquals(14, size())
        assertEquals(unchanged, state.assignment(day, "Middle-1"))
        model.autoGenerate()
        assertEquals(14, size())
        val generated = state.assignment(day, "Middle-1")
        model.toggleExtraSalon(day)
        assertEquals(13, size())
        assertEquals(generated, state.assignment(day, "Middle-1"))
    }

    @Test
    fun rosterChangesImmediatelyRefreshRecommendationsAndInvalidateObsoleteLocks() {
        val baker = "BakerOpen-1"
        model.selectSlot(day, baker)
        fun candidate() = state.candidates.single { it.staffId == person }
        model.updateStaff(person, 4, false)
        assertEquals(CandidateTier.Conflicted, candidate().tier)
        model.updateStaff(person, 3, true)
        assertNotEquals(CandidateTier.Conflicted, candidate().tier)
        assertEquals(3, candidate().staff.starRating)
        model.assignStaff(day, baker, person)
        model.autoGenerate()
        assertEquals(person, state.assignment(day, baker).staffId)
        val removed = scheduleDays.count { state.assignment(it, baker).staffId == person }
        model.updateStaff(person, 4, false)
        assertEquals(CandidateTier.Conflicted, candidate().tier)
        assertNull(state.assignment(day, baker).staffId)
        assertFalse(state.assignment(day, baker).locked)
        assertTrue(scheduleDays.all { scheduleDay -> state.assignment(scheduleDay, baker).staffId != person })
        assertEquals("پروفایل ذخیره شد · ${removed.persianDigits()} جایگاه ناسازگار خالی شد", state.bannerMessage)
        model.autoGenerate()
        assertNotEquals(person, state.assignment(day, baker).staffId)
        model.updateStaff("demo-staff-4", 1, false)
        assertEquals(5, state.roster.single { it.id == "demo-staff-4" }.starRating)
    }

    @Test
    fun manualChangesRefreshDiagnosticsAndPolicyEditsAccumulate() {
        model.assignStaff(day, "OpenSupervisor-1", "demo-staff-4")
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
        assertEquals(1, state.policy.allowedEditsFor("demo-staff-4"))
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
        assertTrue(weeks.filter { it.week != active }.all { requestWeek ->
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
        val demoModel = ManagerScheduleViewModel(schedulingWeek(0L), storage)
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
        val lead = "demo-staff-4"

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
