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
    fun secondHallPreviewIsLocalAndGenerationReleasesOnlyRemovedLocks() {
        val friday = WeekendDay.Friday
        val leader = state.roster.first { it.role.hasFixedFourShiftCap }
        model.assignStaff(day, "OpenBar-2", leader.id)
        model.selectSlot(friday, "Salon-2")
        val worker = state.candidates.first { it.tier != CandidateTier.Conflicted }.staffId
        model.assignStaff(friday, "Salon-2", worker)
        val before = state.schedule
        model.openAutoSetup()
        val draft = initialAutoSetupConfig()
        assertEquals(emptySet<ScheduleDay>(), draft.secondHallDays)
        val preview = state.previewSecondHall(draft.secondHallDays)
        assertEquals(96, preview.schedule.days.values.sumOf { it.assignments.size })
        assertEquals(1, preview.lockCount())
        assertTrue(preview.assignment(day, "OpenBar-2").locked)
        assertFalse(preview.schedule.days.values.any { row -> row.assignments.any { it.slot.id == "Salon-2" } })
        assertSame(state, state.previewSecondHall(null))
        model.closeAutoSetup()
        assertEquals(before, state.schedule)
        assertEquals(2, state.lockCount())

        model.autoGenerate(AutoScheduleConfig(secondHallDays = emptySet()))
        assertEquals(1, state.lockCount())
        assertTrue(state.assignment(day, "OpenBar-2").locked)
        assertContains(assertNotNull(state.bannerMessage), "۱ قفل")
        assertTrue(state.extraSalonDays.isEmpty())
        assertEquals(before.holidays, state.holidays)
        assertEquals(before.holidays, state.schedule.holidays)
        assertEquals(96, state.schedule.days.values.sumOf { it.assignments.size })
        val generated = state.schedule
        model.autoGenerate()
        assertEquals(generated, state.schedule)
    }

    @Test
    fun reopeningSetupStartsWithManualAfterGenerationAndNoSecondHall() {
        val leaders = state.roster.filter { it.role.hasFixedFourShiftCap }
        val previous = AutoScheduleConfig(
            leadershipModes = leaders.associate { it.id to LeadershipScheduleMode.AutoInclude },
            secondHallDays = setOf(day, WeekendDay.Friday),
        )
        model.autoGenerate(previous)
        val before = state.schedule
        model.openAutoSetup()
        val draft = initialAutoSetupConfig()
        assertEquals(previous.leadershipModes, state.leadershipModes)
        assertEquals(previous.secondHallDays, state.extraSalonDays)
        assertEquals(emptySet<ScheduleDay>(), draft.secondHallDays)
        assertTrue(draft.leadershipPreAssignments.isEmpty())
        val preview = state.previewSecondHall(draft.secondHallDays)
        assertEquals(96, preview.schedule.days.values.sumOf { it.assignments.size })
        assertEquals(before.holidays, preview.holidays)
        for (leader in leaders) {
            assertEquals(LeadershipScheduleMode.Exclude, draft.modeFor(leader.id))
            for (date in scheduleDays) {
                val options = preview.setupOptions(leader, date, emptyMap())
                assertTrue(options.any { it.station == StationType.Middle })
                assertTrue(options.none { leader.role.forbidsStation(it.station) })
            }
        }
        val selected = draft.copy(secondHallDays = setOf(day))
        val oneHall = state.previewSecondHall(selected.secondHallDays)
        assertEquals(97, oneHall.schedule.days.values.sumOf { it.assignments.size })
        model.closeAutoSetup()
        assertEquals(before, state.schedule)
        assertEquals(previous.secondHallDays, state.extraSalonDays)
    }

    @Test
    fun secondHallSelectionPreservesLeadershipChoicesAndWeekSettings() {
        val first = state.roster.first { it.role.hasFixedFourShiftCap }
        val middle = SlotRef(day, "Middle-1")
        val kept = SlotRef(Weekday.Sunday, "Middle-1")
        val config = AutoScheduleConfig(
            leadershipModes = mapOf(first.id to LeadershipScheduleMode.ManualPreAssign),
            leadershipPreAssignments = mapOf(first.id to setOf(middle, kept)),
        )
        val holidays = state.holidays
        assertEquals(setOf<ScheduleDay>(WeekendDay.Friday), state.extraSalonDays)
        for (days in listOf(setOf<ScheduleDay>(day, Weekday.Sunday), emptySet(), setOf(WeekendDay.Friday))) {
            val preview = state.previewSecondHall(days)
            assertEquals(96 + days.size, preview.schedule.days.values.sumOf { it.assignments.size })
            model.autoGenerate(config.copy(secondHallDays = days))
            assertEquals(days, state.extraSalonDays)
            assertEquals(holidays, state.holidays)
            assertEquals(holidays, state.schedule.holidays)
            for (date in scheduleDays) {
                val slots = state.schedule.days.getValue(date).assignments.map { it.slot }
                assertEquals(preview.schedule.days.getValue(date).assignments.map { it.slot }, slots)
                assertEquals(date in days, slots.any { it.id == "Salon-2" })
            }
            for (ref in listOf(middle, kept)) {
                val entry = state.assignment(ref.day, ref.slotId)
                assertEquals(first.id, entry.staffId)
                assertTrue(entry.locked)
            }
            assertEquals(2, state.schedule.assignedShifts(first.id))
            model.autoGenerate(config)
            assertEquals(days, state.extraSalonDays)
            assertEquals(96 + days.size, state.schedule.days.values.sumOf { it.assignments.size })
        }
    }

    @Test
    fun managerStationBanSurvivesStaleFlagsAndForcedAssignments() {
        for (original in state.roster.filter { it.role.hasFixedFourShiftCap }) {
            assertFalse(original.canCashier || original.canFloor)
            val leader = original.copy(canCashier = true, canFloor = true)
            val stale = state.copy(roster = listOf(leader))
            val editor = ManagerScheduleViewModel(stale, storage)
            for (slot in listOf("MorningCashier-1", "NightCashier-1", "Salon-1")) {
                editor.selectSlot(day, slot)
                assertTrue(editor.state.value.candidates.isEmpty())
                editor.assignStaff(day, slot, leader.id)
                assertNull(editor.state.value.assignment(day, slot).staffId)
                val forced = stale.schedule.days.getValue(day).assignments.map {
                    if (it.slot.id == slot) it.copy(staffId = leader.id) else it
                }
                val schedule = stale.schedule.copy(days = stale.schedule.days + (day to DaySchedule(forced)))
                assertEquals(slot, schedule.hardConflicts(stale.roster, emptyMap()).single().slot.id)
                assertFailsWith<IllegalArgumentException> {
                    BranchScheduleSolver.generate(state.week, stale.roster, emptyMap(),
                        lockedAssignments = mapOf(day to mapOf(slot to leader.id)))
                }
            }
            assertNotNull(leader.stationConflict(StationType.BakerOpen))
            assertNull(leader.copy(canBakerOpen = true).stationConflict(StationType.BakerOpen))
            val supervisor = leader.copy(role = StaffRole.ShiftSupervisor)
            for (station in listOf(StationType.Salon, StationType.MorningCashier, StationType.NightCashier)) {
                assertNull(supervisor.stationConflict(station))
            }
        }
    }

    @Test
    fun setupPreservesLocksAndOnlyIncludesOptedInManagers() {
        val (first, second) = state.roster.filter { it.role.hasFixedFourShiftCap }
        model.autoGenerate()
        assertEquals(0, state.schedule.assignedShifts(first.id))
        assertEquals(0, state.schedule.assignedShifts(second.id))
        model.assignStaff(day, bar, first.id)
        val before = state.schedule
        model.openAutoSetup()
        assertTrue(state.setupOpen)
        model.closeAutoSetup()
        assertFalse(state.setupOpen)
        assertEquals(before, state.schedule)
        model.openAutoSetup()
        val night = SlotRef(Weekday.Sunday, "CloseSupervisor-1")
        val reserved = mapOf(SlotRef(day, bar) to first.id, night to first.id)
        assertTrue(state.setupOptions(second, day, reserved).none { it.id == bar })
        val options = state.setupOptions(first, Weekday.Monday, reserved)
        assertTrue(options.any { it.station == StationType.Middle })
        assertTrue(options.none { it.station.shift == Shift.Morning || first.role.forbidsStation(it.station) })
        val config = AutoScheduleConfig(
            mapOf(first.id to LeadershipScheduleMode.ManualPreAssign, second.id to LeadershipScheduleMode.AutoInclude),
            mapOf(first.id to setOf(night)),
        )
        model.autoGenerate(config)
        assertFalse(state.setupOpen)
        assertEquals(config.leadershipModes, state.leadershipModes)
        assertEquals(2, state.schedule.assignedShifts(first.id))
        assertEquals(4, state.schedule.assignedShifts(second.id))
        assertTrue(state.assignment(day, bar).locked)
        assertTrue(state.assignment(night.day, night.slotId).locked)
        assertEquals(first.id, state.assignment(night.day, night.slotId).staffId)
        assertTrue(state.schedule.hardConflicts(state.roster, state.submissions).isEmpty())
        model.autoGenerate()
        assertEquals(2, state.schedule.assignedShifts(first.id))
        assertEquals(0, state.schedule.assignedShifts(second.id))
    }

    @Test
    fun preAssignmentsRejectCollisionsForbiddenStationsAndExcessQuota() {
        val (first, second) = state.roster.filter { it.role.hasFixedFourShiftCap }
        val modes = listOf(first, second).associate { it.id to LeadershipScheduleMode.ManualPreAssign }
        fun reject(picks: Set<SlotRef>, other: Set<SlotRef> = emptySet()) {
            val config = AutoScheduleConfig(modes, mapOf(first.id to picks, second.id to other))
            assertFailsWith<IllegalArgumentException> { model.autoGenerate(config) }
            assertEquals(97, state.schedule.unassignedCount)
        }
        reject(setOf(SlotRef(day, bar)), setOf(SlotRef(day, bar)))
        reject(setOf(SlotRef(day, "Salon-1")))
        reject(setOf(SlotRef(day, "NightCashier-1")))
        reject(setOf(SlotRef(day, bar), SlotRef(day, "Middle-1")))
        reject(setOf(SlotRef(day, "CloseBar-1"), SlotRef(Weekday.Sunday, bar)))
        reject(scheduleDays.take(5).map { SlotRef(it, bar) }.toSet())
    }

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
