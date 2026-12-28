package org.example.project.ui.manager

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.example.project.RosterStorage
import org.example.project.ScheduleRepository
import org.example.project.ScheduleWrite
import org.example.project.SkajBranchId
import org.example.project.StaffSubmission
import org.example.project.loadSavedRoster
import org.example.project.localSchedules
import org.example.project.platformRosterStorage
import org.example.project.saveRoster
import org.example.project.domain.*
import org.example.project.domain.scheduling.*

data class ManagerScheduleState(
    val week: SchedulingWeek,
    val roster: List<BranchStaffProfile> = DemoBranchFixture.roster,
    val submissions: Map<String, ScheduleDraft> = demoRequests,
    val holidays: Set<ScheduleDay> = DemoBranchFixture.holidays,
    val extraSalonDays: Set<ScheduleDay> = DemoBranchFixture.extraSalonDays,
    val schedule: BranchWeekSchedule = BranchWeekSchedule(week, holidays, scheduleDays.associateWith { day ->
        DaySchedule(DayDemandTemplate.forDay(day, day in holidays, secondHall = day in extraSalonDays).slots.map { SlotAssignment(it) })
    }),
    val setupOpen: Boolean = false,
    val leadershipModes: Map<String, LeadershipScheduleMode> = emptyMap(),
    val selectedSlot: Pair<ScheduleDay, String>? = null,
    val policy: StaffPolicyConfig = StaffPolicyConfig(),
    val published: Boolean = false,
    val bannerMessage: String? = null,
    val savingPublication: Boolean = false,
    val hasPublishedSchedule: Boolean = published,
    val refreshError: String? = null,
    internal val submissionCounts: Map<String, Int> = emptyMap(),
    internal val storedRequests: Map<Long, Map<String, ScheduleDraft>> = emptyMap(),
) {
    val continuityWarnings = if (!schedule.continuity.available) {
        listOf("برنامهٔ هفته‌های مجاور در دسترس نیست. دوباره به‌روزرسانی کنید.")
    } else roster.mapNotNull { person ->
        val notes = schedule.continuityNotes(person)
        if (notes.isEmpty()) null else "${person.displayName} · ${notes.joinToString("، ")}"
    }
    val candidates: List<CandidateSuggestion> = selectedSlot?.let { (day, slotId) ->
        suggestCandidates(schedule, roster, submissions, day, slotId)
    }.orEmpty()
    val requestWeeks: List<RequestWeek> = DemoBranchFixture.requestWeeks(week, submissions).map { requestWeek ->
        requestWeek.copy(submissions = requestWeek.submissions + storedRequests[requestWeek.week.startsAtMillis].orEmpty())
    }

    internal fun previewSecondHall(days: Set<ScheduleDay>?): ManagerScheduleState {
        if (days == null || days == extraSalonDays) return this
        return scheduleDays.fold(this) { state, day ->
            if ((day in days) == (day in extraSalonDays)) state
            else state.rebuild(day, day in holidays, day in days)
        }
    }

    internal fun rebuild(day: ScheduleDay, holiday: Boolean, extraSalon: Boolean): ManagerScheduleState {
        val template = DayDemandTemplate.forDay(day, holiday, secondHall = extraSalon)
        val old = schedule.days.getValue(day).assignments.associateBy { it.slot.id }
        val updated = DaySchedule(template.slots.map { slot ->
            old[slot.id]?.takeIf { it.slot.timeLabel == slot.timeLabel }?.copy(slot = slot)
                ?: SlotAssignment(slot)
        })
        val holidaySet = if (holiday) holidays + day else holidays - day
        return copy(
            published = false,
            holidays = holidaySet,
            extraSalonDays = if (extraSalon) extraSalonDays + day else extraSalonDays - day,
            selectedSlot = selectedSlot?.takeUnless { (date, id) -> date == day && template.slots.none { it.id == id } },
            schedule = schedule.copy(holidays = holidaySet, days = schedule.days + (day to updated)),
            bannerMessage = null,
        )
    }

    internal fun lockCount() = schedule.days.values.sumOf { day -> day.assignments.count { it.locked } }

    internal fun validLocks(): Pair<Map<ScheduleDay, Map<String, String>>, Int> {
        // Validate against accepted locks only. Unlocked placements are about to be replaced.
        val locks = mutableMapOf<ScheduleDay, MutableMap<String, String>>()
        val shifts = mutableMapOf<String, MutableMap<ScheduleDay, Shift>>()
        var released = 0
        for (day in scheduleDays) {
            for (entry in schedule.days.getValue(day).assignments) {
                if (!entry.locked) continue
                val person = roster.find { it.id == entry.staffId }
                val draft = submissions[entry.staffId]
                val worked = shifts[entry.staffId].orEmpty()
                if (person == null || worked.size >= person.target(draft) ||
                    person.conflict(draft, day, entry.slot.station, schedule.continuity) { worked[it] } != null) {
                    released++
                    continue
                }
                shifts.getOrPut(person.id) { mutableMapOf() }[day] = entry.slot.station.shift
                locks.getOrPut(day) { mutableMapOf() }[entry.slot.id] = person.id
            }
        }
        return locks to released
    }

    fun diagnostic(day: ScheduleDay, shift: Shift) = schedule.diagnostic(day, shift, roster)
    fun assignment(day: ScheduleDay, id: String) = schedule.days.getValue(day).assignments.single { it.slot.id == id }
}

