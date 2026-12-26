package org.example.project.pilot

import kotlin.test.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.example.project.domain.*
import org.example.project.domain.scheduling.*
import org.example.project.ui.staff.StaffScheduleState

class PilotTest {
    @Test
    fun directDemoRouteRequiresOfflineOriginAndOneKnownRole() {
        assertEquals(UserRole.Manager, demoRoleForQuery("", "?demo=manager"))
        assertEquals(UserRole.Staff, demoRoleForQuery("", "?other=1&demo=staff"))
        assertNull(demoRoleForQuery("https://example.invalid", "?demo=manager"))
        assertNull(demoRoleForQuery("https://example.invalid", "?demo=staff"))
        assertNull(demoRoleForQuery("", "?demo=manager&demo=staff"))
        assertNull(demoRoleForQuery("", "?demo=admin"))
        assertNull(demoRoleForQuery("", ""))
    }

    @Test
    fun demoWorkspacesUseFixturesOrRejectTheLiveBuild() = runBlocking<Unit> {
        if (pilotOrigin.isNotBlank()) {
            assertFailsWith<IllegalStateException> { DemoPilotClient(UserRole.Manager) }
        } else {
            val manager = DemoPilotClient(UserRole.Manager).branchClient()
            val staff = DemoPilotClient(UserRole.Staff).branchClient()
            val managerData = manager.load()
            assertTrue(managerData.roster.isNotEmpty())
            assertTrue(managerData.submissions.isNotEmpty())
            val staffState = staff.load().staffState(staff.member)
            assertFalse(staffState.week.isLocked)
            assertEquals(staff.member.user.id, staffState.draft.staffId)
            assertEquals(503, assertFailsWith<ApiFailure> { manager.api }.status)
        }
    }
    @Test
    fun personnelAddressUsesOnePrefix() {
        for (code in listOf(" VLN۱۰۱ ", "vln١٠١", "VlN101")) {
            assertEquals("vln101@skaj.internal", personnelEmail(code))
        }
        assertEquals("vln007a@skaj.internal", personnelEmail("vln۰۰۷a"))
        for (invalid in listOf("", "101", "VLN", "vln10@bad", "vln 101")) {
            assertFailsWith<IllegalArgumentException> { normalizeCode(invalid) }
        }
    }

    private val session = """{"access_token":"test","refresh_token":"refresh","expires_at":4102444800}"""

    @Test
    fun gatedSessionRequiresConfirmedChangeAndFreshLogin() = runBlocking {
        var saved: String? = null
        var gated = true
        var fail = true
        val api = PilotApi(Transport { path, method, token, body, _ ->
            when (path) {
                "/auth/v1/token?grant_type=password" -> {
                    assertEquals("POST", method)
                    val input = Json.parseToJsonElement(body!!).jsonObject
                    assertEquals("vln101@skaj.internal", input.string("email"))
                    if (gated) assertEquals("۱۲test", input.string("password"))
                    HttpResult(200, session)
                }
                "/rest/v1/rpc/skaj_password_gate" -> {
                    assertEquals("test", token)
                    HttpResult(200, """[{"must_change_password":$gated}]""")
                }
                "/functions/v1/first-password" -> {
                    assertTrue(gated)
                    assertEquals("test", token)
                    val input = Json.parseToJsonElement(body!!).jsonObject
                    assertEquals(setOf("current", "password"), input.keys)
                    assertEquals("old", input.string("current"))
                    assertEquals("new-value", input.string("password"))
                    if (fail) HttpResult(503, "") else {
                        gated = false
                        HttpResult(200, """{"changed":true}""")
                    }
                }
                "/rest/v1/rpc/skaj_me" -> {
                    assertFalse(gated)
                    HttpResult(200, """[{"branch_id":"b","id":"p","display_name":"Demo",
                        "role":"assistant_manager","default_target_shifts":4,"server_ms":1000}]""")
                }
                "/auth/v1/logout?scope=local" -> HttpResult(204, "")
                else -> error("Unexpected endpoint")
            }
        }) { saved = it }
        assertEquals(Access.ChangePassword, api.login("vln101", " \n۱۲test\t ", UserRole.Staff))
        assertFailsWith<IllegalArgumentException> { api.changePassword("old", "short") }
        assertFailsWith<IllegalArgumentException> { api.changePassword("new-value ", "\nnew-value") }
        assertFailsWith<ApiFailure> { api.changePassword("old", "new-value") }
        assertNotNull(saved)
        assertTrue(gated)
        fail = false
        assertEquals(Access.SignedOut, api.changePassword(" old\n", "\tnew-value  "))
        assertNull(saved)
        val member = assertIs<Access.Member>(api.login("vln101", "new-value", UserRole.Manager))
        assertEquals(UserRole.Manager, member.user.role)
        assertEquals("assistant_manager", member.role)
        api.logout()
        assertNull(saved)
    }

