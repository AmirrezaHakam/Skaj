package org.example.project

import kotlinx.serialization.json.*
import org.example.project.domain.scheduling.BranchStaffProfile
import org.example.project.domain.scheduling.StaffRole

internal const val ROSTER_KEY = "skaj.roster.v3"

internal interface RosterStorage {
    fun read(): String?
    fun write(json: String): Boolean
    suspend fun <T> withWriteContext(action: () -> T): T = action()
}

internal expect val platformRosterStorage: RosterStorage
internal expect fun platformScheduleStorage(key: String): RosterStorage

// Keep the full set of permissions, including explicit overrides of the star-based defaults.
internal fun RosterStorage.saveRoster(roster: List<BranchStaffProfile>): Boolean = runCatching {
    val json = buildJsonArray {
        for (person in roster) addJsonObject {
            put("id", person.id)
            put("displayName", person.displayName)
            put("role", person.role.name)
            put("starRating", person.starRating)
            put("defaultTargetShifts", person.defaultTargetShifts)
            put("canBakerOpen", person.canBakerOpen)
            put("canCashier", person.canCashier)
            put("canFloor", person.canFloor)
        }
    }
    write(json.toString())
}.getOrDefault(false)

internal fun RosterStorage.loadSavedRoster(): List<BranchStaffProfile>? = runCatching {
    val json = read()?.takeIf { it.isNotBlank() } ?: return null
    val ids = mutableSetOf<String>()
    Json.parseToJsonElement(json).jsonArray.map { element ->
        val fields = element.jsonObject
        fun field(key: String, string: Boolean = false): JsonPrimitive =
            fields.getValue(key).jsonPrimitive.also { require(it.isString == string) }
        val id = field("id", string = true).content
        val name = field("displayName", string = true).content
        require(id.isNotBlank() && ids.add(id) && name.isNotBlank())
        val role = StaffRole.valueOf(field("role", string = true).content)
        BranchStaffProfile(
            id = id,
            displayName = name,
            role = role,
            starRating = field("starRating").int,
            defaultTargetShifts = field("defaultTargetShifts").int,
            canBakerOpen = field("canBakerOpen").boolean,
            canCashier = field("canCashier").boolean && !role.hasFixedFourShiftCap,
            canFloor = field("canFloor").boolean && !role.hasFixedFourShiftCap,
        )
    }.takeIf { it.isNotEmpty() }
}.getOrNull()
