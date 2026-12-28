package org.example.project.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.example.project.domain.Shift
import org.example.project.domain.staffShiftChoices
import org.example.project.ui.theme.LocalCafeColors

internal val Shift.iconAndTime: Pair<ImageVector, String>
    get() = when (this) {
        Shift.Morning -> CafeIcons.Sunrise to "۶:۳۰".isolated()
        Shift.Mid -> CafeIcons.Sun to "۱۰:۰۰".isolated()
        Shift.Night -> CafeIcons.Moon to "۱۵:۰۰".isolated()
        Shift.Open -> CafeIcons.CheckCircle to "همه"
    }

internal fun String.isolated() = "\u2066$this\u2069"

@Composable
internal fun Modifier.focusOutline(shape: Shape): Modifier {
    var focused by remember { mutableStateOf(false) }
    val color = MaterialTheme.colorScheme.primary
    return onFocusChanged { focused = it.isFocused }
        .then(if (focused) Modifier.border(3.dp, color, shape) else Modifier)
}

@Composable
internal fun DayAvailability(
    selectedShifts: Set<Shift>,
    off: Boolean,
    onShiftChange: (Shift, Boolean) -> Unit,
    enabled: Boolean,
    morningBlocked: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val cafe = LocalCafeColors.current
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    Row(modifier.alpha(if (off) 0.55f else 1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (shift in staffShiftChoices) {
            val selected = !off && shift in selectedShifts
            val blocked = shift == Shift.Morning && morningBlocked
            // A previously selected morning must remain removable after a night is added.
            val available = enabled && !off && (!blocked || selected)
            val (icon, time) = shift.iconAndTime
            Column(
                Modifier.weight(1f)
                    .heightIn(min = 44.dp)
                    .alpha(if (blocked && !selected) 0.55f else 1f)
                    .clip(shape)
                    .background(if (selected) cafe.selectedTile else cafe.tile)
                    .border(if (selected) 1.5.dp else 1.dp,
                        if (selected) cafe.selectedTileBorder else cafe.tileBorder, shape)
                    .focusOutline(shape)
                    .toggleable(selected, enabled = available, role = Role.Checkbox) {
                        onShiftChange(shift, it)
                    }
                    .padding(horizontal = 2.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(Modifier.height(18.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (shift != Shift.Open) Icon(icon, null, Modifier.size(17.dp), tint = scheme.onSurface)
                    if (selected) Icon(CafeIcons.CheckCircle, null, Modifier.size(18.dp), tint = scheme.primary)
                }
                Text(
                    shift.label,
                    maxLines = 1,
                    softWrap = false,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                )
                Text(
                    time,
                    maxLines = 1,
                    softWrap = false,
                    color = cafe.mutedForeground,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
    }
}

@Composable
internal fun OffDayToggle(off: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    val cafe = LocalCafeColors.current
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier.heightIn(min = 44.dp).clip(shape)
            .background(if (off) cafe.selectedTile else cafe.tile)
            .border(1.dp, if (off) cafe.selectedTileBorder else cafe.tileBorder, shape)
            .focusOutline(shape)
            .toggleable(off, enabled = enabled, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(CafeIcons.PowerOff, "روز استراحت", Modifier.size(18.dp))
        Text("استراحت", style = MaterialTheme.typography.labelSmall)
        Box(
            Modifier.size(24.dp, 14.dp).background(
                if (off) cafe.switchActiveTrack else cafe.switchInactiveTrack, RoundedCornerShape(50),
            ).padding(2.dp),
            contentAlignment = if (off) Alignment.CenterEnd else Alignment.CenterStart,
        ) {
            Box(Modifier.size(10.dp).background(
                if (off) cafe.switchActiveThumb else cafe.switchInactiveThumb, RoundedCornerShape(50),
            ))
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
        Modifier.heightIn(min = 44.dp)
            .clip(shape)
            .background(pillFill)
            .border(1.dp, pillBorder, shape)
            .focusOutline(shape)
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
        modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .clip(shape)
            .background(fill)
            .border(1.dp, borderColor, shape)
            .focusOutline(shape)
            .semantics(mergeDescendants = true) {}
            .clickable(enabled = enabled, onClickLabel = label, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, Modifier.size(18.dp), tint = ink) }
}
