package org.example.project.ui.manager

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.example.project.domain.StaffPolicyConfig

data class ManagerPolicyStaff(val id: String, val name: String)

data class ManagerPolicyUiState(
    val policy: StaffPolicyConfig = StaffPolicyConfig(),
    val staff: List<ManagerPolicyStaff> = emptyList(),
) {
    fun offDaysFor(target: Int, staffId: String? = null): Int = policy.offDaysForTarget(target, staffId)

    fun bonusEditsFor(staffId: String): Int = policy.staffOverrides[staffId]?.bonusEdits ?: 0
}

/**
 * State holder the Manager Panel can bind to for editing café-wide and per-staff policy.
 * The callbacks are intentionally free of UI concerns so the next stage can render any controls.
 */
class ManagerPolicyController(
    initialPolicy: StaffPolicyConfig = StaffPolicyConfig(),
    staff: List<ManagerPolicyStaff> = emptyList(),
) {
    private val mutableState = MutableStateFlow(ManagerPolicyUiState(initialPolicy, staff))
    val state = mutableState.asStateFlow()

    fun setGlobalOffDays(target: Int, offDays: Int) =
        updatePolicy { it.withGlobalOffDayRule(target, offDays) }

    fun setAllowedPostSubmitEdits(edits: Int) =
        updatePolicy { it.copy(allowedPostSubmitEdits = edits) }

    fun setStaffOffDays(staffId: String, target: Int, offDays: Int) =
        updatePolicy { it.withStaffOffDayRule(staffId, target, offDays) }

    fun clearStaffOffDays(staffId: String, target: Int) =
        updatePolicy { it.clearStaffOffDayRule(staffId, target) }

    fun setStaffBonusEdits(staffId: String, bonusEdits: Int) =
        updatePolicy { it.withStaffBonusEdits(staffId, bonusEdits) }

    fun resetToDefaults() = updatePolicy { StaffPolicyConfig() }

    private fun updatePolicy(transform: (StaffPolicyConfig) -> StaffPolicyConfig) {
        mutableState.update { it.copy(policy = transform(it.policy)) }
    }
}

@Composable
fun rememberManagerPolicyController(
    initialPolicy: StaffPolicyConfig = StaffPolicyConfig(),
    staff: List<ManagerPolicyStaff> = emptyList(),
): ManagerPolicyController = remember { ManagerPolicyController(initialPolicy, staff) }
