package org.example.project.domain.scheduling

import org.example.project.domain.*

object BranchScheduleSolver {
    /** Inconsistent locks are rejected before generation, never silently moved or discarded. */
    fun generate(
        week: SchedulingWeek,
        roster: List<BranchStaffProfile>,
        submissions: Map<String, ScheduleDraft>,
        holidays: Set<ScheduleDay> = emptySet(),
        extraSalonDays: Set<ScheduleDay> = emptySet(),
        lockedAssignments: Map<ScheduleDay, Map<String, String>> = emptyMap(),
        config: AutoScheduleConfig = AutoScheduleConfig(),
        continuity: WeekContinuity = WeekContinuity(),
    ): BranchWeekSchedule {
        require(continuity.available) { "برنامهٔ هفته‌های مجاور در دسترس نیست." }
        require(roster.distinctBy { it.id }.size == roster.size) { "شناسه پرسنل تکراری است." }
        val demand = scheduleDays.associateWith { day ->
            DayDemandTemplate.forDay(day, day in holidays, day in extraSalonDays, config.secondHallDays?.contains(day))
        }
        val plan = Plan(roster.sortedBy { it.id }, submissions, demand, config, continuity)
        val locks = lockedAssignments.mapValues { it.value.toMutableMap() }.toMutableMap()
        for ((id, slots) in config.leadershipPreAssignments) {
            require(roster.any { it.id == id && it.role.hasFixedFourShiftCap } &&
                config.modeFor(id) == LeadershipScheduleMode.ManualPreAssign)
            for ((day, slotId) in slots) {
                val dayLocks = locks.getOrPut(day) { mutableMapOf() }
                require(dayLocks[slotId] == null || dayLocks[slotId] == id)
                dayLocks[slotId] = id
            }
        }
        plan.freeze(locks)
        plan.fillSpecialists(supervisors = true)
        plan.fillSpecialists(supervisors = false)
        plan.fillCashiersAndSalon()
        plan.anchorBlocks()
        plan.fillBars()
        plan.fillMiddle()
        plan.improve()
        return BranchWeekSchedule(week, holidays.toSet(), plan.result(), continuity)
    }
}

// Marginal scoring uses the entire week because placements can be out of order.
internal inline fun weeklyWorkPenalty(
    tail: WorkTail?,
    isPeak: (ScheduleDay) -> Boolean,
    working: (ScheduleDay) -> Shift?,
): Int {
    var consecutiveNights = tail?.consecutiveNights ?: 0
    var carried = tail?.consecutiveDays ?: 0
    var run = 0
    var nights = 0
    var peaks = 0
    var previous: Shift? = null
    var cost = 0
    for (day in scheduleDays) {
        val shift = working(day)
        consecutiveNights = if (shift == Shift.Night) consecutiveNights + 1 else 0
        if (consecutiveNights >= 3) cost += 10
        if (shift == null) {
            carried = 0
            run = 0
        } else {
            run++
            // A run continuing across Friday already pays the carried streak cost.
            if (carried > 0) {
                cost += 2 * carried
                carried++
            } else if (run >= 5) cost += 2 * (run - 1)
            if (shift == Shift.Night) {
                cost += 2 * nights
                nights++
                if (previous == Shift.Morning) cost += 3
            }
            if (isPeak(day)) {
                cost += 2 * peaks
                peaks++
            }
        }
        previous = shift
    }
    return cost
}

private class Seat(val day: ScheduleDay, val slot: StationSlot) {
    val station = slot.station
    val shift = station.shift
    var staff: BranchStaffProfile? = null
    var locked = false
    val bar = station == StationType.OpenBar || station == StationType.CloseBar
    val general = !station.isSupervisor && station != StationType.BakerOpen
}

