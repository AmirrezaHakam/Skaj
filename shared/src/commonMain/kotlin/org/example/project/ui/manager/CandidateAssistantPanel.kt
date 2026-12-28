package org.example.project.ui.manager

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.example.project.domain.*
import org.example.project.domain.scheduling.*
import org.example.project.ui.components.CafeEmptyStateCard
import org.example.project.ui.components.CafeIcons
import org.example.project.ui.components.isolated
import org.example.project.ui.theme.LocalCafeColors

@Composable
internal fun StrengthBadge(diagnostic: ShiftBlockDiagnostic, compact: Boolean = false) {
    val scheme = MaterialTheme.colorScheme
    val cafe = LocalCafeColors.current
    val (fill, border, ink) = when (diagnostic.status) {
        ShiftStrengthStatus.Strong -> Triple(
            scheme.primaryContainer,
            scheme.primary.copy(alpha = 0.25f),
            scheme.onPrimaryContainer,
        )
        ShiftStrengthStatus.FallbackWarning -> Triple(
            cafe.warning,
            cafe.warningAccent,
            cafe.warningForeground,
        )
        ShiftStrengthStatus.Understaffed -> Triple(
            scheme.tertiaryContainer,
            scheme.tertiary,
            scheme.onTertiaryContainer,
        )
    }
    val text = if (compact) {
        diagnostic.shift.label + " " + when (diagnostic.status) {
            ShiftStrengthStatus.Strong -> "✓"
            ShiftStrengthStatus.FallbackWarning -> "!"
            ShiftStrengthStatus.Understaffed -> "−"
        }
    } else {
        when (diagnostic.status) {
            ShiftStrengthStatus.Strong -> {
                val anchor = when {
                    diagnostic.fourStarCount == 1 -> "۴★ ✓"
                    diagnostic.fourStarCount > 1 -> "${diagnostic.fourStarCount.persianDigits()}×۴★ ✓"
                    else -> "${diagnostic.threeStarCount.persianDigits()}×۳★ ✓"
                }
                "۵★ سرپرست ✓ · $anchor"
            }
            ShiftStrengthStatus.FallbackWarning -> "ترکیب جایگزین · ${diagnostic.fourStarCount.persianDigits()}×۴★"
            ShiftStrengthStatus.Understaffed -> if (!diagnostic.hasSupervisor) {
                "بدون سرپرست"
            } else {
                "کمبود نیرو · ${diagnostic.fourStarCount.persianDigits()}×۴★"
            }
        }
    }
    val shape = RoundedCornerShape(999.dp)
    Text(
        text = text,
        modifier = Modifier
            .clip(shape)
            .background(fill)
            .border(1.dp, border, shape)
            .padding(horizontal = if (compact) 6.dp else 8.dp, vertical = 2.dp),
        color = ink,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
        style = MaterialTheme.typography.labelSmall.copy(
            fontWeight = FontWeight.SemiBold,
            fontFeatureSettings = "tnum",
        ),
    )
}

@Composable
internal fun StationRolePill(slot: StationSlot, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val cafe = LocalCafeColors.current
    val (fill, border, ink) = when (slot.station) {
        StationType.OpenSupervisor, StationType.CloseSupervisor -> Triple(
            scheme.primaryContainer,
            scheme.primary.copy(alpha = 0.25f),
            scheme.onPrimaryContainer,
        )
        StationType.BakerOpen -> Triple(
            cafe.warning,
            cafe.warningAccent,
            cafe.warningForeground,
        )
        else -> Triple(
            cafe.card,
            cafe.border,
            scheme.onSurface,
        )
    }
    val label = when (slot.station) {
        StationType.Middle -> "میانی ${slot.timeLabel.substringBefore('–')}"
        else -> slot.stationLabel()
    }
    val shape = RoundedCornerShape(8.dp)
    Text(
        text = label,
        modifier = modifier
            .clip(shape)
            .background(fill)
            .border(1.dp, border, shape)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        color = ink,
        maxLines = 1,
        softWrap = false,
        style = MaterialTheme.typography.labelSmall.copy(
            fontWeight = FontWeight.SemiBold,
            fontFeatureSettings = "tnum",
        ),
    )
}

@Composable
internal fun AssignmentLabel(person: BranchStaffProfile?, locked: Boolean, stacked: Boolean = false) {
    val scheme = MaterialTheme.colorScheme
    if (person == null) {
        Text(
            "؟",
            color = scheme.tertiary,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        )
        return
    }
    val rating = @Composable {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            if (locked) Icon(CafeIcons.Lock, "قفل شده", Modifier.size(13.dp), tint = scheme.primary)
            Text(
                "${person.starRating.persianDigits()}★",
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            )
        }
    }
    if (stacked) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                person.displayName.substringBefore(' '),
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            rating()
        }
    } else {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(person.displayName, style = MaterialTheme.typography.labelMedium)
            rating()
        }
    }
}

