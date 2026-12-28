package org.example.project.ui.manager

import org.example.project.RosterStorage
import org.example.project.ScheduleRepository
import org.example.project.domain.*
import org.example.project.domain.scheduling.DemoBranchFixture
import org.example.project.ui.staff.StaffScheduleViewModel
import kotlin.test.*

class SchedulePersistenceTest {
    private val now = DemoBranchFixture.liveWeekStart - 4 * 86_400_000L
    private val week = schedulingWeek(now)
    private val staffId = "demo-staff-1"
    private val recorded = mutableMapOf<String, String>()
    private var beforeWrite: (() -> Unit)? = null
    private var denied = false
    private var readFailure: (() -> Throwable?)? = null

    private fun repository() = ScheduleRepository { key ->
        object : RosterStorage {
            override fun read(): String? {
                readFailure?.invoke()?.let { throw it }
                return recorded[key]
            }
            override fun write(json: String): Boolean {
                beforeWrite?.invoke()
                if (denied) return false
                recorded[key] = json
                return true
            }
        }
    }

    private fun staff(branchId: String = "branch-a", staffId: String = this.staffId, time: Long = now) =
        StaffScheduleViewModel({ time }, StaffPolicyConfig(), staffId, false, repository(), branchId)

    private fun manager(branchId: String = "branch-a", week: SchedulingWeek = this.week) =
        ManagerScheduleViewModel(week, MemoryRosterStorage(), false, repository(), branchId)

    private fun fillDraft(model: StaffScheduleViewModel) {
        for (day in Weekday.entries) {
            model.edit(week.startsAtMillis) { it.setShift(day, if (day == Weekday.Saturday) Shift.Mid else Shift.Open, true) }
        }
    }

    @Test fun submissionAndRevisionSurviveRecreationAndAppearInTheMatchingManagerWeek() {
        val model = staff()
        fillDraft(model)
        assertNull(model.submit(week.startsAtMillis))
        val first = staff()
        assertEquals(1, first.state.value.submitCount)
        assertEquals(model.state.value.draft, first.state.value.submittedDraft)

        first.edit(week.startsAtMillis) { it.setNote(Weekday.Saturday, "یادداشت جدید") }
        first.submit(week.startsAtMillis)
        first.submit(week.startsAtMillis)
        val restored = staff().state.value
        assertEquals(2, restored.submitCount)
        assertEquals(0, restored.remainingEdits)
        assertEquals(first.state.value.draft, restored.draft)
        assertEquals(restored.draft, manager().state.value.submissions[staffId])
        assertEquals(restored.draft, manager().state.value.requestWeeks.single { it.week == week }.submissions[staffId])
        assertNotEquals(restored.draft, manager("branch-b").state.value.submissions[staffId])
        assertNotEquals(restored.draft, manager(week = week.shiftedByWeeks(1, now)).state.value.submissions[staffId])
        assertEquals(0, staff(staffId = "demo-staff-2").state.value.submitCount)
        assertEquals(0, staff(time = now + 7 * 86_400_000L).state.value.submitCount)
    }

    @Test fun staleSubmissionAndWriteFailureKeepTheAcknowledgedDraftAndAllowRetry() {
        val first = staff()
        val stale = staff()
        fillDraft(first)
        fillDraft(stale)
        denied = true
        first.review(week.startsAtMillis)
        first.confirm(week.startsAtMillis)
        assertTrue(first.state.value.reviewing)
        assertEquals(0, first.state.value.submitCount)
        assertNotNull(first.state.value.submissionError)
        assertNull(staff().state.value.submittedDraft)

        denied = false
        first.confirm(week.startsAtMillis)
        stale.edit(week.startsAtMillis) { it.setNote(Weekday.Saturday, "درخواست قدیمی") }
        stale.submit(week.startsAtMillis)
        assertNotNull(stale.state.value.submissionError)
        assertEquals(1, staff().state.value.submitCount)
        assertEquals(first.state.value.submittedDraft, staff().state.value.submittedDraft)
    }

