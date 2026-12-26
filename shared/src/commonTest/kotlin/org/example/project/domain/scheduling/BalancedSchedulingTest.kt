package org.example.project.domain.scheduling

import kotlin.test.*
import org.example.project.domain.*

class BalancedSchedulingTest {
    private val sat = Weekday.Saturday
    private val week = schedulingWeek(0L)

    private fun bar(id: String, stars: Int = 1) = BranchStaffProfile(id, id, StaffRole.Barista, stars)

    private fun draft(shift: Shift, days: List<ScheduleDay> = listOf(sat), target: Int = 5) =
        ScheduleDraft(target, scheduleDays.associateWith {
            if (it in days) DaySelection(setOf(shift), specialConditions = true)
            else DaySelection(off = true, specialConditions = true)
        })

    private fun saturday(requests: Map<BranchStaffProfile, Shift>): DaySchedule {
        val staff = requests.keys.toList()
        val drafts = requests.entries.associate { (person, shift) -> person.id to draft(shift) }
        val result = BranchScheduleSolver.generate(week, staff, drafts)
        assertTrue(result.hardConflicts(staff, drafts).isEmpty())
        return result.days.getValue(sat)
    }

    private fun DaySchedule.worker(station: StationType) = assignments.single { it.slot.station == station }.staffId

    @Test fun scarceOpenWorkersCoverBothBlocksBeforeMiddle() {
        for (count in 2..6) {
            val day = saturday(List(count) { bar("worker$it") }.associateWith { Shift.Open })
            fun filled(shift: Shift) = day.assignments.count { it.slot.station.shift == shift && it.staffId != null }
            assertEquals(0, filled(Shift.Mid))
            assertEquals(count, filled(Shift.Morning) + filled(Shift.Night))
            val morning = filled(Shift.Morning)
            val night = filled(Shift.Night)
            assertTrue(morning in 1..2 && night in 1..4)
            assertTrue(kotlin.math.abs(morning / 5.0 - night / 7.0) <= 0.2, "M=$morning N=$night")
        }
    }

    @Test fun cashierThenSalonTakePrecedenceAndSpecificFreesOpenForNight() {
        val flexible = bar("a", 2)
        val morning = bar("z", 2)
        val pair = mapOf(flexible to Shift.Open, morning to Shift.Morning)
        val two = saturday(pair)
        assertEquals(morning.id, two.worker(StationType.MorningCashier))
        assertEquals(flexible.id, two.worker(StationType.NightCashier))
        assertNull(two.worker(StationType.Salon))
        val three = saturday(pair + (bar("other", 2) to Shift.Open))
        assertNotNull(three.worker(StationType.Salon))
        assertNull(three.worker(StationType.Middle))
    }

    @Test fun bothCashiersAndSalonReserveHigherRatingsForBar() {
        for (station in listOf(StationType.MorningCashier, StationType.NightCashier, StationType.Salon)) {
            for (lowest in 2..5) {
                val candidates = (lowest..5).map { rating ->
                    bar("worker${6 - rating}", rating).copy(canCashier = station != StationType.Salon)
                }
                val day = saturday(candidates.associateWith { station.shift })
                assertEquals(candidates.first().id, day.worker(station), "$station with minimum $lowest")
            }
        }
    }

    @Test fun nightStaffRotateCashierAndSalonWhenBothCanCoverEither() {
        val people = listOf(bar("a", 2), bar("b", 2))
        val days = scheduleDays.take(2)
        val drafts = people.associate { it.id to draft(Shift.Night, days) }
        val result = BranchScheduleSolver.generate(week, people, drafts)
        for (station in listOf(StationType.NightCashier, StationType.Salon)) {
            assertEquals(setOf("a", "b"), days.map { result.days.getValue(it).worker(station) }.toSet())
        }
    }

    @Test fun sameNightSwapPrefersRepeatingCashierOverRepeatingSalon() {
        val people = listOf(bar("a", 2), bar("b", 2))
        val monday = Weekday.Monday
        val drafts = mapOf("a" to ScheduleDraft(selections = scheduleDays.associateWith { day ->
            when (day) {
                sat -> DaySelection(setOf(Shift.Morning))
                Weekday.Sunday, monday -> DaySelection(setOf(Shift.Night))
                else -> DaySelection(off = true, specialConditions = true)
            }
        }), "b" to draft(Shift.Night, listOf(monday)))
        val locks = mapOf<ScheduleDay, Map<String, String>>(
            sat to mapOf("MorningCashier-1" to "a"),
            Weekday.Sunday to mapOf("Salon-1" to "a"),
        )
        val result = BranchScheduleSolver.generate(week, people, drafts, lockedAssignments = locks)
        val night = result.days.getValue(monday)
        assertEquals("a", night.worker(StationType.NightCashier))
        assertEquals("b", night.worker(StationType.Salon))
        assertTrue(result.hardConflicts(people, drafts).isEmpty())
    }

