package org.example.project.domain.scheduling

import org.example.project.domain.ScheduleDay
import org.example.project.domain.SchedulingWeek
import org.example.project.domain.Shift
import org.example.project.domain.WeekendDay
import org.example.project.domain.persianDigits
import org.example.project.domain.shiftTargets

enum class StaffRole(val label: String) {
    Manager("مدیر شعبه"),
    AssistantManager("دستیار مدیر"),
    ShiftSupervisor("سرپرست شیفت"),
    Barista("باریستا");

    val isLeadership: Boolean get() = this != Barista
    val hasFixedFourShiftCap: Boolean get() = this == Manager || this == AssistantManager
}

enum class LeadershipScheduleMode { Exclude, ManualPreAssign, AutoInclude }

data class SlotRef(val day: ScheduleDay, val slotId: String)

data class AutoScheduleConfig(
    val leadershipModes: Map<String, LeadershipScheduleMode> = emptyMap(),
    val leadershipPreAssignments: Map<String, Set<SlotRef>> = emptyMap(),
    // Null inherits the week. An explicit set also controls Fridays and holidays.
    val secondHallDays: Set<ScheduleDay>? = null,
) {
    fun modeFor(id: String) = leadershipModes[id] ?: LeadershipScheduleMode.Exclude
}

data class BranchStaffProfile(
    val id: String,
    val displayName: String,
    val role: StaffRole,
    val starRating: Int,
    val canBakerOpen: Boolean = false,
    val defaultTargetShifts: Int = if (role.hasFixedFourShiftCap) 4 else 5,
    val canCashier: Boolean = starRating > 1 && !role.hasFixedFourShiftCap,
    val canFloor: Boolean = starRating > 1 && !role.hasFixedFourShiftCap,
) {
    init {
        require(starRating in 1..5)
        require(!role.isLeadership || starRating == 5)
        require(defaultTargetShifts in shiftTargets)
        require(!role.hasFixedFourShiftCap || defaultTargetShifts == 4)
    }
}

enum class StationType(val label: String, val shift: Shift, val timeLabel: String) {
    OpenSupervisor("سرپرست اوپن", Shift.Morning, "۶:۳۰–۱۵:۰۰"),
    OpenBar("بار اوپن", Shift.Morning, "۶:۳۰–۱۵:۰۰"),
    BakerOpen("بیکر-اوپن", Shift.Morning, "۶:۳۰–۱۵:۰۰"),
    MorningCashier("صندوق صبح", Shift.Morning, "۶:۳۰–۱۵:۰۰"),
    Middle("میانی", Shift.Mid, "۱۰:۰۰–۱۸:۰۰"),
    CloseSupervisor("سرپرست کلوز", Shift.Night, "۱۵:۰۰–۰۰:۰۰"),
    CloseBar("بار کلوز", Shift.Night, "۱۵:۰۰–۰۰:۰۰"),
    NightCashier("صندوق شب", Shift.Night, "۱۵:۰۰–۰۰:۰۰"),
    Salon("سالن", Shift.Night, "۱۴:۳۰–۰۰:۰۰"),
}

/** IDs are local to a day. Each station's index starts at one. */
data class StationSlot(
    val id: String,
    val station: StationType,
    val timeLabel: String,
    val index: Int,
)

class DayDemandTemplate private constructor(
    val isPeakDay: Boolean,
    middleTimes: List<String>,
    extraSalon: Boolean,
) {
    val requiredFourStars = if (isPeakDay) 2 else 1
    val slots: List<StationSlot> = buildList {
        fun addStation(station: StationType, index: Int = 1, time: String = station.timeLabel) {
            add(StationSlot("${station.name}-$index", station, time, index))
        }

        addStation(StationType.OpenSupervisor)
        repeat(2) { addStation(StationType.OpenBar, it + 1) }
        addStation(StationType.BakerOpen)
        addStation(StationType.MorningCashier)
        middleTimes.forEachIndexed { index, time -> addStation(StationType.Middle, index + 1, time) }
        addStation(StationType.CloseSupervisor)
        repeat(4) { addStation(StationType.CloseBar, it + 1) }
        addStation(StationType.NightCashier)
        addStation(StationType.Salon)
        if (extraSalon) addStation(StationType.Salon, 2)
    }

    companion object {
        fun weekday(extraSalon: Boolean = false) =
            DayDemandTemplate(false, listOf(StationType.Middle.timeLabel), extraSalon)

        fun thursday(extraSalon: Boolean = false) = DayDemandTemplate(
            true, listOf("۸:۰۰–۱۶:۰۰", StationType.Middle.timeLabel, "۱۴:۰۰–۲۲:۰۰"), extraSalon,
        )

        fun fridayOrHoliday(extraSalon: Boolean = true) = DayDemandTemplate(
            true, listOf("۸:۰۰–۱۶:۰۰", "۹:۰۰–۱۷:۰۰", StationType.Middle.timeLabel, "۱۴:۰۰–۲۲:۰۰"), extraSalon,
        )

        fun forDay(
            day: ScheduleDay,
            isHoliday: Boolean = false,
            extraSalon: Boolean = false,
            secondHall: Boolean? = null,
        ) = when {
            isHoliday || day == WeekendDay.Friday -> fridayOrHoliday(secondHall ?: true)
            day == WeekendDay.Thursday -> thursday(secondHall ?: extraSalon)
            else -> weekday(secondHall ?: extraSalon)
        }
    }
}

