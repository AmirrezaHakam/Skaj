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

import org.example.project.domain.DaySelection

@Composable
internal fun DayAvailability(
    selectedShifts: Set<Shift>, off: Boolean,
    onShiftChange: (Shift, Boolean) -> Unit, onOffChange: (Boolean) -> Unit,
) {
    val cafe = LocalCafeColors.current
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().toggleable(off, role = Role.Switch, onValueChange = onOffChange),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("روز تعطیل")
        Switch(checked = off, onCheckedChange = null, colors = SwitchDefaults.colors(
            checkedTrackColor = scheme.onSurfaceVariant, checkedThumbColor = cafe.card,
        ))
    }
    if (!off) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for (shift in Shift.entries) {
                val selected = shift in selectedShifts
                val shape = RoundedCornerShape(8.dp)
                Box(
                    Modifier.heightIn(min = 38.dp)
                        .background(if (selected) scheme.primary else cafe.card, shape)
                        .border(1.dp, cafe.border, shape)
                        .toggleable(selected, role = Role.Checkbox) { onShiftChange(shift, it) }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(shift.label, color = if (selected) scheme.onPrimary else scheme.onSurface)
                }
            }
        }
        if (!DaySelection(shifts = selectedShifts).hasEnoughShifts) {
            Text("حداقل ۲ شیفت یا گزینهٔ آزاد را انتخاب کنید.", color = scheme.error,
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"))
        }
    }
}