/** All mutable search state belongs to one generation. */
private class Plan(
    private val profiles: List<BranchStaffProfile>,
    val drafts: Map<String, ScheduleDraft>,
    val demand: Map<ScheduleDay, DayDemandTemplate>,
    config: AutoScheduleConfig,
    private val continuity: WeekContinuity,
) {
    // All profiles can hold manual locks. Only opted-in managers enter the search.
    private val roster = profiles.filter {
        !it.role.hasFixedFourShiftCap || config.modeFor(it.id) == LeadershipScheduleMode.AutoInclude
    }
    private val days = demand.mapValues { (day, template) -> template.slots.map { Seat(day, it) } }
    private val seats = days.values.flatten()
    private val targets = profiles.associateWith { it.target(drafts[it.id]) }

    private fun remaining(person: BranchStaffProfile) = targets.getValue(person) - seats.count { it.staff == person }
    private fun working(person: BranchStaffProfile, day: ScheduleDay) =
        days.getValue(day).firstOrNull { it.staff == person }?.shift

    private fun conflict(person: BranchStaffProfile, seat: Seat) =
        person.conflict(drafts[person.id], seat.day, seat.station, continuity) { working(person, it) }

    private fun eligible(person: BranchStaffProfile, seat: Seat) =
        conflict(person, seat) == null && remaining(person) > 0

    private fun match(person: BranchStaffProfile, seat: Seat) =
        person.match(drafts[person.id], seat.day, seat.shift)

    fun freeze(locks: Map<ScheduleDay, Map<String, String>>) {
        for (day in scheduleDays) {
            for ((slotId, id) in locks[day].orEmpty()) {
                val seat = requireNotNull(days.getValue(day).find { it.slot.id == slotId }) { "جایگاه نامعتبر: $slotId" }
                val person = requireNotNull(profiles.find { it.id == id }) { "شناسه نامعتبر: $id" }
                val reason = conflict(person, seat)
                require(reason == null) { "${day.label} · ${person.displayName} · $reason" }
                require(remaining(person) > 0) { "سهمیه هفتگی ${person.displayName} تکمیل است." }
                seat.staff = person
                seat.locked = true
            }
        }
    }

    fun fillSpecialists(supervisors: Boolean) {
        val pending = seats.filter {
            it.staff == null && if (supervisors) it.station.isSupervisor else it.station == StationType.BakerOpen
        }.toMutableList()
        while (pending.isNotEmpty()) {
            val seat = pending.minBy { slot -> roster.count { eligible(it, slot) } }
            pending.remove(seat)
            seat.staff = roster.filter { eligible(it, seat) }.minWithOrNull(
                compareBy<BranchStaffProfile> {
                    if (supervisors) it.role != StaffRole.ShiftSupervisor else it.role == StaffRole.ShiftSupervisor
                }.thenBy { match(it, seat) }
                    .thenByDescending { placementStrength(it, seat) }
                    .thenByDescending { score(it, seat) }.thenBy { it.id }
            )
        }
    }

    private fun block(day: ScheduleDay, shift: Shift) = days.getValue(day).filter { it.shift == shift }

    fun anchorBlocks() {
        val ordered = scheduleDays.sortedBy {
            when {
                it == WeekendDay.Friday -> 0
                demand.getValue(it).isPeakDay && it != WeekendDay.Thursday -> 1
                it == WeekendDay.Thursday -> 2
                else -> 3
            }
        }
        for (day in ordered) {
            // A block without a lead cannot achieve either floor.
            val blocks = listOf(block(day, Shift.Morning), block(day, Shift.Night)).filter { group ->
                group.any { it.station.isSupervisor && it.staff != null }
            }
            // Give both blocks a first anchor before spending a second one.
            for (floor in 1..demand.getValue(day).requiredFourStars) {
                for (group in blocks.sortedWith(compareByDescending<List<Seat>> { vacancyRatio(it) }
                    .thenBy { candidates(it, 4).size })) {
                    if (group.count { it.staff?.starRating == 4 } < floor) addAnchor(group, 4)
                }
            }
            for (group in blocks.sortedByDescending(::vacancyRatio)) {
                val fours = group.count { it.staff?.starRating == 4 }
                if (fours != demand.getValue(day).requiredFourStars - 1) continue
                val required = if (demand.getValue(day).isPeakDay) PeakFallbackThrees else 2
                val needed = required - group.count { it.staff?.starRating == 3 }
                if (needed > 0 && candidates(group, 3).size >= needed &&
                    group.count { it.bar && it.staff == null } >= needed) {
                    repeat(needed) { addAnchor(group, 3) }
                }
            }
        }
    }

    private fun candidates(group: List<Seat>, rating: Int): List<BranchStaffProfile> {
        val seat = group.firstOrNull { it.bar && it.staff == null } ?: return emptyList()
        return roster.filter { it.starRating == rating && eligible(it, seat) }
    }

    private fun addAnchor(group: List<Seat>, rating: Int) {
        val seat = group.firstOrNull { it.bar && it.staff == null } ?: return
        seat.staff = candidates(group, rating).minWithOrNull(
            compareBy<BranchStaffProfile> { match(it, seat) }.thenByDescending { score(it, seat) }.thenBy { it.id }
        )
    }

    private fun workPenalty(person: BranchStaffProfile) =
        weeklyWorkPenalty(continuity.tails[person.id], { demand.getValue(it).isPeakDay }) { working(person, it) }

    private fun prioritizeThree(day: ScheduleDay): Boolean {
        val morning = block(day, Shift.Morning)
        return midPriorityReason(morning.count { it.staff == null }, morning.any { it.staff?.starRating == 4 }) != null
    }

    // Above half the weekly target, a one-star ranks between three and four stars.
    private fun midRank(person: BranchStaffProfile, preferThree: Boolean): Int = when (person.starRating) {
        1 -> {
            val used = seats.count { it.shift == Shift.Mid && it.staff == person }
            if (used >= targets.getValue(person) / 2) 4 else 1
        }
        2 -> 2
        3 -> if (preferThree) 0 else 3
        else -> person.starRating + 1
    }

    private fun strength(group: List<Seat>): Int {
        val status = strengthStatus(
            demand.getValue(group.first().day).isPeakDay,
            group.any { it.station.isSupervisor && it.staff != null },
            group.count { it.staff?.starRating == 4 },
            group.count { it.staff?.starRating == 3 },
        )
        return when (status) {
            ShiftStrengthStatus.Strong -> 20
            ShiftStrengthStatus.FallbackWarning -> 10
            ShiftStrengthStatus.Understaffed -> 0
        }
    }

    private fun placementStrength(person: BranchStaffProfile, seat: Seat): Int {
        seat.staff = person
        val value = blockStrength(seat)
        seat.staff = null
        return value
    }

    private fun score(person: BranchStaffProfile, seat: Seat): Int {
        val penalty = workPenalty(person)
        val urgency = 30 * remaining(person) / targets.getValue(person)
        seat.staff = person
        val gain = penalty - workPenalty(person)
        seat.staff = null
        val previousLoad = continuity.tails[person.id]?.workedDays ?: 0
        return urgency + gain - previousLoad - if (blocksRequestedOpening(person, seat)) 10 else 0
    }

    // A Night placement can consume the worker's only option on the next day.
    private fun blocksRequestedOpening(person: BranchStaffProfile, seat: Seat): Boolean {
        if (seat.shift != Shift.Night) return false
        val next = scheduleDays.getOrNull(scheduleDays.indexOf(seat.day) + 1) ?: return false
        return person.match(drafts[person.id], next, Shift.Morning) == Match.Specific
    }

    private val Seat.cashier: Boolean
        get() = station == StationType.MorningCashier || station == StationType.NightCashier

    private val Seat.protectedStation: Boolean
        get() = cashier || station == StationType.Salon

    private fun cashierCount(person: BranchStaffProfile) = seats.count { it.cashier && it.staff == person }

    // Evaluate against the rest of the week, including manual locks. Both cashier
    // shifts share a counter. A permitted one-star remains an emergency option.
    private fun stationCost(person: BranchStaffProfile, seat: Seat): Int {
        if (!seat.protectedStation) return 0
        val rank = if (person.starRating == 1) 4 else person.starRating - 2
        val repeat = when {
            seat.cashier -> 10 * cashierCount(person)
            seats.any { it.station == StationType.Salon && it.staff == person } -> 25
            else -> 0
        }
        return rank + repeat
    }

    private fun vacancies(seat: Seat) = days.getValue(seat.day).count {
        it.shift == seat.shift && it.staff == null
    }

    private fun vacancyRatio(group: List<Seat>) = group.count { it.staff == null }.toDouble() / group.size

    // Resolve strength and Mid priorities before soft costs. Save Open workers for unmet demand.
    private fun bestCandidate(seat: Seat, minimumStrength: Int = 0): BranchStaffProfile? {
        val preferThree = seat.shift == Shift.Mid && prioritizeThree(seat.day)
        fun priority(person: BranchStaffProfile) = when {
            seat.protectedStation -> -stationCost(person, seat)
            seat.shift == Shift.Mid -> -midRank(person, preferThree)
            else -> placementStrength(person, seat)
        }
        return roster.filter { eligible(it, seat) && (minimumStrength == 0 || placementStrength(it, seat) >= minimumStrength) }
            .minWithOrNull(compareByDescending<BranchStaffProfile> { priority(it) }
                .thenBy { match(it, seat) }
                .thenByDescending { score(it, seat) }.thenBy { it.id })
    }

    // Recompute after every placement. One representative per interchangeable station is enough.
    private fun orderedVacancies(barsOnly: Boolean = false): List<Seat> {
        val open = seats.filter { it.staff == null && if (barsOnly) it.bar else it.general }
            .distinctBy { it.day to it.station }
        val ratios = open.associateWith { vacancyRatio(block(it.day, it.shift)) }
        return open.sortedWith(compareBy<Seat> {
            when {
                it.cashier -> 0
                it.station == StationType.Salon -> 1
                it.bar -> 2
                else -> 3
            }
        }.thenByDescending { ratios.getValue(it) }
            .thenByDescending { vacancies(it) }
            .thenByDescending { it.shift == Shift.Night })
    }

    private fun fillScarce(matches: (Seat) -> Boolean) {
        val pending = seats.filter { it.staff == null && matches(it) }.toMutableList()
        while (pending.isNotEmpty()) {
            val seat = pending.minBy { slot -> roster.count { eligible(it, slot) } }
            pending.remove(seat)
            seat.staff = bestCandidate(seat)
        }
    }

    fun fillCashiersAndSalon() {
        fillScarce { it.cashier }
        fillScarce { it.station == StationType.Salon }
    }

    fun fillMiddle() = fillScarce { it.shift == Shift.Mid }

    fun fillBars() {
        // Adding a person can only narrow the choices for other vacancies in this pass.
        val blocked = mutableSetOf<Pair<ScheduleDay, StationType>>()
        while (true) {
            val seat = orderedVacancies(barsOnly = true).firstOrNull { (it.day to it.station) !in blocked } ?: break
            seat.staff = bestCandidate(seat)
            if (seat.staff == null) blocked.add(seat.day to seat.station)
        }
    }

    private fun canLeaveVacancy(source: Seat, destination: Seat): Boolean {
        if (source.protectedStation) return false
        if (destination.protectedStation) return true
        if (destination.shift == Shift.Mid) return false
        if (source.shift == Shift.Mid) return true
        if (source.shift == Shift.Night && vacancies(source) >= 2) return false
        // Move only if the source will still be at least as well covered as the old destination.
        return vacancies(source) + 1 < vacancies(destination) &&
            (vacancies(source) + 1).toDouble() / block(source.day, source.shift).size <=
            vacancyRatio(block(destination.day, destination.shift))
    }

    private fun blockStrength(seat: Seat) =
        if (seat.shift == Shift.Mid) 0 else strength(block(seat.day, seat.shift))

    private fun refill(source: Seat, minimumStrength: Int): Boolean {
        source.staff = bestCandidate(source, minimumStrength)
        return source.staff != null
    }

    // A staffed position can supply a replacement too. Evaluate both affected blocks
    // against their original strengths, even when two of the seats share a block.
    private fun relay(destination: Seat, sources: List<Seat>): Boolean {
        for (donor in sources) {
            if (!canLeaveVacancy(donor, destination)) continue
            val replacement = donor.staff ?: continue
            val donorStrength = blockStrength(donor)
            donor.staff = null
            for (source in sources) {
                val person = source.staff ?: continue
                if (person == replacement || match(person, destination) == Match.Unavailable) continue
                val sourceStrength = blockStrength(source)
                source.staff = null
                if (eligible(person, destination) && eligible(replacement, source)) {
                    val keepsCashierRotation = !source.cashier ||
                        cashierCount(replacement) <= cashierCount(person)
                    destination.staff = person
                    source.staff = replacement
                    if (keepsCashierRotation && blockStrength(donor) >= donorStrength && blockStrength(source) >= sourceStrength) {
                        return true
                    }
                    destination.staff = null
                }
                source.staff = person
            }
            donor.staff = replacement
        }
        return false
    }

    private fun transfer(destination: Seat, sources: List<Seat>, backfill: Boolean): Boolean {
        for (source in sources) {
            val person = source.staff ?: continue
            if (match(person, destination) == Match.Unavailable) continue
            if (!backfill && !canLeaveVacancy(source, destination)) continue
            val before = blockStrength(source)
            source.staff = null
            if (eligible(person, destination)) {
                destination.staff = person
                val safe = if (backfill) refill(source, before) else blockStrength(source) >= before
                if (safe) return true
                destination.staff = null
            }
            source.staff = person
        }
        return false
    }

    private fun rebalance() {
        while (true) {
            val sources = seats.filter { it.general && !it.locked && it.staff != null }
                .sortedBy(::vacancies)
            val spareQuota = roster.any { remaining(it) > 0 }
            val changed = orderedVacancies().any { destination ->
                // A two-worker move can also smooth a two-slot gap in a full-quota week.
                val tryRelay = destination.protectedStation || vacancies(destination) > 1
                if (spareQuota) destination.staff = bestCandidate(destination)
                destination.staff != null ||
                    (spareQuota && transfer(destination, sources, backfill = true)) ||
                    transfer(destination, sources, backfill = false) ||
                    (tryRelay && relay(destination, sources))
            }
            if (!changed) return
        }
    }

    fun improve() {
        rebalance()
        exchangeWorkers()
        rebalance()
        restorePeakAnchors()
    }

    // If swapping occupied seats failed, move a surplus anchor into an empty bar seat.
    // Prefer the opposite bar and only release a second Salon as a last resort.
    private fun restorePeakAnchors() {
        for ((day, entries) in days) {
            if (!demand.getValue(day).isPeakDay) continue
            for (destination in entries.filter { it.bar && it.staff == null }) {
                val before = blockStrength(destination)
                val donors = entries.filter {
                    !it.locked && it.shift != destination.shift && it.staff?.starRating == 4 &&
                        (it.bar || (it.station == StationType.Salon && it.slot.index > 1))
                }.sortedBy { it.protectedStation }
                for (source in donors) {
                    val person = source.staff!!
                    val donorStrength = blockStrength(source)
                    source.staff = null
                    if (blockStrength(source) >= donorStrength && eligible(person, destination) &&
                        placementStrength(person, destination) > before) {
                        destination.staff = person
                        break
                    }
                    source.staff = person
                }
            }
        }
    }

    // Only exchange general seats. Identical weekly counts cancel the quota term.
    private fun exchangeWorkers() {
        val movable = seats.filter { it.general && !it.locked && it.staff != null }
        repeat(2) {
            var changed = false
            for (i in movable.indices) for (j in i + 1 until movable.size) {
                val a = movable[i]
                val b = movable[j]
                val first = a.staff!!
                val second = b.staff!!
                if (first == second || a.day == b.day && a.station == b.station) continue
                if (match(first, b) == Match.Unavailable || match(second, a) == Match.Unavailable) continue
                val groups = listOf(a, b).filter { it.shift != Shift.Mid }.map { block(it.day, it.shift) }
                val before = groups.map(::strength)
                val oldScore = match(first, a).points + match(second, b).points -
                    workPenalty(first) - workPenalty(second)
                // Measure Morning before temporarily removing either worker.
                val preferThreeA = a.shift == Shift.Mid && prioritizeThree(a.day)
                val preferThreeB = b.shift == Shift.Mid && prioritizeThree(b.day)
                a.staff = null
                b.staff = null
                if (eligible(first, b) && eligible(second, a)) {
                    // Compare both Mid choices with both workers removed, so the cap is marginal.
                    val gainA = if (a.shift == Shift.Mid) midRank(first, preferThreeA) - midRank(second, preferThreeA) else 0
                    val gainB = if (b.shift == Shift.Mid) midRank(second, preferThreeB) - midRank(first, preferThreeB) else 0
                    val midGain = gainA + gainB
                    val cashierGain =
                        (if (a.cashier) cashierCount(first) - cashierCount(second) else 0) +
                        (if (b.cashier) cashierCount(second) - cashierCount(first) else 0)
                    val salonGain =
                        (if (a.station == StationType.Salon) stationCost(first, a) - stationCost(second, a) else 0) +
                        (if (b.station == StationType.Salon) stationCost(second, b) - stationCost(first, b) else 0)
                    val stationGain = stationCost(first, a) + stationCost(second, b) -
                        stationCost(first, b) - stationCost(second, a)
                    a.staff = second
                    b.staff = first
                    val after = groups.map(::strength)
                    val newScore = match(first, b).points + match(second, a).points -
                        workPenalty(first) - workPenalty(second)
                    val better = when {
                        after.sum() > before.sum() -> true
                        cashierGain != 0 && salonGain in -4..4 -> cashierGain > 0
                        else -> midGain > 0 || (midGain == 0 && newScore + stationGain > oldScore)
                    }
                    if (better && before.indices.all { after[it] >= before[it] }) {
                        changed = true
                        continue
                    }
                }
                a.staff = first
                b.staff = second
            }
            if (!changed) return
        }
    }

    fun result() = days.mapValues { (_, entries) ->
        DaySchedule(entries.map { seat ->
            val reason = when {
                seat.staff != null -> null
                seat.station.isSupervisor -> "سرپرست واجد شرایط در دسترس نیست."
                seat.station == StationType.BakerOpen -> "نیروی مجاز بیکر-اوپن در دسترس نیست."
                else -> "نیروی آزاد با سهمیه و زمان مناسب وجود ندارد."
            }
            SlotAssignment(seat.slot, seat.staff?.id, seat.locked, reason)
        })
    }
}
