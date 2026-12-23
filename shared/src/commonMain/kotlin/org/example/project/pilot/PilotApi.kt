package org.example.project.pilot

import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.*
import org.example.project.domain.*

internal fun normalizeCode(input: String): String {
    val code = input.trim().normalizeDigits()
    require(code.matches(Regex("[vV][lL][nN][a-zA-Z0-9]{1,29}")))
    return code.uppercase()
}

internal fun personnelEmail(input: String) = normalizeCode(input).lowercase() + "@skaj.internal"

internal class ApiFailure(val status: Int) : Exception()

internal fun JsonObject.string(key: String) = getValue(key).jsonPrimitive.content
internal fun JsonObject.number(key: String) = getValue(key).jsonPrimitive.long
internal fun JsonObject.flag(key: String) = getValue(key).jsonPrimitive.boolean
internal fun JsonElement.rows() = jsonArray.map { it.jsonObject }
internal fun JsonElement.row() = if (this is JsonArray) single().jsonObject else jsonObject

internal sealed interface Access {
    data object SignedOut : Access
    data object ChangePassword : Access
    class Member(val branch: String, val user: AuthenticatedUser, val role: String, val target: Int) : Access
}

internal class PilotApi(
    private val http: Transport = pilotTransport,
    private val persist: (String?) -> Unit = ::storeSession,
) {
    private val mutex = Mutex()
    private var tokens: JsonObject? = null
    private var code = ""
    var clockOffset = 0L
        private set

    private suspend fun call(
        path: String, method: String, body: JsonObject? = null,
        bearer: String? = null, requestId: String? = null,
    ): JsonElement {
        val response = withTimeout(45000) { http.send(path, method, bearer, body?.toString(), requestId) }
        if (response.status !in 200..299) throw ApiFailure(response.status)
        return if (response.body.isBlank()) JsonNull else Json.parseToJsonElement(response.body)
    }

    private suspend fun accept(response: JsonElement) {
        val result = response.jsonObject
        val session = buildJsonObject {
            put("access_token", result.string("access_token"))
            put("refresh_token", result.string("refresh_token"))
            put("expires_at", result.number("expires_at"))
            put("code", code)
        }
        withContext(Dispatchers.Default) { persist(session.toString()) }
        tokens = session
    }

    private suspend fun bearer(): String = mutex.withLock {
        val session = tokens ?: throw ApiFailure(401)
        if (session.number("expires_at") * 1000 <= currentEpochMillis() + 60000) {
            val refresh = buildJsonObject { put("refresh_token", session.string("refresh_token")) }
            try {
                accept(call("/auth/v1/token?grant_type=refresh_token", "POST", refresh))
            } catch (error: ApiFailure) {
                if (error.status in listOf(400, 401, 403)) throw ApiFailure(401)
                throw error
            }
        }
        checkNotNull(tokens).string("access_token")
    }

    suspend fun login(input: String, password: String): Access {
        code = normalizeCode(input)
        val credentials = buildJsonObject {
            put("email", personnelEmail(input))
            put("password", password)
        }
        accept(call("/auth/v1/token?grant_type=password", "POST", credentials))
        return resolve()
    }

    suspend fun restore(saved: String?): Access {
        if (saved == null) return Access.SignedOut
        val session = Json.parseToJsonElement(saved).jsonObject
        code = normalizeCode(session.string("code"))
        tokens = session
        call("/auth/v1/user", "GET", bearer = bearer())
        return resolve()
    }

    private suspend fun resolve(): Access {
        val gate = rpc("skaj_password_gate").rows().singleOrNull() ?: throw ApiFailure(401)
        if (gate.flag("must_change_password")) return Access.ChangePassword
        val profile = rpc("skaj_me").rows().singleOrNull() ?: throw ApiFailure(401)
        clockOffset = profile.number("server_ms") - currentEpochMillis()
        val role = profile.string("role")
        val userRole = when (role) {
            "manager", "assistant_manager" -> UserRole.Manager
            "barista", "shift_supervisor" -> UserRole.Staff
            else -> throw ApiFailure(403)
        }
        val user = AuthenticatedUser(profile.string("id"), profile.string("display_name"), userRole, code)
        return Access.Member(profile.string("branch_id"), user, role, profile.number("default_target_shifts").toInt())
    }

    suspend fun changePassword(current: String, password: String): Access {
        require(password.length in 8..128 && current != password)
        val body = buildJsonObject {
            put("current", current)
            put("password", password)
        }
        val response = call("/functions/v1/first-password", "POST", body, bearer())
        if (!response.jsonObject.flag("changed")) throw ApiFailure(503)
        clear()
        return Access.SignedOut
    }

    private suspend fun clear() {
        tokens = null
        code = ""
        withContext(Dispatchers.Default) { persist(null) }
    }

    suspend fun logout() {
        val token = tokens?.string("access_token")
        clear()
        if (token != null) call("/auth/v1/logout?scope=local", "POST", bearer = token)
    }

    suspend fun get(query: String) = call("/rest/v1/$query", "GET", bearer = bearer()).rows()

    suspend fun rpc(name: String, body: JsonObject = buildJsonObject {}) =
        call("/rest/v1/rpc/$name", "POST", body, bearer())

    suspend fun create(body: JsonObject, requestId: String) =
        call("/functions/v1/admin-create-staff", "POST", body, bearer(), requestId).jsonObject
}
