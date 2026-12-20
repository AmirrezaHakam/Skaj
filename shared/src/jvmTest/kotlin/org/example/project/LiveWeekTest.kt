package org.example.project

import java.io.File
import kotlin.test.*
import org.example.project.domain.*
import org.example.project.domain.scheduling.*
import org.example.project.ui.manager.ManagerScheduleViewModel

class LiveWeekTest {
    @Test fun liveWeekMatchesEditableManagerSchedule() {
        val store = object : RosterStorage {
            override fun read(): String? = null
            override fun write(json: String): Boolean = error("Unexpected roster write")
        }
        val model = ManagerScheduleViewModel(schedulingWeekStartingAt(DemoBranchFixture.liveWeekStart, 0), store)
        val state = model.state.value
        val plan = state.schedule
        val summary = SchedulePublishSummary(plan, state.roster, state.submissions)
        assertEquals(97, summary.totalSlots)
        assertTrue(summary.hardConflicts.isEmpty())
        assertEquals("۲۸ آذر", state.week.dates.getValue(Weekday.Saturday).label)
        assertEquals("۴ دی", state.week.dates.getValue(WeekendDay.Friday).label)
        model.autoGenerate()
        assertEquals(plan, model.state.value.schedule)
        val rows = buildList {
            for (p in state.roster) {
                val draft = state.submissions[p.id]
                val choices = scheduleDays.map { day ->
                    val s = draft?.get(day)
                    when {
                        s == null -> ""
                        s.off -> "استراحت"
                        else -> s.shifts.single().label
                    }
                }
                add(listOf("P", p.displayName, p.role.label, p.starRating, p.canBakerOpen, p.canCashier,
                    p.canFloor, p.defaultTargetShifts, plan.assignedShifts(p.id), draft?.offQuota).plus(choices).joinToString("\t"))
            }
            for (day in scheduleDays) {
                for (e in plan.days.getValue(day).assignments) {
                    val name = state.roster.find { it.id == e.staffId }?.displayName.orEmpty()
                    add(listOf("S", day.label, state.week.dates.getValue(day).label, e.slot.stationLabel(),
                        e.slot.timeLabel, e.slot.station.shift.label, name, e.unassignedReason.orEmpty()).joinToString("\t"))
                }
                for (shift in listOf(Shift.Morning, Shift.Night)) {
                    val d = state.diagnostic(day, shift)
                    add(listOf("D", day.label, shift.label, d.hasSupervisor, d.fourStarCount, d.threeStarCount, d.status).joinToString("\t"))
                }
            }
        }
        File("build/live-week.tsv").writeText(rows.joinToString("\n"))
    }
}
