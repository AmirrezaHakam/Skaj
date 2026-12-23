package org.example.project.domain.scheduling

import org.example.project.domain.*

import kotlin.test.*

class BranchScheduleSolverTest {
    private val week = schedulingWeek(0L)
    private val sat = Weekday.Saturday
    private val sun = Weekday.Sunday
    private val roster = DemoBranchFixture.roster
    private val submissions = DemoBranchFixture.submissions.associateBy { requireNotNull(it.staffId) }
    private val supervisor = BranchStaffProfile("lead", "سرپرست", StaffRole.ShiftSupervisor, 5)
    private val manager = BranchStaffProfile("manager", "مدیر", StaffRole.Manager, 5)
    private val assistant = BranchStaffProfile("assistant", "کمک", StaffRole.AssistantManager, 5)

    private fun includeManagers(people: List<BranchStaffProfile>) = AutoScheduleConfig(
        people.filter { it.role.hasFixedFourShiftCap }.associate { it.id to LeadershipScheduleMode.AutoInclude }
    )

    private fun bar(id: String, stars: Int = 3, baker: Boolean = false) =
        BranchStaffProfile(id, id, StaffRole.Barista, stars, canBakerOpen = baker)

    private fun draft(shift: Shift, day: ScheduleDay = sat, target: Int = 5) = ScheduleDraft(
        target = target,
        selections = scheduleDays.associateWith {
            if (it == day) DaySelection(setOf(shift), specialConditions = true)
            else DaySelection(off = true, specialConditions = true)
        },
    )

    private fun BranchWeekSchedule.on(day: ScheduleDay, id: String) =
        days.getValue(day).assignments.single { it.slot.id == id }

    @Test
    fun secondHallSelectionOnlyChangesSalonAndPreservesHolidayTemplates() {
        val holidays = setOf<ScheduleDay>(sat, WeekendDay.Friday)
        val existing = setOf<ScheduleDay>(sun, WeekendDay.Thursday)
        fun generate(days: Set<ScheduleDay>?) = BranchScheduleSolver.generate(
            week, roster, submissions, holidays, existing, config = AutoScheduleConfig(secondHallDays = days),
        )
        val defaults = generate(null)
        assertEquals(BranchScheduleSolver.generate(week, roster, submissions, holidays, existing), defaults)
        for (selected in listOf(emptySet(), setOf(WeekendDay.Friday), setOf(sun, WeekendDay.Thursday), scheduleDays.toSet())) {
            val result = generate(selected)
            assertEquals(holidays, result.holidays)
            for (day in scheduleDays) {
                val slots = result.days.getValue(day).assignments.map { it.slot }
                val original = defaults.days.getValue(day).assignments.map { it.slot }
                assertEquals(original.filterNot { it.id == "Salon-2" }, slots.filterNot { it.id == "Salon-2" })
                assertEquals(if (day in selected) 2 else 1, slots.count { it.station == StationType.Salon })
            }
            assertTrue(result.hardConflicts(roster, submissions).isEmpty())
        }
    }

