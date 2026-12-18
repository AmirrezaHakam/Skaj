package org.example.project.ui.manager

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.example.project.RosterStorage
import org.example.project.loadSavedRoster
import org.example.project.platformRosterStorage
import org.example.project.saveRoster
import org.example.project.domain.*
import org.example.project.domain.scheduling.*

data class ManagerScheduleState(
    val week: SchedulingWeek,
    val roster: List<BranchStaffProfile> = DemoBranchFixture.roster,
    val submissions: Map<String, ScheduleDraft> = DemoBranchFixture.submissions.associateBy { requireNotNull(it.staffId) },
    val holidays: Set<ScheduleDay> = DemoBranchFixture.holidays,
    val extraSalonDays: Set<ScheduleDay> = DemoBranchFixture.extraSalonDays,
    val schedule: BranchWeekSchedule = BranchWeekSchedule(week, holidays, scheduleDays.associateWith { day ->
        DaySchedule(DayDemandTemplate.forDay(day, day in holidays, day in extraSalonDays).slots.map { SlotAssignment(it) })
    }),
    val selectedSlot: Pair<ScheduleDay, String>? = null,
    val policy: StaffPolicyConfig = StaffPolicyConfig(),
    val published: Boolean = false,
    val bannerMessage: String? = null,
) {
    val candidates: List<CandidateSuggestion> = selectedSlot?.let { (day, slotId) ->
        suggestCandidates(schedule, roster, submissions, day, slotId)
    }.orEmpty()
    val requestWeeks: List<RequestWeek> = DemoBranchFixture.requestWeeks(week, submissions)

    fun diagnostic(day: ScheduleDay, shift: Shift) = schedule.diagnostic(day, shift, roster)
    fun assignment(day: ScheduleDay, id: String) = schedule.days.getValue(day).assignments.single { it.slot.id == id }
}

