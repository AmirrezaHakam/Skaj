package org.example.project.pilot

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.json.*
import org.example.project.domain.*
import org.example.project.domain.scheduling.*
import org.example.project.ui.staff.StaffScheduleState

internal val roles = mapOf(
    "manager" to StaffRole.Manager, "assistant_manager" to StaffRole.AssistantManager,
    "shift_supervisor" to StaffRole.ShiftSupervisor, "barista" to StaffRole.Barista,
)

internal data class Person(
    val profile: BranchStaffProfile,
    val revision: Long,
    val code: String?,
    val offDaysOverride: Int? = null,
)

internal class OffDayQuotaExceeded(val staffName: String) : IllegalStateException()

internal fun solverDrafts(
    submissions: Map<String, JsonObject>,
    policy: StaffPolicyConfig,
    roster: List<Person>,
): Map<String, ScheduleDraft> {
    val drafts = submissions.mapValues { it.value.draft(policy) }
    for (person in roster) {
        if (person.offDaysOverride == null) continue
        val draft = drafts[person.profile.id] ?: continue
        if (draft.offDays.size > draft.offQuota) throw OffDayQuotaExceeded(person.profile.displayName)
    }
    return drafts
}

internal fun JsonObject.profile() = BranchStaffProfile(
    id = string("id"), displayName = string("display_name"), role = roles.getValue(string("role")),
    starRating = number("star_rating").toInt(), canBakerOpen = flag("can_baker_open"),
    canCashier = flag("can_cashier"), canFloor = flag("can_floor"),
    defaultTargetShifts = number("default_target_shifts").toInt(),
)

internal fun BranchStaffProfile.payload(code: String? = null) = buildJsonObject {
    if (code != null) {
        put("personnel_code", normalizeCode(code))
        put("role", roles.entries.single { it.value == role }.key)
    }
    put("display_name", displayName.trim())
    put("star_rating", starRating)
    put("default_target_shifts", defaultTargetShifts)
    put("can_baker_open", canBakerOpen)
    put("can_cashier", canCashier)
    put("can_floor", canFloor)
}

internal fun BranchStaffProfile.staffPayload(offDaysOverride: Int?, code: String? = null) = buildJsonObject {
    require(offDaysOverride == null || offDaysOverride in 0..maxPersonalOffDays(defaultTargetShifts))
    payload(code).forEach { (key, value) -> put(key, value) }
    put("personal_off_days_override", offDaysOverride?.let(::JsonPrimitive) ?: JsonNull)
}

internal fun ScheduleDraft.selectionsJson() = buildJsonObject {
    selections.forEach { (day, choice) ->
        putJsonObject(scheduleDays.indexOf(day).toString()) {
            putJsonArray("shifts") { choice.shifts.forEach { add(it.name) } }
            put("off", choice.off)
            put("note", choice.note)
            put("specialConditions", choice.specialConditions)
        }
    }
}

internal fun JsonObject.draft(policy: StaffPolicyConfig): ScheduleDraft {
    val choices = getValue("selections").jsonObject.entries.associate { (key, value) ->
        val day = value.jsonObject
        scheduleDays[key.toInt()] to DaySelection(
            shifts = day["shifts"]?.jsonArray.orEmpty().map { Shift.valueOf(it.jsonPrimitive.content) }.toSet(),
            off = day["off"]?.jsonPrimitive?.boolean ?: false,
            note = day["note"]?.jsonPrimitive?.content.orEmpty(),
            specialConditions = day["specialConditions"]?.jsonPrimitive?.boolean ?: false,
        )
    }
    return ScheduleDraft(number("target").toInt(), choices, policy, string("staff_id"))
}

private fun JsonObject.quotas() = this["offDaysByTarget"]?.jsonObject?.entries?.associate {
    it.key.toInt() to it.value.jsonPrimitive.int
}