    @Test
    fun demoIsDeterministicAndRespectsEveryHardBoundary() {
        val holidays = setOf(sun)
        val result = BranchScheduleSolver.generate(week, roster, submissions, holidays, setOf(sat))
        assertEquals(result, BranchScheduleSolver.generate(week, roster.reversed(),
            submissions.entries.reversed().associate { it.toPair() }, holidays, setOf(sat)))
        assertEquals(14, result.days.getValue(sat).assignments.size)
        assertEquals(17, result.days.getValue(sun).assignments.size)
        assertEquals(holidays, result.holidays)
        val profiles = roster.associateBy { it.id }
        var previousNight = emptySet<String>()
        for (day in scheduleDays) {
            val slots = result.days.getValue(day).assignments
            assertEquals(DayDemandTemplate.forDay(day, day == sun, day == sat).slots, slots.map { it.slot })
            val ids = slots.mapNotNull { it.staffId }
            assertEquals(ids.distinct().size, ids.size)
            assertTrue(ids.isNotEmpty())
            for (entry in slots) {
                val id = entry.staffId
                if (id == null) {
                    assertFalse(entry.unassignedReason.isNullOrBlank())
                    continue
                }
                assertNull(entry.unassignedReason)
                val person = profiles.getValue(id)
                val station = entry.slot.station
                if (station == StationType.BakerOpen) assertTrue(person.canBakerOpen)
                if (station == StationType.MorningCashier || station == StationType.NightCashier) {
                    assertTrue(person.canCashier)
                }
                if (station == StationType.Salon) assertTrue(person.canFloor)
                if (station == StationType.OpenSupervisor || station == StationType.CloseSupervisor) {
                    assertTrue(person.role.isLeadership)
                }
                if (station.shift == Shift.Morning) assertFalse(id in previousNight)
                val selection = submissions[id]?.get(day) ?: run {
                    assertTrue(person.role.isLeadership)
                    DaySelection(shifts = setOf(Shift.Open))
                }
                assertFalse(selection.off)
                if (!person.role.isLeadership) {
                    assertTrue(station.shift in selection.shifts || Shift.Open in selection.shifts ||
                        day is WeekendDay && !selection.specialConditions)
                }
            }
            previousNight = slots.filter { it.slot.station.shift == Shift.Night }.mapNotNull { it.staffId }.toSet()
        }
        for (person in roster) {
            val limit = if (person.role.hasFixedFourShiftCap) 4 else submissions[person.id]?.target ?: 0
            assertTrue(result.assignedShifts(person.id) <= limit)
        }
    }

    @Test
    fun supervisorsTakePriorityAndManagersCoverAbsencesWithinCap() {
        val people = listOf(manager, assistant, supervisor)
        val result = BranchScheduleSolver.generate(week, people, mapOf(supervisor.id to draft(Shift.Morning)), config = includeManagers(people))
        assertEquals(supervisor.id, result.on(sat, "OpenSupervisor-1").staffId)
        assertTrue(result.on(sun, "OpenSupervisor-1").staffId in setOf(manager.id, assistant.id))
        assertEquals(4, result.assignedShifts(manager.id))
        assertEquals(4, result.assignedShifts(assistant.id))
    }

    @Test
    fun bakerPrefersSpecificAndFlexibleWorkersCoverNightCashierAndSalon() {
        val people = listOf(bar("a", baker = true), bar("z", baker = true), bar("open"), bar("specific"))
        val drafts = mapOf("a" to draft(Shift.Open), "z" to draft(Shift.Morning),
            "open" to draft(Shift.Open), "specific" to draft(Shift.Morning))
        val result = BranchScheduleSolver.generate(week, people, drafts)
        assertEquals("z", result.on(sat, "BakerOpen-1").staffId)
        assertTrue(result.days.getValue(sat).assignments.any {
            it.staffId == "specific" && it.slot.station.shift == Shift.Morning
        })
        assertEquals(setOf("open", "a"), setOf(
            result.on(sat, "Salon-1").staffId, result.on(sat, "NightCashier-1").staffId,
        ))
    }

    @Test
    fun specificWinsTheLastGeneralSlot() {
        val people = listOf(bar("a"), bar("z"), bar("one"), bar("two"))
        val drafts = people.associate { it.id to draft(if (it.id == "a") Shift.Open else Shift.Morning) }
        val locks: Map<ScheduleDay, Map<String, String>> = mapOf(sat to mapOf("OpenBar-1" to "one", "OpenBar-2" to "two"))
        val result = BranchScheduleSolver.generate(week, people, drafts, lockedAssignments = locks)
        assertEquals("z", result.on(sat, "MorningCashier-1").staffId)
        assertEquals("a", result.on(sat, "NightCashier-1").staffId)
        assertNull(result.on(sat, "Salon-1").staffId)
    }

    @Test
    fun disabledWeekendExceptionCannotBlockOrBiasDefaultAvailability() {
        val person = bar("weekend")
        val friday = WeekendDay.Friday
        val baseline = ScheduleDraft(selections = mapOf(
            WeekendDay.Thursday to DaySelection(off = true, specialConditions = true),
        ))
        val exception = baseline.setSpecialConditions(friday, true)
            .setShift(friday, Shift.Night, true)
            .setOff(friday, true)
            .setNote(friday, "یادداشت پنهان")
        val disabled = exception.setSpecialConditions(friday, false)
        assertEquals(Match.Unavailable, person.match(exception, friday, Shift.Night))
        for (shift in listOf(Shift.Morning, Shift.Mid, Shift.Night)) {
            assertEquals(Match.Open, person.match(disabled, friday, shift))
        }
        fun generate(draft: ScheduleDraft) =
            BranchScheduleSolver.generate(week, listOf(person), mapOf(person.id to draft))
        val result = generate(disabled)
        assertEquals(1, result.days.getValue(friday).assignedShifts(person.id))
        assertEquals(generate(baseline), result)
        assertEquals(exception, disabled.setSpecialConditions(friday, true))
    }

