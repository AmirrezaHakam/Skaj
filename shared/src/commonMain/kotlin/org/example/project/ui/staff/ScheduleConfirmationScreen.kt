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
import androidx.compose.runtime.remember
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
    val notes = remember(draft) { scheduleDays.count { !draft.isDefault(it) && draft[it].note.isNotBlank() } }
    val selectedCount = remember(draft) { draft.selectedCount }
    BoxWithConstraints(Modifier.fillMaxSize().background(scheme.background)) {
        val wide = maxWidth >= 680.dp
        Column {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                CafeIconAction(CafeIcons.BackRight, "بازگشت به ویرایش", cafe.card, scheme.onSurface, onEdit, Modifier.size(48.dp))
                Column(Modifier.weight(1f)) {
                    Text("تأیید نهایی برنامه", style = type.headlineMedium)
                    Text("${week.rangeLabel} · $staffName", style = type.labelSmall, color = cafe.mutedForeground)
                }
                ReviewPill(week.compactStatusLabel, cafe.warning, cafe.warningForeground, CafeIcons.Clock)
            }
            Row(Modifier.weight(1f).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ReviewCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Metric(selectedCount.persianDigits(), "شیفت انتخاب‌شده")
                            VerticalDivider(Modifier.height(32.dp), color = cafe.border)
                            Metric("${draft.offDays.size.persianDigits()} از ${draft.offQuota.persianDigits()}", "روز استراحت استفاده شده")
                            VerticalDivider(Modifier.height(32.dp), color = cafe.border)
                            Metric(notes.persianDigits(), "یادداشت")
                        }
                    }
                    ReviewCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("خلاصه شیفت‌های هفته", Modifier.weight(1f), style = type.titleMedium)
                            Text("هدف: ${draft.target.persianDigits()} شیفت", style = type.labelMedium)
                        }
                        for (day in scheduleDays) {
                            HorizontalDivider(color = cafe.border)
                            ReviewDay(day, week.dates.getValue(day).label, draft[day])
                        }
                    }
                }
                if (wide) {
                    Column(Modifier.widthIn(max = 360.dp).weight(0.8f).verticalScroll(rememberScrollState())) {
                        ReviewCard {
                            Text("مهلت ثبت", style = type.titleMedium)
                            Text(TehranDeadline, style = type.bodyMedium, color = cafe.warningForeground)
                            HorizontalDivider(color = cafe.border)
                            ReviewActions(state, onEdit, onConfirm)
                        }
                    }
                }
            }
            if (!wide) {
                Surface(color = scheme.surfaceContainerLow, tonalElevation = 0.dp, shadowElevation = 4.dp) {
                    Column {
                        HorizontalDivider(color = cafe.border)
                        Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                            ReviewActions(state, onEdit, onConfirm)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReviewActions(state: StaffScheduleState, onEdit: () -> Unit, onConfirm: () -> Unit) {
    val edits = state.editsAfterThisSubmit
    val rights = if (edits == 0) "پس از ثبت امکان ویرایش ندارید."
        else "تا پایان مهلت ثبت، ${edits.persianDigits()} بار دیگر می‌توانید ویرایش کنید."
    Text("برنامه برای سرپرست کافه ارسال می‌شود. $rights", style = MaterialTheme.typography.bodyMedium)
    state.submissionError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
    Spacer(Modifier.height(8.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val shape = RoundedCornerShape(12.dp)
        OutlinedButton(onEdit, Modifier.weight(0.35f).heightIn(min = 46.dp), shape = shape,
            enabled = !state.savingSubmission, contentPadding = PaddingValues(6.dp)) { Text("ویرایش") }
        Button(onConfirm, Modifier.weight(0.65f).heightIn(min = 46.dp), enabled = state.canEdit,
            shape = shape, contentPadding = PaddingValues(6.dp)) {
            Text(if (state.savingSubmission) "در حال ذخیره" else "ارسال و ثبت نهایی")
        }
    }
}

@Composable
private fun ReviewCard(content: @Composable ColumnScope.() -> Unit) {
    val cafe = LocalCafeColors.current
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = cafe.card,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 0.dp, shadowElevation = 0.dp) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

@Composable
private fun RowScope.Metric(value: String, caption: String) {
    val cafe = LocalCafeColors.current
    Column(Modifier.weight(1f).padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.headlineMedium)
        Text(caption, textAlign = androidx.compose.ui.text.style.TextAlign.Center, color = cafe.mutedForeground, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun ReviewDay(day: ScheduleDay, date: String, selection: DaySelection) {
    val cafe = LocalCafeColors.current
    val scheme = MaterialTheme.colorScheme
    val locked = day is WeekendDay && !selection.specialConditions
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("${day.label} $date", Modifier.weight(0.38f), style = MaterialTheme.typography.titleSmall)
        FlowRow(Modifier.weight(0.62f), horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val outline = BorderStroke(1.dp, cafe.tileBorder)
            when {
                locked -> ReviewPill("پیش‌فرض: آزاد", cafe.muted, cafe.mutedForeground)
                selection.off -> ReviewPill("استراحت", Color.Transparent, scheme.onSurface, CafeIcons.PowerOff, outline)
                else -> staffShiftChoices.filter { it in selection.shifts }.forEach { shift ->
                    val (icon, time) = shift.iconAndTime
                    ReviewPill("${shift.label} $time", Color.Transparent, scheme.onSurface, icon, outline)
                }
            }
        }
    }
    if (!locked && selection.note.isNotBlank()) {
        Row(Modifier.background(cafe.warning, RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(CafeIcons.Note, null, Modifier.size(16.dp), tint = cafe.warningForeground)
            Text("یادداشت: ${selection.note}", color = cafe.warningForeground, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun ReviewPill(text: String, fill: Color, ink: Color, icon: ImageVector? = null, border: BorderStroke? = null) {
    Surface(shape = CircleShape, color = fill, contentColor = ink, border = border, tonalElevation = 0.dp) {
        Row(Modifier.padding(horizontal = 6.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) Icon(icon, null, Modifier.size(14.dp))
            Text(text, style = MaterialTheme.typography.labelSmall)
        }
    }
}
