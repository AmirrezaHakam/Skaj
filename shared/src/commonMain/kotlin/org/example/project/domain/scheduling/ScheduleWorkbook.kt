package org.example.project.domain.scheduling

import org.example.project.domain.*

private const val PlanSheet = "برنامه هفتگی"
private const val RequestSheet = "درخواست‌ها و هشدارها"
private const val StrengthSheet = "وضعیت پوشش و قدرت"

internal data class ScheduleWorkbook(
    val schedule: BranchWeekSchedule,
    val roster: List<BranchStaffProfile>,
    val submissions: Map<String, ScheduleDraft>,
    val counts: Map<String, Int>,
    val version: Long,
    val status: String,
    val branch: String = "ولنجک",
) {
    private val saturday = schedule.week.dates.getValue(Weekday.Saturday)
    val fileName = with(saturday) {
        "skaj-velenjak-$year-${month.toString().padStart(2, '0')}-${day.toString().padStart(2, '0')}-v$version.xlsx"
    }
    private val title = "$branch · ${schedule.week.rangeLabel} · نسخهٔ ${version.toString().toPersianDigits()} · $status"
    private val labels = roster.mapIndexed { i, person ->
        person.id to "${(i + 1).persianDigits()} · ${person.displayName}"
    }.toMap()

    fun bytes(): ByteArray {
        require(roster.isNotEmpty() && labels.size == roster.size && version > 0)
        fun range(column: String) = "'$RequestSheet'!\$$column\$3:\$$column\$${roster.size + 2}"
        return workbookPackage(
            linkedMapOf(PlanSheet to plan(), RequestSheet to requests(), StrengthSheet to coverage()),
            mapOf("Roster" to range("A"), "Stars" to range("D"), "Leads" to range("AD")),
        )
    }

    private fun plan(): String {
        val headers = listOf("روز", "تاریخ") + weeklyColumns.map { "${it.stationLabel()}\n${it.timeLabel}" }
        val sheet = Sheet(title, headers, "سبز · قفل‌شده   |   هلویی · خالی   |   خط تیره · بدون نیاز")
        scheduleDays.forEachIndexed { index, day ->
            val seats = schedule.days.getValue(day)
            require(seats.assignments.size == weeklyColumns.count { seats.slotFor(it) != null })
            sheet.row(index + 3) {
                text(day.label)
                text(schedule.week.dates.getValue(day).label)
                weeklyColumns.forEach { slot ->
                    val seat = seats.slotFor(slot)
                    when {
                        seat == null -> text("—", 2)
                        seat.locked && seat.staffId == null -> lockedVacancy()
                        seat.locked -> text(labels.getValue(checkNotNull(seat.staffId)), 3)
                        else -> editable(seat.staffId?.let(labels::getValue))
                    }
                }
            }
        }
        // Ratings are calculated by exact comparison, so wildcard characters in names stay literal.
        scheduleDays.indices.forEach { i ->
            sheet.row(i + 11, hidden = true) {
                text("")
                text("")
                weeklyColumns.indices.forEach { j ->
                    formula("SUMPRODUCT(--(Roster=${column(j + 2)}${i + 3}),Stars)")
                }
            }
        }
        return sheet.finish()
    }

    private fun requests(): String {
        val headers = listOf("شناسهٔ جدول", "نام", "نقش", "ستاره", "بیکر", "صندوق", "سالن", "هدف") +
            scheduleDays.map { it.label } + listOf("استراحت", "سهمیه", "وضعیت", "تعداد ثبت", "یادداشت", "جمع شیفت", "هشدار") +
            scheduleDays.map { "جایگاه ${it.label}" } + "سرپرستی"
        val sheet = Sheet(title, headers)
        val conflicts = schedule.hardConflicts(roster, submissions)
        roster.forEachIndexed { i, person ->
            val draft = submissions[person.id]
            val row = i + 3
            val notes = mutableListOf<String>()
            val warnings = schedule.continuityNotes(person).toMutableList()
            conflicts.filter { schedule.days[it.day]?.slotFor(it.slot)?.staffId == person.id }
                .forEach { warnings.add("${it.day.label} · ${it.reason}") }
            draft?.errors()?.forEach { warnings.add("${it.day.label} · درخواست نیاز به بررسی دارد") }
            sheet.row(row, height = 72) {
                text(labels.getValue(person.id))
                text(person.displayName)
                text(person.role.label)
                number(person.starRating)
                for (skill in listOf(person.canBakerOpen, person.canCashier, person.canFloor)) {
                    text(if (skill) "بله" else "خیر")
                }
                number(person.target(draft))
                for (day in scheduleDays) {
                    val choice = draft?.get(day)
                    if (choice == null) text("ثبت نشده")
                    else if (choice.isDefaultWeekend(day)) text("آزاد پیش‌فرض")
                    else {
                        if (choice.note.isNotBlank()) notes.add("${day.label} · ${choice.note}")
                        val prefix = if (choice.specialConditions) "ویژه · " else ""
                        text(prefix + if (choice.off) "استراحت" else Shift.entries.filter { it in choice.shifts }
                            .joinToString("، ") { it.label }.ifEmpty { "بدون انتخاب" })
                    }
                }
                number(draft?.offDays?.size ?: 0)
                number(draft?.offQuota ?: StaffPolicyConfig().offDaysForTarget(person.defaultTargetShifts, person.id))
                text(if (draft == null) "در انتظار ثبت" else "ثبت‌شده")
                number(counts[person.id] ?: if (draft == null) 0 else 1)
                text(notes.joinToString("\n"))
                formula("SUMPRODUCT(--('$PlanSheet'!C3:S9=A$row))")
                text(warnings.distinct().joinToString("\n"))
                scheduleDays.indices.forEach { day ->
                    val stations = weeklyColumns.indices.joinToString("&") { index ->
                        val col = column(index + 2)
                        """IF('$PlanSheet'!$col${day + 3}=A$row,'$PlanSheet'!${col}2,"")"""
                    }
                    formula(stations, string = true)
                }
                number(if (person.role.isLeadership) 1 else 0)
            }
        }
        var line = roster.size + 4
        sheet.row(line++) { listOf("روز", "جایگاه خالی هنگام خروجی", "ساعت", "علت").forEach { text(it, 1) } }
        for (day in scheduleDays) {
            for (slot in weeklyColumns) {
                val seat = schedule.days.getValue(day).slotFor(slot) ?: continue
                if (seat.staffId == null) sheet.row(line++) {
                    text(day.label)
                    text(slot.stationLabel())
                    text(slot.timeLabel)
                    text(seat.unassignedReason ?: "تخصیص نیافته")
                }
            }
        }
        return sheet.finish()
    }

    private fun coverage(): String {
        val sheet = Sheet(title, listOf("روز", "شیفت", "نوع روز", "سرپرست", "چهارستاره", "سه‌ستاره",
            "جایگاه خالی", "قدرت فعلی", "نتیجهٔ اولیه"))
        var line = 3
        scheduleDays.forEachIndexed { i, day ->
            val peak = day is WeekendDay || day in schedule.holidays
            for (shift in listOf(Shift.Morning, Shift.Night)) {
                val initial = schedule.diagnostic(day, shift, roster)
                val indices = weeklyColumns.indices.filter { weeklyColumns[it].station.shift == shift }
                val start = column(indices.first() + 2)
                val end = column(indices.last() + 2)
                val lead = column(indices.single { weeklyColumns[it].station.isSupervisor } + 2)
                fun block(row: Int) = "'$PlanSheet'!$start$row:$end$row"
                val r = line++
                sheet.row(r) {
                    text(day.label)
                    text(shift.label)
                    text(if (peak) "اوج" else "عادی")
                    formula("""IF(SUMPRODUCT(--(Roster='$PlanSheet'!$lead${i + 3}),Leads)>0,"بله","خیر")""", true)
                    formula("COUNTIF(${block(i + 11)},4)")
                    formula("COUNTIF(${block(i + 11)},3)")
                    formula("COUNTBLANK(${block(i + 3)})")
                    val strength = if (peak)
                        """IF(E$r>=2,"ترکیب مناسب",IF(AND(E$r=1,F$r>=$PeakFallbackThrees),"ترکیب جایگزین","کمبود نیروی باتجربه"))"""
                    else """IF(OR(E$r>=1,F$r>=2),"ترکیب مناسب","کمبود نیروی باتجربه")"""
                    formula("""IF(D$r="بله",$strength,"بدون سرپرست")""", true)
                    text(initial.summary.substringBefore(" · "))
                }
            }
        }
        return sheet.finish()
    }
}

