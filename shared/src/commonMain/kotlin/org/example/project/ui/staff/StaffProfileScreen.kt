package org.example.project.ui.staff

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.example.project.domain.*
import org.example.project.ui.components.CafeIcons
import org.example.project.ui.components.CafeInlineErrorBanner
import org.example.project.ui.components.CafeModalDialog
import org.example.project.ui.components.iconAndTime
import org.example.project.ui.components.isolated
import org.example.project.ui.theme.LocalCafeColors

@Composable
fun StaffProfileDialog(
    user: AuthenticatedUser,
    draft: ScheduleDraft,
    week: SchedulingWeek,
    state: StaffScheduleState,
    onRetryRefresh: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val cafe = LocalCafeColors.current
    val scheme = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    CafeModalDialog(
        onDismissRequest = onDismiss,
        title = "پروفایل باریستا",
        subtitle = week.rangeLabel,
        actions = {
            Button(onDismiss, Modifier.weight(1f).heightIn(min = 44.dp), shape = RoundedCornerShape(12.dp)) {
                Text("بستن")
            }
        },
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(CafeIcons.Person, null, Modifier.size(44.dp).background(scheme.primaryContainer,
                RoundedCornerShape(12.dp)).padding(10.dp), tint = scheme.onPrimaryContainer)
            Column(Modifier.weight(1f)) {
                Text(user.displayName, style = type.titleMedium, fontWeight = FontWeight.Bold)
                Text(user.role.label, style = type.labelMedium, color = cafe.mutedForeground)
                Text(user.username.toPersianDigits().isolated(), style = type.bodyMedium)
            }
        }
        state.refreshError?.let { refreshErr ->
            CafeInlineErrorBanner(
                message = refreshErr,
                onRetry = onRetryRefresh,
            )
        }
        val publishedAssignments = remember(state.publishedSchedules, state.staffId) {
            state.publishedSchedules.map { published ->
                published to scheduleDays.flatMap { day ->
                    published.days.getValue(day).assignments.filter { it.staffId == state.staffId }.map { day to it.slot }
                }
            }
        }
        if (publishedAssignments.isEmpty() && state.refreshError == null) {
            Text(
                "هنوز برنامهٔ منتشرشده‌ای برای این هفته ثبت نشده است.",
                style = type.bodyMedium,
                color = cafe.mutedForeground,
            )
        }
        for ((published, assignments) in publishedAssignments) {
            Text("برنامه منتشر شده · ${published.week.rangeLabel}", style = type.titleSmall)
            if (assignments.isEmpty()) Text("برای شما شیفتی ثبت نشده است.", style = type.bodyMedium)
            for ((day, slot) in assignments) {
                Text(
                    "${day.label} ${published.week.dates.getValue(day).label} · ${slot.station.label} · ${slot.timeLabel.isolated()}",
                    style = type.bodyMedium,
                )
            }
        }
        Text("خلاصه شیفت‌های هفته", style = type.titleSmall)
        val metrics = remember(draft) {
            listOf("شیفت انتخاب‌شده" to draft.selectedCount) +
                staffShiftChoices.map { shift -> shift.label to scheduleDays.count { shift in draft.activeShifts(it) } } +
                ("استراحت" to draft.offDays.size)
        }
        Column(Modifier.fillMaxWidth().background(cafe.card, RoundedCornerShape(16.dp)).padding(8.dp)) {
            metrics.chunked(3).forEachIndexed { index, cells ->
                if (index > 0) HorizontalDivider(color = cafe.border)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    cells.forEachIndexed { i, (label, count) ->
                        if (i > 0) VerticalDivider(Modifier.height(36.dp), color = cafe.border)
                        Column(Modifier.weight(1f).padding(vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(count.persianDigits(), style = type.headlineMedium)
                            Text(label, style = type.labelSmall, color = cafe.mutedForeground,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                        }
                    }
                }
            }
        }
        Text("نمای هفته", style = type.titleSmall)
        WeekStrip(draft)
        HorizontalDivider(color = cafe.border)
        Text("قوانین فعال", style = type.titleMedium)
        Text("سهمیه استراحت · ${draft.offDays.size.persianDigits()} از ${draft.offQuota.persianDigits()} روز استفاده شده",
            style = type.labelMedium)
        for (target in shiftTargets) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                val quota = state.policy.offDaysForTarget(target, state.staffId)
                Text("${target.persianDigits()} شیفت", Modifier.width(68.dp), style = type.bodyMedium)
                HorizontalDivider(Modifier.weight(1f), color = cafe.border)
                Text("${quota.persianDigits()} روز", Modifier.padding(start = 16.dp), style = type.bodyMedium)
            }
        }
        RuleRow(CafeIcons.CheckCircle, "حداقل روزانه", "حداقل یک شیفت در هر روز کاری (صبح، میانی، شب یا آزاد) کافی است.")
        RuleRow(CafeIcons.Sun, "شیفت میانی هفته", "انتخاب حداقل یک شیفت میانی در طول هفته برای همه پرسنل الزامی است.")
        RuleRow(CafeIcons.Moon, "صبح بعد از شب", "روز بعد از شیفت شب، شیفت صبح ممکن نیست.")
        RuleRow(CafeIcons.Clock, "مهلت ثبت", TehranDeadline)
        RuleRow(CafeIcons.Lock, "ویرایش پس از ثبت",
            "${state.remainingEdits.persianDigits()} از ${state.allowedEdits.persianDigits()} باقی مانده")
    }
}

@Composable
private fun WeekStrip(draft: ScheduleDraft) {
    val cafe = LocalCafeColors.current
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        for (day in scheduleDays) {
            val default = draft.isDefault(day)
            val shifts = staffShiftChoices.filter { it in draft.activeShifts(day) }
            val status = when {
                default -> "پیش‌فرض: آزاد"
                draft[day].off -> "استراحت"
                shifts.isEmpty() -> "بدون انتخاب"
                else -> shifts.joinToString("، ") { it.label }
            }
            Column(
                Modifier.weight(1f).fillMaxHeight().clearAndSetSemantics {
                    contentDescription = "${day.label}، $status"
                }.background(if (default) cafe.muted else cafe.card, RoundedCornerShape(8.dp)).padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(day.shortLabel, style = MaterialTheme.typography.labelMedium)
                when {
                    default -> Icon(CafeIcons.Lock, null, Modifier.size(16.dp), tint = cafe.mutedForeground)
                    draft[day].off -> Icon(CafeIcons.PowerOff, null, Modifier.size(16.dp))
                    shifts.isEmpty() -> Text("—", style = MaterialTheme.typography.labelSmall)
                    else -> shifts.forEach { Icon(it.iconAndTime.first, null, Modifier.size(16.dp)) }
                }
            }
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        val legend = staffShiftChoices.map { it.iconAndTime.first to it.label } +
            listOf(CafeIcons.PowerOff to "استراحت", CafeIcons.Lock to "پیش‌فرض: آزاد")
        for ((icon, label) in legend) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                Icon(icon, null, Modifier.size(14.dp))
                Text(label, style = MaterialTheme.typography.labelSmall)
            }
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