    @Test
    fun profileRoleMustMatchSelectedTabBeforeSessionIsSaved() = runBlocking {
        var saved: String? = null
        var profileStatus = 200
        var role = "manager"
        val api = PilotApi(Transport { path, _, token, _, _ ->
            when (path) {
                "/auth/v1/token?grant_type=password" -> HttpResult(200, session)
                "/rest/v1/rpc/skaj_password_gate" -> HttpResult(200, """[{"must_change_password":false}]""")
                "/rest/v1/rpc/skaj_me" -> {
                    assertEquals("test", token)
                    HttpResult(profileStatus, """[{"branch_id":"b","id":"p","display_name":"Demo",
                        "role":"$role","default_target_shifts":4,"server_ms":1000}]""")
                }
                else -> error("Unexpected endpoint")
            }
        }) { saved = it }

        for ((tab, roles, message) in listOf(
            Triple(UserRole.Staff, listOf("manager", "assistant_manager"),
                "این حساب مربوط به بخش مدیر است. لطفاً از تب «مدیر» وارد شوید."),
            Triple(UserRole.Manager, listOf("barista", "shift_supervisor"),
                "این حساب مربوط به بخش پرسنل است. لطفاً از تب «پرسنل» وارد شوید."),
        )) {
            for (backendRole in roles) {
                role = backendRole
                val failure = assertFailsWith<RolePathMismatch> { api.login("VLN101", "password", tab) }
                assertEquals(message, failure.messageFa)
                assertNull(saved)
                assertEquals("", api.currentCode)
            }
        }

        profileStatus = 503
        assertEquals(503, assertFailsWith<ApiFailure> { api.login("VLN101", "password", UserRole.Staff) }.status)
        assertNull(saved)
        profileStatus = 200
        val member = assertIs<Access.Member>(api.login("VLN101", "password", UserRole.Staff))
        assertEquals("shift_supervisor", member.role)
        assertEquals("VLN101", Json.parseToJsonElement(assertNotNull(saved)).jsonObject.string("code"))
    }

    @Test
    fun expiredSessionRotatesBeforeRestore() = runBlocking {
        var persisted: String? = null
        val api = PilotApi(Transport { path, _, token, _, _ ->
            when (path) {
                "/auth/v1/token?grant_type=refresh_token" -> HttpResult(200, session)
                "/auth/v1/user" -> {
                    assertEquals("test", token)
                    HttpResult(200, "{}")
                }
                "/rest/v1/rpc/skaj_password_gate" -> HttpResult(200, """[{"must_change_password":true}]""")
                else -> error("Unexpected request")
            }
        }) { persisted = it }
        assertEquals(Access.ChangePassword, api.restore("""{"code":"VLN101","expires_at":1,"refresh_token":"old"}"""))
        assertEquals("refresh", Json.parseToJsonElement(persisted!!).jsonObject.string("refresh_token"))
    }

    @Test
    fun onlyExactAdjacentPublishedVersionsSupplyHistory() = runBlocking {
        val week = schedulingWeek(0)
        val previous = week.shiftedByWeeks(-1, 0)
        val next = week.shiftedByWeeks(1, 0)
        var response = HttpResult(200, "[]")
        val api = PilotApi(Transport { path, _, _, _, _ ->
            when {
                path.startsWith("/auth/v1/token") -> HttpResult(200, session)
                path.endsWith("skaj_password_gate") -> HttpResult(200, """[{"must_change_password":false}]""")
                path.endsWith("skaj_me") -> HttpResult(200, """[{"branch_id":"b","id":"p","display_name":"Demo",
                    "role":"manager","default_target_shifts":4,"server_ms":1000}]""")
                path.startsWith("/rest/v1/schedule_weeks?") -> {
                    assertContains(path, "branch_id=eq.b")
                    assertContains(path, "starts_at_ms=in.(${previous.startsAtMillis},${next.startsAtMillis})")
                    assertContains(path, "published_version=not.is.null")
                    assertFalse("archived_at" in path)
                    response
                }
                path.startsWith("/rest/v1/schedule_assignments?") -> {
                    assertContains(path, "branch_id=eq.b&week_id=eq.prior&version=eq.4&")
                    HttpResult(200, (0..6).joinToString(",", "[", "]") { day ->
                        """{"day":$day,"staff_id":"p","station":"Salon","slot_id":"Salon-1",
                            "slot_index":1,"locked":false,"time_label":"14:30"}"""
                    })
                }
                else -> error("Unexpected endpoint")
            }
        }) {}
        val branch = BranchClient(api, assertIs<Access.Member>(api.login("vln101", "test", UserRole.Manager)))
        assertEquals(WeekContinuity(), branch.history(week))
        response = HttpResult(503, "")
        assertFailsWith<ApiFailure> { branch.history(week) }
        response = HttpResult(200, """[{"id":"prior","starts_at_ms":${previous.startsAtMillis},
            "schema_version":1,"published_version":4,"draft_version":5}]""")
        val history = branch.history(week)
        assertTrue(history.closedFriday("p"))
        assertEquals(4L, history.previousVersion)
    }