    @Test fun freshCashierOutranksALowerStarWithOneOrTwoCashiers() {
        for (stars in 3..4) for (prior in 1..2) {
            val repeat = bar("repeat", 2).copy(canFloor = false)
            val fresh = bar("fresh", stars).copy(canFloor = false)
            val priorDays = scheduleDays.take(prior)
            val day = scheduleDays[prior]
            val night = bar("night", 2)
            val barLocks = listOf(bar("bar1"), bar("bar2"))
            val repeatDraft = draft(Shift.Morning, priorDays + day)
            val drafts = mapOf(repeat.id to repeatDraft.copy(
                selections = repeatDraft.selections + (day to DaySelection(setOf(Shift.Morning, Shift.Mid)))),
                fresh.id to draft(Shift.Open, listOf(day)), night.id to draft(Shift.Night, listOf(day))) +
                barLocks.associate { it.id to draft(Shift.Morning, listOf(day)) }
            val locks = priorDays.associateWith { mapOf("MorningCashier-1" to repeat.id) } +
                (day to mapOf("NightCashier-1" to night.id, "OpenBar-1" to "bar1", "OpenBar-2" to "bar2"))
            val result = BranchScheduleSolver.generate(week, listOf(repeat, fresh, night) + barLocks,
                drafts, lockedAssignments = locks)
            assertEquals(fresh.id, result.days.getValue(day).worker(StationType.MorningCashier),
                "Fresh ${stars}★ versus a 2★ with $prior Cashiers")
        }
    }

    @Test fun repeatsRemainLegalWhenNoOtherWorkerIsAvailable() {
        for (station in listOf(StationType.NightCashier, StationType.Salon)) {
            val worker = bar("only", 2).copy(canCashier = station != StationType.Salon)
            val days = scheduleDays.take(3)
            val result = BranchScheduleSolver.generate(week, listOf(worker),
                mapOf(worker.id to draft(Shift.Night, days)))
            days.forEach { assertEquals(worker.id, result.days.getValue(it).worker(station)) }
        }
    }

    private fun morning(four: Boolean = true, baker: Boolean = true): Map<BranchStaffProfile, Shift> = buildMap {
        put(BranchStaffProfile("supervisor", "lead", StaffRole.ShiftSupervisor, 5), Shift.Morning)
        put(bar("anchor", if (four) 4 else 3), Shift.Morning)
        put(bar("cashier", 3), Shift.Morning)
        if (baker) put(bar("baker", 2).copy(canBakerOpen = true), Shift.Morning)
    }

    @Test fun oneMorningGapWithFourStarsKeepsDefaultMidOrder() {
        for (lowest in 1..5) {
            val choices = (lowest..5).associate { bar("mid${6 - it}", it) to Shift.Mid }
            val requests = morning() + choices
            val day = saturday(requests)
            assertEquals("mid${6 - lowest}", day.worker(StationType.Middle))
            assertNull(day.midPriorityNote(requests.keys.toList()))
        }
    }

    @Test fun twoMorningGapsOrNoFourStarsEachTriggerThreeStarMidAndExplainWhy() {
        for (gap in listOf(true, false)) {
            val requests = morning(four = gap, baker = !gap) +
                (1..3).associate { bar("mid$it", it) to Shift.Mid }
            val day = saturday(requests)
            val roster = requests.keys.toList()
            if (!gap) {
                val morning = evaluateShiftBlock(Shift.Morning, false, day.assignments, roster)
                assertEquals(ShiftStrengthStatus.Strong, morning.status)
                assertEquals(2, morning.threeStarCount)
            }
            assertEquals("mid3", day.worker(StationType.Middle))
            val note = assertNotNull(day.midPriorityNote(roster))
            assertContains(note, "سه‌ستاره")
            assertContains(note, if (gap) "جایگاه خالی" else "چهارستاره")
        }
    }

    @Test fun oneStarMidPreferenceSoftensAtHalfTheTargetButNeverBlocksCoverage() {
        val junior = bar("a")
        val other = bar("b", 2)
        val days = scheduleDays.take(4)
        fun assigned(target: Int, alternate: Boolean): Int {
            val roster = if (alternate) listOf(junior, other) else listOf(junior)
            val requests = roster.associate { it.id to draft(Shift.Mid, days, target) }
            val result = BranchScheduleSolver.generate(week, roster, requests)
            assertTrue(days.all { result.days.getValue(it).worker(StationType.Middle) != null })
            return result.assignedShifts(junior.id)
        }
        assertEquals(2, assigned(5, true))
        assertEquals(3, assigned(6, true))
        assertEquals(4, assigned(5, false))
    }

