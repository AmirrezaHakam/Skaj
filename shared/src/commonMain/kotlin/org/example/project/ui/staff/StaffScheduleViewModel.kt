package org.example.project.ui.staff

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.example.project.domain.ScheduleDraft
import org.example.project.domain.ScheduleError
import org.example.project.domain.SchedulingWeek
import org.example.project.domain.currentEpochMillis
import org.example.project.domain.schedulingWeek

data class StaffScheduleState(
    val week: SchedulingWeek,
    val draft: ScheduleDraft = ScheduleDraft(),
    val submittedDraft: ScheduleDraft? = null,
    val simulateLock: Boolean = false,
)

class StaffScheduleViewModel(
    private val now: () -> Long = ::currentEpochMillis,
) : ViewModel() {
    private val mutableState = MutableStateFlow(StaffScheduleState(schedulingWeek(now())))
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
            if (current.week.isLocked || current.week.startsAtMillis != weekStart) current
            else current.copy(draft = transform(current.draft))
        }
    }

    fun submit(weekStart: Long): ScheduleError? {
        while (true) {
            val previous = mutableState.value
            val current = previous.withCurrentWeek()
            val canSubmit = !current.week.isLocked && current.week.startsAtMillis == weekStart
            val error = if (canSubmit) current.draft.errors().firstOrNull() else null
            val updated = if (canSubmit && error == null) current.copy(submittedDraft = current.draft) else current
            if (mutableState.compareAndSet(previous, updated)) return error
        }
    }

    private fun StaffScheduleState.withCurrentWeek(): StaffScheduleState {
        val realWeek = schedulingWeek(now())
        val effectiveWeek = if (simulateLock && !realWeek.isLocked) schedulingWeek(realWeek.locksAtMillis) else realWeek
        return if (week.startsAtMillis == effectiveWeek.startsAtMillis) copy(week = effectiveWeek)
        else StaffScheduleState(effectiveWeek, simulateLock = simulateLock)
    }
}