    @Test
    fun missingDraftAndRestrictedWeekendsLeaveExplainedVacancies() {
        val people = listOf(bar("absent", baker = true), bar("restricted"), bar("default"))
        val result = BranchScheduleSolver.generate(week, people, mapOf(
            "restricted" to draft(Shift.Mid, WeekendDay.Friday), "default" to ScheduleDraft(),
        ))
        assertEquals(0, result.assignedShifts("absent"))
        assertEquals(2, result.assignedShifts("default"))
        assertEquals("restricted", result.on(WeekendDay.Friday, "Middle-1").staffId)
        for (entry in result.days.getValue(sat).assignments) {
            assertNull(entry.staffId)
            assertFalse(entry.unassignedReason.isNullOrBlank())
        }
    }

    @Test
    fun locksConsumeQuotaAndProtectAdjacentMorningsInBothDirections() {
        val people = listOf(bar("early"), bar("late"))
        val drafts = people.associate { person -> person.id to ScheduleDraft(target = 4,
            selections = scheduleDays.associateWith { DaySelection(setOf(Shift.Open)) }) }
        val locks: Map<ScheduleDay, Map<String, String>> = mapOf(sat to mapOf("CloseBar-1" to "late"), sun to mapOf("OpenBar-1" to "early"))
        val result = BranchScheduleSolver.generate(week, people, drafts, lockedAssignments = locks)
        for ((day, entries) in locks) for ((slotId, id) in entries) {
            val entry = result.on(day, slotId)
            assertEquals(id, entry.staffId)
            assertTrue(entry.locked)
            assertEquals(4, result.assignedShifts(id))
        }
        assertFalse(result.days.getValue(sat).assignments.any { it.staffId == "early" && it.slot.station.shift == Shift.Night })
        assertFalse(result.days.getValue(sun).assignments.any { it.staffId == "late" && it.slot.station.shift == Shift.Morning })
        assertEquals(result, BranchScheduleSolver.generate(week, people.reversed(), drafts, lockedAssignments = locks))
        assertFailsWith<IllegalArgumentException> {
            BranchScheduleSolver.generate(week, people, drafts, lockedAssignments =
                locks + (sun to mapOf("OpenBar-1" to "late")))
        }
    }