private fun JsonObject.policy() = StaffPolicyConfig(
    quotas() ?: StaffPolicyConfig().offDaysByTarget,
    this["allowedPostSubmitEdits"]?.jsonPrimitive?.int ?: 1,
    this["staffOverrides"]?.jsonObject.orEmpty().mapValues { (_, value) ->
        StaffPolicyOverride(value.jsonObject.quotas().orEmpty(), value.jsonObject["bonusEdits"]?.jsonPrimitive?.int ?: 0)
    },
)

internal fun JsonObject.livePolicy(): StaffPolicyConfig {
    val policy = policy()
    val defaults = StaffPolicyConfig.DefaultOffDaysByTarget
    // Older pilot weeks stored this map as their generated default.
    val stored = policy.offDaysByTarget.takeUnless { it == mapOf(4 to 2, 5 to 1, 6 to 1) }.orEmpty()
    return policy.copy(offDaysByTarget = defaults + stored)
}

internal fun JsonObject.week(now: Long): SchedulingWeek {
    val dates = getValue("dates").jsonArray.map { date ->
        val parts = date.jsonArray.map { it.jsonPrimitive.int }
        JalaliDate(parts[0], parts[1], parts[2])
    }
    val week = schedulingWeekStartingAt(number("starts_at_ms"), now)
    require(dates.size == 7 && week.locksAtMillis == number("locks_at_ms"))
    return week.copy(dates = scheduleDays.zip(dates).toMap(), rangeLabel = string("range_label"))
}

internal fun List<JsonObject>.schedule(week: SchedulingWeek) = BranchWeekSchedule(
    week, days = scheduleDays.associateWith { day ->
        val seats = filter { it.number("day").toInt() == scheduleDays.indexOf(day) }
        DaySchedule(seats.map {
            SlotAssignment(
                StationSlot(it.string("slot_id"), StationType.valueOf(it.string("station")),
                    it.string("time_label"), it.number("slot_index").toInt()),
                it["staff_id"]?.jsonPrimitive?.contentOrNull, it.flag("locked"),
                it["unassigned_reason"]?.jsonPrimitive?.contentOrNull,
            )
        })
    },
)

internal fun BranchWeekSchedule.seats() = buildJsonArray {
    days.forEach { (day, schedule) ->
        schedule.assignments.forEach { seat ->
            addJsonObject {
                put("day", scheduleDays.indexOf(day))
                put("slot_id", seat.slot.id)
                put("station", seat.slot.station.name)
                put("time_label", seat.slot.timeLabel)
                put("slot_index", seat.slot.index)
                put("staff_id", seat.staffId)
                put("locked", seat.locked)
                put("unassigned_reason", seat.unassignedReason)
            }
        }
    }
}

internal class LiveWeek(val row: JsonObject, val week: SchedulingWeek) {
    val id = row.string("id")
    val published = row["published_at"] != JsonNull
    val archived = row["archived_at"]?.let { it != JsonNull } == true
    val version get() = row.number("draft_version")
    val isPublished get() = published && row["published_version"] == row["draft_version"]
    val predecessor get() = row["draft_predecessor_version"]?.jsonPrimitive?.longOrNull
    fun days(key: String) = row.getValue(key).jsonArray.map { scheduleDays[it.jsonPrimitive.int] }.toSet()
}

