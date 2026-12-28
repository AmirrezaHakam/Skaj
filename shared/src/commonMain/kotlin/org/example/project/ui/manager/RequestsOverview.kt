package org.example.project.ui.manager

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import org.example.project.ExportResult
import org.example.project.domain.*
import org.example.project.domain.scheduling.*
import org.example.project.saveExportFile
import org.example.project.ui.components.CafeEmptyStateCard
import org.example.project.ui.components.CafeIcons
import org.example.project.ui.components.CafeModalDialog
import org.example.project.ui.components.CafeSearchField
import org.example.project.ui.theme.LocalCafeColors

private const val WeekMillis = 7L * 24 * 60 * 60 * 1000

@Composable
internal fun RequestsOverview(
    state: ManagerScheduleState,
    model: ManagerScheduleViewModel,
    expanded: Boolean,
) {
    val roster = state.roster
    val weeks = state.requestWeeks
    val activeWeekStart = state.week.startsAtMillis
    var historyMode by rememberSaveable { mutableStateOf(false) }
    var chosenWeekStart by rememberSaveable { mutableStateOf(activeWeekStart) }
    var filterIndex by rememberSaveable { mutableStateOf(0) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var exportOpen by rememberSaveable { mutableStateOf(false) }
    val currentWeek = remember(weeks, activeWeekStart) {
        weeks.firstOrNull { it.week.startsAtMillis == activeWeekStart } ?: weeks.first()
    }
    val selectedWeek = remember(weeks, historyMode, chosenWeekStart, currentWeek) {
        if (historyMode) {
            weeks.firstOrNull { it.week.startsAtMillis == chosenWeekStart } ?: currentWeek
        } else {
            currentWeek
        }
    }
    val submittedCount = remember(roster, selectedWeek.submissions) {
        roster.count { it.id in selectedWeek.submissions }
    }
    val pendingCount = roster.size - submittedCount
    val filtered = remember(roster, selectedWeek.submissions, filterIndex, searchQuery) {
        val needle = searchQuery.normalizePersianForSearch()
        roster.filter { staff ->
            val matchesFilter = when (filterIndex) {
                1 -> staff.id in selectedWeek.submissions
                2 -> staff.id !in selectedWeek.submissions
                else -> true
            }
            val matchesSearch = needle.isEmpty() ||
                staff.displayName.normalizePersianForSearch().contains(needle) ||
                staff.role.label.normalizePersianForSearch().contains(needle) ||
                "${staff.starRating} ستاره".normalizePersianForSearch().contains(needle) ||
                (staff.canBakerOpen && "بیکر اوپن".contains(needle)) ||
                (staff.canCashier && "صندوق".contains(needle)) ||
                (staff.canFloor && "سالن".contains(needle))
            matchesFilter && matchesSearch
        }.sortedBy { staff -> if (staff.id in selectedWeek.submissions) 1 else 0 }
    }

    if (exportOpen) {
        ExportRequestsDialog(state = state, onDismiss = { exportOpen = false })
    }

    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val columns = if (expanded) 2 else 1
        val rows = remember(filtered, columns) { filtered.chunked(columns) }
        LazyColumn(
            Modifier
                .widthIn(max = 1100.dp)
                .fillMaxWidth()
                .fillMaxHeight(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "requests_header") {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        "درخواست‌های پرسنل",
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    )
                    Button(
                        onClick = { exportOpen = true },
                        modifier = Modifier.heightIn(min = 44.dp),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Icon(CafeIcons.Note, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("خروجی اکسل", maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            item(key = "week_mode") {
                WeekModeControl(
                    historyMode = historyMode,
                    onChange = { historyMode = it },
                )
            }

            if (historyMode) {
                item(key = "week_history_row") {
                    LazyRow(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(weeks, key = { it.week.startsAtMillis }) { requestWeek ->
                            val offset = ((requestWeek.week.startsAtMillis - state.week.startsAtMillis) / WeekMillis).toInt()
                            val weekSubmitted = remember(roster, requestWeek.submissions) {
                                roster.count { it.id in requestWeek.submissions }
                            }
                            RequestWeekCard(
                                requestWeek = requestWeek,
                                offset = offset,
                                submittedCount = weekSubmitted,
                                rosterSize = roster.size,
                                selected = requestWeek.week.startsAtMillis == selectedWeek.week.startsAtMillis,
                                onClick = { chosenWeekStart = requestWeek.week.startsAtMillis },
                            )
                        }
                    }
                }
            }

            item(key = "week_summary") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            selectedWeek.week.rangeLabel,
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = LocalCafeColors.current.tile,
                            border = BorderStroke(1.dp, LocalCafeColors.current.border),
                            tonalElevation = 0.dp,
                        ) {
                            Text(
                                selectedWeek.week.compactStatusLabel,
                                Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                color = LocalCafeColors.current.mutedForeground,
                                maxLines = 1,
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            )
                        }
                    }

                    RequestSummaryCard(submittedCount = submittedCount, pendingCount = pendingCount)

                    RequestFilterRow(
                        selected = filterIndex,
                        total = roster.size,
                        submitted = submittedCount,
                        pending = pendingCount,
                        onSelect = { filterIndex = it },
                    )

                    if (roster.isNotEmpty()) {
                        CafeSearchField(
                            query = searchQuery,
                            onQueryChange = { searchQuery = it },
                            placeholder = "جستجوی نام یا نقش پرسنل...",
                        )
                    }

                    DayLegend()
                }
            }

            if (roster.isEmpty()) {
                item(key = "requests_no_roster") {
                    CafeEmptyStateCard(
                        title = "هنوز پرسنلی در فهرست نیست",
                        description = "برای مشاهدهٔ درخواست‌های هفتگی، ابتدا اعضای تیم شعبه را تنظیم کنید.",
                        icon = CafeIcons.Person,
                        actionLabel = "بازگردانی تیم نمونه",
                        onAction = model::resetRosterToDemo,
                    )
                }
            } else if (filtered.isEmpty()) {
                item(key = "requests_empty") {
                    val hasSearch = searchQuery.isNotBlank()
                    val hasFilter = filterIndex != 0
                    CafeEmptyStateCard(
                        title = if (hasSearch) "نتیجه‌ای برای جستجو پیدا نشد" else "در این فیلتر درخواستی وجود ندارد",
                        description = if (hasSearch || hasFilter) {
                            "برای دیدن همهٔ اعضای تیم، فیلتر یا عبارت جستجو را پاک کنید."
                        } else {
                            "هنوز درخواستی برای این هفته ثبت نشده است."
                        },
                        icon = CafeIcons.Note,
                        actionLabel = if (hasSearch || hasFilter) "پاک کردن فیلترها" else null,
                        onAction = if (hasSearch || hasFilter) {
                            {
                                searchQuery = ""
                                filterIndex = 0
                            }
                        } else null,
                    )
                }
            } else {
                items(rows, key = { row -> row.joinToString("|") { it.id } }) { row ->
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        row.forEach { staff ->
                            Box(Modifier.weight(1f)) {
                                RequestStaffCard(staff = staff, draft = selectedWeek.submissions[staff.id])
                            }
                        }
                        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeekModeControl(historyMode: Boolean, onChange: (Boolean) -> Unit) {
    val cafe = LocalCafeColors.current
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(999.dp))
            .background(cafe.tile)
            .border(1.dp, cafe.border, RoundedCornerShape(999.dp))
            .padding(3.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        listOf("هفته جاری", "انتخاب هفته").forEachIndexed { index, label ->
            val active = (index == 1) == historyMode
            val shape = RoundedCornerShape(999.dp)
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
                    .clip(shape)
                    .background(if (active) cafe.selectedTile else Color.Transparent)
                    .border(1.dp, if (active) cafe.selectedTileBorder else Color.Transparent, shape)
                    .selectable(active, role = Role.RadioButton) { onChange(index == 1) }
                    .padding(vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    color = scheme.onSurface,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    ),
                )
            }
        }
    }
}

@Composable
private fun RequestWeekCard(
    requestWeek: RequestWeek,
    offset: Int,
    submittedCount: Int,
    rosterSize: Int,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val cafe = LocalCafeColors.current
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    Column(
        Modifier
            .width(184.dp)
            .heightIn(min = 92.dp)
            .clip(shape)
            .background(if (selected) cafe.selectedTile else cafe.card)
            .border(1.dp, if (selected) cafe.selectedTileBorder else cafe.border, shape)
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(
            relativeWeekLabel(offset),
            color = if (selected) scheme.primary else cafe.mutedForeground,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
        )
        Text(
            requestWeek.week.rangeLabel,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
        )
        Text(
            "${submittedCount.persianDigits()}/${rosterSize.persianDigits()} ثبت‌شده",
            color = cafe.mutedForeground,
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
        )
        Text(
            requestWeek.week.compactStatusLabel,
            color = cafe.mutedForeground,
            maxLines = 1,
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
        )
    }
}

private fun relativeWeekLabel(offset: Int): String = when (offset) {
    -2 -> "دو هفته پیش"
    -1 -> "هفته گذشته"
    0 -> "هفته جاری"
    1 -> "هفته آینده"
    else -> if (offset < 0) "${(-offset).persianDigits()} هفته پیش" else "${offset.persianDigits()} هفته دیگر"
}

@Composable
private fun RequestSummaryCard(submittedCount: Int, pendingCount: Int) {
    val cafe = LocalCafeColors.current
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = cafe.card,
        contentColor = scheme.onSurface,
        border = BorderStroke(1.dp, cafe.border),
        tonalElevation = 0.dp,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SummaryMetric(
                label = "ثبت‌شده",
                count = submittedCount,
                color = scheme.primary,
                modifier = Modifier.weight(1f),
            )
            VerticalDivider(Modifier.height(36.dp), color = cafe.border)
            SummaryMetric(
                label = "در انتظار",
                count = pendingCount,
                color = if (pendingCount > 0) cafe.warningForeground else cafe.mutedForeground,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun SummaryMetric(label: String, count: Int, color: Color, modifier: Modifier = Modifier) {
    val cafe = LocalCafeColors.current
    Column(
        modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        Text(
            "${count.persianDigits()} نفر",
            color = color,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
        )
        Text(label, color = cafe.mutedForeground, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun RequestFilterRow(
    selected: Int,
    total: Int,
    submitted: Int,
    pending: Int,
    onSelect: (Int) -> Unit,
) {
    val cafe = LocalCafeColors.current
    val scheme = MaterialTheme.colorScheme
    val labels = listOf("همه", "ثبت‌شده", "در انتظار")
    val counts = listOf(total, submitted, pending)
    Row(
        Modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        labels.forEachIndexed { index, label ->
            val active = selected == index
            val shape = RoundedCornerShape(12.dp)
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
                    .clip(shape)
                    .background(if (active) cafe.selectedTile else cafe.tile)
                    .border(1.dp, if (active) cafe.selectedTileBorder else cafe.tileBorder, shape)
                    .selectable(active, role = Role.RadioButton) { onSelect(index) }
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "$label ${counts[index].persianDigits()}",
                    color = if (active) scheme.primary else scheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        fontFeatureSettings = "tnum",
                    ),
                )
            }
        }
    }
}

@Composable
private fun DayLegend() {
    val cafe = LocalCafeColors.current
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        val items = listOf(
            CafeIcons.Sunrise to "صبح",
            CafeIcons.Moon to "شب",
            CafeIcons.CheckCircle to "آزاد",
            CafeIcons.PowerOff to "استراحت",
            CafeIcons.Lock to "پیش‌فرض: آزاد",
        )
        for ((icon, label) in items) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                Icon(icon, null, Modifier.size(14.dp), tint = cafe.mutedForeground)
                Text(label, color = cafe.mutedForeground, style = MaterialTheme.typography.labelSmall)
            }
        }
        Text("— بدون درخواست", color = cafe.mutedForeground, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun RequestStaffCard(staff: BranchStaffProfile, draft: ScheduleDraft?) {
    val cafe = LocalCafeColors.current
    val scheme = MaterialTheme.colorScheme
    val target = if (staff.role.hasFixedFourShiftCap) 4 else draft?.target ?: staff.defaultTargetShifts
    val restCount = draft?.offDays?.size
    val notes = remember(draft) {
        if (draft == null) emptyList() else scheduleDays.mapNotNull { day ->
            val note = draft[day].note.trim()
            if (note.isEmpty()) null else day.label to note
        }
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = cafe.card,
        contentColor = scheme.onSurface,
        border = BorderStroke(1.dp, cafe.border),
        tonalElevation = 0.dp,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(if (staff.role.isLeadership) scheme.primaryContainer else cafe.tile)
                        .border(1.dp, if (staff.role.isLeadership) scheme.primary else cafe.border, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        staff.displayName.take(1),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (staff.role.isLeadership) scheme.onPrimaryContainer else scheme.onSurface,
                    )
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        staff.displayName,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        "${staff.role.label} · ${staff.starRating.persianDigits()} ستاره",
                        color = cafe.mutedForeground,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    )
                }
                if (draft != null) {
                    BadgeText(
                        label = "ثبت‌شده",
                        fill = cafe.selectedTile,
                        border = cafe.selectedTileBorder,
                        ink = scheme.onSurface,
                    )
                } else {
                    BadgeText(
                        label = "در انتظار",
                        fill = cafe.warning,
                        border = cafe.warningAccent,
                        ink = cafe.warningForeground,
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (staff.canBakerOpen) BadgeText("بیکر-اوپن", cafe.tile, cafe.border, scheme.onSurface)
                if (staff.canCashier) BadgeText("صندوق", cafe.tile, cafe.border, scheme.onSurface)
                if (staff.canFloor) BadgeText("سالن", cafe.tile, cafe.border, scheme.onSurface)
                BadgeText(
                    label = "هدف ${target.persianDigits()} شیفت",
                    fill = cafe.card,
                    border = cafe.border,
                    ink = cafe.mutedForeground,
                )
                if (restCount != null) {
                    BadgeText(
                        label = "استراحت ${restCount.persianDigits()} روز",
                        fill = cafe.card,
                        border = cafe.border,
                        ink = cafe.mutedForeground,
                    )
                }
            }

            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                for (day in scheduleDays) {
                    val selection = draft?.get(day)
                    val isDefault = draft != null && selection != null && day is WeekendDay && !selection.specialConditions
                    val visible = if (draft == null || selection == null || selection.off || isDefault) {
                        emptyList()
                    } else {
                        staffShiftChoices.filter { it in selection.shifts }
                    }
                    val description = when {
                        draft == null -> "بدون درخواست"
                        isDefault -> "پیش‌فرض: آزاد"
                        selection?.off == true -> "استراحت"
                        visible.isNotEmpty() -> visible.joinToString(" و ") { it.label }
                        else -> "بدون انتخاب"
                    }
                    val fill = when {
                        draft == null || isDefault -> cafe.muted
                        selection?.off == true -> cafe.tile
                        visible.isNotEmpty() -> cafe.selectedTile
                        else -> cafe.tile
                    }
                    val borderColor = when {
                        draft == null || isDefault || selection?.off == true || visible.isEmpty() -> cafe.border
                        else -> cafe.selectedTileBorder
                    }
                    Column(
                        Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            shortDayLabel(day),
                            maxLines = 1,
                            softWrap = false,
                            color = cafe.mutedForeground,
                            style = MaterialTheme.typography.labelSmall,
                        )
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 36.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(fill)
                                .border(1.dp, borderColor, RoundedCornerShape(8.dp))
                                .clearAndSetSemantics { contentDescription = "${day.label}: $description" },
                            contentAlignment = Alignment.Center,
                        ) {
                            when {
                                draft == null -> Text("—", color = cafe.mutedForeground, style = MaterialTheme.typography.labelMedium)
                                isDefault -> Icon(CafeIcons.Lock, null, Modifier.size(14.dp), tint = cafe.mutedForeground)
                                selection?.off == true -> Icon(CafeIcons.PowerOff, null, Modifier.size(14.dp), tint = scheme.onSurface)
                                visible.isEmpty() -> Text("—", color = cafe.mutedForeground, style = MaterialTheme.typography.labelMedium)
                                else -> Row(
                                    horizontalArrangement = Arrangement.spacedBy(1.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    visible.forEach { shift ->
                                        Icon(shiftIcon(shift), null, Modifier.size(13.dp), tint = scheme.primary)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (draft == null) {
                Text(
                    "هنوز درخواستی ثبت نکرده است.",
                    color = cafe.mutedForeground,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
            if (notes.isNotEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = cafe.warning,
                    contentColor = cafe.warningForeground,
                    border = BorderStroke(1.dp, cafe.warningAccent.copy(alpha = 0.45f)),
                    tonalElevation = 0.dp,
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        for ((dayLabel, note) in notes) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    dayLabel,
                                    color = cafe.warningForeground,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                )
                                Text(
                                    note,
                                    Modifier.weight(1f),
                                    color = cafe.warningForeground,
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun shortDayLabel(day: ScheduleDay): String = when (day) {
    Weekday.Saturday -> "شن"
    Weekday.Sunday -> "یک"
    Weekday.Monday -> "دو"
    Weekday.Tuesday -> "سه"
    Weekday.Wednesday -> "چهار"
    WeekendDay.Thursday -> "پنج"
    WeekendDay.Friday -> "جم"
}

private fun shiftIcon(shift: Shift): ImageVector = when (shift) {
    Shift.Morning -> CafeIcons.Sunrise
    Shift.Mid -> CafeIcons.Sun
    Shift.Night -> CafeIcons.Moon
    Shift.Open -> CafeIcons.CheckCircle
}

@Composable
private fun ExportRequestsDialog(state: ManagerScheduleState, onDismiss: () -> Unit) {
    val cafe = LocalCafeColors.current
    val scheme = MaterialTheme.colorScheme
    val sortedWeeks = remember(state.requestWeeks) {
        state.requestWeeks.sortedBy { it.week.startsAtMillis }
    }
    var scopeIndex by remember { mutableStateOf(0) }
    var selectedStaff by remember { mutableStateOf(emptySet<String>()) }
    var fromIndex by remember { mutableStateOf(0) }
    var toIndex by remember { mutableStateOf((sortedWeeks.size - 1).coerceAtLeast(0)) }
    var saving by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<ExportResult?>(null) }
    val coroutineScope = rememberCoroutineScope()

    val fromWeek = sortedWeeks.getOrNull(fromIndex)
    val toWeek = sortedWeeks.getOrNull(toIndex)
    val staffIds = remember(scopeIndex, state.roster, selectedStaff) {
        if (scopeIndex == 0) state.roster.map { it.id }.toSet() else selectedStaff
    }
    val weekCount = if (fromWeek != null && toWeek != null) toIndex - fromIndex + 1 else 0
    val rowCount = staffIds.size * weekCount
    val canSave = fromWeek != null && toWeek != null && staffIds.isNotEmpty() && !saving

    CafeModalDialog(
        onDismissRequest = onDismiss,
        title = "خروجی اکسل درخواست‌ها",
        subtitle = "فایل CSV با پشتیبانی از فارسی و اکسل",
        actions = {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.weight(0.4f).heightIn(min = 44.dp),
                shape = RoundedCornerShape(12.dp),
            ) { Text("بستن") }
            Button(
                onClick = {
                    if (saving) return@Button
                    val start = fromWeek?.week?.startsAtMillis ?: return@Button
                    val end = toWeek?.week?.startsAtMillis ?: return@Button
                    saving = true
                    result = null
                    coroutineScope.launch {
                        try {
                            val csv = exportRequestsCsv(sortedWeeks, state.roster, staffIds, start, end)
                            val name = requestExportFileName(sortedWeeks, start, end)
                            result = saveExportFile(name, csv)
                        } catch (failure: Exception) {
                            currentCoroutineContext().ensureActive()
                            result = ExportResult(false, "ذخیرهٔ فایل انجام نشد. دوباره تلاش کنید.")
                        } finally {
                            saving = false
                        }
                    }
                },
                enabled = canSave,
                modifier = Modifier.weight(0.6f).heightIn(min = 44.dp),
                shape = RoundedCornerShape(12.dp),
            ) {
                if (saving) {
                    CircularProgressIndicator(
                        Modifier.size(16.dp),
                        color = scheme.onPrimary,
                        strokeWidth = 2.dp,
                    )
                } else {
                    Text(if (result?.success == true) "ذخیره دوباره" else "ذخیره فایل")
                }
            }
        },
    ) {
        Text("پرسنل", style = MaterialTheme.typography.titleSmall)
        Row(
            Modifier.fillMaxWidth().selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf("همه پرسنل", "انتخاب پرسنل خاص").forEachIndexed { index, label ->
                val active = scopeIndex == index
                val shape = RoundedCornerShape(12.dp)
                Box(
                    Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                        .clip(shape)
                        .background(if (active) cafe.selectedTile else cafe.tile)
                        .border(1.dp, if (active) cafe.selectedTileBorder else cafe.tileBorder, shape)
                        .selectable(active, role = Role.RadioButton) { scopeIndex = index }
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label,
                        color = scheme.onSurface,
                        maxLines = 1,
                        softWrap = false,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        ),
                    )
                }
            }
        }

        if (scopeIndex == 1) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                state.roster.forEach { staff ->
                    val checked = staff.id in selectedStaff
                    val shape = RoundedCornerShape(999.dp)
                    Row(
                        Modifier
                            .heightIn(min = 44.dp)
                            .clip(shape)
                            .background(if (checked) cafe.selectedTile else cafe.tile)
                            .border(1.dp, if (checked) cafe.selectedTileBorder else cafe.tileBorder, shape)
                            .toggleable(
                                value = checked,
                                role = Role.Checkbox,
                            ) {
                                selectedStaff = if (it) selectedStaff + staff.id else selectedStaff - staff.id
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (checked) Icon(CafeIcons.CheckCircle, null, Modifier.size(14.dp), tint = scheme.primary)
                        Text(staff.displayName, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        Text("از هفته", style = MaterialTheme.typography.titleSmall)
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            sortedWeeks.forEachIndexed { index, requestWeek ->
                ChoicePill(
                    label = requestWeek.week.rangeLabel,
                    selected = fromIndex == index,
                    onClick = {
                        fromIndex = index
                        if (toIndex < index) toIndex = index
                    },
                )
            }
        }

        Text("تا هفته", style = MaterialTheme.typography.titleSmall)
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            sortedWeeks.forEachIndexed { index, requestWeek ->
                ChoicePill(
                    label = requestWeek.week.rangeLabel,
                    selected = toIndex == index,
                    onClick = {
                        toIndex = index
                        if (fromIndex > index) fromIndex = index
                    },
                )
            }
        }

        Text(
            if (staffIds.isEmpty()) {
                "حداقل یک پرسنل را انتخاب کنید."
            } else {
                "${staffIds.size.persianDigits()} پرسنل × ${weekCount.persianDigits()} هفته = ${rowCount.persianDigits()} ردیف"
            },
            color = if (staffIds.isEmpty()) scheme.error else cafe.mutedForeground,
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
        )
        Text(
            "روزهای ثبت‌نشده با «ثبت نشده» و تعطیلات پیش‌فرض با «پیش‌فرض: آزاد» در فایل مشخص می‌شوند.",
            color = cafe.mutedForeground,
            style = MaterialTheme.typography.labelSmall,
        )

        result?.let { outcome ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = if (outcome.success) cafe.selectedTile else cafe.warning,
                contentColor = if (outcome.success) scheme.onSurface else cafe.warningForeground,
                border = BorderStroke(1.dp, if (outcome.success) cafe.selectedTileBorder else cafe.warningAccent),
                tonalElevation = 0.dp,
            ) {
                Text(
                    outcome.message,
                    Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}

@Composable
private fun ChoicePill(label: String, selected: Boolean, onClick: () -> Unit) {
    val cafe = LocalCafeColors.current
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    Box(
        Modifier
            .heightIn(min = 44.dp)
            .clip(shape)
            .background(if (selected) cafe.selectedTile else cafe.tile)
            .border(1.dp, if (selected) cafe.selectedTileBorder else cafe.tileBorder, shape)
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = scheme.onSurface,
            maxLines = 1,
            softWrap = false,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                fontFeatureSettings = "tnum",
            ),
        )
    }
}