@Composable
internal fun CandidateAssistantPanel(state: ManagerScheduleState, model: ManagerScheduleViewModel) {
    val selection = state.selectedSlot ?: return
    val (day, slotId) = selection
    val entry = state.assignment(day, slotId)
    val shift = entry.slot.station.shift
    val cafe = LocalCafeColors.current
    val scheme = MaterialTheme.colorScheme
    var expanded by remember(selection) { mutableStateOf(false) }
    val rosterById = remember(state.roster) { state.roster.associateBy { it.id } }
    val candidatesByTier = remember(state.candidates) { state.candidates.groupBy { it.tier } }
    val assignedCounts = remember(state.schedule) {
        buildMap<String, Int> {
            for (daySchedule in state.schedule.days.values) {
                for (seat in daySchedule.assignments) {
                    val id = seat.staffId ?: continue
                    put(id, (this[id] ?: 0) + 1)
                }
            }
        }
    }
    val diagnostic = remember(state.schedule, state.roster, day, shift) {
        if (shift != Shift.Mid) state.diagnostic(day, shift) else null
    }
    key(selection) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("انتخاب پرسنل", style = MaterialTheme.typography.titleMedium)
                        StationRolePill(entry.slot)
                    }
                    Text(
                        "${day.label} ${state.week.dates.getValue(day).label} · ${entry.slot.timeLabel.isolated()}",
                        color = cafe.mutedForeground,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    )
                }
                TextButton(onClick = model::clearSelection) { Text("بستن") }
            }
            if (entry.staffId != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = cafe.tile,
                    border = BorderStroke(1.dp, cafe.border),
                    tonalElevation = 0.dp,
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            rosterById[entry.staffId]?.displayName.orEmpty(),
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        TextButton(onClick = { model.toggleLock(day, slotId) }) {
                            Text(if (entry.locked) "باز کردن قفل" else "قفل")
                        }
                        TextButton(onClick = { model.unassignSlot(day, slotId) }) {
                            Text("حذف", color = scheme.error)
                        }
                    }
                }
            } else {
                entry.unassignedReason?.let {
                    Text(it, color = scheme.onTertiaryContainer, style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (diagnostic != null) StrengthBadge(diagnostic)
            if (state.candidates.isEmpty()) {
                CafeEmptyStateCard(
                    title = "پرسنل واجد شرایطی موجود نیست",
                    description = "هیچ عضوی در فهرست فعلی مجوز یا شرایط این جایگاه را ندارد.",
                    icon = CafeIcons.Person,
                )
            } else CandidateTier.entries.forEach { tier ->
                val options = candidatesByTier[tier].orEmpty()
                val conflict = tier == CandidateTier.Conflicted
                val label = when (tier) {
                    CandidateTier.BestFit -> "پیشنهاد مناسب"
                    CandidateTier.WithTradeoff -> "قابل انتخاب با هشدار"
                    CandidateTier.Conflicted -> "غیرقابل انتخاب"
                }
                HorizontalDivider(color = cafe.border)
                Row(
                    Modifier.fillMaxWidth().clickable(enabled = conflict) { expanded = !expanded }.padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "$label (${options.size.persianDigits()})",
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                    )
                    if (conflict) Text(if (expanded) "بستن" else "نمایش", color = scheme.primary, style = MaterialTheme.typography.labelMedium)
                }
                if (!conflict || expanded) options.forEach { suggestion ->
                    val person = suggestion.staff
                    val draft = state.submissions[person.id]
                    val load = (assignedCounts[person.id] ?: 0).persianDigits()
                    val target = person.target(draft).persianDigits()
                    val availability = when (person.match(draft, day, shift)) {
                        Match.Specific -> "درخواست مشخص"
                        Match.Open -> "آزاد"
                        Match.Unavailable -> "خارج از درخواست"
                    }
                    val assign = {
                        model.assignStaff(day, slotId, person.id, lock = !conflict)
                        model.clearSelection()
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = cafe.tile,
                        border = BorderStroke(1.dp, cafe.border),
                        tonalElevation = 0.dp,
                    ) {
                        Column(
                            Modifier.fillMaxWidth().then(if (conflict) Modifier else Modifier.clickable(onClick = assign))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            AssignmentLabel(person, entry.locked && person.id == entry.staffId)
                            Text(
                                "$availability · ${"$load/$target".isolated()} شیفت",
                                color = cafe.mutedForeground,
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            )
                            suggestion.warnings.forEach { warning ->
                                Text(
                                    warning,
                                    Modifier.clip(RoundedCornerShape(8.dp))
                                        .background(cafe.warning)
                                        .border(1.dp, cafe.warningAccent, RoundedCornerShape(8.dp))
                                        .padding(horizontal = 6.dp, vertical = 3.dp),
                                    color = cafe.warningForeground,
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                            suggestion.conflictReason?.let {
                                Text(it, color = scheme.error, style = MaterialTheme.typography.bodyMedium)
                                OutlinedButton(onClick = assign, shape = RoundedCornerShape(10.dp)) { Text("ثبت با تداخل") }
                            }
                        }
                    }
                }
            }
        }
    }
}
