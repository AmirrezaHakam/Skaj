package org.example.project.ui.manager

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.example.project.domain.persianDigits
import org.example.project.domain.scheduling.BranchStaffProfile
import org.example.project.domain.scheduling.StaffRole
import org.example.project.ui.components.CafeIcons
import org.example.project.ui.components.CafeModalDialog
import org.example.project.ui.components.CafePillSwitch
import org.example.project.ui.components.focusOutline
import org.example.project.ui.theme.LocalCafeColors

@Composable
internal fun StaffProfileEditorDialog(
    member: BranchStaffProfile,
    model: ManagerScheduleViewModel,
    onDismiss: () -> Unit,
) {
    val cafe = LocalCafeColors.current
    val scheme = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    var role by remember(member.id) { mutableStateOf(member.role) }
    var starRating by remember(member.id) { mutableStateOf(member.starRating.coerceIn(1, 5)) }
    var canBakerOpen by remember(member.id) { mutableStateOf(member.canBakerOpen) }
    var canCashier by remember(member.id) { mutableStateOf(member.canCashier) }
    var canFloor by remember(member.id) { mutableStateOf(member.canFloor) }
    var saving by remember(member.id) { mutableStateOf(false) }
    val effectiveStarRating = if (role.isLeadership) 5 else starRating

    CafeModalDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = "ویرایش پروفایل",
        subtitle = member.displayName,
        actions = {
            OutlinedButton(
                onClick = onDismiss,
                enabled = !saving,
                modifier = Modifier.weight(0.4f).heightIn(min = 48.dp),
                shape = RoundedCornerShape(12.dp),
            ) { Text("انصراف") }
            Button(
                onClick = {
                    if (saving) return@Button
                    saving = true
                    model.updateStaffProfile(
                        staffId = member.id,
                        role = role,
                        starRating = effectiveStarRating,
                        canBakerOpen = canBakerOpen,
                        canCashier = canCashier && !role.hasFixedFourShiftCap,
                        canFloor = canFloor && !role.hasFixedFourShiftCap,
                    )
                    onDismiss()
                },
                enabled = !saving,
                modifier = Modifier.weight(0.6f).heightIn(min = 48.dp),
                shape = RoundedCornerShape(12.dp),
            ) { Text("ذخیره تغییرات") }
        },
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(scheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(CafeIcons.Person, null, Modifier.size(22.dp), tint = scheme.onPrimaryContainer)
            }
            Column(Modifier.weight(1f)) {
                Text(member.displayName, style = type.titleMedium, fontWeight = FontWeight.Bold)
                Text(member.role.label, style = type.labelMedium, color = cafe.mutedForeground)
            }
        }

        Text("نقش", style = type.titleSmall)
        Row(
            Modifier.fillMaxWidth().selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            for (option in listOf(StaffRole.ShiftSupervisor, StaffRole.Barista)) {
                val active = role == option
                val shape = RoundedCornerShape(12.dp)
                Box(
                    Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                        .clip(shape)
                        .background(if (active) scheme.primaryContainer else cafe.tile)
                        .border(1.dp, if (active) scheme.primary else cafe.tileBorder, shape)
                        .selectable(active, role = Role.RadioButton) { role = option }
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        option.label,
                        color = if (active) scheme.onPrimaryContainer else scheme.onSurface,
                        style = type.labelMedium.copy(fontWeight = if (active) FontWeight.Bold else FontWeight.Medium),
                    )
                }
            }
        }

        if (role.isLeadership) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = cafe.tile,
                border = androidx.compose.foundation.BorderStroke(1.dp, cafe.tileBorder),
                tonalElevation = 0.dp,
            ) {
                Text(
                    "سرپرست شیفت به‌صورت خودکار ۵★ است.",
                    Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                    style = type.bodyMedium,
                )
            }
        } else {
            Text("ستاره", style = type.titleSmall)
            FlowRow(
                Modifier.fillMaxWidth().selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (rating in listOf(1, 2, 3, 4, 5)) {
                    val active = starRating == rating
                    val shape = RoundedCornerShape(12.dp)
                    Box(
                        Modifier
                            .widthIn(min = 48.dp)
                            .heightIn(min = 44.dp)
                            .clip(shape)
                            .background(if (active) scheme.primaryContainer else cafe.tile)
                            .border(1.dp, if (active) scheme.primary else cafe.tileBorder, shape)
                            .focusOutline(shape)
                            .selectable(active, role = Role.RadioButton) {
                                if (starRating != rating) {
                                    starRating = rating
                                    if (rating == 1) {
                                        canBakerOpen = false
                                        canCashier = false
                                        canFloor = false
                                    }
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            "${rating.persianDigits()}★",
                            maxLines = 1,
                            softWrap = false,
                            color = if (active) scheme.onPrimaryContainer else scheme.onSurface,
                            style = type.labelMedium.copy(
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                fontFeatureSettings = "tnum",
                            ),
                        )
                    }
                }
            }
            if (starRating == 1) {
                Text(
                    "برای پرسنل ۱★ مجوزهای بیکر-اوپن، صندوق و سالن به‌صورت پیش‌فرض غیرفعال است.",
                    style = type.labelSmall,
                    color = cafe.mutedForeground,
                )
            }
        }

        Text("دسترسی‌ها", style = type.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            CafePillSwitch("بیکر-اوپن", canBakerOpen, enabled = true, onChange = { canBakerOpen = it })
            CafePillSwitch("صندوق", canCashier && !role.hasFixedFourShiftCap, enabled = !role.hasFixedFourShiftCap, onChange = { canCashier = it })
            CafePillSwitch("سالن", canFloor && !role.hasFixedFourShiftCap, enabled = !role.hasFixedFourShiftCap, onChange = { canFloor = it })
        }
        Text(
            "این مجوزها روی چیدمان خودکار و پیشنهاد پرسنل اثر می‌گذارند.",
            style = type.labelSmall,
            color = cafe.mutedForeground,
        )
    }
}
