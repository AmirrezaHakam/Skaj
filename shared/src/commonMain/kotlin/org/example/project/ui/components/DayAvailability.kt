package org.example.project.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.example.project.domain.DaySelection
import org.example.project.domain.REQUIRED_SHIFTS_PER_DAY
import org.example.project.ui.theme.LocalCafeColors

internal val Shift.iconAndTime: Pair<ImageVector, String>
    get() = when (this) {
        Shift.Morning -> CafeIcons.Sunrise to "۶:۳۰"
        Shift.Mid -> CafeIcons.Sun to "۱۰:۰۰"
        Shift.Night -> CafeIcons.Moon to "۱۵:۰۰"
        Shift.Open -> CafeIcons.CheckCircle to "همه"
    }

@Composable
internal fun DayAvailability(
    selectedShifts: Set<Shift>,
    off: Boolean,
    onShiftChange: (Shift, Boolean) -> Unit,
    enabled: Boolean,
    morningBlocked: Boolean = false,
) {
    val cafe = LocalCafeColors.current
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().animateContentSize()) {
        Row(
            Modifier.fillMaxWidth().alpha(if (off) 0.45f else 1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            for (shift in Shift.entries) {
                val selected = shift in selectedShifts
                val blocked = shift == Shift.Morning && morningBlocked
                val shiftEnabled = enabled && !off && !blocked
                val shape = RoundedCornerShape(14.dp)
                val (icon, time) = shift.iconAndTime
                val ink = if (selected) scheme.onPrimary else if (blocked) cafe.mutedForeground else scheme.onSurface
                Column(
                    Modifier.weight(1f)
                        .alpha(if (blocked) 0.38f else 1f)
                        .then(if (selected) Modifier.dropShadow(shape, Shadow(
                            8.dp, scheme.primary.copy(alpha = 0.24f), offset = DpOffset(0.dp, 3.dp),
                        )) else Modifier)
                        .clip(shape)
                        .background(if (selected) cafe.selectedTile else cafe.tile)
                        .border(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) cafe.selectedTileBorder else cafe.tileBorder,
                            shape = shape,
                        )
                        .toggleable(selected, enabled = shiftEnabled, role = Role.Checkbox) {
                            onShiftChange(shift, it)
                        }
                        .padding(vertical = 6.dp),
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
        if (!off) {
            val filled = DaySelection(shifts = selectedShifts).shiftRequirementProgress
            Row(
                Modifier.padding(top = 4.dp).progressSemantics(
                    filled.toFloat(), 0f..REQUIRED_SHIFTS_PER_DAY.toFloat(), steps = REQUIRED_SHIFTS_PER_DAY - 1,
                ),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                repeat(REQUIRED_SHIFTS_PER_DAY) { index ->
                    Box(Modifier.size(8.dp).background(
                        if (index < filled) scheme.primary else cafe.tileBorder, CircleShape,
                    ))
                }
            }
        }
    }
}

@Composable
internal fun OffDayToggle(
    off: Boolean,
    enabled: Boolean,
    onChange: (Boolean) -> Unit,
) {
    val cafe = LocalCafeColors.current
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(999.dp)
    val fill = if (off) cafe.muted else cafe.tile
    val border = if (off) cafe.mutedForeground.copy(alpha = 0.35f) else cafe.tileBorder
    val ink = if (off) cafe.mutedForeground else scheme.onSurface
    val trackColor = if (off) cafe.switchActiveTrack else cafe.switchInactiveTrack
    val thumbColor = if (off) cafe.switchActiveThumb else cafe.switchInactiveThumb
    val thumbBorder = if (!off) cafe.switchInactiveThumbBorder else Color.Transparent
    Row(
        Modifier.heightIn(min = 30.dp)
            .clip(shape)
            .background(fill)
            .border(1.dp, border, shape)
            .toggleable(off, enabled = enabled, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = if (off) CafeIcons.SleepRest else CafeIcons.PowerOff,
            contentDescription = "روز استراحت",
            modifier = Modifier.size(18.dp),
            tint = ink,
        )
        Box(
            Modifier.size(24.dp, 14.dp).clip(shape).background(trackColor).padding(2.dp),
            contentAlignment = if (off) Alignment.CenterEnd else Alignment.CenterStart,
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

@Composable
internal fun RestDayCount(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurface) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(CafeIcons.SleepRest, "روز استراحت", Modifier.size(14.dp), tint = color)
        Text(
            text, color = color, maxLines = 1, softWrap = false,
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
        )
    }
}