    @Test
    fun restrictedStationsStayVacantWhenOnlyUnqualifiedWorkersRemain() {
        val rookie = BranchStaffProfile("rookie", "rookie", StaffRole.Barista, 1)
        assertFalse(rookie.canCashier)
        assertFalse(rookie.canFloor)

        // Fill the bar seats so the anchor and fallback passes must consider restricted seats.
        val barSlots = DayDemandTemplate.weekday().slots.filter {
            it.station == StationType.OpenBar || it.station == StationType.CloseBar
        }
        val incumbents = barSlots.map { BranchStaffProfile(it.id, it.id, StaffRole.Barista, 2) }
        val locks = barSlots.associate { it.id to it.id }
        val leads = listOf(
            BranchStaffProfile("open", "open", StaffRole.ShiftSupervisor, 5),
            BranchStaffProfile("close", "close", StaffRole.ShiftSupervisor, 5),
        )
        val baker = BranchStaffProfile("baker", "baker", StaffRole.Barista, 2, canBakerOpen = true)
        val day = Weekday.Saturday
        fun runCase(profile: BranchStaffProfile, availability: Shift) {
            val workers = List(7) { profile.copy(id = "worker-$it") }
            val people = incumbents + leads + baker + workers
            val drafts = people.associate { person ->
                val shift = when (person.id) {
                    "open", "baker" -> Shift.Morning
                    "close" -> Shift.Night
                    else -> if (person in incumbents) Shift.Open else availability
                }
                person.id to ScheduleDraft(selections = scheduleDays.associateWith {
                    if (it == day) DaySelection(setOf(shift)) else DaySelection(off = true, specialConditions = true)
                })
            }
            val result = BranchScheduleSolver.generate(
                schedulingWeek(0L), people, drafts, extraSalonDays = setOf(day),
                lockedAssignments = mapOf(day to locks),
            )
            val entries = result.days.getValue(day).assignments
            assertTrue(entries.any { it.slot.station == StationType.OpenSupervisor && it.staffId == "open" })
            assertTrue(entries.any { it.slot.station == StationType.CloseSupervisor && it.staffId == "close" })
            assertTrue(entries.any { it.slot.station == StationType.BakerOpen && it.staffId == "baker" })
            for (id in listOf("MorningCashier-1", "NightCashier-1", "Salon-1", "Salon-2")) {
                val entry = entries.single { it.slot.id == id }
                val permitted = if (entry.slot.station == StationType.Salon) profile.canFloor else profile.canCashier
                val matchesShift = availability == Shift.Open || availability == entry.slot.station.shift
                assertEquals(permitted && matchesShift, entry.staffId != null,
                    "$id with $availability and $profile")
            }
        }
        runCase(rookie, Shift.Open)
        for (rating in listOf(3, 4)) {
            val worker = BranchStaffProfile("worker", "worker", StaffRole.Barista, rating)
            runCase(worker.copy(canCashier = false, canFloor = true), Shift.Open)
            runCase(worker.copy(canCashier = true, canFloor = false), Shift.Open)
            for (shift in listOf(Shift.Morning, Shift.Night, Shift.Open)) {
                runCase(worker.copy(canCashier = false, canFloor = false), shift)
            }
        }
    }

    @Test
    fun improvingANightStreakCannotBypassCashierOrFloorPermissions() {
        val monday = Weekday.Monday
        val bars = DayDemandTemplate.weekday().slots.filter { it.station == StationType.CloseBar }
        val incumbents = bars.map { BranchStaffProfile(it.id, it.id, StaffRole.Barista, 2) }
        val locks = mapOf<ScheduleDay, Map<String, String>>(
            Weekday.Saturday to mapOf("CloseBar-1" to "b"),
            Weekday.Sunday to mapOf("CloseBar-1" to "b"),
            monday to bars.associate { it.id to it.id },
        )
        for (station in listOf(StationType.NightCashier, StationType.Salon)) {
            val qualified = BranchStaffProfile("b", "b", StaffRole.Barista, 3,
                canCashier = station == StationType.NightCashier, canFloor = station == StationType.Salon)
            for (allowed in listOf(false, true)) {
                val alternate = qualified.copy(id = "a", canCashier = allowed && qualified.canCashier,
                    canFloor = allowed && qualified.canFloor)
                val people = incumbents + qualified + alternate
                val drafts = people.associate { person ->
                    person.id to ScheduleDraft(selections = scheduleDays.associateWith { date ->
                        when {
                            date == monday -> DaySelection(setOf(Shift.Mid, Shift.Night))
                            person.id == "b" && date in locks -> DaySelection(setOf(Shift.Night))
                            else -> DaySelection(off = true, specialConditions = true)
                        }
                    })
                }
                val result = BranchScheduleSolver.generate(schedulingWeek(0L), people, drafts, lockedAssignments = locks)
                val entries = result.days.getValue(monday).assignments
                // Swapping the two workers breaks b's third night only when a can cover that station.
                assertEquals(if (allowed) "a" else "b", entries.single { it.slot.station == station }.staffId)
                assertEquals(if (allowed) "b" else "a", entries.single { it.slot.station == StationType.Middle }.staffId)
            }
        }
    }

