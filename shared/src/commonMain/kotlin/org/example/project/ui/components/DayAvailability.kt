package org.example.project.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.example.project.domain.DaySelection
import org.example.project.ui.theme.LocalCafeColors

@Composable
internal fun DayAvailability(
    selectedShifts: Set<Shift>,
    off: Boolean,
    onShiftChange: (Shift, Boolean) -> Unit,
    enabled: Boolean,
    showError: Boolean,
) {
    val cafe = LocalCafeColors.current
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().animateContentSize()) {
        Row(
            Modifier.fillMaxWidth().alpha(if (off) 0.45f else 1f),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            for (shift in Shift.entries) {
                val selected = shift in selectedShifts
                val shape = RoundedCornerShape(12.dp)
                val (icon, time) = when (shift) {
                    Shift.Morning -> CafeIcons.Sunrise to "۶:۳۰"
                    Shift.Mid -> CafeIcons.Sun to "۱۰:۰۰"
                    Shift.Night -> CafeIcons.Moon to "۱۵:۰۰"
                    Shift.Open -> CafeIcons.CheckCircle to "همه"
                }
                val ink = scheme.onSurface
                Column(
                    Modifier.weight(1f)
                        .shadow(if (selected) 2.dp else 0.dp, shape)
                        .clip(shape)
                        .background(if (selected) cafe.selectedTile else cafe.tile)
                        .border(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) cafe.selectedTileBorder else cafe.tileBorder,
                            shape = shape,
                        )
                        .toggleable(selected, enabled = enabled && !off, role = Role.Checkbox) {
                            onShiftChange(shift, it)
                        }
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(icon, null, Modifier.size(18.dp), tint = ink)
                    Text(
                        shift.label,
                        color = ink,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    )
                    Text(
                        time,
                        color = if (selected) ink else cafe.mutedForeground,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp, lineHeight = 12.sp, fontFeatureSettings = "tnum",
                        ),
                    )
                }
            }
        }
        if (!off && showError && !DaySelection(shifts = selectedShifts).hasEnoughShifts) {
            Text(
                "حداقل ۲ شیفت یا گزینهٔ آزاد را انتخاب کنید.",
                color = scheme.error,
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            )
        }
    }
}

@Composable
internal fun CafePillSwitch(
    label: String, checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit,
    warning: Boolean = false,
) {
    val cafe = LocalCafeColors.current
    val shape = RoundedCornerShape(999.dp)
    val ink = if (warning) cafe.warningForeground else MaterialTheme.colorScheme.onSurface
    val pillFill = if (warning) cafe.warning else cafe.tile
    val pillBorder = if (warning) cafe.warningAccent else cafe.tileBorder
    val trackColor = when {
        warning && checked -> cafe.warningForeground
        checked -> cafe.switchActiveTrack
        else -> cafe.switchInactiveTrack
    }
    val thumbColor = when {
        warning && checked -> cafe.card
        checked -> cafe.switchActiveThumb
        else -> cafe.switchInactiveThumb
    }
    val thumbBorder = if (!checked) cafe.switchInactiveThumbBorder else Color.Transparent
    Row(
        Modifier.heightIn(min = 30.dp)
            .clip(shape)
            .background(pillFill)
            .border(1.dp, pillBorder, shape)
            .toggleable(checked, enabled = enabled, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = ink, style = MaterialTheme.typography.labelMedium)
        Box(
            Modifier.size(24.dp, 14.dp).clip(shape).background(trackColor).padding(2.dp),
            contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
        ) {
            Box(
                Modifier.size(10.dp).clip(shape).background(thumbColor).let {
                    if (thumbBorder != Color.Transparent) it.border(1.dp, thumbBorder, shape) else it
                },
            )
        }
    }
}

@Composable
internal fun CafeIconAction(
    icon: ImageVector, label: String, fill: Color, ink: Color, onClick: () -> Unit,
    modifier: Modifier = Modifier, enabled: Boolean = true,
    borderColor: Color = LocalCafeColors.current.tileBorder,
) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier.clip(shape).background(fill).border(1.dp, borderColor, shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, Modifier.size(18.dp), tint = ink) }
}
