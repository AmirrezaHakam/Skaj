package org.example.project.ui.staff

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.example.project.domain.ScheduleDraft
import org.example.project.domain.ScheduleError

data class StaffScheduleState(
    val draft: ScheduleDraft = ScheduleDraft(),
    val submittedDraft: ScheduleDraft? = null,
)

class StaffScheduleViewModel : ViewModel() {
    private val mutableState = MutableStateFlow(StaffScheduleState())
    val state = mutableState.asStateFlow()

    fun edit(transform: (ScheduleDraft) -> ScheduleDraft) {
        mutableState.update { it.copy(draft = transform(it.draft)) }
    }

    fun submit(): ScheduleError? {
        while (true) {
            val current = mutableState.value
            current.draft.errors().firstOrNull()?.let { return it }
            if (mutableState.compareAndSet(current, current.copy(submittedDraft = current.draft))) return null
        }
    }
}