class ManagerScheduleViewModel internal constructor(
    initialState: ManagerScheduleState,
    private val storage: RosterStorage,
) : ViewModel() {
    constructor(
        week: SchedulingWeek = schedulingWeekStartingAt(DemoBranchFixture.liveWeekStart, currentEpochMillis()),
        autoPopulateDemo: Boolean = true,
    ) : this(week, platformRosterStorage, autoPopulateDemo)

    internal constructor(
        week: SchedulingWeek,
        storage: RosterStorage,
        autoPopulateDemo: Boolean = true,
    ) : this(
        ManagerScheduleState(week, roster = storage.loadSavedRoster() ?: DemoBranchFixture.roster).let { initial ->
            if (!autoPopulateDemo) initial
            else initial.copy(
                schedule = BranchScheduleSolver.generate(
                    initial.week,
                    initial.roster,
                    initial.submissions,
                    initial.holidays,
                    initial.extraSalonDays,
                ),
            )
        },
        storage,
    )
    private val mutable = MutableStateFlow(initialState)
    val state = mutable.asStateFlow()

    fun publishSchedule() = mutable.update {
        val conflicts = it.schedule.hardConflicts(it.roster, it.submissions)
        if (conflicts.isEmpty()) {
            it.copy(published = true, bannerMessage = "برنامه هفته منتشر شد")
        } else {
            it.copy(published = false, bannerMessage = "پیش از انتشار، تداخل‌های برنامه را برطرف کنید.")
        }
    }

    fun unpublishSchedule() = mutable.update {
        it.copy(published = false, bannerMessage = "برنامه به پیش‌نویس بازگشت")
    }

    fun autoGenerate() = mutable.update { current ->
        // Validate against accepted locks only. Unlocked placements are about to be replaced.
        val locks = mutableMapOf<ScheduleDay, MutableMap<String, String>>()
        val shifts = mutableMapOf<String, MutableMap<ScheduleDay, Shift>>()
        var released = 0
        for (day in scheduleDays) {
            for (entry in current.schedule.days.getValue(day).assignments) {
                if (!entry.locked) continue
                val person = current.roster.find { it.id == entry.staffId }
                val draft = current.submissions[entry.staffId]
                val worked = shifts[entry.staffId].orEmpty()
                if (person == null || worked.size >= person.target(draft) ||
                    person.conflict(draft, day, entry.slot.station) { worked[it] } != null) {
                    released++
                    continue
                }
                shifts.getOrPut(person.id) { mutableMapOf() }[day] = entry.slot.station.shift
                locks.getOrPut(day) { mutableMapOf() }[entry.slot.id] = person.id
            }
        }
        val schedule = BranchScheduleSolver.generate(current.week, current.roster, current.submissions,
            current.holidays, current.extraSalonDays, locks)
        val message = if (released == 0) "چیدمان انجام شد" else "${released.persianDigits()} قفل ناسازگار باز شد"
        current.copy(published = false, schedule = schedule, bannerMessage = "$message · ${schedule.unassignedCount.persianDigits()} جایگاه خالی")
    }

    fun clearUnlocked() = mutable.update { current ->
        val days = current.schedule.days.mapValues { (_, day) ->
            DaySchedule(day.assignments.map { if (it.locked) it else SlotAssignment(it.slot) })
        }
        current.copy(published = false, schedule = current.schedule.copy(days = days), bannerMessage = "جایگاه‌های بدون قفل پاک شدند")
    }

    fun selectSlot(day: ScheduleDay, slotId: String) = mutable.update { it.copy(selectedSlot = day to slotId) }
    fun clearSelection() = mutable.update { it.copy(selectedSlot = null) }
    fun dismissBanner() = mutable.update { it.copy(bannerMessage = null) }

    fun assignStaff(day: ScheduleDay, slotId: String, staffId: String, lock: Boolean = true) {
        require(state.value.roster.any { it.id == staffId })
        edit(day, slotId) { SlotAssignment(it.slot, staffId, locked = lock) }
    }

    fun unassignSlot(day: ScheduleDay, slotId: String) = edit(day, slotId) { SlotAssignment(it.slot) }
    fun toggleLock(day: ScheduleDay, slotId: String) = edit(day, slotId) {
        if (it.staffId == null) it else it.copy(locked = !it.locked)
    }

    private fun edit(day: ScheduleDay, id: String, change: (SlotAssignment) -> SlotAssignment) = mutable.update { current ->
        val days = current.schedule.days
        val updated = days.getValue(day).assignments.map { if (it.slot.id == id) change(it) else it }
        current.copy(published = false, schedule = current.schedule.copy(days = days + (day to DaySchedule(updated))), bannerMessage = null)
    }

    fun toggleHoliday(day: ScheduleDay) = mutable.update { it.rebuild(day, it.holidays.toggle(day), it.extraSalonDays) }
    fun toggleExtraSalon(day: ScheduleDay) = mutable.update { it.rebuild(day, it.holidays, it.extraSalonDays.toggle(day)) }

    private fun Set<ScheduleDay>.toggle(day: ScheduleDay) = if (day in this) this - day else this + day

    private fun ManagerScheduleState.rebuild(day: ScheduleDay, holidaySet: Set<ScheduleDay>, salonSet: Set<ScheduleDay>): ManagerScheduleState {
        val template = DayDemandTemplate.forDay(day, day in holidaySet, day in salonSet)
        val old = schedule.days.getValue(day).assignments.associateBy { it.slot.id }
        val updated = DaySchedule(template.slots.map { slot ->
            old[slot.id]?.takeIf { it.slot.timeLabel == slot.timeLabel }?.copy(slot = slot)
                ?: SlotAssignment(slot)
        })
        val selection = selectedSlot?.takeUnless { (date, id) -> date == day && template.slots.none { it.id == id } }
        return copy(published = false, holidays = holidaySet, extraSalonDays = salonSet, selectedSlot = selection,
            schedule = schedule.copy(holidays = holidaySet, days = schedule.days + (day to updated)), bannerMessage = null)
    }

    fun updateStaff(staffId: String, starRating: Int, canBakerOpen: Boolean) =
        editProfile(staffId) { person ->
            person.copy(starRating = if (person.role.isLeadership) 5 else starRating, canBakerOpen = canBakerOpen)
        }

    fun updateStaffProfile(
        staffId: String,
        role: StaffRole,
        starRating: Int,
        canBakerOpen: Boolean,
        canCashier: Boolean,
        canFloor: Boolean,
    ) = editProfile(staffId) { person ->
        person.copy(
            role = role,
            starRating = if (role.isLeadership) 5 else starRating,
            canBakerOpen = canBakerOpen,
            canCashier = canCashier,
            canFloor = canFloor,
            defaultTargetShifts = if (role.hasFixedFourShiftCap) 4 else person.defaultTargetShifts,
        )
    }

    private fun editProfile(
        staffId: String,
        transform: (BranchStaffProfile) -> BranchStaffProfile,
    ) {
        mutable.update { current ->
            val roster = current.roster.map { if (it.id == staffId) transform(it) else it }
            current.withRoster(roster, staffId)
        }
        persistRoster()
    }

    fun resetRosterToDemo() {
        mutable.update { it.withRoster(DemoBranchFixture.roster, editedId = null) }
        persistRoster()
    }

    private fun persistRoster() {
        // StateFlow can retry update lambdas. Write only after the change is accepted.
        if (!storage.saveRoster(mutable.value.roster)) {
            mutable.update { it.copy(bannerMessage = "تغییرات فقط در این جلسه اعمال شد. ذخیره روی دستگاه ممکن نشد.") }
        }
    }

    private fun ManagerScheduleState.withRoster(
        updatedRoster: List<BranchStaffProfile>,
        editedId: String?,
    ): ManagerScheduleState {
        val profiles = updatedRoster.associateBy { it.id }
        val kept = mutableMapOf<String, Int>()
        var cleared = 0
        val updatedDays = scheduleDays.associateWith { day ->
            DaySchedule(
                schedule.days.getValue(day).assignments.map { entry ->
                    val id = entry.staffId ?: return@map entry
                    if (editedId != null && id != editedId) return@map entry
                    val updated = profiles[id]
                    val count = kept[id] ?: 0
                    if (updated == null || updated.stationConflict(entry.slot.station) != null ||
                        count >= updated.target(submissions[id])) {
                        cleared++
                        SlotAssignment(entry.slot)
                    } else {
                        kept[id] = count + 1
                        entry
                    }
                },
            )
        }
        val message = if (cleared > 0) {
            "پروفایل ذخیره شد · ${cleared.persianDigits()} جایگاه ناسازگار خالی شد"
        } else {
            "پروفایل ذخیره شد"
        }
        return copy(
            roster = updatedRoster,
            schedule = schedule.copy(days = updatedDays),
            published = false,
            bannerMessage = message,
        )
    }

    fun grantBonusEdit(staffId: String) = mutable.update { current ->
        val count = current.policy.staffOverrides[staffId]?.bonusEdits ?: 0
        current.copy(policy = current.policy.withStaffBonusEdits(staffId, count + 1),
            bannerMessage = "یک ویرایش اضافه شد")
    }

    fun updateGlobalOffDayRule(target: Int, offDays: Int) = mutable.update {
        it.copy(policy = it.policy.withGlobalOffDayRule(target, offDays))
    }
}
