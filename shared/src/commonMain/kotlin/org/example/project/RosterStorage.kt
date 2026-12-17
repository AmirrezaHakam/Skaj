package org.example.project

import kotlinx.serialization.json.*
import org.example.project.domain.scheduling.BranchStaffProfile
import org.example.project.domain.scheduling.StaffRole

internal const val ROSTER_KEY = "skaj.roster.v1"

internal interface RosterStorage {
    fun read(): String?
    fun write(json: String)
}

internal expect val platformRosterStorage: RosterStorage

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
}.isSuccess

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
        BranchStaffProfile(
            id = id,
            displayName = name,
            role = StaffRole.valueOf(field("role", string = true).content),
            starRating = field("starRating").int,
            defaultTargetShifts = field("defaultTargetShifts").int,
            canBakerOpen = field("canBakerOpen").boolean,
            canCashier = field("canCashier").boolean,
            canFloor = field("canFloor").boolean,
        )
    }.takeIf { it.isNotEmpty() }
}.getOrNull()
