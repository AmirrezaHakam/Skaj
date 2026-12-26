package org.example.project

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.*
import org.example.project.domain.*
import org.example.project.domain.scheduling.*

internal const val SkajBranchId = "skaj"
internal val localSchedules = ScheduleRepository(::platformScheduleStorage)

internal data class StaffSubmission(val draft: ScheduleDraft, val count: Int) {
    init { require(count > 0) }
}

internal data class StoredScheduleWeek(
    val submissions: Map<String, StaffSubmission> = emptyMap(),
    val published: BranchWeekSchedule? = null,
)

internal enum class ScheduleWrite { Saved, Rejected, Failed }

/** Owns read-modify-write transactions shared by the staff and manager flows. */
internal class ScheduleRepository(private val storageForKey: (String) -> RosterStorage) {
    private val writes = Mutex()

    fun load(branchId: String, week: SchedulingWeek): Result<StoredScheduleWeek> =
        runCatching { storage(branchId, week).loadWeek(week) }

    fun continuity(branchId: String, week: SchedulingWeek): WeekContinuity {
        fun adjacent(offset: Int) = load(branchId, week.shiftedByWeeks(offset, week.locksAtMillis))
        val previous = adjacent(-1).getOrElse { return WeekContinuity(available = false) }
        val next = adjacent(1).getOrElse { return WeekContinuity(available = false) }
        return WeekContinuity.from(previous.published, next.published)
    }

    suspend fun submit(
        branchId: String,
        week: SchedulingWeek,
        staffId: String,
        draft: ScheduleDraft,
        previousCount: Int,
    ): ScheduleWrite {
        require(staffId.isNotBlank())
        val ownedDraft = draft.copy(staffId = staffId)
        if (previousCount !in 0 until ownedDraft.policy.maxSubmissions(staffId) || ownedDraft.errors().isNotEmpty()) {
            return ScheduleWrite.Rejected
        }
        val savedDraft = ownedDraft.copy(policy = StaffPolicyConfig(), closedPreviousFriday = false)
        val submission = StaffSubmission(savedDraft, previousCount + 1)
        return update(branchId, week) { current ->
            val existing = current.submissions[staffId]
            when {
                existing == submission -> current
                (existing?.count ?: 0) != previousCount -> null
                else -> current.copy(submissions = current.submissions + (staffId to submission))
            }
        }
    }

    suspend fun publish(
        branchId: String,
        schedule: BranchWeekSchedule,
        roster: List<BranchStaffProfile>,
        seedSubmissions: Map<String, ScheduleDraft>,
    ): ScheduleWrite = update(branchId, schedule.week) { current ->
        val submissions = seedSubmissions + current.submissions.mapValues { it.value.draft }
        val latest = continuity(branchId, schedule.week)
        if (!latest.available || latest != schedule.continuity) return@update null
        if (schedule.hardConflicts(roster, submissions).isEmpty()) current.copy(published = schedule) else null
    }

    suspend fun withdraw(branchId: String, week: SchedulingWeek): ScheduleWrite =
        update(branchId, week) { it.copy(published = null) }

    private fun storage(branchId: String, week: SchedulingWeek): RosterStorage {
        require(branchId.isNotBlank())
        val branch = branchId.encodeToByteArray().toHexString()
        return storageForKey("skaj.schedule.v1.$branch.${week.startsAtMillis}")
    }