    @Test
    fun profileAndAssignmentColumnsMatchPilotSchema() {
        val person = BranchStaffProfile("staff", "Demo", StaffRole.Barista, 3, true)
        val payload = person.payload("vln۱۰۱")
        assertEquals(setOf("display_name", "role", "personnel_code", "star_rating", "can_baker_open",
            "can_cashier", "can_floor", "default_target_shifts"), payload.keys)
        assertEquals("VLN101", payload.string("personnel_code"))
        assertEquals(person, JsonObject(payload + ("id" to JsonPrimitive("staff"))).profile())
        assertFalse("role" in person.payload())
        val week = schedulingWeek(0)
        val vacant = SlotAssignment(StationSlot("Middle-1", StationType.Middle, "08:00", 1), unassignedReason = "gap")
        val schedule = BranchWeekSchedule(week, days = scheduleDays.associateWith {
            DaySchedule(if (it == Weekday.Saturday) listOf(vacant) else emptyList())
        })
        val seat = schedule.seats().single().jsonObject
        assertEquals(setOf("day", "slot_id", "station", "time_label", "slot_index", "staff_id",
            "locked", "unassigned_reason"), seat.keys)
        assertEquals(JsonNull, seat["staff_id"])
        assertEquals(schedule, listOf(seat).schedule(week))
    }

    @Test
    fun unsetPersonalQuotaUsesDefaultsAndExplicitQuotaPreservesBonusEdits() {
        val default = StaffPolicyConfig().withStaffBonusEdits("staff", 2)
        val unset = default.withPersonalOffDays("staff", 4, null)
        assertEquals(listOf(2, 2, 1), shiftTargets.map { unset.offDaysForTarget(it, "staff") })
        val legacy = Json.parseToJsonElement("""{"offDaysByTarget":{"4":2,"5":1,"6":1}}""").jsonObject
        assertEquals(unset.offDaysByTarget, legacy.livePolicy().offDaysByTarget)
        val explicit = default.withPersonalOffDays("staff", 4, 3)
        assertEquals(listOf(3, 2, 1), shiftTargets.map { explicit.offDaysForTarget(it, "staff") })
        assertEquals(3, explicit.allowedEditsFor("staff"))
        assertEquals(2, explicit.offDaysForTarget(4, "other"))
    }

    @Test
    fun solverInputRejectsRequestsAbovePersonalQuotaAndKeepsValidRestDays() {
        val profile = BranchStaffProfile("staff", "Demo", StaffRole.Barista, 3)
        val draft = ScheduleDraft(staffId = profile.id).setOff(Weekday.Saturday, true)
        val submission = mapOf(profile.id to buildJsonObject {
            put("target", draft.target)
            put("staff_id", profile.id)
            put("selections", draft.selectionsJson())
        })
        val person = Person(profile, 1, null, 1)
        val policy = StaffPolicyConfig()
        val reduced = policy.withPersonalOffDays(profile.id, profile.defaultTargetShifts, 0)
        val error = assertFailsWith<OffDayQuotaExceeded> {
            solverDrafts(submission, reduced, listOf(person.copy(offDaysOverride = 0)))
        }
        assertEquals(profile.displayName, error.staffName)
        val accepted = solverDrafts(submission,
            policy.withPersonalOffDays(profile.id, profile.defaultTargetShifts, 1), listOf(person)).getValue(profile.id)
        assertEquals(1, accepted.offQuota)
        assertEquals(listOf(Weekday.Saturday), accepted.offDays)
    }