    @Test
    fun strengthRequiresTheDesignatedSupervisorAndExactStarCounts() {
        fun evaluate(peak: Boolean, ratings: List<Int>, lead: Boolean = true): ShiftBlockDiagnostic {
            val people = ratings.mapIndexed { i, stars -> bar("b$i", stars) }
            val slots = DayDemandTemplate.weekday().slots.filter { it.station.shift == Shift.Night }
            val entries = listOf(SlotAssignment(slots.first(), if (lead) supervisor.id else null)) +
                people.mapIndexed { i, person -> SlotAssignment(slots[i + 1], person.id) }
            return evaluateShiftBlock(Shift.Night, peak, entries, people + supervisor)
        }
        assertEquals(ShiftStrengthStatus.Strong, evaluate(false, listOf(4)).status)
        assertEquals(ShiftStrengthStatus.Strong, evaluate(false, listOf(3, 3)).status)
        assertEquals(ShiftStrengthStatus.Understaffed, evaluate(false, listOf(5, 3)).status)
        for (peak in listOf(false, true)) {
            val juniors = evaluate(peak, listOf(1, 2, 1, 2))
            assertEquals(0, juniors.fourStarCount)
            assertEquals(0, juniors.threeStarCount)
            assertEquals(ShiftStrengthStatus.Understaffed, juniors.status)
        }
        assertEquals(ShiftStrengthStatus.Strong, evaluate(true, listOf(4, 4)).status)
        assertEquals(ShiftStrengthStatus.Understaffed, evaluate(true, listOf(4, 3, 3)).status)
        val fallback = evaluate(true, listOf(4, 3, 3, 3))
        assertEquals(ShiftStrengthStatus.FallbackWarning, fallback.status)
        assertEquals(1, fallback.fourStarCount)
        assertEquals(3, fallback.threeStarCount)
        assertTrue(fallback.hasSupervisor)
        assertTrue(fallback.summary.isNotBlank())
        assertEquals(ShiftStrengthStatus.Understaffed, evaluate(true, listOf(4, 3)).status)
        assertEquals(ShiftStrengthStatus.Understaffed, evaluate(true, listOf(4, 4), false).status)
    }

    @Test
    fun anchorsFillBothBlocksOnFridayAndPublicHoliday() {
        val people = listOf(supervisor, manager) + List(4) { bar("b$it", 4) }
        for (day in listOf(WeekendDay.Friday, sat, WeekendDay.Thursday)) {
            val drafts = people.associate { it.id to draft(Shift.Open, day) }
            val result = BranchScheduleSolver.generate(week, people, drafts, if (day == sat) setOf(sat) else emptySet(), config = includeManagers(people))
            for (shift in listOf(Shift.Morning, Shift.Night)) {
                val diagnostic = result.diagnostic(day, shift, people)
                assertEquals(2, diagnostic.fourStarCount)
                assertEquals(ShiftStrengthStatus.Strong, diagnostic.status)
            }
        }
    }

    @Test
    fun assistantRanksSpecificAndExplainsQuotaBakerStrengthAndConflicts() {
        val people = listOf(supervisor, bar("z", 4), bar("a", 4), bar("weak"), bar("busy", 2), bar("off"),
            bar("late"), bar("trained", 4, true), bar("full", 4), bar("missing"))
        val drafts = people.filter { it.id != "missing" }.associate { it.id to when (it.id) {
            "off" -> draft(Shift.Open, sat)
            "a" -> draft(Shift.Open, sun)
            "full" -> draft(Shift.Morning, sun, target = 4)
            else -> draft(Shift.Morning, sun)
        } }
        fun day(vararg entries: Pair<String, String>): DaySchedule {
            val assigned = entries.toMap()
            return DaySchedule(DayDemandTemplate.weekday().slots.map { SlotAssignment(it, assigned[it.id]) })
        }
        val schedule = BranchWeekSchedule(week, days = mapOf(
            sat to day("CloseBar-1" to "late"),
            sun to day("OpenSupervisor-1" to supervisor.id, "OpenBar-1" to "busy", "OpenBar-2" to "z"),
            Weekday.Monday to day("Middle-1" to "full"),
            Weekday.Tuesday to day("Middle-1" to "full"),
            Weekday.Wednesday to day("Middle-1" to "full"),
            WeekendDay.Thursday to day("Middle-1" to "full"),
        ))
        val suggestions = suggestCandidates(schedule, people, drafts, sun, "OpenBar-2")
        val byId = suggestions.associateBy { it.staffId }
        assertEquals(listOf("z", "a"), suggestions.filter { it.tier == CandidateTier.BestFit }.map { it.staffId })
        for (id in listOf("weak", "trained", "full")) {
            assertEquals(CandidateTier.WithTradeoff, byId.getValue(id).tier)
            assertTrue(byId.getValue(id).warnings.all { it.isNotBlank() })
            assertTrue(byId.getValue(id).warnings.isNotEmpty())
        }
        for (id in listOf("busy", "off", "late", "missing")) {
            assertEquals(CandidateTier.Conflicted, byId.getValue(id).tier)
            assertFalse(byId.getValue(id).conflictReason.isNullOrBlank())
        }
        assertContains(byId.getValue("late").conflictReason!!, "شب قبل")
        assertContains(byId.getValue("full").warnings.single(), "سقف")
        assertContains(byId.getValue("trained").warnings.single(), "بیکر")
        val baker = suggestCandidates(schedule, people, drafts, sun, "BakerOpen-1")
        assertContains(baker.single { it.staffId == "a" }.conflictReason!!, "بیکر")
        assertEquals(CandidateTier.BestFit, baker.single { it.staffId == "trained" }.tier)
    }

