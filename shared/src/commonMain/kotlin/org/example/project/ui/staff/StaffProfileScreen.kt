package org.example.project.ui.staff

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.example.project.domain.AuthenticatedUser
import org.example.project.domain.ScheduleDraft
import org.example.project.domain.ScheduleDay
import org.example.project.domain.SchedulingWeek
import org.example.project.domain.Shift
import org.example.project.domain.Weekday
import org.example.project.domain.WeekendDay
import org.example.project.domain.persianDigits
import org.example.project.domain.scheduleDays
import org.example.project.ui.components.CafeIcons
import org.example.project.ui.components.CafeModalDialog
import org.example.project.ui.components.RestDayCount
import org.example.project.ui.theme.LocalCafeColors

@Composable
fun StaffProfileDialog(
    user: AuthenticatedUser,
    draft: ScheduleDraft,
    week: SchedulingWeek,
    state: StaffScheduleState,
    onDismiss: () -> Unit,
) {
    val cafe = LocalCafeColors.current
    val scheme = MaterialTheme.colorScheme
    val counts = Shift.entries.associateWith { shift ->
        scheduleDays.count { shift in draft[it].shifts }
    }
    val totalShifts = counts.values.sum()
    val offCount = draft.offDays.size

    CafeModalDialog(
        onDismissRequest = onDismiss,
        title = "پروفایل باریستا",
        subtitle = week.rangeLabel,
        actions = {
            androidx.compose.material3.Button(
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                    containerColor = scheme.primary,
                    contentColor = scheme.onPrimary,
                ),
            ) { Text("بستن", fontWeight = FontWeight.Bold) }
        },
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = cafe.tile,
            contentColor = scheme.onSurface,
            border = BorderStroke(1.dp, cafe.tileBorder),
            tonalElevation = 0.dp,
            shadowElevation = 2.dp,
        ) {
            Row(
                Modifier.padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(scheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(CafeIcons.Person, null, Modifier.size(24.dp), tint = scheme.primary)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        user.displayName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "باریستا • ${user.username}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = cafe.mutedForeground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    user.role.label,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = scheme.onPrimary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(scheme.primary)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }

        Text(
            "خلاصهٔ شیفت‌های هفته",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            StatCell("کل شیفت", totalShifts.persianDigits(), Modifier.weight(1f))
            StatCell(Shift.Morning.label, counts.getValue(Shift.Morning).persianDigits(), Modifier.weight(1f))
            StatCell(Shift.Mid.label, counts.getValue(Shift.Mid).persianDigits(), Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            StatCell(Shift.Night.label, counts.getValue(Shift.Night).persianDigits(), Modifier.weight(1f))
            StatCell(Shift.Open.label, counts.getValue(Shift.Open).persianDigits(), Modifier.weight(1f))
            StatCell(null, offCount.persianDigits(), Modifier.weight(1f))
        }

        Text(
            "نمای هفته",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for (day in scheduleDays) {
                val selection = draft[day]
                val lockedWeekend = day is WeekendDay && !selection.specialConditions
                val status = when {
                    lockedWeekend -> "آزاد"
                    selection.off -> null
                    selection.shifts.isEmpty() -> "—"
                    else -> selection.shifts.sortedBy(Shift::ordinal).joinToString("") { it.shortLabel }
                }
                val completed = selection.shifts.isNotEmpty() && !selection.off
                val fill = when {
                    selection.off -> cafe.muted
                    completed -> scheme.primaryContainer
                    else -> cafe.tile
                }
                val border = if (completed) cafe.selectedTileBorder else cafe.tileBorder
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(fill)
                        .border(1.dp, border, RoundedCornerShape(10.dp))
                        .padding(vertical = 5.dp, horizontal = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    Text(
                        day.shortLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = cafe.mutedForeground,
                    )
                    if (status == null) Icon(CafeIcons.SleepRest, "روز استراحت", Modifier.size(12.dp)) else Text(
                        status,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.sp, lineHeight = 11.sp, fontFeatureSettings = "tnum",
                        ),
                        color = if (completed) MaterialTheme.colorScheme.onSurface else cafe.mutedForeground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        RulesCard(draft, state)
    }
}

@Composable
private fun StatCell(label: String?, value: String, modifier: Modifier = Modifier) {
    val cafe = LocalCafeColors.current
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(10.dp)).background(cafe.tile)
            .border(1.dp, cafe.tileBorder, RoundedCornerShape(10.dp)).padding(vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        Text(
            value,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
            color = scheme.onSurface,
        )
        if (label == null) Icon(CafeIcons.SleepRest, "روز استراحت", Modifier.size(14.dp)) else Text(
            label,
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            color = cafe.mutedForeground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun RulesCard(draft: ScheduleDraft, state: StaffScheduleState) {
    val cafe = LocalCafeColors.current
    val scheme = MaterialTheme.colorScheme
    val quota4 = state.policy.offDaysForTarget(4, state.staffId).persianDigits()
    val quota5 = state.policy.offDaysForTarget(5, state.staffId).persianDigits()
    val quota6 = state.policy.offDaysForTarget(6, state.staffId).persianDigits()
    val rules = listOf(
        Triple(CafeIcons.SleepRest, "سهمیهٔ استراحت", "۴ شیفت ← $quota4 • ۵ شیفت ← $quota5 • ۶ شیفت ← $quota6"),
        Triple(CafeIcons.Moon, "صبح بعد از شب", "روز بعد از شیفت شب، شیفت صبح ممکن نیست."),
        Triple(CafeIcons.Clock, "مهلت ثبت", "چهارشنبه ۲۳:۵۹ به وقت تهران"),
        Triple(
            CafeIcons.Lock,
            "ویرایش پس از ثبت",
            "${state.remainingEdits.persianDigits()} از ${state.allowedEdits.persianDigits()} باقی مانده",
        ),
    )
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = cafe.card,
        contentColor = scheme.onSurface,
        border = BorderStroke(1.dp, cafe.border),
        tonalElevation = 0.dp,
        shadowElevation = 2.dp,
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                "قوانین فعال",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            )
            RestDayCount(
                text = "${draft.offDays.size.persianDigits()}/${draft.offQuota.persianDigits()}",
                color = scheme.primary,
            )
            HorizontalDivider(thickness = 1.dp, color = cafe.border)
            for (rule in rules) RuleRow(rule.first, rule.second, rule.third)
        }
    }
}

@Composable
private fun RuleRow(icon: ImageVector, title: String, description: String) {
    val cafe = LocalCafeColors.current
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(16.dp), tint = cafe.mutedForeground)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = cafe.mutedForeground,
            )
            Text(
                description,
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Start,
            )
        }
    }
}

private val ScheduleDay.shortLabel: String
    get() = when (this) {
        Weekday.Saturday -> "ش"
        Weekday.Sunday -> "ی"
        Weekday.Monday -> "د"
        Weekday.Tuesday -> "س"
        Weekday.Wednesday -> "چ"
        WeekendDay.Thursday -> "پ"
        WeekendDay.Friday -> "ج"
    }

private val Shift.shortLabel: String
    get() = when (this) {
        Shift.Morning -> "ص"
        Shift.Mid -> "م"
        Shift.Night -> "ش"
        Shift.Open -> "آ"
    }
