package org.example.project.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import org.example.project.ui.theme.LocalCafeColors

@Composable
fun ShiftCountSegmentedControl(
    selectedCount: Int,
    onCountChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cafe = LocalCafeColors.current
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(8.dp)
    Row(modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        for (count in org.example.project.domain.shiftTargets) {
            val active = count == selectedCount
            Box(
                Modifier.weight(1f).heightIn(min = 38.dp)
                    .background(if (active) scheme.primary else cafe.card, shape)
                    .border(1.dp, cafe.border, shape)
                    .selectable(active, role = Role.RadioButton) { onCountChange(count) }
                    .padding(8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = listOf("۴", "۵", "۶")[count - 4] + " شیفت",
                    color = if (active) scheme.onPrimary else scheme.onSurface,
                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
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
) {
    val cafe = LocalCafeColors.current
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp),
        color = if (off) cafe.muted else cafe.card, contentColor = scheme.onSurface, border = BorderStroke(1.dp, cafe.border),
        tonalElevation = 0.dp, shadowElevation = 0.dp,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(day.label, style = MaterialTheme.typography.titleMedium)
                OffSwitch(off, onOffChange)
            }
            DayAvailability(selectedShifts, off, onShiftChange)
            TextButton(
                onClick = { onNoteExpandedChange(!noteExpanded) },
                modifier = Modifier.heightIn(min = 38.dp), shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.textButtonColors(contentColor = scheme.onSurface),
            ) {
                Text(if (noteExpanded) "بستن یادداشت" else "نمایش یادداشت")
            }
            if (noteExpanded) {
                OutlinedTextField(value = note, onValueChange = onNoteChange,
                    modifier = Modifier.fillMaxWidth(), label = { Text("یادداشت اختیاری") },
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = scheme.onSurfaceVariant,
                        focusedLabelColor = scheme.onSurfaceVariant, cursorColor = scheme.onSurface))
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
) {
    val cafe = LocalCafeColors.current
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp),
        color = cafe.card, contentColor = scheme.onSurface, border = BorderStroke(1.dp, cafe.border),
        tonalElevation = 0.dp, shadowElevation = 0.dp,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(day.label, style = MaterialTheme.typography.titleMedium)
                Text("پیش‌فرض: آزاد", modifier = Modifier.background(cafe.warning, RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp), color = cafe.warningForeground)
            }
            Row(
                Modifier.heightIn(min = 48.dp).toggleable(specialConditions, role = Role.Switch, onValueChange = onSpecialConditionsChange),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("شرایط خاص")
                Switch(checked = specialConditions, onCheckedChange = null, colors = SwitchDefaults.colors(
                    checkedTrackColor = cafe.warning, checkedThumbColor = cafe.warningForeground,
                ))
            }
            if (specialConditions) {
                OffSwitch(off, onOffChange)
                DayAvailability(selectedShifts, off, onShiftChange)
                OutlinedTextField(value = note, onValueChange = onNoteChange, modifier = Modifier.fillMaxWidth(),
                    label = { Text("توضیح شرایط خاص") }, isError = note.isBlank(),
                    supportingText = { if (note.isBlank()) Text("نوشتن توضیح الزامی است.") },
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = scheme.onSurfaceVariant,
                        focusedLabelColor = scheme.onSurfaceVariant, cursorColor = scheme.onSurface))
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
) {
    val cafe = LocalCafeColors.current
    val scheme = MaterialTheme.colorScheme
    Surface(modifier = modifier.fillMaxWidth(), color = cafe.card, contentColor = scheme.onSurface,
        shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, cafe.border),
        tonalElevation = 0.dp, shadowElevation = 0.dp) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(validationError ?: if (submitted) "برنامه در حافظه ثبت شد." else "آمادهٔ ثبت", color = if (validationError == null) scheme.onSurface else scheme.error,
                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"))
            Button(onClick = onSubmit,
                modifier = Modifier.fillMaxWidth().heightIn(min = 38.dp), shape = RoundedCornerShape(8.dp)) {
                Text(if (validationError == null) "ثبت برنامه" else "بررسی و ثبت برنامه")
            }
        }
    }
}