data class SlotAssignment(
    val slot: StationSlot,
    val staffId: String? = null,
    val locked: Boolean = false,
    val unassignedReason: String? = null,
)

data class DaySchedule(val assignments: List<SlotAssignment>) {
    fun assignedShifts(staffId: String) = assignments.count { it.staffId == staffId }
    val unassignedCount: Int get() = assignments.count { it.staffId == null }
}

data class BranchWeekSchedule(
    val week: SchedulingWeek,
    val holidays: Set<ScheduleDay> = emptySet(),
    val days: Map<ScheduleDay, DaySchedule>,
    val continuity: WeekContinuity = WeekContinuity(),
) {
    fun assignedShifts(staffId: String) = days.values.sumOf { it.assignedShifts(staffId) }
    val unassignedCount: Int get() = days.values.sumOf { it.unassignedCount }
}

enum class ShiftStrengthStatus { Strong, FallbackWarning, Understaffed }

data class ShiftBlockDiagnostic(
    val shift: Shift,
    val hasSupervisor: Boolean,
    val fourStarCount: Int,
    val threeStarCount: Int,
    val status: ShiftStrengthStatus,
    val summary: String,
)

internal val StationType.isSupervisor: Boolean
    get() = this == StationType.OpenSupervisor || this == StationType.CloseSupervisor

internal const val PeakFallbackThrees = 3

internal fun midPriorityReason(morningVacancies: Int, hasFour: Boolean): String? = when {
    morningVacancies > 1 && !hasFour -> "چند جایگاه خالی و نبود نیروی چهارستاره در صبح"
    morningVacancies > 1 -> "بیش از یک جایگاه خالی در صبح"
    !hasFour -> "نبود نیروی چهارستاره در صبح"
    else -> null
}

// Derive from current seats so review also works after manual edits or a reload.
fun DaySchedule.midPriorityNote(roster: List<BranchStaffProfile>): String? {
    val morning = assignments.filter { it.slot.station.shift == Shift.Morning }
    if (morning.isEmpty() || assignments.none { it.slot.station.shift == Shift.Mid && !it.locked }) return null
    val reason = midPriorityReason(morning.count { it.staffId == null },
        morning.any { seat -> roster.any { it.id == seat.staffId && it.starRating == 4 } })
    return reason?.let { "اولویت شیفت میانی با نیروی سه‌ستاره است · $it" }
}

internal fun strengthStatus(peak: Boolean, supervisor: Boolean, fours: Int, threes: Int) = when {
    !supervisor -> ShiftStrengthStatus.Understaffed
    !peak && (fours >= 1 || threes >= 2) -> ShiftStrengthStatus.Strong
    peak && fours >= 2 -> ShiftStrengthStatus.Strong
    peak && fours == 1 && threes >= PeakFallbackThrees -> ShiftStrengthStatus.FallbackWarning
    else -> ShiftStrengthStatus.Understaffed
}

/** Only the designated supervisor seat counts. A five-star support worker is not a four-star anchor. */
fun evaluateShiftBlock(
    shift: Shift,
    isPeakDay: Boolean,
    assignments: List<SlotAssignment>,
    roster: List<BranchStaffProfile>,
): ShiftBlockDiagnostic {
    require(shift == Shift.Morning || shift == Shift.Night)
    val staff = roster.associateBy { it.id }
    val block = assignments.filter { it.slot.station.shift == shift }
    val supervisor = block.any { it.slot.station.isSupervisor && staff[it.staffId]?.role?.isLeadership == true }
    val ratings = block.mapNotNull { staff[it.staffId]?.starRating }
    val fours = ratings.count { it == 4 }
    val threes = ratings.count { it == 3 }
    val status = strengthStatus(isPeakDay, supervisor, fours, threes)
    val message = when (status) {
        ShiftStrengthStatus.Strong -> "ترکیب مناسب"
        ShiftStrengthStatus.FallbackWarning -> "ترکیب جایگزین"
        ShiftStrengthStatus.Understaffed -> if (supervisor) "کمبود نیروی باتجربه" else "بدون سرپرست"
    }
    return ShiftBlockDiagnostic(shift, supervisor, fours, threes, status,
        "$message · ${fours.persianDigits()} نفر چهارستاره و ${threes.persianDigits()} نفر سه‌ستاره")
}

fun BranchWeekSchedule.diagnostic(day: ScheduleDay, shift: Shift, roster: List<BranchStaffProfile>) =
    evaluateShiftBlock(shift, day is WeekendDay || day in holidays, days.getValue(day).assignments, roster)
