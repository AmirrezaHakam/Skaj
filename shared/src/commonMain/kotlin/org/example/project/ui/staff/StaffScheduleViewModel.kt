package org.example.project.ui.staff

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlin.uuid.Uuid
import org.example.project.pilot.*
import org.example.project.ScheduleRepository
import org.example.project.ScheduleWrite
import org.example.project.SkajBranchId
import org.example.project.localSchedules
import org.example.project.domain.scheduling.WeekContinuity
import org.example.project.domain.ScheduleDraft
import org.example.project.domain.ScheduleError
import org.example.project.domain.SchedulingWeek
import org.example.project.domain.StaffPolicyConfig
import org.example.project.domain.currentEpochMillis
import org.example.project.domain.schedulingWeek
import org.example.project.domain.shiftedByWeeks
import org.example.project.domain.scheduling.BranchWeekSchedule

data class StaffScheduleState(
    val week: SchedulingWeek,
    val draft: ScheduleDraft = ScheduleDraft(),
    val submittedDraft: ScheduleDraft? = null,
    val simulateLock: Boolean = false,
    val submitCount: Int = 0,
    val reviewing: Boolean = false,
    val staffId: String? = null,
    val policy: StaffPolicyConfig = StaffPolicyConfig(),
    val savingSubmission: Boolean = false,
    val submissionError: String? = null,
    val publishedSchedules: List<BranchWeekSchedule> = emptyList(),
    val refreshError: String? = null,
) {
    val allowedEdits: Int get() = policy.allowedEditsFor(staffId)
    val maxSubmissions: Int get() = policy.maxSubmissions(staffId)
    val remainingEdits: Int get() = policy.remainingEdits(submitCount, staffId)
    val isLockedByEditLimit: Boolean get() = policy.isLockedByEditLimit(submitCount, staffId)
    val canEdit: Boolean get() = !week.isLocked && !isLockedByEditLimit && !savingSubmission

    /** Edits that would remain if the current draft is submitted now. */
    val editsAfterThisSubmit: Int
        get() = if (submitCount == 0) allowedEdits else (remainingEdits - 1).coerceAtLeast(0)
}

private const val DemoUnlockLeadMillis = 24L * 60 * 60 * 1000

