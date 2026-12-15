package org.example.project.ui.manager

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.example.project.domain.*
import org.example.project.domain.scheduling.*
import org.example.project.ui.components.CafeIcons
import org.example.project.ui.theme.LocalCafeColors

@Composable
internal fun StrengthBadge(diagnostic: ShiftBlockDiagnostic, compact: Boolean = false) {
    val scheme = MaterialTheme.colorScheme
    val cafe = LocalCafeColors.current
    val (fill, ink) = when (diagnostic.status) {
        ShiftStrengthStatus.Strong -> scheme.primary to scheme.onPrimary
        ShiftStrengthStatus.FallbackWarning -> cafe.warningAccent to androidx.compose.ui.graphics.Color(0xFF283618)
        ShiftStrengthStatus.Understaffed -> scheme.errorContainer to scheme.onErrorContainer
    }
    val text = if (compact) diagnostic.shift.label + " " + when (diagnostic.status) {
        ShiftStrengthStatus.Strong -> "✓"
        ShiftStrengthStatus.FallbackWarning -> "!"
        ShiftStrengthStatus.Understaffed -> "−"
    } else diagnostic.summary
    Text(text, Modifier.background(fill, RoundedCornerShape(10.dp)).padding(horizontal = 6.dp, vertical = 2.dp),
        color = ink, style = MaterialTheme.typography.labelSmall)
}

@Composable
internal fun AssignmentLabel(person: BranchStaffProfile?, locked: Boolean, stacked: Boolean = false) {
    if (person == null) {
        Text("؟", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleMedium)
        return
    }
    val rating = @Composable {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            if (locked) Icon(CafeIcons.Lock, "قفل شده", Modifier.size(14.dp))
            Text("${person.starRating.persianDigits()}★", style = MaterialTheme.typography.labelSmall)
        }
    }
    if (stacked) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(person.displayName.substringBefore(' '), style = MaterialTheme.typography.labelMedium, maxLines = 1)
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
    var expanded by remember(selection) { mutableStateOf(false) }
    key(selection) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("انتخاب پرسنل · ${entry.slot.stationLabel()}", style = MaterialTheme.typography.titleMedium)
                    Text("${day.label} ${state.week.dates.getValue(day).label} · \u200E${entry.slot.timeLabel}",
                        style = MaterialTheme.typography.labelMedium)
                }
                TextButton(onClick = model::clearSelection) { Text("بستن") }
            }
            if (entry.staffId != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(state.roster.first { it.id == entry.staffId }.displayName, Modifier.weight(1f),
                        style = MaterialTheme.typography.titleSmall)
                    TextButton(onClick = { model.toggleLock(day, slotId) }) {
                        Text(if (entry.locked) "باز کردن قفل" else "قفل")
                    }
                    TextButton(onClick = { model.unassignSlot(day, slotId) }) {
                        Text("حذف", color = MaterialTheme.colorScheme.error)
                    }
                }
            } else entry.unassignedReason?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            if (shift != Shift.Mid) StrengthBadge(state.diagnostic(day, shift))
            CandidateTier.entries.forEach { tier ->
                val options = state.candidates.filter { it.tier == tier }
                val conflict = tier == CandidateTier.Conflicted
                val label = when (tier) {
                    CandidateTier.BestFit -> "پیشنهاد مناسب"
                    CandidateTier.WithTradeoff -> "قابل انتخاب با هشدار"
                    CandidateTier.Conflicted -> "غیرقابل انتخاب"
                }
                HorizontalDivider(color = cafe.border)
                Row(Modifier.fillMaxWidth().clickable(enabled = conflict) { expanded = !expanded }.padding(vertical = 6.dp)) {
                    Text("$label (${options.size.persianDigits()})", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                    if (conflict) Text(if (expanded) "بستن" else "نمایش", color = MaterialTheme.colorScheme.primary)
                }
                if (!conflict || expanded) options.forEach { suggestion ->
                    val person = suggestion.staff
                    val draft = state.submissions[person.id]
                    val load = state.schedule.assignedShifts(person.id).persianDigits()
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
                    Surface(shape = RoundedCornerShape(12.dp), color = cafe.tile, tonalElevation = 0.dp) {
                        Column(Modifier.fillMaxWidth().then(if (conflict) Modifier else Modifier.clickable(onClick = assign))
                            .padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            AssignmentLabel(person, entry.locked && person.id == entry.staffId)
                            Text("$availability · \u200E$load/$target شیفت", style = MaterialTheme.typography.labelMedium)
                            suggestion.warnings.forEach { warning ->
                                Text(warning, Modifier.background(cafe.warning, RoundedCornerShape(8.dp)).padding(5.dp),
                                    color = cafe.warningForeground, style = MaterialTheme.typography.labelSmall)
                            }
                            suggestion.conflictReason?.let {
                                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                                OutlinedButton(onClick = assign) { Text("ثبت با تداخل") }
                            }
                        }
                    }
                }
            }
        }
    }
}
