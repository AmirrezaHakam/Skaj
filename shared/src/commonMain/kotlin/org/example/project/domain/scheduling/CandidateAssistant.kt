package org.example.project.domain.scheduling

import org.example.project.domain.*

enum class CandidateTier { BestFit, WithTradeoff, Conflicted }

data class CandidateSuggestion(
    val staff: BranchStaffProfile,
    val tier: CandidateTier,
    val warnings: List<String> = emptyList(),
    val conflictReason: String? = null,
) {
    val staffId: String get() = staff.id
}

object CandidateAssistant {
    fun suggestCandidates(
        schedule: BranchWeekSchedule,
        roster: List<BranchStaffProfile>,
        submissions: Map<String, ScheduleDraft>,
        day: ScheduleDay,
        slotId: String,
    ): List<CandidateSuggestion> {
        val assignments = schedule.days.getValue(day).assignments
        val current = requireNotNull(assignments.singleOrNull { it.slot.id == slotId }) { "جایگاه نامعتبر: $slotId" }
        val station = current.slot.station
        val peak = day is WeekendDay || day in schedule.holidays
        val bakerVacant = assignments.any { it.slot.station == StationType.BakerOpen && it.staffId == null }
        return roster.filterNot { it.role.forbidsStation(station) }.map { person ->
            val draft = submissions[person.id]
            fun working(date: ScheduleDay): Shift? =
                schedule.days[date]?.assignments?.firstOrNull {
                    it.staffId == person.id && (date != day || it.slot.id != slotId)
                }?.slot?.station?.shift
            val conflict = person.conflict(draft, day, station, schedule.continuity, ::working)
            if (conflict != null) {
                return@map CandidateSuggestion(person, CandidateTier.Conflicted, conflictReason = conflict)
            }
            val warnings = buildList {
                if (current.locked && current.staffId != person.id) add("این جایگاه قفل است.")
                if (current.staffId != person.id && schedule.assignedShifts(person.id) >= person.target(draft)) {
                    add("از سقف شیفت هفتگی عبور می‌کند.")
                }
                if (station.shift != Shift.Mid) {
                    val proposed = assignments.map { if (it == current) it.copy(staffId = person.id) else it }
                    val after = evaluateShiftBlock(station.shift, peak, proposed, roster)
                    when (after.status) {
                        ShiftStrengthStatus.FallbackWarning -> add("ترکیب جایگزین است و حد نصاب چهارستاره کامل نیست.")
                        ShiftStrengthStatus.Understaffed -> add(after.summary)
                        ShiftStrengthStatus.Strong -> Unit
                    }
                }
                if (bakerVacant && person.canBakerOpen && station != StationType.BakerOpen &&
                    person.conflict(draft, day, StationType.BakerOpen, schedule.continuity, ::working) == null) {
                    add("جایگاه بیکر-اوپن هنوز خالی است.")
                }
            }
            val tier = if (warnings.isEmpty()) CandidateTier.BestFit else CandidateTier.WithTradeoff
            CandidateSuggestion(person, tier, warnings)
        }.sortedWith(compareBy<CandidateSuggestion> { it.tier }
            .thenBy { it.staff.match(submissions[it.staffId], day, station.shift) }
            .thenBy { it.warnings.size }
            .thenBy { it.staffId })
    }
}

fun suggestCandidates(
    schedule: BranchWeekSchedule,
    roster: List<BranchStaffProfile>,
    submissions: Map<String, ScheduleDraft>,
    day: ScheduleDay,
    slotId: String,
): List<CandidateSuggestion> = CandidateAssistant.suggestCandidates(schedule, roster, submissions, day, slotId)
