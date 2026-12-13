package org.example.project.ui.staff

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import org.example.project.domain.*
import org.example.project.ui.components.CafeIconAction
import org.example.project.ui.components.CafeIcons
import org.example.project.ui.components.iconAndTime
import org.example.project.ui.theme.LocalCafeColors

@Composable
internal fun ScheduleConfirmationScreen(
    state: StaffScheduleState,
    staffName: String,
    onEdit: () -> Unit,
    onConfirm: () -> Unit,
) {
    val cafe = LocalCafeColors.current
    val scheme = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val week = state.week
    val draft = state.draft
    val shiftCount = scheduleDays.sumOf { day ->
        val selection = draft[day]
        if (selection.off || (day is WeekendDay && !selection.specialConditions)) 0 else selection.shifts.size
    }
    val noteCount = scheduleDays.count { draft[it].note.isNotBlank() }
    Column(Modifier.fillMaxSize().background(scheme.background)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            CafeIconAction(CafeIcons.BackRight, "بازگشت", cafe.card, scheme.onSurface, onEdit, Modifier.size(36.dp))
            Column(Modifier.weight(1f)) {
                Text("تایید نهایی برنامه", style = type.headlineMedium)
                Text("${week.rangeLabel} · $staffName", style = type.labelSmall, color = cafe.mutedForeground)
            }
            ReviewPill(week.compactStatusLabel, cafe.warning, cafe.warningForeground, CafeIcons.Clock)
        }
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ReviewCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Metric("${shiftCount.persianDigits()} / ${draft.target.persianDigits()}", "شیفت انتخاب‌شده")
                    Metric("${draft.offDays.size.persianDigits()} / ${draft.offQuota.persianDigits()}", "روز استراحت")
                    Metric(noteCount.persianDigits(), "یادداشت ثبت‌شده")
                }
            }
            ReviewCard {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("خلاصه شیفت‌های هفته", Modifier.weight(1f), style = type.titleMedium)
                    Text("${scheduleDays.size.persianDigits()} روز", color = cafe.mutedForeground, style = type.labelSmall)
                }
                scheduleDays.forEach { day ->
                    HorizontalDivider(color = cafe.border)
                    ReviewDay(day, week.dates.getValue(day).label, draft[day])
                }
            }
            ReviewCard {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(CafeIcons.Info, null, Modifier.size(18.dp), tint = scheme.primary)
                    val edits = state.editsAfterThisSubmit
                    val rights = if (edits == 0) "پس از این ثبت، امکان ویرایش باقی نمی‌ماند."
                        else "تا پایان مهلت ثبت می‌توانید برنامه را حداکثر ${edits.persianDigits()} بار دیگر ویرایش کنید."
                    Text("پس از تایید نهایی، برنامه برای سرپرست کافه ارسال می‌شود. $rights", style = type.bodyMedium)
                }
            }
            Spacer(Modifier.height(2.dp))
        }
        Surface(color = scheme.surfaceContainerLow, tonalElevation = 0.dp, shadowElevation = 4.dp) {
            Column {
                HorizontalDivider(color = cafe.border)
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val shape = RoundedCornerShape(12.dp)
                    Button(onEdit, Modifier.weight(0.36f).height(46.dp), shape = shape,
                        border = BorderStroke(1.dp, cafe.border),
                        colors = ButtonDefaults.buttonColors(containerColor = cafe.secondary, contentColor = scheme.onSurface)) {
                        Text("ویرایش")
                    }
                    Button(onConfirm, Modifier.weight(0.64f).height(46.dp), enabled = state.canEdit,
                        shape = shape, contentPadding = PaddingValues(horizontal = 8.dp)) {
                        Icon(CafeIcons.CheckCircle, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("ارسال و ثبت نهایی")
                    }
                }
            }
        }
    }
}

@Composable
private fun ReviewCard(content: @Composable ColumnScope.() -> Unit) {
    val cafe = LocalCafeColors.current
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = cafe.card,
        contentColor = MaterialTheme.colorScheme.onSurface, border = BorderStroke(1.dp, cafe.border),
        tonalElevation = 0.dp, shadowElevation = 2.dp) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

@Composable
private fun RowScope.Metric(value: String, caption: String) {
    val cafe = LocalCafeColors.current
    Column(Modifier.weight(1f).background(cafe.tile, RoundedCornerShape(12.dp)).padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.headlineMedium)
        Text(caption, color = cafe.mutedForeground, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun ReviewDay(day: ScheduleDay, date: String, selection: DaySelection) {
    val cafe = LocalCafeColors.current
    val scheme = MaterialTheme.colorScheme
    val locked = day is WeekendDay && !selection.specialConditions
    val active = !locked && !selection.off && selection.shifts.isNotEmpty()
    val dot = when {
        active -> scheme.primary
        !locked && selection.off -> cafe.warningAccent
        else -> cafe.mutedForeground
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Spacer(Modifier.size(8.dp).background(dot, CircleShape))
        Text("${day.label} $date", Modifier.weight(0.42f), style = MaterialTheme.typography.titleSmall)
        FlowRow(Modifier.weight(0.58f), horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
            when {
                locked -> ReviewPill("پیش‌فرض: آزاد", cafe.tile, cafe.mutedForeground)
                selection.off -> ReviewPill("روز استراحت", cafe.warning, cafe.warningForeground, CafeIcons.SleepRest,
                    BorderStroke(1.dp, cafe.warningAccent))
                active -> Shift.entries.filter { it in selection.shifts }.forEach { shift ->
                    val (icon, time) = shift.iconAndTime
                    ReviewPill("${shift.label} $time", scheme.primary, scheme.onPrimary, icon)
                }
                else -> ReviewPill("بدون شیفت", cafe.tile, cafe.mutedForeground)
            }
        }
    }
    if (selection.note.isNotBlank()) {
        Row(Modifier.fillMaxWidth().background(cafe.warning, RoundedCornerShape(10.dp)).padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(CafeIcons.Note, null, Modifier.size(16.dp), tint = cafe.warningForeground)
            Text("یادداشت: ${selection.note}", color = cafe.warningForeground, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun ReviewPill(text: String, fill: Color, ink: Color, icon: ImageVector? = null, border: BorderStroke? = null) {
    Surface(shape = CircleShape, color = fill, contentColor = ink, border = border, tonalElevation = 0.dp) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) Icon(icon, null, Modifier.size(14.dp))
            Text(text, style = MaterialTheme.typography.labelSmall)
        }
    }
}
