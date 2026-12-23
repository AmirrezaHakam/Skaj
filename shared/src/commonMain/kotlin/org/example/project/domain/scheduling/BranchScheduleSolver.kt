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
        plan.anchorBlocks()
        plan.fillRemaining()
        plan.improve()
        return BranchWeekSchedule(week, holidays.toSet(), plan.result(), continuity)
    }
}

private class Seat(val day: ScheduleDay, val slot: StationSlot) {
    val station = slot.station
    val shift = station.shift
    var staff: BranchStaffProfile? = null
    var locked = false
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
                }.thenBy { match(it, seat) }.thenByDescending { score(it, seat) }.thenBy { it.id }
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
            // A block without a lead cannot achieve either floor. Leave its workers for pass 4.
            val blocks = listOf(block(day, Shift.Morning), block(day, Shift.Night)).filter { group ->
                group.any { it.station.isSupervisor && it.staff != null }
            }
            // Give both blocks a first anchor before spending a second one.
            for (floor in 1..demand.getValue(day).requiredFourStars) {
                for (group in blocks.sortedBy { candidates(it, 4).size }) {
                    if (group.count { it.staff?.starRating == 4 } < floor) addAnchor(group, 4)
                }
            }
            for (group in blocks) {
                val fours = group.count { it.staff?.starRating == 4 }
                if (fours != demand.getValue(day).requiredFourStars - 1) continue
                val needed = 2 - group.count { it.staff?.starRating == 3 }
                if (needed > 0 && candidates(group, 3).size >= needed &&
                    group.count { it.general && it.staff == null } >= needed) {
                    repeat(needed) { addAnchor(group, 3) }
                }
            }
        }
    }

    private fun candidates(group: List<Seat>, rating: Int): List<BranchStaffProfile> {
        val seat = group.firstOrNull { it.general && it.staff == null } ?: return emptyList()
        return roster.filter { it.starRating == rating && eligible(it, seat) }
    }

    private fun addAnchor(group: List<Seat>, rating: Int) {
        val seat = group.firstOrNull { it.general && it.staff == null } ?: return
        seat.staff = candidates(group, rating).minWithOrNull(
            compareBy<BranchStaffProfile> { match(it, seat) }.thenByDescending { score(it, seat) }.thenBy { it.id }
        )
    }

    private fun workPenalty(person: BranchStaffProfile): Int {
        val tail = continuity.tails[person.id]
        var nights = tail?.consecutiveNights ?: 0
        var consecutive = tail?.consecutiveDays ?: 0
        var penalty = 0
        for (day in scheduleDays) {
            val shift = working(person, day)
            nights = if (shift == Shift.Night) nights + 1 else 0
            if (nights >= 3) penalty += 10
            // Prefer a break after a long run across Friday. Keep weekly quotas unchanged.
            if (shift == null) consecutive = 0
            if (consecutive > 0) {
                penalty += 2 * consecutive
                consecutive++
            }
        }
        return penalty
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

    // Score the marginal change, including nights on either side of an out-of-order placement.
    private fun score(person: BranchStaffProfile, seat: Seat): Int {
        val group = if (seat.shift == Shift.Mid) null else block(seat.day, seat.shift)
        val before = group?.let(::strength) ?: 0
        val penalty = workPenalty(person)
        val urgency = 30 * remaining(person) / targets.getValue(person)
        seat.staff = person
        val gain = (group?.let(::strength) ?: 0) - before + penalty - workPenalty(person)
        seat.staff = null
        val availability = match(person, seat)
        val explicit = if (availability == Match.Specific) 1 else 0
        val previousLoad = continuity.tails[person.id]?.workedDays ?: 0
        return availability.points + urgency + gain + explicit - previousLoad
    }

    private val Seat.cashier: Boolean
        get() = station == StationType.MorningCashier || station == StationType.NightCashier

    private val Seat.protectedStation: Boolean
        get() = cashier || station == StationType.Salon

    private fun vacancies(seat: Seat) = days.getValue(seat.day).count {
        it.shift == seat.shift && it.staff == null
    }

    private fun bestCandidate(seat: Seat): BranchStaffProfile? =
        roster.filter { eligible(it, seat) }.minWithOrNull(
            compareBy<BranchStaffProfile> { match(it, seat) }
                .thenByDescending { score(it, seat) }.thenBy { it.id }
        )

    // Recompute after each assignment. Identical stations on a day have identical eligibility.
    private fun orderedVacancies(): List<Seat> {
        val open = seats.filter { it.general && it.staff == null }
            .distinctBy { it.day to it.station }
        val empty = open.associateWith(::vacancies)
        return open.sortedWith(compareBy<Seat> {
            when {
                it.cashier -> 0
                it.station == StationType.Salon -> 1
                it.shift == Shift.Night && empty.getValue(it) > 2 -> 2
                else -> 3
            }
        }.thenByDescending { empty.getValue(it) }
            .thenByDescending { it.shift == Shift.Night }
            .thenByDescending { it.shift == Shift.Mid })
    }

    private fun fillScarce(matches: (Seat) -> Boolean) {
        val pending = seats.filter { it.staff == null && matches(it) }.toMutableList()
        while (pending.isNotEmpty()) {
            val seat = pending.minBy { slot -> roster.count { eligible(it, slot) } }
            pending.remove(seat)
            seat.staff = bestCandidate(seat)
        }
    }

    fun fillRemaining() {
        fillScarce { it.cashier }
        fillScarce { it.station == StationType.Salon }
        // Adding a person can only narrow the choices for other vacancies in this pass.
        val blocked = mutableSetOf<Pair<ScheduleDay, StationType>>()
        while (true) {
            val seat = orderedVacancies().firstOrNull { (it.day to it.station) !in blocked } ?: break
            seat.staff = bestCandidate(seat)
            if (seat.staff == null) blocked.add(seat.day to seat.station)
        }
    }

    private fun canLeaveVacancy(source: Seat, destination: Seat): Boolean {
        if (source.protectedStation) return false
        if (destination.protectedStation) return true
        if (source.shift == Shift.Night && vacancies(source) >= 2) return false
        // Moving one vacancy to a fuller block must strictly reduce the sum of squared gaps.
        return vacancies(source) + 1 < vacancies(destination)
    }

    private fun blockStrength(seat: Seat) =
        if (seat.shift == Shift.Mid) 0 else strength(block(seat.day, seat.shift))

    private fun refill(source: Seat, minimumStrength: Int): Boolean {
        for (replacement in roster) {
            if (!eligible(replacement, source)) continue
            source.staff = replacement
            if (blockStrength(source) >= minimumStrength) return true
            source.staff = null
        }
        return false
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
                    destination.staff = person
                    source.staff = replacement
                    if (blockStrength(donor) >= donorStrength && blockStrength(source) >= sourceStrength) {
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
                if (first == second || a.day == b.day && a.shift == b.shift) continue
                if (match(first, b) == Match.Unavailable || match(second, a) == Match.Unavailable) continue
                val groups = listOf(a, b).filter { it.shift != Shift.Mid }.map { block(it.day, it.shift) }
                val before = groups.map(::strength)
                val oldScore = match(first, a).points + match(second, b).points + before.sum() -
                    workPenalty(first) - workPenalty(second)
                a.staff = null
                b.staff = null
                if (eligible(first, b) && eligible(second, a)) {
                    a.staff = second
                    b.staff = first
                    val after = groups.map(::strength)
                    val newScore = match(first, b).points + match(second, a).points + after.sum() -
                        workPenalty(first) - workPenalty(second)
                    if (newScore > oldScore && before.indices.all { after[it] >= before[it] }) {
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