private fun column(index: Int): String =
    (if (index < 26) "" else column(index / 26 - 1)) + ('A' + index % 26)

private fun xml(value: String) = value.filter { it >= ' ' && it < '\uFFFE' || it in "\n\t\r" }
    .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

private class Sheet(title: String, headers: List<String>, legend: String = "") {
    private val output = StringBuilder()
    private val editable = mutableListOf<String>()
    private val last = column(headers.lastIndex)

    init {
        output.append("""<worksheet xmlns="$sheetNamespace"><sheetViews><sheetView rightToLeft="1" workbookViewId="0">
            <pane xSplit="2" ySplit="2" topLeftCell="C3" activePane="bottomRight" state="frozen"/>
            </sheetView></sheetViews><cols>""")
        headers.forEachIndexed { index, header ->
            val width = if (header in listOf("یادداشت", "هشدار", "علت")) 42 else 22
            output.append("""<col min="${index + 1}" max="${index + 1}" width="$width" customWidth="1"/>""")
        }
        output.append("</cols><sheetData>")
        row(1) { text(listOf(title, legend).filter { it.isNotEmpty() }.joinToString("    "), 1) }
        row(2) { headers.forEach { text(it, 1) } }
    }

    fun row(index: Int, height: Int = 42, hidden: Boolean = false, cells: Row.() -> Unit) {
        output.append("""<row r="$index" ht="$height" customHeight="1" hidden="${if (hidden) 1 else 0}">""")
        Row(index).cells()
        output.append("</row>")
    }