    @Test
    fun draftTargetsAndFixedCapsTakePrecedenceOverDefaults() {
        val people = listOf(manager, assistant, bar("four"), bar("five"), bar("six"))
        val drafts = people.associate { person ->
            val target = when (person.id) {
                "four" -> 4
                "five" -> 5
                else -> 6
            }
            person.id to ScheduleDraft(target, scheduleDays.associateWith { DaySelection(setOf(Shift.Open)) })
        }
        val schedule = BranchScheduleSolver.generate(week, people, drafts, config = includeManagers(people))
        assertEquals(listOf(4, 4, 4, 5, 6), people.map { schedule.assignedShifts(it.id) })
    }

    @Test
    fun invalidLocksNeverBypassEligibility() {
        val staff = bar("staff")
        val drafts = mapOf(staff.id to draft(Shift.Open))
        for (slot in listOf("BakerOpen-1", "OpenSupervisor-1", "Salon-2", "unknown")) {
            assertFailsWith<IllegalArgumentException> {
                BranchScheduleSolver.generate(week, listOf(staff), drafts,
                    lockedAssignments = mapOf(sat to mapOf(slot to staff.id)))
            }
        }
        assertFailsWith<IllegalArgumentException> {
            BranchScheduleSolver.generate(week, listOf(staff), drafts,
                lockedAssignments = mapOf(sat to mapOf("Middle-1" to staff.id, "Salon-1" to staff.id)))
        }
    }

    @Test
    fun solverBuildsWeekdayAndPeakFallbacksWhenFourStarsAreScarce() {
        for (peak in listOf(false, true)) {
            val people = listOf(supervisor, bar("one"), bar("two")) + if (peak) listOf(bar("four", 4), bar("three", baker = true)) else emptyList()
            val drafts = people.associate { it.id to draft(Shift.Morning) }
            val schedule = BranchScheduleSolver.generate(week, people, drafts, holidays = if (peak) setOf(sat) else emptySet())
            val diagnostic = schedule.diagnostic(sat, Shift.Morning, people)
            assertEquals(if (peak) 3 else 2, diagnostic.threeStarCount)
            assertEquals(if (peak) ShiftStrengthStatus.FallbackWarning else ShiftStrengthStatus.Strong, diagnostic.status)
        }
    }

    @Test
    fun morningOrNightRequestsDoNotMatchMiddleSlots() {
        for (shift in listOf(Shift.Morning, Shift.Night)) {
            val staff = bar("staff")
            val drafts = mapOf(staff.id to draft(shift))
            assertFailsWith<IllegalArgumentException> {
                BranchScheduleSolver.generate(
                    week,
                    listOf(staff),
                    drafts,
                    lockedAssignments = mapOf(sat to mapOf("Middle-1" to staff.id)),
                )
            }
            val result = BranchScheduleSolver.generate(week, listOf(staff), drafts)
            assertNull(result.on(sat, "Middle-1").staffId)
        }
    }

    @Test
    fun explicitMidShiftMatchesMiddleAndOutranksOpenFallback() {
        val openStaff = bar("a")
        val midStaff = bar("z")
        val result = BranchScheduleSolver.generate(
            week,
            listOf(openStaff, midStaff),
            mapOf("a" to draft(Shift.Open), "z" to draft(Shift.Mid)),
        )
        assertEquals("z", result.on(sat, "Middle-1").staffId)
        assertTrue(result.days.getValue(sat).assignments.any { it.staffId == "a" && it.slot.station.shift != Shift.Mid })
    }

