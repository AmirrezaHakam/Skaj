package org.example.project.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
    val trackShape = RoundedCornerShape(999.dp)
    val shape = trackShape
    Row(
        modifier
            .clip(trackShape)
            .background(cafe.tile)
            .border(1.dp, cafe.tileBorder, trackShape)
            .padding(3.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        for (count in org.example.project.domain.shiftTargets) {
            val active = count == selectedCount
            Box(
                Modifier.weight(1f).heightIn(min = 30.dp)
                    .shadow(if (active) 2.dp else 0.dp, shape).clip(shape)
                    .background(if (active) scheme.primary else Color.Transparent)
                    .selectable(active, enabled = enabled, role = Role.RadioButton) { onCountChange(count) }
                    .padding(vertical = 3.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = listOf("۴", "۵", "۶")[count - 4] + " شیفت",
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    color = if (active) scheme.onPrimary else scheme.onSurface,
                    style = MaterialTheme.typography.labelLarge.copy(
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
) {
    val cafe = LocalCafeColors.current
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth().dropShadow(
            RoundedCornerShape(20.dp), Shadow(10.dp, cafe.cardShadow, offset = DpOffset(0.dp, 2.dp)),
        ), shape = RoundedCornerShape(20.dp),
        color = if (off) cafe.muted else cafe.card, contentColor = scheme.onSurface,
        border = BorderStroke(1.dp, cafe.border),
        tonalElevation = 0.dp, shadowElevation = 0.dp,
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (dateLabel.isEmpty()) day.label else "${day.label} $dateLabel",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                )
                CafeIconAction(
                    icon = CafeIcons.Note,
                    label = if (noteExpanded) "بستن یادداشت" else "نمایش یادداشت",
                    fill = cafe.tile,
                    ink = if (note.isNotBlank()) scheme.tertiary else scheme.onSurface,
                    onClick = { onNoteExpandedChange(!noteExpanded) },
                    modifier = Modifier.size(30.dp),
                    enabled = enabled,
                    borderColor = cafe.tileBorder,
                )
                Spacer(Modifier.width(6.dp))
                OffDayToggle(off, enabled, onOffChange)
            }
            DayAvailability(selectedShifts, off, onShiftChange, enabled, morningBlocked)
            if (noteExpanded || (!enabled && note.isNotEmpty())) {
                OutlinedTextField(value = note, onValueChange = onNoteChange, enabled = enabled,
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp),
                    label = { Text("یادداشت اختیاری") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = scheme.onSurfaceVariant,
                        unfocusedBorderColor = cafe.tileBorder,
                        focusedLabelColor = scheme.onSurfaceVariant,
                        unfocusedLabelColor = cafe.mutedForeground,
                        cursorColor = scheme.onSurface,
                    ))
            }
        }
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
) {
    val cafe = LocalCafeColors.current
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth().dropShadow(
            RoundedCornerShape(20.dp), Shadow(10.dp, cafe.cardShadow, offset = DpOffset(0.dp, 2.dp)),
        ), shape = RoundedCornerShape(20.dp),
        color = if (specialConditions && off) cafe.muted else cafe.card, contentColor = scheme.onSurface,
        border = BorderStroke(1.dp, cafe.border),
        tonalElevation = 0.dp, shadowElevation = 0.dp,
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (dateLabel.isEmpty()) day.label else "${day.label} $dateLabel",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                )
                Row(
                    Modifier.background(cafe.warning, RoundedCornerShape(999.dp)).padding(horizontal = 8.dp, vertical = 3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(CafeIcons.Lock, null, Modifier.size(16.dp), tint = cafe.warningForeground)
                    Text("پیش‌فرض: آزاد", color = cafe.warningForeground, style = MaterialTheme.typography.labelMedium)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                CafePillSwitch("شرایط خاص", specialConditions, enabled, onSpecialConditionsChange, warning = true)
                if (specialConditions) OffDayToggle(off, enabled, onOffChange)
            }
            if (specialConditions) {
                DayAvailability(selectedShifts, off, onShiftChange, enabled, morningBlocked)
                val missingNote = showError && note.isBlank()
                OutlinedTextField(value = note, onValueChange = onNoteChange, enabled = enabled,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    leadingIcon = { Icon(CafeIcons.Note, null, Modifier.size(18.dp)) },
                    label = { Text("توضیح شرایط خاص") }, isError = missingNote,
                    supportingText = if (missingNote) {{ Text("نوشتن توضیح الزامی است.") }} else null,
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = cafe.warningAccent,
                        unfocusedBorderColor = cafe.warningAccent, errorBorderColor = cafe.warningAccent,
                        focusedLabelColor = scheme.onSurfaceVariant, unfocusedLabelColor = cafe.mutedForeground,
                        cursorColor = scheme.onSurface))
            }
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
                    submitted -> "ثبت شد — قابل ویرایش تا چهارشنبه ۲۳:۵۹"
                    validationError != null && !highlightError -> "شیفت‌های هفته را انتخاب کنید."
                    else -> validationError ?: "آمادهٔ ثبت"
                }
                Text(
                    status, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = if (enabled && highlightError && validationError != null) scheme.error else scheme.onSurface,
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                )
                Button(
                    onClick = onSubmit,
                    enabled = enabled && !submitted,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp),
                    shape = RoundedCornerShape(14.dp),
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