    inner class Row(private val index: Int) {
        private var position = 0
        private fun ref() = column(position++) + index

        fun text(value: String, style: Int = 0) {
            require(value.length <= 32767)
            output.append("""<c r="${ref()}" s="$style" t="inlineStr"><is><t xml:space="preserve">${xml(value)}</t></is></c>""")
        }

        fun lockedVacancy() {
            output.append("""<c r="${ref()}" s="3"/>""")
        }

        fun editable(label: String?) {
            editable.add(column(position) + index)
            if (label == null) output.append("""<c r="${ref()}" s="4"/>""") else text(label, 5)
        }

        fun number(value: Int) {
            output.append("""<c r="${ref()}"><v>$value</v></c>""")
        }

        fun formula(expression: String, string: Boolean = false) {
            val type = if (string) "str" else "n"
            output.append("""<c r="${ref()}" t="$type"><f>${xml(expression)}</f></c>""")
        }
    }

    fun finish(): String {
        output.append("""</sheetData><sheetProtection sheet="1"/><mergeCells count="1"><mergeCell ref="A1:${last}1"/></mergeCells>""")
        if (editable.isNotEmpty()) {
            output.append("""<dataValidations count="1"><dataValidation type="list" allowBlank="1" showErrorMessage="1"
                sqref="${editable.joinToString(" ")}"><formula1>Roster</formula1></dataValidation></dataValidations>""")
        }
        return output.append("</worksheet>").toString()
    }
}
