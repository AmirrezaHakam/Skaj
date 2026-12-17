package org.example.project.domain.scheduling

import org.example.project.domain.*

private val RequestCsvHeaders = listOf(
    "هفته", "نام پرسنل", "نقش", "ستاره", "هدف شیفت",
    "شنبه", "یکشنبه", "دوشنبه", "سه‌شنبه", "چهارشنبه", "پنجشنبه", "جمعه",
    "تعداد استراحت", "یادداشت‌ها",
)

private fun requestCsvField(raw: String): String {
    val value = raw.replace("\r\n", " ").replace('\n', ' ').replace('\r', ' ')
    return if (',' in value || '"' in value) "\"${value.replace("\"", "\"\"")}\"" else value
}

private fun requestCsvRow(fields: List<String>): String =
    fields.joinToString(",") { requestCsvField(it) }

fun requestExportFileName(
    weeks: List<RequestWeek>,
    fromWeekStart: Long,
    toWeekStart: Long,
): String {
    val selected = weeks.sortedBy { it.week.startsAtMillis }
        .filter { it.week.startsAtMillis in fromWeekStart..toWeekStart }
    if (selected.isEmpty()) return "skaj-requests.csv"
    fun pad(value: Int) = value.toString().padStart(2, '0')
    val first = selected.first().week.dates.getValue(Weekday.Saturday)
    val last = selected.last().week.dates.getValue(WeekendDay.Friday)
    return "skaj-requests-${first.year}-${pad(first.month)}-${pad(first.day)}" +
        "_to_${last.year}-${pad(last.month)}-${pad(last.day)}.csv"
}

/** Selected weeks are ordered by start date, then staff in roster order, one row per staff/week. */
fun exportRequestsCsv(
    weeks: List<RequestWeek>,
    roster: List<BranchStaffProfile>,
    staffIds: Set<String>,
    fromWeekStart: Long,
    toWeekStart: Long,
): String {
    val selectedWeeks = weeks.sortedBy { it.week.startsAtMillis }
        .filter { it.week.startsAtMillis in fromWeekStart..toWeekStart }
    val selectedStaff = roster.filter { it.id in staffIds }
    return buildString {
        append('\uFEFF')
        append(requestCsvRow(RequestCsvHeaders))
        for (requestWeek in selectedWeeks) {
            for (staff in selectedStaff) {
                append("\r\n")
                append(requestCsvRow(requestRow(requestWeek, staff)))
            }
        }
    }
}

private fun requestRow(requestWeek: RequestWeek, staff: BranchStaffProfile): List<String> {
    val base = listOf(
        requestWeek.week.rangeLabel,
        staff.displayName,
        staff.role.label,
        "${staff.starRating.persianDigits()}★",
    )
    val draft = requestWeek.submissions[staff.id]
    if (draft == null) {
        return base +
            listOf("—") +
            List(scheduleDays.size) { "ثبت نشده" } +
            listOf("—", "—")
    }
    val target = staff.target(draft)
    val dayCells = scheduleDays.map { day ->
        val selection = draft[day]
        val visible = staffShiftChoices.filter { it in selection.shifts }
        when {
            selection.isDefaultWeekend(day) -> "پیش‌فرض: آزاد"
            selection.off -> "استراحت"
            visible.isNotEmpty() -> visible.joinToString("، ") { it.label }
            else -> "—"
        }
    }
    val notes = scheduleDays.mapNotNull { day ->
        val selection = draft[day]
        if (selection.isDefaultWeekend(day)) return@mapNotNull null
        val note = selection.note.trim()
        if (note.isEmpty()) null else "${day.label}: $note"
    }.joinToString(" | ").ifEmpty { "—" }
    return base +
        listOf("${target.persianDigits()} شیفت") +
        dayCells +
        listOf("${draft.offDays.size.persianDigits()} روز", notes)
}
