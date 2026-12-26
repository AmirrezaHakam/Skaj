package org.example.project.domain

internal fun maxPersonalOffDays(target: Int): Int {
    require(target in shiftTargets)
    return scheduleDays.size - target
}

/** Per-staff overrides for the global café scheduling policy. */
data class StaffPolicyOverride(
    val offDaysByTarget: Map<Int, Int> = emptyMap(),
    val bonusEdits: Int = 0,
) {
    init {
        require(offDaysByTarget.keys.all { it in shiftTargets }) { "Unsupported shift target" }
        require(offDaysByTarget.values.all { it >= 0 }) { "Off-day count cannot be negative" }
        require(bonusEdits >= 0) { "Bonus edits cannot be negative" }
    }
}

/**
 * Café-wide staffing rules.
 *
 * [offDaysByTarget] maps a weekly shift target (4, 5 or 6) to the number of allowed off days.
 * A single [StaffPolicyOverride] can replace either mapping or grant extra post-submit edits.
 */
data class StaffPolicyConfig(
    val offDaysByTarget: Map<Int, Int> = DefaultOffDaysByTarget,
    val allowedPostSubmitEdits: Int = 1,
    val staffOverrides: Map<String, StaffPolicyOverride> = emptyMap(),
) {
    init {
        require(offDaysByTarget.keys.all { it in shiftTargets }) { "Unsupported shift target" }
        require(offDaysByTarget.values.all { it >= 0 }) { "Off-day count cannot be negative" }
        require(allowedPostSubmitEdits >= 0) { "Allowed edits cannot be negative" }
    }

    fun offDaysForTarget(targetShifts: Int, staffId: String? = null): Int {
        require(targetShifts in shiftTargets) { "Unsupported shift target: $targetShifts" }
        val override = staffId?.let { staffOverrides[it]?.offDaysByTarget }
        return override?.get(targetShifts)
            ?: offDaysByTarget[targetShifts]
            ?: (scheduleDays.size - targetShifts).coerceAtLeast(0)
    }

    fun allowedEditsFor(staffId: String? = null): Int =
        allowedPostSubmitEdits + (staffId?.let { staffOverrides[it]?.bonusEdits } ?: 0)

    fun maxSubmissions(staffId: String? = null): Int = 1 + allowedEditsFor(staffId)

    fun isLockedByEditLimit(submitCount: Int, staffId: String? = null): Boolean =
        submitCount >= maxSubmissions(staffId)

    fun remainingEdits(submitCount: Int, staffId: String? = null): Int {
        val allowed = allowedEditsFor(staffId)
        return if (submitCount <= 1) allowed else (allowed - (submitCount - 1)).coerceAtLeast(0)
    }

    fun withGlobalOffDayRule(target: Int, offDays: Int): StaffPolicyConfig {
        require(target in shiftTargets) { "Unsupported shift target: $target" }
        require(offDays >= 0) { "Off-day count cannot be negative" }
        return copy(offDaysByTarget = offDaysByTarget + (target to offDays))
    }

    fun withStaffOffDayRule(staffId: String, target: Int, offDays: Int): StaffPolicyConfig {
        require(staffId.isNotBlank()) { "Staff id cannot be blank" }
        require(target in shiftTargets) { "Unsupported shift target: $target" }
        require(offDays >= 0) { "Off-day count cannot be negative" }
        return withOverride(staffId) { it.copy(offDaysByTarget = it.offDaysByTarget + (target to offDays)) }
    }

    internal fun withPersonalOffDays(staffId: String, defaultTarget: Int, offDays: Int?): StaffPolicyConfig {
        if (offDays == null) return this
        require(offDays in 0..maxPersonalOffDays(defaultTarget)) { "Invalid personal off-day quota" }
        return withOverride(staffId) {
            it.copy(offDaysByTarget = shiftTargets.associateWith { target ->
                minOf(offDays, maxPersonalOffDays(target))
            })
        }
    }

    fun clearStaffOffDayRule(staffId: String, target: Int): StaffPolicyConfig {
        val current = staffOverrides[staffId] ?: return this
        return withOverride(staffId) { it.copy(offDaysByTarget = it.offDaysByTarget - target) }
    }

    fun withStaffBonusEdits(staffId: String, bonusEdits: Int): StaffPolicyConfig {
        require(staffId.isNotBlank()) { "Staff id cannot be blank" }
        require(bonusEdits >= 0) { "Bonus edits cannot be negative" }
        return withOverride(staffId) { it.copy(bonusEdits = bonusEdits) }
    }

    private fun withOverride(
        staffId: String,
        transform: (StaffPolicyOverride) -> StaffPolicyOverride,
    ): StaffPolicyConfig {
        val updated = transform(staffOverrides[staffId] ?: StaffPolicyOverride())
        val overrides = if (updated == StaffPolicyOverride()) staffOverrides - staffId
        else staffOverrides + (staffId to updated)
        return copy(staffOverrides = overrides)
    }

    companion object {
        val DefaultOffDaysByTarget: Map<Int, Int> = mapOf(4 to 2, 5 to 2, 6 to 1)
    }
}