    @Test fun publicationAcknowledgesWriteBeforeRestoringTheExactWeekInBothFlows() {
        val request = staff()
        fillDraft(request)
        request.submit(week.startsAtMillis)
        val model = manager()
        model.assignStaff(Weekday.Saturday, "OpenBar-1", staffId)
        val snapshot = model.state.value.schedule
        beforeWrite = {
            assertFalse(model.state.value.published)
            assertTrue(model.state.value.savingPublication)
            assertTrue(staff().state.value.publishedSchedules.isEmpty())
        }
        model.publishSchedule()
        beforeWrite = null
        assertTrue(model.state.value.published)
        val restored = manager()
        assertTrue(restored.state.value.published)
        assertEquals(snapshot, restored.state.value.schedule)
        assertEquals(snapshot, staff().state.value.publishedSchedules.single())
        assertEquals(request.state.value.submittedDraft, restored.state.value.submissions[staffId])
        assertTrue(staff("branch-b").state.value.publishedSchedules.isEmpty())

        restored.unassignSlot(Weekday.Saturday, "OpenBar-1")
        assertFalse(restored.state.value.published)
        assertEquals(snapshot, staff().state.value.publishedSchedules.single())
        restored.unpublishSchedule()
        assertFalse(manager().state.value.published)
        assertTrue(staff().state.value.publishedSchedules.isEmpty())
    }

    @Test fun theActiveWeekRollsOverAndStaffCanStillSeeTheCurrentPublishedWeek() {
        var clock = now
        val manager = ManagerScheduleViewModel(
            week, MemoryRosterStorage(), false, repository(), "branch-a",
            activeWeek = { schedulingWeek(clock) },
        )
        manager.publishSchedule()
        clock += 7 * 86_400_000L
        manager.refreshRequests()
        val upcoming = staff(time = clock).state.value
        assertEquals(upcoming.week.startsAtMillis, manager.state.value.week.startsAtMillis)
        assertFalse(manager.state.value.published)
        assertEquals(week.startsAtMillis, upcoming.publishedSchedules.single().week.startsAtMillis)
    }

    @Test fun adjacentPublicationIsBranchScopedAndRecheckedBeforeWriting() {
        val earlier = manager(week = week.shiftedByWeeks(-1, now))
        val stale = manager()
        stale.assignStaff(Weekday.Saturday, "OpenBar-1", staffId)
        earlier.assignStaff(WeekendDay.Friday, "Salon-1", staffId)
        earlier.publishSchedule()
        assertTrue(earlier.state.value.published)
        stale.publishSchedule()
        assertFalse(stale.state.value.published)
        val fresh = manager()
        fresh.assignStaff(Weekday.Saturday, "OpenBar-1", staffId)
        assertNull(fresh.state.value.assignment(Weekday.Saturday, "OpenBar-1").staffId)
        assertContains(fresh.state.value.bannerMessage.orEmpty(), "جمعه")
        assertTrue(staff().state.value.draft.isMorningBlocked(Weekday.Saturday))
        assertFalse(staff("branch-b").state.value.draft.isMorningBlocked(Weekday.Saturday))
    }

    @Test fun deniedPublicationAndHardConflictsNeverCreatePublishedState() {
        val model = manager()
        model.assignStaff(Weekday.Saturday, "OpenBar-1", staffId)
        denied = true
        model.publishSchedule()
        assertFalse(model.state.value.published)
        assertContains(assertNotNull(model.state.value.bannerMessage), "ذخیره نشد")
        assertFalse(manager().state.value.published)
        assertTrue(staff().state.value.publishedSchedules.isEmpty())

        denied = false
        beforeWrite = { fail("A conflicted schedule must not reach storage") }
        model.assignStaff(Weekday.Saturday, "OpenBar-2", staffId)
        model.publishSchedule()
        assertFalse(model.state.value.published)
        assertContains(assertNotNull(model.state.value.bannerMessage), "تداخل")
    }