    @Test fun improveSwapsAnOpenJuniorIntoMidWithoutWeakeningMorning() {
        val junior = bar("a")
        val general = List(5) { bar("bar$it", 2).copy(canCashier = false, canFloor = false) }
        val requests = morning() + (junior to Shift.Open) + general.associateWith { Shift.Open }
        val day = saturday(requests)
        assertEquals(junior.id, day.worker(StationType.Middle))
        val diagnostic = evaluateShiftBlock(Shift.Morning, false, day.assignments, requests.keys.toList())
        assertEquals(ShiftStrengthStatus.Strong, diagnostic.status)
        assertEquals(1, diagnostic.fourStarCount)
        assertNull(day.midPriorityNote(requests.keys.toList()))
    }

    @Test fun bakerStrengthOutranksALighterWorkload() {
        val lead = BranchStaffProfile("lead", "lead", StaffRole.ShiftSupervisor, 5)
        val strong = bar("strong", 4).copy(canBakerOpen = true)
        val other = bar("other", 2).copy(canBakerOpen = true)
        val people = listOf(lead, strong, other)
        val requests = people.associate { it.id to draft(Shift.Morning, listOf(Weekday.Sunday)) } +
            (strong.id to draft(Shift.Morning, listOf(sat, Weekday.Sunday)))
        val result = BranchScheduleSolver.generate(week, people, requests,
            lockedAssignments = mapOf(sat to mapOf("OpenBar-1" to strong.id)))
        assertEquals(strong.id, result.days.getValue(Weekday.Sunday).worker(StationType.BakerOpen))
    }

    @Test fun fairnessBreaksTiesForEquallyLoadedCashiers() {
        val people = listOf(bar("a", 2), bar("b", 2))
        fun winner(first: String, second: String, shift: Shift): String? {
            val date = scheduleDays[first.length]
            val locks = scheduleDays.take(first.length).associateWith { day ->
                val assignments = mutableMapOf<String, String>()
                for ((person, history) in people.zip(listOf(first, second))) {
                    val station = when (history[scheduleDays.indexOf(day)]) {
                        'M' -> "OpenBar"
                        'N' -> "CloseBar"
                        else -> continue
                    }
                    assignments["$station-${assignments.size + 1}"] = person.id
                }
                assignments
            }
            val drafts = people.associate { person ->
                person.id to ScheduleDraft(5, scheduleDays.associateWith { day ->
                    when {
                        day == date -> DaySelection(setOf(shift), specialConditions = true)
                        person.id in locks[day].orEmpty().values -> DaySelection(setOf(Shift.Open))
                        else -> DaySelection(off = true, specialConditions = true)
                    }
                })
            }
            val schedule = BranchScheduleSolver.generate(week, people, drafts, lockedAssignments = locks)
            val cashier = if (shift == Shift.Night) StationType.NightCashier else StationType.MorningCashier
            return schedule.days.getValue(date).worker(cashier)
        }
        assertEquals("b", winner("N--", "M--", Shift.Night))
        assertEquals("b", winner("-M", "M-", Shift.Night))
        assertEquals("b", winner("-MMMM", "MM-MM", Shift.Morning))
    }

    private fun cost(vararg shifts: Shift?, peaks: Set<ScheduleDay> = emptySet()) =
        weeklyWorkPenalty(null, { it in peaks }) { shifts.getOrNull(scheduleDays.indexOf(it)) }

    @Test fun streakCostsStartOnDayFiveAndResetAfterRest() {
        val m = Shift.Morning
        assertEquals(0, cost(m, m, m, m))
        assertEquals(8, cost(m, m, m, m, m))
        assertEquals(18, cost(m, m, m, m, m, m))
        assertEquals(0, cost(m, m, m, m, null, m))
    }

    @Test fun nightAndPeakCostsScaleAcrossRestDaysAndPreserveThirdNightCost() {
        val n = Shift.Night
        assertEquals(0, cost(n))
        assertEquals(2, cost(n, null, n))
        assertEquals(6, cost(n, null, n, null, n))
        assertEquals(16, cost(n, n, n))
        val peaks = setOf(sat, Weekday.Monday, WeekendDay.Friday)
        assertEquals(6, cost(Shift.Mid, null, Shift.Mid, null, null, null, Shift.Mid, peaks = peaks))
    }

    @Test fun onlyAdjacentMorningToNightCostsThree() {
        assertEquals(3, cost(Shift.Morning, Shift.Night))
        assertEquals(0, cost(Shift.Morning, null, Shift.Night))
        assertEquals(0, cost(Shift.Mid, Shift.Night))
    }
}
