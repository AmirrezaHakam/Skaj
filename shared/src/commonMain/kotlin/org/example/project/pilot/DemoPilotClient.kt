package org.example.project.pilot

import kotlinx.serialization.json.*
import org.example.project.domain.*
import org.example.project.domain.scheduling.*
import org.example.project.ui.staff.StaffScheduleState

internal fun demoRoleForQuery(origin: String, query: String): UserRole? {
    if (origin.isNotBlank()) return null
    val value = query.removePrefix("?").split('&')
        .filter { it.substringBefore('=') == "demo" }.singleOrNull()
        ?.substringAfter('=', "")
    return when (value) {
        "manager" -> UserRole.Manager
        "staff" -> UserRole.Staff
        else -> null
    }
}

internal class DemoPilotClient private constructor(private val role: UserRole, fromLoginButton: Boolean) {
    constructor(role: UserRole) : this(role, fromLoginButton = false)

    init { check(fromLoginButton || pilotOrigin.isBlank()) }

    companion object {
        fun fromLoginButton(role: UserRole) = DemoPilotClient(role, fromLoginButton = true)
    }

    val now = currentEpochMillis()
    private val week = schedulingWeek(now).let {
        if (it.isLocked) it.shiftedByWeeks(1, now) else it
    }
    private val live = LiveWeek(buildJsonObject {
        put("id", "demo-week")
        put("published_at", JsonNull)
        put("draft_version", 1)
        put("draft_predecessor_version", 0)
        put("holidays", JsonArray(emptyList()))
        put("extra_salon_days", JsonArray(emptyList()))
        put("second_hall_days", JsonNull)
        putJsonObject("leadership_modes") {}
        putJsonObject("leadership_pre_assignments") {}
    }, week)
    private val profile = DemoBranchFixture.roster.first {
        it.role == if (role == UserRole.Manager) StaffRole.Manager else StaffRole.Barista
    }
    private val roster = DemoBranchFixture.roster.mapIndexed { index, staff -> Person(staff, 1, "VLN${100 + index}") }
        .associateBy { it.profile.id }.toMutableMap()
    private val requests = DemoBranchFixture.submissions.associate { draft ->
        val id = checkNotNull(draft.staffId)
        id to submission(id, draft, 1, "fixture")
    }.toMutableMap().apply { if (role == UserRole.Staff) remove(profile.id) }
    private var assignments = emptyList<JsonObject>()

    fun branchClient() = BranchClient(null, Access.Member("demo", AuthenticatedUser(
        profile.id, profile.displayName, role, profile.id, isDemo = true,
    ), if (role == UserRole.Manager) "manager" else "barista", profile.defaultTargetShifts), this)

    fun load(): BranchData {
        val people = roster.values.toList()
        val policy = people.fold(StaffPolicyConfig()) { rules, person ->
            rules.withPersonalOffDays(person.profile.id, person.profile.defaultTargetShifts, person.offDaysOverride)
        }
        return BranchData(listOf(live), live, people, requests.toMap(), policy, assignments)
    }

    fun submit(state: StaffScheduleState, request: String): JsonObject {
        check(role == UserRole.Staff)
        val previous = requests[profile.id]
        if (previous?.string("request_id") == request) return previous
        if ((previous?.number("submit_count")?.toInt() ?: 0) != state.submitCount) throw ApiFailure(409)
        return submission(profile.id, state.draft, state.submitCount + 1, request)
            .also { requests[profile.id] = it }
    }

    fun update(person: Person, profile: BranchStaffProfile, offDays: Int?) {
        check(role == UserRole.Manager)
        if (roster[person.profile.id]?.revision != person.revision) throw ApiFailure(409)
        require(offDays == null || offDays in 0..maxPersonalOffDays(profile.defaultTargetShifts))
        roster[person.profile.id] = person.copy(profile = profile, revision = person.revision + 1, offDaysOverride = offDays)
    }

    fun saveDraft(draft: BranchWeekSchedule) {
        check(role == UserRole.Manager)
        assignments = draft.seats().rows()
    }

    private fun submission(id: String, draft: ScheduleDraft, count: Int, request: String) = buildJsonObject {
        put("staff_id", id)
        put("target", draft.target)
        put("selections", draft.selectionsJson())
        put("submit_count", count)
        put("request_id", request)
    }
}