class StaffScheduleViewModel internal constructor(
    private val now: () -> Long,
    private val policy: StaffPolicyConfig,
    private val staffId: String?,
    private val isDemo: Boolean,
    private val repository: ScheduleRepository?,
    private val branchId: String = SkajBranchId,
    private val live: BranchClient? = null,
    private val liveWeekId: String? = null,
    private val liveScope: CoroutineScope? = null,
    initial: StaffScheduleState? = null,
    private val onExpired: () -> Unit = {},
) : ViewModel() {
    constructor(
        now: () -> Long = ::currentEpochMillis,
        policy: StaffPolicyConfig = StaffPolicyConfig(),
        staffId: String? = null,
        isDemo: Boolean = false,
    ) : this(now, policy, staffId, isDemo, localSchedules)

    private val mutableState = MutableStateFlow(initial ?: restoreWeek(effectiveWeek(simulateLock = false), false))
    private var requestId = Uuid.random().toString()
    val state = mutableState.asStateFlow()

    fun refreshClock() {
        mutableState.update { it.withCurrentWeek() }
    }

    fun refreshPublishedSchedules() {
        if (live != null) return
        mutableState.update { current ->
            val loaded = loadPublishedSchedules(current.week)
            if (loaded.isFailure) {
                return@update current.copy(
                    refreshError = "بارگذاری برنامهٔ منتشرشده انجام نشد. دوباره تلاش کنید.",
                )
            }
            val publications = loaded.getOrThrow()
            val blocked = closedFriday(publications, current.week)
            current.copy(
                publishedSchedules = publications,
                draft = current.draft.copy(closedPreviousFriday = blocked),
                submittedDraft = current.submittedDraft?.copy(closedPreviousFriday = blocked),
                refreshError = null,
            )
        }
    }

    fun dismissRefreshError() {
        mutableState.update { if (it.refreshError == null) it else it.copy(refreshError = null) }
    }

    fun setSimulatedLock(enabled: Boolean) {
        mutableState.update { it.copy(simulateLock = enabled).withCurrentWeek() }
    }

    fun edit(weekStart: Long, transform: (ScheduleDraft) -> ScheduleDraft) {
        requestId = Uuid.random().toString()
        mutableState.update { previous ->
            val current = previous.withCurrentWeek()
            if (!current.canEdit || current.week.startsAtMillis != weekStart) current
            else current.copy(draft = transform(current.draft), reviewing = false, submissionError = null)
        }
    }

    fun review(weekStart: Long) {
        mutableState.update { previous ->
            val current = previous.withCurrentWeek()
            if (current.week.startsAtMillis == weekStart && current.canEdit &&
                current.draft != current.submittedDraft && current.draft.errors().isEmpty()
            ) current.copy(reviewing = true) else current
        }
    }

    fun returnToEditor() {
        mutableState.update { if (it.savingSubmission) it else it.copy(reviewing = false) }
    }

    fun confirm(weekStart: Long) = submit(weekStart, requireReview = true)

    fun submit(weekStart: Long): ScheduleError? = submit(weekStart, requireReview = false)

    private fun submit(weekStart: Long, requireReview: Boolean): ScheduleError? {
        while (true) {
            val previous = mutableState.value
            val current = previous.withCurrentWeek()
            val canSubmit = current.canEdit && current.week.startsAtMillis == weekStart &&
                (!requireReview || current.reviewing)
            val error = if (canSubmit) current.draft.errors().firstOrNull() else null
            val isNewSubmission = current.draft != current.submittedDraft
            val shouldSave = canSubmit && error == null && isNewSubmission && staffId != null &&
                (repository != null || live != null)
            val updated = if (canSubmit && error == null) {
                if (shouldSave) current.copy(savingSubmission = true, submissionError = null)
                else current.copy(
                    reviewing = false,
                    submittedDraft = current.draft,
                    submitCount = if (isNewSubmission) current.submitCount + 1 else current.submitCount,
                )
            } else {
                current
            }
            if (mutableState.compareAndSet(previous, updated)) {
                if (shouldSave) saveSubmission(current)
                return error
            }
        }
    }

    private fun saveSubmission(submitting: StaffScheduleState) {
        if (live != null) {
            val id = checkNotNull(liveWeekId)
            checkNotNull(liveScope).launch {
                try {
                    val saved = live.submit(id, submitting, requestId)
                    mutableState.update { it.copy(
                        submittedDraft = saved.draft(policy).copy(closedPreviousFriday = it.draft.closedPreviousFriday), submitCount = saved.number("submit_count").toInt(),
                        savingSubmission = false, reviewing = false, submissionError = null,
                    ) }
                } catch (failure: Exception) {
                    currentCoroutineContext().ensureActive()
                    val status = (failure as? ApiFailure)?.status
                    if (status == 401) onExpired()
                    val latest = if (status == 409) {
                        try {
                            live.load(id).takeIf { it.active?.id == id }?.staffState(live.member)
                        } catch (retry: Exception) {
                            currentCoroutineContext().ensureActive()
                            if ((retry as? ApiFailure)?.status == 401) onExpired()
                            null
                        }
                    } else null
                    if (latest != null) requestId = Uuid.random().toString()
                    mutableState.update { it.copy(
                        submittedDraft = latest?.submittedDraft ?: it.submittedDraft,
                        submitCount = latest?.submitCount ?: it.submitCount,
                        savingSubmission = false, reviewing = false,
                        submissionError = when (status) {
                            409 -> "درخواست جدیدتری ثبت شده است. پیش از ارسال دوباره بررسی کنید."
                            403 -> "مهلت یا تعداد ویرایش مجاز پایان یافته است."
                            400 -> "روزها و شیفت‌های انتخابی را بررسی کنید."
                            else -> "ثبت تأیید نشد. اتصال را بررسی و دوباره تلاش کنید."
                        },
                    ) }
                }
            }
            return
        }
        val repository = requireNotNull(repository)
        val staffId = requireNotNull(staffId)
        viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            val result = repository.submit(branchId, submitting.week, staffId, submitting.draft, submitting.submitCount)
            mutableState.update { current ->
                if (current.week.startsAtMillis != submitting.week.startsAtMillis) return@update current
                when (result) {
                    ScheduleWrite.Saved -> current.copy(
                        submittedDraft = submitting.draft,
                        submitCount = submitting.submitCount + 1,
                        reviewing = false,
                        savingSubmission = false,
                    )
                    ScheduleWrite.Rejected -> {
                        val latest = repository.load(branchId, current.week).getOrNull()?.submissions?.get(staffId)
                        current.copy(
                            submittedDraft = latest?.draft?.copy(policy = policy,
                                closedPreviousFriday = current.draft.closedPreviousFriday) ?: current.submittedDraft,
                            submitCount = latest?.count ?: current.submitCount,
                            savingSubmission = false,
                            submissionError = "درخواست جدیدتری ثبت شده است. پیش از تلاش دوباره آن را بررسی کنید.",
                        )
                    }
                    ScheduleWrite.Failed -> current.copy(
                        savingSubmission = false,
                        submissionError = "درخواست روی دستگاه ذخیره نشد. دوباره تلاش کنید.",
                    )
                }
            }
        }
    }

    private fun effectiveWeek(simulateLock: Boolean): SchedulingWeek {
        val realWeek = schedulingWeek(now())
        return when {
            simulateLock -> schedulingWeek(realWeek.locksAtMillis)
            isDemo && realWeek.isLocked -> schedulingWeek(realWeek.locksAtMillis - DemoUnlockLeadMillis)
            else -> realWeek
        }
    }

    private fun StaffScheduleState.withCurrentWeek(): StaffScheduleState {
        if (live != null) {
            val refreshed = org.example.project.domain.schedulingWeekStartingAt(week.startsAtMillis, now())
            return copy(week = refreshed.copy(dates = week.dates, rangeLabel = week.rangeLabel),
                reviewing = reviewing && !refreshed.isLocked)
        }
        val effectiveWeek = effectiveWeek(simulateLock)
        return if (week.startsAtMillis == effectiveWeek.startsAtMillis) copy(week = effectiveWeek, reviewing = reviewing && !effectiveWeek.isLocked)
        else restoreWeek(effectiveWeek, simulateLock)
    }

    private fun closedFriday(publications: List<BranchWeekSchedule>, week: SchedulingWeek): Boolean {
        val previous = publications.firstOrNull { it.week.startsAtMillis < week.startsAtMillis }
        return staffId != null && WeekContinuity.from(previous).closedFriday(staffId)
    }

    private fun restoreWeek(week: SchedulingWeek, simulated: Boolean): StaffScheduleState {
        val saved = staffId?.let { repository?.load(branchId, week)?.getOrNull()?.submissions?.get(it) }
        val publications = publishedSchedules(week)
        val blocked = closedFriday(publications, week)
        val draft = saved?.draft?.copy(policy = policy, closedPreviousFriday = blocked)
        return StaffScheduleState(
            week = week,
            draft = draft ?: ScheduleDraft(policy = policy, staffId = staffId, closedPreviousFriday = blocked),
            submittedDraft = draft,
            submitCount = saved?.count ?: 0,
            simulateLock = simulated,
            staffId = staffId,
            policy = policy,
            publishedSchedules = publications,
        )
    }

    private fun publishedSchedules(week: SchedulingWeek): List<BranchWeekSchedule> =
        loadPublishedSchedules(week).getOrDefault(emptyList())

    private fun loadPublishedSchedules(week: SchedulingWeek): Result<List<BranchWeekSchedule>> {
        if (staffId == null || repository == null) return Result.success(emptyList())
        val weeks = listOf(week.shiftedByWeeks(-1, now()), week)
        val loaded = mutableListOf<BranchWeekSchedule>()
        for (target in weeks) {
            val result = repository.load(branchId, target)
            if (result.isFailure) return Result.failure(result.exceptionOrNull() ?: IllegalStateException("Load failed"))
            result.getOrNull()?.published?.let { loaded += it }
        }
        return Result.success(loaded)
    }
}
