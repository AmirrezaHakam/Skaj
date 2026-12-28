package org.example.project.ui.manager

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.example.project.domain.*
import org.example.project.domain.scheduling.BranchStaffProfile
import org.example.project.ui.components.CafeEmptyStateCard
import org.example.project.ui.components.CafeIcons
import org.example.project.ui.components.CafeModalDialog
import org.example.project.ui.components.CafeSearchField
import org.example.project.ui.theme.LocalCafeColors

@Composable
internal fun StaffOverview(state: ManagerScheduleState, model: ManagerScheduleViewModel, expanded: Boolean) {
    val roster = state.roster
    val drafts = state.submissions
    val cafe = LocalCafeColors.current
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var detailId by rememberSaveable { mutableStateOf<String?>(null) }
    var searchQuery by rememberSaveable { mutableStateOf("") }

    roster.find { it.id == editingId && !it.role.hasFixedFourShiftCap }?.let { member ->
        StaffProfileEditorDialog(member, model) { editingId = null }
    }
    roster.find { it.id == detailId }?.let { member ->
        StaffDetailDialog(member, state, model) { detailId = null }
    }

    val summaryText = remember(roster) {
        "${roster.count { it.role.isLeadership }.persianDigits()} مدیر و سرپرست · " +
            "${roster.count { it.canBakerOpen }.persianDigits()} بیکر-اوپن · " +
            "${roster.count { it.canCashier }.persianDigits()} صندوق · " +
            "${roster.count { it.canFloor }.persianDigits()} سالن"
    }
    val filteredRoster = remember(roster, searchQuery) {
        val needle = searchQuery.normalizePersianForSearch()
        if (needle.isEmpty()) roster
        else roster.filter { staff ->
            staff.displayName.normalizePersianForSearch().contains(needle) ||
                staff.role.label.normalizePersianForSearch().contains(needle) ||
                "${staff.starRating} ستاره".normalizePersianForSearch().contains(needle) ||
                (staff.canBakerOpen && "بیکر اوپن".contains(needle)) ||
                (staff.canCashier && "صندوق".contains(needle)) ||
                (staff.canFloor && "سالن".contains(needle))
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        val split = expanded
        val pairs = maxWidth >= if (split) 1020.dp else 700.dp
        val columns = if (pairs) 2 else 1
        val staffRows = remember(filteredRoster, columns) { filteredRoster.chunked(columns) }
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            LazyColumn(
                Modifier.weight(1f),
                contentPadding = PaddingValues(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (!split) {
                    item(key = "rules_card") { RulesCard(state, model) }
                }
                item(key = "team_header") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("اعضای تیم · ${roster.size.persianDigits()} نفر", style = MaterialTheme.typography.headlineMedium)
                            Text(
                                summaryText,
                                color = cafe.mutedForeground,
                                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                            )
                        }
                        if (roster.isNotEmpty()) {
                            CafeSearchField(
                                query = searchQuery,
                                onQueryChange = { searchQuery = it },
                                placeholder = "جستجوی نام یا نقش عضو تیم...",
                            )
                        }
                    }
                }
                if (roster.isEmpty()) {
                    item(key = "team_empty") {
                        CafeEmptyStateCard(
                            title = "اعضای تیم خالی است",
                            description = "هیچ پرسنلی در فهرست شعبه ثبت نشده است.",
                            icon = CafeIcons.Person,
                            actionLabel = "بازگردانی تیم نمونه",
                            onAction = model::resetRosterToDemo,
                        )
                    }
                } else if (filteredRoster.isEmpty()) {
                    item(key = "team_search_empty") {
                        CafeEmptyStateCard(
                            title = "همکاری با این جستجو پیدا نشد",
                            description = "عبارت جستجو را تغییر دهید یا پاک کنید تا همهٔ اعضای تیم نمایش داده شوند.",
                            icon = CafeIcons.Person,
                            actionLabel = "پاک کردن جستجو",
                            onAction = { searchQuery = "" },
                        )
                    }
                } else {
                    items(staffRows, key = { row -> row.joinToString("|") { it.id } }) { staffRow ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            staffRow.forEach { staff ->
                                Box(Modifier.weight(1f)) {
                                    StaffCard(
                                        staff = staff,
                                        onClick = {
                                            if (staff.role.hasFixedFourShiftCap) detailId = staff.id else editingId = staff.id
                                        },
                                    )
                                }
                            }
                            if (pairs && staffRow.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
            if (split) {
                Column(Modifier.width(284.dp).verticalScroll(rememberScrollState()).padding(vertical = 12.dp)) {
                    RulesCard(state, model)
                }
            }
        }
    }
}

@Composable
private fun StaffCard(staff: BranchStaffProfile, onClick: () -> Unit) {
    val cafe = LocalCafeColors.current
    val scheme = MaterialTheme.colorScheme
    val cardShape = RoundedCornerShape(16.dp)
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = cardShape,
        color = cafe.card,
        contentColor = scheme.onSurface,
        border = BorderStroke(1.dp, cafe.border),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(38.dp)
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
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        staff.displayName,
                        Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    BadgeText(
                        label = "${staff.starRating.persianDigits()}★",
                        fill = if (staff.role.isLeadership) scheme.primaryContainer else cafe.tile,
                        border = if (staff.role.isLeadership) scheme.primary.copy(alpha = 0.25f) else cafe.border,
                        ink = if (staff.role.isLeadership) scheme.onPrimaryContainer else scheme.onSurface,
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    BadgeText(
                        label = staff.role.label,
                        fill = if (staff.role.isLeadership) scheme.primaryContainer else cafe.tile,
                        border = if (staff.role.isLeadership) scheme.primary.copy(alpha = 0.25f) else cafe.border,
                        ink = if (staff.role.isLeadership) scheme.onPrimaryContainer else scheme.onSurface,
                    )
                    if (staff.canBakerOpen) BadgeText("بیکر-اوپن", cafe.tile, cafe.border, scheme.onSurface)
                    if (staff.canCashier) BadgeText("صندوق", cafe.tile, cafe.border, scheme.onSurface)
                    if (staff.canFloor) BadgeText("سالن", cafe.tile, cafe.border, scheme.onSurface)
                }
                if (staff.role.hasFixedFourShiftCap) {
                    Text(
                        "نقش ثابت مدیریتی · جزئیات درخواست",
                        color = cafe.mutedForeground,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        }
    }
}

@Composable
internal fun BadgeText(label: String, fill: Color, border: Color, ink: Color) {
    val shape = RoundedCornerShape(999.dp)
    Text(
        text = label,
        modifier = Modifier
            .clip(shape)
            .background(fill)
            .border(1.dp, border, shape)
            .padding(horizontal = 8.dp, vertical = 2.dp),
        maxLines = 1,
        softWrap = false,
        style = MaterialTheme.typography.labelSmall.copy(
            fontWeight = FontWeight.Medium,
            fontFeatureSettings = "tnum",
        ),
        color = ink,
    )
}

@Composable
private fun RulesCard(state: ManagerScheduleState, model: ManagerScheduleViewModel) {
    val cafe = LocalCafeColors.current
    SummaryCard("قوانین چیدمان فعال") {
        Text("سهمیه استراحت هفتگی", style = MaterialTheme.typography.titleSmall)
        for (target in shiftTargets) {
            val days = state.policy.offDaysForTarget(target)
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(cafe.tile)
                    .border(1.dp, cafe.border, RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "${target.persianDigits()} شیفت",
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                )
                TextButton(
                    onClick = { model.updateGlobalOffDayRule(target, days - 1) },
                    enabled = days > 0,
                    modifier = Modifier
                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        .semantics {
                            contentDescription = "کاهش سهمیه استراحت ${target.persianDigits()} شیفت"
                        },
                    contentPadding = PaddingValues(0.dp),
                ) { Text("−") }
                Text(
                    "${days.persianDigits()} روز",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                )
                TextButton(
                    onClick = { model.updateGlobalOffDayRule(target, days + 1) },
                    enabled = days < 7,
                    modifier = Modifier
                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        .semantics {
                            contentDescription = "افزایش سهمیه استراحت ${target.persianDigits()} شیفت"
                        },
                    contentPadding = PaddingValues(0.dp),
                ) { Text("+") }
            }
        }
        listOf(
            "سقف هفتگی مدیر و دستیار مدیر ۴ شیفت است.",
            "مدیر، دستیار مدیر و سرپرست‌ها باید ۵ ستاره باشند.",
            "بیکر-اوپن، صندوق و سالن فقط با مجوز مربوط قابل واگذاری است.",
            "حداقل یک شیفت در هر روز کاری (صبح، میانی، شب یا آزاد) کافی است.",
            "انتخاب حداقل یک شیفت میانی در طول هفته برای همه پرسنل الزامی است.",
            "روز عادی به یک نیروی ۴ ستاره یا دو نیروی ۳ ستاره نیاز دارد. در روز اوج دو نیروی ۴ ستاره لازم است.",
            "پس از شیفت شب، شیفت صبح مجاز نیست.",
        ).forEach { rule ->
            HorizontalDivider(color = cafe.border)
            Text(
                rule,
                Modifier.padding(vertical = 2.dp),
                color = cafe.mutedForeground,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun StaffDetailDialog(
    member: BranchStaffProfile,
    state: ManagerScheduleState,
    model: ManagerScheduleViewModel,
    close: () -> Unit,
) {
    val draft = state.submissions[member.id]
    val cafe = LocalCafeColors.current
    val scheme = MaterialTheme.colorScheme
    CafeModalDialog(
        onDismissRequest = close,
        title = member.displayName,
        subtitle = "${member.role.label} · ${member.starRating.persianDigits()} ستاره",
        actions = {
            Button(onClick = close, Modifier.fillMaxWidth().heightIn(min = 44.dp), shape = RoundedCornerShape(12.dp)) {
                Text("بستن")
            }
        },
    ) {
        Text(
            "این نقش ثابت است و از این بخش ویرایش نمی‌شود.",
            style = MaterialTheme.typography.bodyMedium,
            color = cafe.mutedForeground,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (member.canBakerOpen) BadgeText("بیکر-اوپن", cafe.tile, cafe.border, scheme.onSurface)
            if (member.canCashier) BadgeText("صندوق", cafe.tile, cafe.border, scheme.onSurface)
            if (member.canFloor) BadgeText("سالن", cafe.tile, cafe.border, scheme.onSurface)
        }
        HorizontalDivider(color = cafe.border)
        Text("درخواست هفتگی", style = MaterialTheme.typography.titleSmall)
        if (draft == null) {
            Text("هنوز درخواستی ثبت نشده است.", color = cafe.mutedForeground)
        } else {
            for (day in scheduleDays) {
                val selection = draft[day]
                val visible = staffShiftChoices.filter { it in selection.shifts }
                val availability = when {
                    selection.off -> "استراحت"
                    day is WeekendDay && !selection.specialConditions -> "پیش‌فرض: آزاد"
                    visible.isNotEmpty() -> visible.joinToString("، ") { it.label }
                    else -> "—"
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(day.label, style = MaterialTheme.typography.labelMedium)
                    Text(availability, color = cafe.mutedForeground, style = MaterialTheme.typography.bodyMedium)
                }
                if (selection.note.isNotBlank()) {
                    Text(selection.note, color = cafe.mutedForeground, style = MaterialTheme.typography.bodyMedium)
                }
                HorizontalDivider(color = cafe.border)
            }
        }
        val bonus = state.policy.staffOverrides[member.id]?.bonusEdits ?: 0
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "ویرایش اضافه · ${bonus.persianDigits()}",
                Modifier.weight(1f),
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            )
            Button(
                onClick = { model.grantBonusEdit(member.id) },
                shape = RoundedCornerShape(12.dp),
            ) { Text("+۱ ویرایش اضافه") }
        }
    }
}