    @Test
    fun profilePayloadRejectsInvalidQuotasAndSendsNullToClear() {
        val profile = BranchStaffProfile("staff", "Demo", StaffRole.Barista, 3, defaultTargetShifts = 6)
        val key = "personal_off_days_override"
        assertEquals(JsonNull, profile.staffPayload(null)[key])
        assertEquals(JsonPrimitive(0), profile.staffPayload(0, "VLN123")[key])
        for (invalid in listOf(-1, 2)) {
            assertFailsWith<IllegalArgumentException> { profile.staffPayload(invalid) }
            assertFailsWith<IllegalArgumentException> {
                StaffPolicyConfig().withPersonalOffDays(profile.id, 6, invalid)
            }
        }
    }

    @Test
    fun profileQuotaUpdateReportsOfflineFailureAndCanRetry() = runBlocking {
        val profile = BranchStaffProfile("staff", "Demo", StaffRole.Barista, 3)
        val person = Person(profile, 1, "VLN123", 1)
        val bodies = mutableListOf<JsonObject>()
        val api = PilotApi(Transport { path, _, _, body, _ ->
            when (path) {
                "/auth/v1/token?grant_type=password" -> HttpResult(200, session)
                "/rest/v1/rpc/skaj_password_gate" -> HttpResult(200, """[{"must_change_password":false}]""")
                "/rest/v1/rpc/skaj_me" -> HttpResult(200, """[{"branch_id":"b","id":"manager","display_name":"Demo",
                    "role":"manager","default_target_shifts":4,"server_ms":1000}]""")
                "/rest/v1/rpc/skaj_update_staff" -> {
                    bodies += Json.parseToJsonElement(checkNotNull(body)).jsonObject
                    if (bodies.size == 1) throw java.io.IOException("Offline")
                    HttpResult(200, "2")
                }
                else -> error("Unexpected endpoint")
            }
        }, {})
        val member = assertIs<Access.Member>(api.login("VLN123", "test", UserRole.Manager))
        val branch = BranchClient(api, member)
        assertFailsWith<java.io.IOException> { branch.update(person, profile, null) }
        branch.update(person, profile, null)
        assertEquals(bodies[0], bodies[1])
        assertEquals(JsonNull, bodies[1].getValue("p_patch").jsonObject["personal_off_days_override"])
    }

    @Test
    fun submissionUsesExpectedCountAndRetainsDormantSelections() = runBlocking {
        val draft = ScheduleDraft(staffId = "staff")
            .setShift(Weekday.Saturday, Shift.Mid, true).setOff(Weekday.Saturday, true)
            .setNote(Weekday.Saturday, "یادداشت")
        val row = buildJsonObject {
            put("target", 5)
            put("staff_id", "staff")
            put("selections", draft.selectionsJson())
            put("submit_count", 1)
        }
        assertEquals(draft, row.draft(StaffPolicyConfig()))
        var sent: String? = null
        val api = PilotApi(Transport { path, _, _, body, _ ->
            when (path) {
                "/auth/v1/token?grant_type=password" -> HttpResult(200, session)
                "/rest/v1/rpc/skaj_password_gate" -> HttpResult(200, """[{"must_change_password":false}]""")
                "/rest/v1/rpc/skaj_me" -> HttpResult(200, """[{"branch_id":"b","id":"staff","display_name":"Demo",
                    "role":"barista","default_target_shifts":5,"server_ms":1000}]""")
                "/rest/v1/rpc/skaj_submit_availability" -> {
                    if (sent == null) {
                        sent = body
                        throw java.io.IOException("Offline")
                    }
                    assertEquals(sent, body)
                    val input = Json.parseToJsonElement(body!!).jsonObject
                    assertEquals(setOf("p_branch","p_week","p_target","p_selections","p_expected_count","p_request"), input.keys)
                    assertEquals(0L, input.number("p_expected_count"))
                    assertEquals(draft.selectionsJson(), input["p_selections"])
                    HttpResult(200, row.toString())
                }
                else -> error("Unexpected endpoint")
            }
        }) {}
        val branch = BranchClient(api, assertIs<Access.Member>(api.login("vln101", "test", UserRole.Staff)))
        val state = StaffScheduleState(schedulingWeek(0), draft)
        assertFailsWith<java.io.IOException> { branch.submit("week", state, "request") }
        assertEquals(0, state.submitCount)
        assertEquals(1L, branch.submit("week", state, "request").number("submit_count"))
    }
}