    @Test
    fun oneStarStaffWithoutPermissionsSkipSpecialStationsAndExperienceAnchors() {
        val oneStar = bar("one", stars = 1)
        assertFalse(oneStar.canBakerOpen)
        assertFalse(oneStar.canCashier)
        assertFalse(oneStar.canFloor)
        val drafts = mapOf(oneStar.id to draft(Shift.Open))
        for (slot in listOf("BakerOpen-1", "MorningCashier-1", "NightCashier-1", "Salon-1")) {
            assertFailsWith<IllegalArgumentException> {
                BranchScheduleSolver.generate(
                    week,
                    listOf(oneStar),
                    drafts,
                    lockedAssignments = mapOf(sat to mapOf(slot to oneStar.id)),
                )
            }
        }
        val onlyRestricted = BranchScheduleSolver.generate(
            week,
            listOf(supervisor, oneStar),
            drafts,
            lockedAssignments = mapOf(
                sat to mapOf(
                    "OpenSupervisor-1" to supervisor.id,
                ),
            ),
        )
        // Even with Open request, 1★ without permissions lands in general slots (OpenBar/CloseBar/Middle), never Cashier/Salon/BakerOpen.
        val assigned = onlyRestricted.days.getValue(sat).assignments.single { it.staffId == oneStar.id }
        assertTrue(assigned.slot.station in setOf(StationType.OpenBar, StationType.CloseBar, StationType.Middle))
        val morningDiag = onlyRestricted.diagnostic(sat, Shift.Morning, listOf(supervisor, oneStar))
        assertEquals(0, morningDiag.fourStarCount)
        assertEquals(0, morningDiag.threeStarCount)

        // Explicitly granting cashier permission allows placing the 1★ barista in cashier slots.
        val cashierAllowed = oneStar.copy(canCashier = true)
        val withPermission = BranchScheduleSolver.generate(
            week,
            listOf(cashierAllowed),
            mapOf(cashierAllowed.id to draft(Shift.Morning)),
            lockedAssignments = mapOf(sat to mapOf("MorningCashier-1" to cashierAllowed.id)),
        )
        assertEquals(cashierAllowed.id, withPermission.on(sat, "MorningCashier-1").staffId)
    }

    @Test
    fun futureLockedMorningConflictsWithManualNightAndIsNotAutoFilled() {
        val staff = bar("staff")
        val drafts = mapOf(staff.id to ScheduleDraft(selections = mapOf(
            sat to DaySelection(setOf(Shift.Mid, Shift.Night)), sun to DaySelection(setOf(Shift.Morning)),
        )))
        val result = BranchScheduleSolver.generate(week, listOf(staff), drafts,
            lockedAssignments = mapOf(sun to mapOf("OpenBar-1" to staff.id)))
        assertEquals(0, result.days.getValue(sat).assignments.count {
            it.staffId == staff.id && it.slot.station.shift == Shift.Night
        })
        assertEquals(staff.id, result.on(sat, "Middle-1").staffId)
        val candidate = suggestCandidates(result, listOf(staff), drafts, sat, "Salon-1").single()
        assertEquals(CandidateTier.Conflicted, candidate.tier)
        assertContains(candidate.conflictReason!!, "صبح روز بعد")
    }

    @Test
    fun pairwiseImprovementAvoidsAThirdNightWithoutMovingLocks() {
        val people = listOf(bar("a"), bar("b"))
        val monday = Weekday.Monday
        val drafts = people.associate { person ->
            person.id to ScheduleDraft(selections = scheduleDays.associateWith { date ->
                when {
                    date == monday -> DaySelection(setOf(Shift.Mid, Shift.Night))
                    person.id == "b" && (date == sat || date == sun) -> DaySelection(setOf(Shift.Night))
                    else -> DaySelection(off = true, specialConditions = true)
                }
            })
        }
        // Leave just Salon and Middle available to the two workers on Monday.
        val fixed = (1..4).map { "CloseBar-$it" } + "NightCashier-1"
        val incumbents = fixed.map { bar(it) }
        val fixedDrafts = incumbents.associate { it.id to draft(Shift.Night, monday) }
        val result = BranchScheduleSolver.generate(week, people + incumbents, drafts + fixedDrafts, lockedAssignments = mapOf(
            monday to fixed.associateWith { it },
            sat to mapOf("CloseBar-1" to "b"), sun to mapOf("CloseBar-1" to "b"),
        ))
        assertEquals("b", result.on(monday, "Middle-1").staffId)
        assertEquals("a", result.on(monday, "Salon-1").staffId)
        assertTrue(result.on(sat, "CloseBar-1").locked)
        assertTrue(result.on(sun, "CloseBar-1").locked)
    }

