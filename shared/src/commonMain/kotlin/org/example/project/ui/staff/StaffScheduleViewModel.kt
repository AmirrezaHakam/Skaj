package org.example.project.ui.staff

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.example.project.domain.ScheduleDraft
import org.example.project.domain.ScheduleError
import org.example.project.domain.SchedulingWeek
import org.example.project.domain.StaffPolicyConfig
import org.example.project.domain.currentEpochMillis
import org.example.project.domain.schedulingWeek

data class StaffScheduleState(
    val week: SchedulingWeek,
    val draft: ScheduleDraft = ScheduleDraft(),
    val submittedDraft: ScheduleDraft? = null,
    val simulateLock: Boolean = false,
    val submitCount: Int = 0,
    val reviewing: Boolean = false,
    val staffId: String? = null,
    val policy: StaffPolicyConfig = StaffPolicyConfig(),
) {
    val allowedEdits: Int get() = policy.allowedEditsFor(staffId)
    val maxSubmissions: Int get() = policy.maxSubmissions(staffId)
    val remainingEdits: Int get() = policy.remainingEdits(submitCount, staffId)
    val isLockedByEditLimit: Boolean get() = policy.isLockedByEditLimit(submitCount, staffId)
    val canEdit: Boolean get() = !week.isLocked && !isLockedByEditLimit

    /** Edits that would remain if the current draft is submitted now. */
    val editsAfterThisSubmit: Int
        get() = if (submitCount == 0) allowedEdits else (remainingEdits - 1).coerceAtLeast(0)
}

private const val DemoUnlockLeadMillis = 24L * 60 * 60 * 1000

class StaffScheduleViewModel(
    private val now: () -> Long = ::currentEpochMillis,
    private val policy: StaffPolicyConfig = StaffPolicyConfig(),
    private val staffId: String? = null,
    private val isDemo: Boolean = false,
) : ViewModel() {
    private val mutableState = MutableStateFlow(
        StaffScheduleState(
            week = effectiveWeek(simulateLock = false),
            draft = ScheduleDraft(policy = policy, staffId = staffId),
            staffId = staffId,
            policy = policy,
        ),
    )
    val state = mutableState.asStateFlow()

    fun refreshClock() {
        mutableState.update { it.withCurrentWeek() }
    }

    fun setSimulatedLock(enabled: Boolean) {
        mutableState.update { it.copy(simulateLock = enabled).withCurrentWeek() }
    }

    fun edit(weekStart: Long, transform: (ScheduleDraft) -> ScheduleDraft) {
        mutableState.update { previous ->
            val current = previous.withCurrentWeek()
            if (!current.canEdit || current.week.startsAtMillis != weekStart) current
            else current.copy(draft = transform(current.draft), reviewing = false)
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
        mutableState.update { it.copy(reviewing = false) }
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
            val updated = if (canSubmit && error == null) {
                current.copy(
                    reviewing = false,
                    submittedDraft = current.draft,
                    submitCount = if (isNewSubmission) current.submitCount + 1 else current.submitCount,
                )
            } else {
                current
            }
            if (mutableState.compareAndSet(previous, updated)) return error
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
        val effectiveWeek = effectiveWeek(simulateLock)
        return if (week.startsAtMillis == effectiveWeek.startsAtMillis) copy(week = effectiveWeek, reviewing = reviewing && !effectiveWeek.isLocked)
        else StaffScheduleState(
            week = effectiveWeek,
            draft = ScheduleDraft(policy = policy, staffId = staffId),
            simulateLock = simulateLock,
            staffId = staffId,
            policy = policy,
        )
    }
}