class ManagerScheduleViewModel internal constructor(
    initialState: ManagerScheduleState,
    private val storage: RosterStorage,
    private val repository: ScheduleRepository? = null,
    private val branchId: String = SkajBranchId,
    private val activeWeek: (() -> SchedulingWeek)? = null,
    private val autoPopulateDemo: Boolean = true,
) : ViewModel() {
    constructor(autoPopulateDemo: Boolean = true) : this(
        week = currentRequestWeek(),
        storage = platformRosterStorage,
        autoPopulateDemo = autoPopulateDemo,
        repository = localSchedules,
        activeWeek = ::currentRequestWeek,
    )

    constructor(week: SchedulingWeek, autoPopulateDemo: Boolean = true) :
        this(week, platformRosterStorage, autoPopulateDemo, localSchedules)

    internal constructor(
        week: SchedulingWeek,
        storage: RosterStorage,
        autoPopulateDemo: Boolean = true,
        repository: ScheduleRepository? = null,
        branchId: String = SkajBranchId,
        activeWeek: (() -> SchedulingWeek)? = null,
    ) : this(
        prepareWeek(
            week, storage.loadSavedRoster() ?: DemoBranchFixture.roster, autoPopulateDemo, repository, branchId,
        ),
        storage, repository, branchId, activeWeek, autoPopulateDemo,
    )
    private val mutable = MutableStateFlow(initialState)
    val state = mutable.asStateFlow()
    private val rosterWrites = Mutex()

    fun refreshRequests() {
        mutable.update { current ->
            if (current.savingPublication) return@update current
            val week = activeWeek?.invoke() ?: current.week
            if (week.startsAtMillis != current.week.startsAtMillis) {
                prepareWeek(week, current.roster, autoPopulateDemo, repository, branchId).copy(policy = current.policy)
            } else if (repository != null) {
                val loaded = repository.load(branchId, week)
                if (loaded.isFailure) {
                    return@update current.copy(
                        refreshError = "به‌روزرسانی درخواست‌ها انجام نشد. دوباره تلاش کنید.",
                    )
                }
                val stored = loaded.getOrThrow()
                val published = stored.published
                val continuity = repository.continuity(branchId, week)
                val submissions = mergeRequests(stored.submissions)
                val submissionCounts = stored.submissions.mapValues { it.value.count }
                val storedRequests = readOtherRequests(week, repository, branchId)
                val hasPublishedSchedule = published != null
                val isPublished = current.published && published != null &&
                    published.days == current.schedule.days && published.holidays == current.schedule.holidays
                val updated = current.copy(
                    week = week,
                    schedule = current.schedule.copy(continuity = continuity),
                    submissions = submissions,
                    submissionCounts = submissionCounts,
                    storedRequests = storedRequests,
                    hasPublishedSchedule = hasPublishedSchedule,
                    published = isPublished,
                    refreshError = null,
                )
                if (updated == current) current else updated
            } else {
                current
            }
        }
    }

    fun dismissRefreshError() = mutable.update {
        if (it.refreshError == null) it else it.copy(refreshError = null)
    }

    fun publishSchedule() = changePublication(publish = true)

    fun unpublishSchedule() = changePublication(publish = false)

    private fun changePublication(publish: Boolean) {
        val current = mutable.value
        if (current.savingPublication) return
        if (!mutable.compareAndSet(current, current.copy(savingPublication = true, bannerMessage = null))) return
        viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            val result = when {
                repository != null && publish ->
                    repository.publish(branchId, current.schedule, current.roster, current.submissions)
                repository != null -> repository.withdraw(branchId, current.week)
                publish && current.schedule.hardConflicts(current.roster, current.submissions).isNotEmpty() ->
                    ScheduleWrite.Rejected
                else -> ScheduleWrite.Saved
            }
            mutable.update { latest ->
                when (result) {
                    ScheduleWrite.Saved -> latest.copy(
                        published = publish && latest.schedule == current.schedule && latest.roster == current.roster,
                        hasPublishedSchedule = publish,
                        bannerMessage = if (publish) "برنامه هفته منتشر شد" else "برنامه به پیش‌نویس بازگشت",
                        savingPublication = false,
                    )
                    ScheduleWrite.Rejected -> latest.copy(
                        published = false,
                        bannerMessage = "پیش از انتشار، تداخل‌های برنامه را برطرف کنید.",
                        savingPublication = false,
                    )
                    ScheduleWrite.Failed -> latest.copy(
                        published = !publish && latest.published,
                        bannerMessage = if (publish) "انتشار روی دستگاه ذخیره نشد. دوباره تلاش کنید."
                            else "لغو انتشار روی دستگاه ذخیره نشد. دوباره تلاش کنید.",
                        savingPublication = false,
                    )
                }
            }
        }
    }

    fun openAutoSetup() = mutable.update {
        if (it.savingPublication) it else it.copy(setupOpen = true, selectedSlot = null)
    }
    fun closeAutoSetup() = mutable.update { it.copy(setupOpen = false) }

    fun autoGenerate(config: AutoScheduleConfig = AutoScheduleConfig()) = mutable.update { current ->
        if (current.savingPublication) return@update current
        if (!current.schedule.continuity.available) return@update current.copy(setupOpen = false,
            bannerMessage = current.continuityWarnings.first())
        val planned = current.previewSecondHall(config.secondHallDays)
        val (locks, invalid) = planned.validLocks()
        val released = invalid + current.lockCount() - planned.lockCount()
        val boundaryLock = planned.schedule.days.entries.firstNotNullOfOrNull { (day, seats) ->
            seats.assignments.firstNotNullOfOrNull { seat ->
                if (!seat.locked || seat.staffId == null) null
                else planned.schedule.continuity.conflict(seat.staffId, day, seat.slot.station.shift)
            }
        }
        if (boundaryLock != null) return@update current.copy(setupOpen = false, bannerMessage = boundaryLock)
        val schedule = BranchScheduleSolver.generate(planned.week, planned.roster, planned.submissions,
            planned.holidays, lockedAssignments = locks, config = config.copy(secondHallDays = planned.extraSalonDays),
            continuity = planned.schedule.continuity)
        val message = if (released == 0) "چیدمان انجام شد" else "${released.persianDigits()} قفل ناسازگار باز شد"
        planned.copy(setupOpen = false, leadershipModes = config.leadershipModes.toMap(),
            published = false, schedule = schedule, bannerMessage = "$message · ${schedule.unassignedCount.persianDigits()} جایگاه خالی")
    }

    fun clearUnlocked() = mutable.update { current ->
        if (current.savingPublication) return@update current
        val days = current.schedule.days.mapValues { (_, day) ->
            DaySchedule(day.assignments.map { if (it.locked) it else SlotAssignment(it.slot) })
        }
        current.copy(published = false, schedule = current.schedule.copy(days = days), bannerMessage = "جایگاه‌های بدون قفل پاک شدند")
    }

    fun selectSlot(day: ScheduleDay, slotId: String) = mutable.update { it.copy(selectedSlot = day to slotId) }
    fun clearSelection() = mutable.update { it.copy(selectedSlot = null) }
    fun dismissBanner() = mutable.update { it.copy(bannerMessage = null) }

    fun assignStaff(day: ScheduleDay, slotId: String, staffId: String, lock: Boolean = true) {
        val current = state.value
        val person = current.roster.single { it.id == staffId }
        val station = current.assignment(day, slotId).slot.station
        if (person.role.forbidsStation(station)) {
            mutable.update { it.copy(bannerMessage = person.stationConflict(station)) }
            return
        }
        edit(day, slotId) { SlotAssignment(it.slot, staffId, locked = lock) }
    }

    fun unassignSlot(day: ScheduleDay, slotId: String) = edit(day, slotId) { SlotAssignment(it.slot) }
    fun toggleLock(day: ScheduleDay, slotId: String) = edit(day, slotId) {
        if (it.staffId == null) it else it.copy(locked = !it.locked)
    }

    private fun edit(day: ScheduleDay, id: String, change: (SlotAssignment) -> SlotAssignment) = mutable.update { current ->
        val days = current.schedule.days
        val updated = days.getValue(day).assignments.map { seat ->
            if (seat.slot.id != id) return@map seat
            val replacement = change(seat)
            if (replacement.staffId != null && (replacement.locked || replacement.staffId != seat.staffId)) {
                current.schedule.continuity.conflict(replacement.staffId, day, seat.slot.station.shift)?.let {
                    return@update current.copy(bannerMessage = it)
                }
            }
            replacement
        }
        current.copy(published = false, schedule = current.schedule.copy(days = days + (day to DaySchedule(updated))), bannerMessage = null)
    }

    fun toggleHoliday(day: ScheduleDay) = mutable.update { current ->
        val holiday = day !in current.holidays
        current.rebuild(day, holiday, extraSalon = holiday || day == WeekendDay.Friday)
    }

    fun toggleExtraSalon(day: ScheduleDay) = mutable.update { current ->
        current.rebuild(day, day in current.holidays, day !in current.extraSalonDays)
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
            canCashier = canCashier && !role.hasFixedFourShiftCap,
            canFloor = canFloor && !role.hasFixedFourShiftCap,
            defaultTargetShifts = if (role.hasFixedFourShiftCap) 4 else person.defaultTargetShifts,
        )
    }

    private fun editProfile(
        staffId: String,
        transform: (BranchStaffProfile) -> BranchStaffProfile,
    ) = persistRoster { current ->
        val roster = current.roster.map { if (it.id == staffId) transform(it) else it }
        current.withRoster(roster, staffId)
    }

    fun resetRosterToDemo() = persistRoster {
        it.withRoster(DemoBranchFixture.roster, editedId = null)
    }

    private fun persistRoster(edit: (ManagerScheduleState) -> ManagerScheduleState) {
        viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            rosterWrites.withLock {
                val edited = applyRosterEdit(edit)
                val saved = storage.withWriteContext { storage.saveRoster(edited.roster) }
                mutable.update {
                    it.copy(bannerMessage = if (saved) edited.bannerMessage
                        else "تغییرات فقط در این جلسه اعمال شد. ذخیره روی دستگاه ممکن نشد.")
                }
            }
        }
    }

    private fun applyRosterEdit(edit: (ManagerScheduleState) -> ManagerScheduleState): ManagerScheduleState {
        while (true) {
            val current = mutable.value
            val edited = edit(current)
            if (mutable.compareAndSet(current, edited.copy(bannerMessage = null))) return edited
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

private val demoRequests = DemoBranchFixture.submissions.associateBy { requireNotNull(it.staffId) }

private fun currentRequestWeek() = schedulingWeek(currentEpochMillis())

private fun mergeRequests(stored: Map<String, StaffSubmission>) =
    demoRequests + stored.mapValues { it.value.draft }

private fun readOtherRequests(week: SchedulingWeek, repository: ScheduleRepository?, branchId: String) =
    if (repository == null) emptyMap() else RequestWeekOffsets.filter { it != 0 }.associate { offset ->
        val other = week.shiftedByWeeks(offset, week.locksAtMillis)
        val submissions = repository.load(branchId, other).getOrNull()?.submissions.orEmpty()
        other.startsAtMillis to submissions.mapValues { it.value.draft }
    }

private fun prepareWeek(
    week: SchedulingWeek,
    roster: List<BranchStaffProfile>,
    autoPopulateDemo: Boolean,
    repository: ScheduleRepository?,
    branchId: String,
): ManagerScheduleState {
    val stored = repository?.load(branchId, week)?.getOrNull()
    val initial = ManagerScheduleState(
        week,
        roster = roster,
        submissions = mergeRequests(stored?.submissions.orEmpty()),
        submissionCounts = stored?.submissions.orEmpty().mapValues { it.value.count },
        storedRequests = readOtherRequests(week, repository, branchId),
    )
    val continuity = repository?.continuity(branchId, week) ?: WeekContinuity()
    val published = stored?.published
    return when {
        published != null -> initial.copy(
            schedule = published.copy(continuity = continuity),
            holidays = published.holidays,
            extraSalonDays = published.days.filterValues { day ->
                day.assignments.any { it.slot.station == StationType.Salon && it.slot.index == 2 }
            }.keys,
            published = true,
            hasPublishedSchedule = true,
        )
        autoPopulateDemo && continuity.available -> initial.copy(
            schedule = BranchScheduleSolver.generate(
                initial.week, initial.roster, initial.submissions, initial.holidays,
                config = AutoScheduleConfig(secondHallDays = initial.extraSalonDays), continuity = continuity,
            ),
        )
        else -> initial.copy(schedule = initial.schedule.copy(continuity = continuity))
    }
}
