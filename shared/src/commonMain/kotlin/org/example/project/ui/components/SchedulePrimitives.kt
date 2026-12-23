package org.example.project.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.example.project.domain.DaySelection
import org.example.project.domain.REQUIRED_SHIFTS_PER_DAY
import org.example.project.domain.persianDigits
import org.example.project.ui.theme.LocalCafeColors

@Composable
fun ShiftCountSegmentedControl(
    selectedCount: Int,
    onCountChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val cafe = LocalCafeColors.current
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(50)
    Row(
        modifier
            .clip(shape)
            .background(cafe.tile)
            .border(1.dp, cafe.tileBorder, shape)
            .padding(3.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        for (count in org.example.project.domain.shiftTargets) {
            val active = count == selectedCount
            Box(
                Modifier.weight(1f).heightIn(min = 44.dp)
                    .clip(shape)
                    .background(if (active) cafe.selectedTile else Color.Transparent)
                    .border(1.dp, if (active) cafe.selectedTileBorder else Color.Transparent, shape)
                    .focusOutline(shape)
                    .selectable(active, enabled = enabled, role = Role.RadioButton) { onCountChange(count) }
                    .padding(vertical = 3.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = count.persianDigits() + " شیفت",
                    maxLines = 1,
                    softWrap = false,
                    color = scheme.onSurface,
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
fun DayShiftCard(
    day: Weekday,
    selectedShifts: Set<Shift>,
    off: Boolean,
    noteExpanded: Boolean,
    note: String,
    onShiftChange: (Shift, Boolean) -> Unit,
    onOffChange: (Boolean) -> Unit,
    onNoteExpandedChange: (Boolean) -> Unit,
    onNoteChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    dateLabel: String = "",
    enabled: Boolean = true,
    morningBlocked: Boolean = false,
    wide: Boolean = false,
) {
    DayGroup(modifier) {
        DayControls(day.label, dateLabel, selectedShifts, off, enabled, morningBlocked, wide,
            onShiftChange, onOffChange) {
            val marked = noteExpanded || note.isNotBlank()
            val cafe = LocalCafeColors.current
            CafeIconAction(
                CafeIcons.Note, if (noteExpanded) "بستن یادداشت" else "نمایش یادداشت",
                if (marked) cafe.warning else cafe.tile,
                if (marked) cafe.warningForeground else MaterialTheme.colorScheme.onSurface,
                { onNoteExpandedChange(!noteExpanded) }, Modifier.size(44.dp), enabled,
            )
        }
        if (noteExpanded || (!enabled && note.isNotEmpty())) {
            OutlinedTextField(note, onNoteChange, Modifier.fillMaxWidth(), enabled = enabled,
                shape = RoundedCornerShape(12.dp), label = { Text("یادداشت اختیاری") })
        }
    }
}

@Composable
private fun DayGroup(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().background(LocalCafeColors.current.card, RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp), content = content,
    )
}

@Composable
private fun DayControls(
    day: String, date: String, shifts: Set<Shift>, off: Boolean, enabled: Boolean,
    blocked: Boolean, wide: Boolean, onShift: (Shift, Boolean) -> Unit, onOff: (Boolean) -> Unit,
    noteAction: @Composable () -> Unit = {},
) {
    val cafe = LocalCafeColors.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(if (wide) Modifier.width(124.dp) else Modifier.weight(1f)) {
            Text("$day $date", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            val selection = DaySelection(shifts)
            val status = when {
                off -> "روز استراحت"
                Shift.Open in shifts -> "آزاد انتخاب شد"
                selection.hasEnoughShifts -> "انتخاب شد"
                else -> "${selection.shiftRequirementProgress.persianDigits()} از ${REQUIRED_SHIFTS_PER_DAY.persianDigits()} انتخاب لازم"
            }
            Text(status, style = MaterialTheme.typography.labelSmall, color = cafe.mutedForeground)
        }
        if (wide) DayAvailability(shifts, off, onShift, enabled, blocked, Modifier.weight(1f))
        noteAction()
        OffDayToggle(off, enabled, onOff)
    }
    if (!wide) DayAvailability(shifts, off, onShift, enabled, blocked, Modifier.fillMaxWidth())
    if (blocked && !off) {
        Text(
            if (day == org.example.project.domain.Weekday.Saturday.label) "به‌دلیل شیفت شب جمعهٔ قبل، صبح شنبه مجاز نیست."
            else if (Shift.Morning in shifts) "صبح را بردارید یا شیفت شب روز قبل را تغییر دهید."
            else "بعد از شیفت شب، صبح روز بعد در دسترس نیست.",
            style = MaterialTheme.typography.labelMedium, color = cafe.mutedForeground,
        )
    }
}

@Composable
fun LockedWeekendCard(
    day: WeekendDay,
    specialConditions: Boolean,
    note: String,
    onSpecialConditionsChange: (Boolean) -> Unit,
    onNoteChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    selectedShifts: Set<Shift> = emptySet(),
    off: Boolean = false,
    onShiftChange: (Shift, Boolean) -> Unit = { _, _ -> },
    onOffChange: (Boolean) -> Unit = {},
    dateLabel: String = "",
    showError: Boolean = false,
    enabled: Boolean = true,
    morningBlocked: Boolean = false,
    wide: Boolean = false,
) {
    DayGroup(modifier) {
        val cafe = LocalCafeColors.current
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                if (!specialConditions) {
                    Text("${day.label} $dateLabel", style = MaterialTheme.typography.titleSmall)
                    Text("پیش‌فرض: آزاد", color = cafe.mutedForeground, style = MaterialTheme.typography.labelMedium)
                } else {
                    Text("تغییر برنامهٔ ${day.label}", style = MaterialTheme.typography.labelMedium)
                }
            }
            CafePillSwitch("شرایط خاص", specialConditions, enabled, onSpecialConditionsChange)
        }
        if (specialConditions) {
            DayControls(day.label, dateLabel, selectedShifts, off, enabled, morningBlocked, wide,
                onShiftChange, onOffChange)
            val missing = showError && note.isBlank()
            OutlinedTextField(note, onNoteChange, Modifier.fillMaxWidth(), enabled = enabled,
                shape = RoundedCornerShape(12.dp), label = { Text("توضیح شرایط خاص (الزامی)") },
                isError = missing, supportingText = if (missing) {{ Text("نوشتن توضیح الزامی است.") }} else null)
        }
    }
}

@Composable
fun ValidationFooterBar(
    validationError: String?,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
    submitted: Boolean = false,
    resubmitting: Boolean = false,
    highlightError: Boolean = true,
    enabled: Boolean = true,
    editLimitReached: Boolean = false,
    progress: String = "",
) {
    val cafe = LocalCafeColors.current
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth().dropShadow(RectangleShape,
            Shadow(24.dp, cafe.dockShadow, offset = DpOffset(0.dp, (-8).dp))),
        color = scheme.surfaceContainerLow,
        contentColor = scheme.onSurface,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Column(Modifier.fillMaxWidth()) {
            HorizontalDivider(thickness = 1.dp, color = cafe.border)
            Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val status = when {
                    editLimitReached -> "سقف ویرایش پس از ثبت پر شده است."
                    !enabled -> "مهلت ثبت به پایان رسید. فرم فقط خواندنی است."
                    submitted -> "ثبت شد — قابل ویرایش تا چهارشنبه \u2066۲۳:۵۹\u2069"
                    validationError != null && !highlightError -> progress
                    else -> validationError ?: progress.ifBlank { "آمادهٔ بررسی برنامه" }
                }
                Text(
                    status,
                    color = if (enabled && highlightError && validationError != null) scheme.error else scheme.onSurface,
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                )
                Button(
                    onClick = onSubmit,
                    enabled = enabled && !submitted,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = scheme.primary,
                        contentColor = scheme.onPrimary,
                        disabledContainerColor = cafe.tile,
                        disabledContentColor = cafe.mutedForeground,
                    ),
                ) {
                    Text(
                        text = when {
                            submitted -> "ثبت شد"
                            resubmitting -> "ویرایش و ثبت مجدد"
                            validationError != null && enabled && highlightError -> "بررسی و ثبت برنامه"
                            else -> "ثبت برنامه"
                        },
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}