internal class BranchData(
    val weeks: List<LiveWeek>,
    val active: LiveWeek?,
    val roster: List<Person>,
    val submissions: Map<String, JsonObject>,
    val policy: StaffPolicyConfig,
    val assignments: List<JsonObject>,
    val continuity: WeekContinuity = WeekContinuity(),
    val snapshot: JsonObject? = null,
) {
    fun defaultOffDays(target: Int, staffId: String?): Int =
        (active?.row?.get("policy")?.jsonObject?.livePolicy() ?: StaffPolicyConfig()).offDaysForTarget(target, staffId)

    fun staffState(member: Access.Member): StaffScheduleState {
        val week = checkNotNull(active)
        val saved = submissions[member.user.id]
        val blocked = continuity.closedFriday(member.user.id)
        val draft = saved?.draft(policy)?.copy(closedPreviousFriday = blocked)
        return StaffScheduleState(
            week.week, draft ?: ScheduleDraft(member.target, policy = policy, staffId = member.user.id, closedPreviousFriday = blocked),
            submittedDraft = draft, staffId = member.user.id, policy = policy,
            submitCount = saved?.number("submit_count")?.toInt() ?: 0,
            publishedSchedules = weeks.filter { it.published }.map { published ->
                assignments.filter { it.string("week_id") == published.id }.schedule(published.week)
            },
        )
    }

    fun workbook(schedule: BranchWeekSchedule, preview: Boolean): ScheduleWorkbook {
        val live = checkNotNull(active)
        val frozen = snapshot?.takeUnless { preview }
        val config = frozen?.getValue("config")?.jsonObject
        val staff = config?.getValue("roster_snapshot")?.rows()?.map { it.profile() } ?: roster.map { it.profile }
        val requests = frozen?.getValue("requests")?.rows()?.associateBy { it.string("staff_id") } ?: submissions
        val rules = config?.getValue("policy")?.jsonObject?.policy() ?: policy
        val status = when {
            preview -> "پیش‌نمایش"
            live.archived -> "بایگانی"
            live.isPublished -> "منتشرشده"
            else -> "پیش‌نویس"
        }
        return ScheduleWorkbook(schedule, staff, requests.mapValues { it.value.draft(rules) },
            requests.mapValues { it.value.number("submit_count").toInt() },
            if (preview && live.isPublished) live.version + 1 else live.version, status)
    }

    fun review(): BranchWeekSchedule {
        val live = checkNotNull(active)
        return assignments.schedule(live.week).copy(holidays = live.days("holidays"),
            continuity = continuity)
    }

    fun generate(): BranchWeekSchedule {
        val live = checkNotNull(active)
        val row = live.row
        check(!live.archived)
        val modes = row.getValue("leadership_modes").jsonObject.mapValues {
            LeadershipScheduleMode.valueOf(it.value.jsonPrimitive.content)
        }
        val picks = row.getValue("leadership_pre_assignments").jsonObject.mapValues { (_, entries) ->
            entries.jsonArray.map {
                SlotRef(scheduleDays[it.jsonObject.number("day").toInt()], it.jsonObject.string("slotId"))
            }.toSet()
        }
        val config = AutoScheduleConfig(modes, picks,
            if (row["second_hall_days"] == JsonNull) null else live.days("second_hall_days"))
        val locks = assignments.filter { it.flag("locked") && it["staff_id"] != JsonNull }
            .groupBy { scheduleDays[it.number("day").toInt()] }
            .mapValues { (_, seats) -> seats.associate { it.string("slot_id") to it.string("staff_id") } }
        return BranchScheduleSolver.generate(live.week, roster.map { it.profile },
            solverDrafts(submissions, policy, roster), live.days("holidays"), live.days("extra_salon_days"),
            locks, config, continuity)
    }
}