    private suspend fun update(
        branchId: String,
        week: SchedulingWeek,
        transform: (StoredScheduleWeek) -> StoredScheduleWeek?,
    ): ScheduleWrite = writes.withLock {
        try {
            val storage = storage(branchId, week)
            storage.withWriteContext {
                val current = storage.loadWeek(week)
                val updated = transform(current)
                when {
                    updated == null -> ScheduleWrite.Rejected
                    updated == current || storage.write(updated.toJson().toString()) -> ScheduleWrite.Saved
                    else -> ScheduleWrite.Failed
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            ScheduleWrite.Failed
        }
    }
}

private val daysByName = scheduleDays.associateBy { it.persistenceName }
private val ScheduleDay.persistenceName: String
    get() = when (this) {
        is Weekday -> name
        is WeekendDay -> name
    }

private fun RosterStorage.loadWeek(week: SchedulingWeek): StoredScheduleWeek {
    val json = read() ?: return StoredScheduleWeek()
    val fields = Json.parseToJsonElement(json).jsonObject
    return StoredScheduleWeek(
        submissions = fields.getValue("submissions").jsonObject.mapValues { (staffId, value) ->
            val submission = value.jsonObject
            val selections = submission.getValue("days").jsonObject.map { (day, selection) ->
                val entry = selection.jsonObject
                daysByName.getValue(day) to DaySelection(
                    shifts = entry.getValue("shifts").jsonArray.map { Shift.valueOf(it.jsonPrimitive.content) }.toSet(),
                    off = entry.getValue("off").jsonPrimitive.boolean,
                    note = entry.getValue("note").jsonPrimitive.content,
                    specialConditions = entry.getValue("specialConditions").jsonPrimitive.boolean,
                )
            }.toMap()
            StaffSubmission(
                ScheduleDraft(submission.getValue("target").jsonPrimitive.int, selections, staffId = staffId),
                submission.getValue("count").jsonPrimitive.int,
            )
        },
        published = fields.getValue("published").takeUnless { it == JsonNull }?.jsonObject?.toSchedule(week),
    )
}

private fun StoredScheduleWeek.toJson() = buildJsonObject {
    putJsonObject("submissions") {
        for ((staffId, entry) in submissions) putJsonObject(staffId) {
            put("target", entry.draft.target)
            put("count", entry.count)
            putJsonObject("days") {
                for ((day, selection) in entry.draft.selections) putJsonObject(day.persistenceName) {
                    putJsonArray("shifts") { selection.shifts.forEach { add(it.name) } }
                    put("off", selection.off)
                    put("note", selection.note)
                    put("specialConditions", selection.specialConditions)
                }
            }
        }
    }
    put("published", published?.toJson() ?: JsonNull)
}

private fun BranchWeekSchedule.toJson() = buildJsonObject {
    putJsonArray("holidays") { holidays.forEach { add(it.persistenceName) } }
    putJsonObject("days") {
        for ((day, schedule) in days) putJsonArray(day.persistenceName) {
            for (assignment in schedule.assignments) addJsonObject {
                put("id", assignment.slot.id)
                put("station", assignment.slot.station.name)
                put("time", assignment.slot.timeLabel)
                put("index", assignment.slot.index)
                put("staffId", assignment.staffId)
                put("locked", assignment.locked)
                put("reason", assignment.unassignedReason)
            }
        }
    }
}

private fun JsonObject.toSchedule(week: SchedulingWeek): BranchWeekSchedule {
    val days = getValue("days").jsonObject
    return BranchWeekSchedule(
        week,
        holidays = getValue("holidays").jsonArray.map { daysByName.getValue(it.jsonPrimitive.content) }.toSet(),
        days = scheduleDays.associateWith { day ->
            DaySchedule(days.getValue(day.persistenceName).jsonArray.map { value ->
                val entry = value.jsonObject
                SlotAssignment(
                    StationSlot(
                        entry.getValue("id").jsonPrimitive.content,
                        StationType.valueOf(entry.getValue("station").jsonPrimitive.content),
                        entry.getValue("time").jsonPrimitive.content,
                        entry.getValue("index").jsonPrimitive.int,
                    ),
                    entry.getValue("staffId").jsonPrimitive.contentOrNull,
                    entry.getValue("locked").jsonPrimitive.boolean,
                    entry.getValue("reason").jsonPrimitive.contentOrNull,
                )
            })
        },
    )
}
