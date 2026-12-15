package org.example.project.ui.manager

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import org.example.project.domain.*
import org.example.project.domain.scheduling.BranchStaffProfile
import org.example.project.ui.theme.LocalCafeColors

@Composable
internal fun StaffOverview(state: ManagerScheduleState, model: ManagerScheduleViewModel, expanded: Boolean, showRules: Boolean) {
    val roster = state.roster
    val drafts = state.submissions
    var detail by rememberSaveable(showRules) { mutableStateOf<String?>(null) }
    val member = roster.find { it.id == detail }
    if (member != null) {
        StaffDialog(member, showRules, state, model) { detail = null }
    }
    var filter by rememberSaveable { mutableStateOf(0) }
    val visible = roster.filter { staff ->
        showRules || filter == 0 || (staff.id in drafts) == (filter == 1)
    }
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        val split = expanded && showRules
        val pairs = maxWidth >= if (split) 1020.dp else 700.dp
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (showRules) {
                    if (!split) RulesCard(state, model)
                    Text("اعضای تیم · ${roster.size.persianDigits()} نفر", style = MaterialTheme.typography.headlineMedium)
                    Text("${roster.count { it.role.isLeadership }.persianDigits()} مدیر و سرپرست · " +
                        "${roster.count { it.canBakerOpen }.persianDigits()} بیکر-اوپن",
                        style = MaterialTheme.typography.bodyMedium)
                } else {
                    Text("درخواست‌های هفته", style = MaterialTheme.typography.headlineMedium)
                    SubmissionFilters(filter, roster.size, drafts.size) { filter = it }
                }
                visible.chunked(if (pairs) 2 else 1).forEach { staffRow ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        staffRow.forEach { staff ->
                            Box(Modifier.weight(1f).clickable { detail = staff.id }) { StaffCard(staff, drafts[staff.id], showRules) }
                        }
                        if (pairs && staffRow.size == 1) Spacer(Modifier.weight(1f))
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
private fun SubmissionFilters(selected: Int, total: Int, count: Int, onSelect: (Int) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val options = listOf("همه" to total, "ثبت‌شده" to count, "در انتظار" to total - count)
    Row(Modifier.fillMaxWidth().background(LocalCafeColors.current.card, RoundedCornerShape(20.dp))
        .padding(4.dp).selectableGroup()) {
        options.forEachIndexed { index, option ->
            val active = index == selected
            Column(Modifier.weight(1f).background(if (active) scheme.primary else LocalCafeColors.current.card,
                RoundedCornerShape(16.dp)).selectable(active, role = Role.Tab) { onSelect(index) }
                .padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                val ink = if (active) scheme.onPrimary else scheme.onSurface
                Text(option.second.persianDigits(), color = ink, style = MaterialTheme.typography.titleMedium)
                Text(option.first, color = ink, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun StaffCard(staff: BranchStaffProfile, draft: ScheduleDraft?, team: Boolean) {
    val cafe = LocalCafeColors.current
    val scheme = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(20.dp), color = cafe.card, tonalElevation = 0.dp,
        border = androidx.compose.foundation.BorderStroke(1.dp, cafe.border), shadowElevation = 1.dp) {
        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(38.dp).background(scheme.primaryContainer, CircleShape), contentAlignment = Alignment.Center) {
                Text(staff.displayName.take(1), style = MaterialTheme.typography.titleMedium,
                    color = scheme.onPrimaryContainer)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(staff.displayName, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    if (team) BadgeText("${staff.starRating.persianDigits()}★", warm = true)
                    else BadgeText(if (draft == null) "در انتظار" else "ثبت‌شده", warm = draft == null)
                }
                if (team) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        BadgeText(staff.role.label)
                        if (staff.canBakerOpen) BadgeText("بیکر-اوپن", warm = true)
                    }
                } else {
                    val target = draft?.target ?: staff.defaultTargetShifts
                    val rest = draft?.offDays?.size?.persianDigits() ?: "—"
                    Text("هدف ${target.persianDigits()} شیفت · استراحت $rest روز", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
private fun BadgeText(label: String, warm: Boolean = false) {
    val cafe = LocalCafeColors.current
    Text(label, Modifier.background(if (warm) cafe.warning else cafe.tile, CircleShape)
        .padding(horizontal = 8.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall,
        color = if (warm) cafe.warningForeground else MaterialTheme.colorScheme.onSurface)
}

@Composable
private fun RulesCard(state: ManagerScheduleState, model: ManagerScheduleViewModel) {
    SummaryCard("قوانین چیدمان فعال") {
        Text("سهمیه استراحت هفتگی", style = MaterialTheme.typography.titleSmall)
        for (target in shiftTargets) {
            val days = state.policy.offDaysForTarget(target)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("${target.persianDigits()} شیفت", Modifier.weight(1f))
                TextButton(onClick = { model.updateGlobalOffDayRule(target, days - 1) },
                    enabled = days > 0, modifier = Modifier.width(44.dp), contentPadding = PaddingValues(0.dp)) { Text("−") }
                Text("${days.persianDigits()} روز", style = MaterialTheme.typography.labelMedium)
                TextButton(onClick = { model.updateGlobalOffDayRule(target, days + 1) },
                    enabled = days < 7, modifier = Modifier.width(44.dp), contentPadding = PaddingValues(0.dp)) { Text("+") }
            }
        }
        listOf(
            "سقف هفتگی مدیر و کمک‌مدیر ۴ شیفت است.",
            "مدیر، کمک‌مدیر و سرپرست‌ها باید ۵ ستاره باشند.",
            "روز عادی به یک نیروی ۴ ستاره یا دو نیروی ۳ ستاره نیاز دارد. در روز اوج دو نیروی ۴ ستاره لازم است.",
            "پس از شیفت شب، شیفت صبح مجاز نیست.",
        ).forEach { rule ->
            HorizontalDivider(color = LocalCafeColors.current.border)
            Text(rule, Modifier.padding(vertical = 4.dp), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun StaffDialog(
    member: BranchStaffProfile,
    team: Boolean,
    state: ManagerScheduleState,
    model: ManagerScheduleViewModel,
    close: () -> Unit,
) {
    val draft = state.submissions[member.id]
    AlertDialog(
        onDismissRequest = close,
        shape = RoundedCornerShape(24.dp),
        containerColor = LocalCafeColors.current.card,
        tonalElevation = 0.dp,
        title = { Text(member.displayName, style = MaterialTheme.typography.headlineMedium) },
        confirmButton = { TextButton(onClick = close) { Text("بستن") } },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (team) {
                    Text("${member.role.label} · ${member.starRating.persianDigits()} ستاره")
                    if (!member.role.isLeadership) {
                        Row(Modifier.fillMaxWidth().selectableGroup()) {
                            for (rating in 1..5) {
                                val active = member.starRating == rating
                                val scheme = MaterialTheme.colorScheme
                                Box(Modifier.weight(1f).height(44.dp)
                                    .background(if (active) scheme.primary else scheme.surfaceVariant, RoundedCornerShape(10.dp))
                                    .selectable(active, role = Role.RadioButton) {
                                        model.updateStaff(member.id, rating, member.canBakerOpen)
                                    }, contentAlignment = Alignment.Center) {
                                    Text("${rating.persianDigits()}★", color = if (active) scheme.onPrimary else scheme.onSurface)
                                }
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth().toggleable(member.canBakerOpen, role = Role.Switch) {
                        model.updateStaff(member.id, member.starRating, it)
                    }, verticalAlignment = Alignment.CenterVertically) {
                        Text("مجاز به بیکر-اوپن", Modifier.weight(1f))
                        Switch(member.canBakerOpen, onCheckedChange = null)
                    }
                } else {
                    if (draft == null) Text("هنوز درخواستی ثبت نشده است.")
                    else for (day in scheduleDays) {
                        val selection = draft[day]
                        val availability = when {
                            selection.off -> "استراحت"
                            day is WeekendDay && !selection.specialConditions -> "آزاد"
                            else -> selection.shifts.joinToString("، ") { it.label }.ifBlank { "—" }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(day.label)
                            Text(availability)
                        }
                        if (selection.note.isNotBlank()) Text(selection.note, style = MaterialTheme.typography.bodyMedium)
                        HorizontalDivider(color = LocalCafeColors.current.border)
                    }
                    val bonus = state.policy.staffOverrides[member.id]?.bonusEdits ?: 0
                    Text("ویرایش اضافه · ${bonus.persianDigits()}")
                    Button(onClick = { model.grantBonusEdit(member.id) }) { Text("+۱ ویرایش اضافه") }
                }
            }
        },
    )
}