    @Test fun staffRefreshFailurePreservesPublishedSchedulesAndRecoversOnRetry() {
        val managerModel = manager()
        managerModel.assignStaff(Weekday.Saturday, "OpenBar-1", staffId)
        managerModel.publishSchedule()
        assertTrue(managerModel.state.value.published)

        val staffModel = staff()
        fillDraft(staffModel)
        val visibleSchedules = staffModel.state.value.publishedSchedules
        val visibleDraft = staffModel.state.value.draft
        assertEquals(1, visibleSchedules.size)
        assertNull(staffModel.state.value.refreshError)

        readFailure = { IllegalStateException("Transient storage error") }
        staffModel.refreshPublishedSchedules()
        assertEquals(visibleSchedules, staffModel.state.value.publishedSchedules)
        assertEquals(visibleDraft, staffModel.state.value.draft)
        assertNotNull(staffModel.state.value.refreshError)

        readFailure = null
        staffModel.refreshPublishedSchedules()
        assertEquals(visibleSchedules, staffModel.state.value.publishedSchedules)
        assertNull(staffModel.state.value.refreshError)
    }

    @Test fun managerRefreshFailurePreservesScheduleAndRecoversOnRetry() {
        val staffModel = staff()
        fillDraft(staffModel)
        staffModel.submit(week.startsAtMillis)

        val managerModel = manager()
        managerModel.assignStaff(Weekday.Saturday, "OpenBar-1", staffId)
        val visibleSchedule = managerModel.state.value.schedule
        val visibleRoster = managerModel.state.value.roster
        val visibleSubmissions = managerModel.state.value.submissions
        assertNull(managerModel.state.value.refreshError)

        readFailure = { IllegalStateException("Disk unreadable") }
        managerModel.refreshRequests()
        assertEquals(visibleSchedule, managerModel.state.value.schedule)
        assertEquals(visibleRoster, managerModel.state.value.roster)
        assertEquals(visibleSubmissions, managerModel.state.value.submissions)
        assertNotNull(managerModel.state.value.refreshError)

        readFailure = null
        managerModel.refreshRequests()
        assertEquals(visibleSchedule, managerModel.state.value.schedule)
        assertNull(managerModel.state.value.refreshError)
    }

    @Test fun inFlightPublicationBlocksDuplicatePublishAndConcurrentScheduleEdits() {
        val managerModel = manager()
        managerModel.assignStaff(Weekday.Saturday, "OpenBar-1", staffId)
        val snapshot = managerModel.state.value.schedule
        var writes = 0
        beforeWrite = {
            writes++
            assertTrue(managerModel.state.value.savingPublication)
            managerModel.publishSchedule()
            managerModel.openAutoSetup()
            assertFalse(managerModel.state.value.setupOpen)
            managerModel.clearUnlocked()
            managerModel.autoGenerate()
            assertEquals(snapshot, managerModel.state.value.schedule)
        }
        managerModel.publishSchedule()
        beforeWrite = null
        assertEquals(1, writes)
        assertTrue(managerModel.state.value.published)
        assertFalse(managerModel.state.value.savingPublication)
    }

    @Test fun inFlightSubmissionBlocksDuplicateConfirmCalls() {
        val staffModel = staff()
        fillDraft(staffModel)
        staffModel.review(week.startsAtMillis)
        var writes = 0
        beforeWrite = {
            writes++
            assertTrue(staffModel.state.value.savingSubmission)
            staffModel.confirm(week.startsAtMillis)
            staffModel.returnToEditor()
            assertTrue(staffModel.state.value.reviewing)
        }
        staffModel.confirm(week.startsAtMillis)
        beforeWrite = null
        assertEquals(1, writes)
        assertEquals(1, staffModel.state.value.submitCount)
        assertFalse(staffModel.state.value.savingSubmission)
    }
}