internal class BranchClient(
    private val liveApi: PilotApi?,
    val member: Access.Member,
    private val demo: DemoPilotClient? = null,
) {
    val api: PilotApi get() = liveApi ?: throw ApiFailure(503)
    private val branch = member.branch
    fun now() = demo?.now ?: (currentEpochMillis() + api.clockOffset)

    // No archive filter or nearest-earlier fallback: a gap cannot turn an older Friday into yesterday.
    internal suspend fun history(week: SchedulingWeek): WeekContinuity {
        val previous = week.shiftedByWeeks(-1, now())
        val next = week.shiftedByWeeks(1, now())
        val adjacent = api.get("schedule_weeks?branch_id=eq.$branch" +
            "&starts_at_ms=in.(${previous.startsAtMillis},${next.startsAtMillis})" +
            "&published_version=not.is.null&select=id,starts_at_ms,published_version,schema_version")
        suspend fun published(date: SchedulingWeek): BranchWeekSchedule? {
            val row = adjacent.singleOrNull { it.number("starts_at_ms") == date.startsAtMillis } ?: return null
            require(row.number("schema_version") == 1L)
            val version = row.number("published_version")
            val seats = api.get("schedule_assignments?branch_id=eq.$branch&week_id=eq.${row.string("id")}" +
                "&version=eq.$version&order=day,slot_id")
            require(seats.map { it.number("day") }.toSet() == (0L..6L).toSet())
            return seats.schedule(date)
        }
        val version = adjacent.find { it.number("starts_at_ms") == previous.startsAtMillis }?.number("published_version")
        return WeekContinuity.from(published(previous), published(next), version ?: 0)
    }

    suspend fun load(selected: String? = null): BranchData {
        demo?.let { return it.load() }
        val admin = member.user.role == UserRole.Manager
        val args = buildJsonObject { put("p_branch", branch) }
        val rows = if (admin) api.get("schedule_weeks?branch_id=eq.$branch&select=archived_at,draft_predecessor_version," +
            "id,starts_at_ms,locks_at_ms,dates,range_label,published_at,revision,draft_version,published_version," +
            "holidays,extra_salon_days,second_hall_days,leadership_modes,leadership_pre_assignments,policy,schema_version")
        else api.rpc("skaj_week_status", args).rows()
        val now = now()
        val weeks = rows.filter { admin || (it["archived_at"] == JsonNull && it.number("starts_at_ms") + 604800000L > now) }.map {
            if (admin) require(it.number("schema_version") == 1L)
            LiveWeek(it, it.week(now))
        }.sortedBy { it.week.startsAtMillis }
        val active = weeks.find { it.id == selected } ?: weeks.find { !it.archived && it.week.startsAtMillis > now }
            ?: weeks.lastOrNull { !it.archived } ?: weeks.lastOrNull()
        val roster = if (admin) {
            val codes = api.rpc("skaj_personnel_codes", args).rows().associate { it.string("staff_id") to it.string("personnel_code") }
            api.get("staff_profiles?branch_id=eq.$branch&active=eq.true&order=display_name&select=" +
                "id,display_name,role,star_rating,can_baker_open,can_cashier,can_floor,default_target_shifts," +
                "revision,personal_off_days_override")
                .map {
                    Person(it.profile(), it.number("revision"), codes[it.string("id")],
                        it["personal_off_days_override"]?.takeUnless { value -> value == JsonNull }?.jsonPrimitive?.int)
                }
        } else emptyList()
        if (active == null) return BranchData(weeks, null, roster, emptyMap(), StaffPolicyConfig(), emptyList())
        val filter = "branch_id=eq.$branch&week_id=eq.${active.id}"
        val policy = if (admin) roster.fold(active.row.getValue("policy").jsonObject.livePolicy()) { rules, person ->
            rules.withPersonalOffDays(person.profile.id, person.profile.defaultTargetShifts, person.offDaysOverride)
        } else
            api.rpc("skaj_my_policy", buildJsonObject {
                put("p_branch", branch)
                put("p_week", active.id)
            }).jsonObject.policy()
        val requests = api.get("availability_submissions?$filter&select=staff_id,target,selections,submit_count,request_id")
            .associateBy { it.string("staff_id") }
        val seats = if (admin) api.get("schedule_assignments?$filter&version=eq.${active.row.number("draft_version")}&order=day,slot_id")
        else api.get("schedule_assignments?branch_id=eq.$branch&week_id=in.(${weeks.joinToString(",") { it.id }})")
        val history = if (admin) {
            try {
                history(active.week)
            } catch (failure: Exception) {
                currentCoroutineContext().ensureActive()
                if ((failure as? ApiFailure)?.status in listOf(401, 403)) throw failure
                WeekContinuity(available = false)
            }
        } else {
            // RLS exposes only this employee's own published seats, including archived Fridays.
            val previous = active.week.shiftedByWeeks(-1, now)
            val prior = rows.singleOrNull { it.number("starts_at_ms") == previous.startsAtMillis && it["published_at"] != JsonNull }
            WeekContinuity.from(prior?.let {
                api.get("schedule_assignments?branch_id=eq.$branch&week_id=eq.${it.string("id")}").schedule(previous)
            })
        }
        // Draft seats can be replaced under the same version. Never pair them with a stale week.
        val snapshot = if (admin) {
            val select = if (active.isPublished) "version_snapshots" else "revision"
            val checked = api.get("schedule_weeks?branch_id=eq.$branch&id=eq.${active.id}" +
                "&revision=eq.${active.row.number("revision")}&select=$select").singleOrNull() ?: throw ApiFailure(409)
            checked["version_snapshots"]?.jsonObject?.getValue(active.version.toString())?.jsonObject
        } else null
        return BranchData(weeks, active, roster, requests, policy, seats, history, snapshot)
    }

    suspend fun submit(id: String, state: StaffScheduleState, request: String) =
        demo?.submit(state, request) ?: api.rpc("skaj_submit_availability", buildJsonObject {
            put("p_branch", branch)
            put("p_week", id)
            put("p_target", state.draft.target)
            put("p_selections", state.draft.selectionsJson())
            put("p_expected_count", state.submitCount)
            put("p_request", request)
        }).row()

    suspend fun update(person: Person, profile: BranchStaffProfile, offDaysOverride: Int?) {
        demo?.let { return it.update(person, profile, offDaysOverride) }
        api.rpc("skaj_update_staff", buildJsonObject {
            put("p_branch", branch)
            put("p_id", person.profile.id)
            put("p_revision", person.revision)
            put("p_patch", profile.staffPayload(offDaysOverride))
        })
    }

    suspend fun saveDraft(live: LiveWeek, draft: BranchWeekSchedule) {
        demo?.let { return it.saveDraft(draft) }
        api.rpc("skaj_replace_draft", buildJsonObject {
            put("p_branch", branch)
            put("p_week", live.id)
            put("p_revision", live.row.number("revision"))
            put("p_predecessor", draft.continuity.previousVersion)
            put("p_seats", draft.seats())
        })
    }

    suspend fun publish(live: LiveWeek) {
        api.rpc("skaj_publish_week", buildJsonObject {
            put("p_branch", branch)
            put("p_week", live.id)
            put("p_revision", live.row.number("revision"))
        })
    }

    suspend fun cloneWeek(source: LiveWeek): String {
        val next = source.week.shiftedByWeeks(1, now())
        return api.rpc("skaj_clone_week", buildJsonObject {
            put("p_branch", branch)
            put("p_week", source.id)
            put("p_revision", source.row.number("revision"))
            put("p_calendar", next.calendar())
        }).jsonPrimitive.content
    }

    suspend fun archive(live: LiveWeek) {
        api.rpc("skaj_archive_week", buildJsonObject {
            put("p_branch", branch)
            put("p_week", live.id)
            put("p_revision", live.row.number("revision"))
        })
    }

    suspend fun createWeek(loadRoster: List<BranchStaffProfile>): String {
        val week = schedulingWeek(now())
        val result = api.rpc("skaj_save_week", buildJsonObject {
            put("p_branch", branch)
            put("p_week", JsonNull)
            put("p_revision", JsonNull)
            putJsonObject("p_patch") {
                put("starts_at_ms", week.startsAtMillis)
                put("locks_at_ms", week.locksAtMillis)
                week.calendar().forEach { (key, value) -> put(key, value) }
                putJsonObject("policy") {
                    put("allowedPostSubmitEdits", 1)
                    putJsonObject("offDaysByTarget") {
                        StaffPolicyConfig.DefaultOffDaysByTarget.forEach { (target, quota) -> put(target.toString(), quota) }
                    }
                }
                putJsonArray("roster_snapshot") {
                    loadRoster.forEach { person ->
                        addJsonObject {
                            put("id", person.id)
                            put("role", roles.entries.single { it.value == person.role }.key)
                            person.payload().forEach { (key, value) -> put(key, value) }
                        }
                    }
                }
            }
        })
        return result.row().string("id")
    }
}

private fun SchedulingWeek.calendar() = buildJsonObject {
    put("range_label", rangeLabel)
    put("status_label", statusLabel)
    put("compact_status_label", compactStatusLabel)
    putJsonArray("dates") {
        scheduleDays.forEach {
            val date = dates.getValue(it)
            addJsonArray { add(date.year); add(date.month); add(date.day) }
        }
    }
}