    @Test
    fun liveShortageProtectsCashiersAndSalonAndBalancesEachDay() {
        val result = BranchScheduleSolver.generate(
            week, roster, submissions, DemoBranchFixture.holidays, DemoBranchFixture.extraSalonDays, config = includeManagers(roster),
        )
        val summary = SchedulePublishSummary(result, roster, submissions)
        assertTrue(summary.hardConflicts.isEmpty())
        assertEquals(97, summary.totalSlots)
        assertEquals(79, summary.filledSlots)
        assertTrue(summary.understaffedBlocks.isEmpty())
        assertTrue(summary.fallbackBlocks.size <= 2)
        for ((day, schedule) in result.days) {
            val slots = schedule.assignments
            for (id in listOf("MorningCashier-1", "NightCashier-1")) {
                val cashier = result.on(day, id).staffId
                assertTrue(roster.any { it.id == cashier && it.canCashier }, "${day.label} $id")
            }
            val salon = slots.filter { it.slot.station == StationType.Salon }
            assertEquals(if (day == WeekendDay.Friday) 2 else 1, salon.size)
            assertTrue(salon.all { entry -> roster.any { it.id == entry.staffId && it.canFloor } }, day.label)
            fun empty(shift: Shift) = slots.count { it.slot.station.shift == shift && it.staffId == null }
            val morning = empty(Shift.Morning)
            val evening = empty(Shift.Night)
            assertTrue(evening <= 2, day.label)
            assertTrue(kotlin.math.abs(morning - evening) <= 1, day.label)
        }
    }

    @Test
    fun nightAnchorCanCoverProtectedStationsWithoutLosingStrengthOrMovingLocks() {
        for (cashier in listOf(true, false)) {
            val anchor = bar("anchor", 4).copy(canCashier = cashier)
            val locked = bar("locked", 2)
            val people = listOf(supervisor, anchor, locked)
            val result = BranchScheduleSolver.generate(week, people,
                people.associate { it.id to draft(Shift.Night) },
                lockedAssignments = mapOf(sat to mapOf("CloseBar-1" to locked.id)))
            val station = if (cashier) "NightCashier-1" else "Salon-1"
            assertEquals(anchor.id, result.on(sat, station).staffId)
            assertEquals(locked.id, result.on(sat, "CloseBar-1").staffId)
            assertTrue(result.on(sat, "CloseBar-1").locked)
            assertEquals(ShiftStrengthStatus.Strong, result.diagnostic(sat, Shift.Night, people).status)
        }
    }

    @Test
    fun tightDayGetsTheLastCashierOrFloorQuotaBeforeAnEasierDay() {
        for (cashier in listOf(true, false)) {
            val shared = bar("a").copy(canCashier = cashier)
            val saturdayOnly = bar("b").copy(canCashier = cashier)
            val reserved = scheduleDays.drop(2).take(3)
            val locks = reserved.associateWith { mapOf("Middle-1" to shared.id) }
            val shift = if (cashier) Shift.Morning else Shift.Open
            val sharedDraft = ScheduleDraft(4, scheduleDays.associateWith {
                DaySelection(setOf(if (it in reserved) Shift.Open else shift), specialConditions = true)
            })
            val result = BranchScheduleSolver.generate(week, listOf(shared, saturdayOnly),
                mapOf(shared.id to sharedDraft, saturdayOnly.id to draft(shift)),
                lockedAssignments = locks)
            val station = if (cashier) "MorningCashier-1" else "Salon-1"
            assertEquals(shared.id, result.on(sun, station).staffId)
            assertEquals(saturdayOnly.id, result.on(sat, station).staffId)
            assertEquals(4, result.assignedShifts(shared.id))
        }
    }
}
