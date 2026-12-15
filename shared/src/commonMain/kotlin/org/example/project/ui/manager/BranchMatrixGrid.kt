package org.example.project.ui.manager

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.example.project.domain.*
import org.example.project.domain.scheduling.*
import org.example.project.ui.theme.LocalCafeColors

@Composable
internal fun stationColor(station: StationType) = when (station) {
    StationType.OpenSupervisor, StationType.CloseSupervisor -> MaterialTheme.colorScheme.primaryContainer
    StationType.BakerOpen -> LocalCafeColors.current.warning
    else -> LocalCafeColors.current.tile
}

@Composable
internal fun BranchMatrixGrid(state: ManagerScheduleState, model: ManagerScheduleViewModel, compact: Boolean = false) {
    val horizontal = rememberScrollState()
    val scope = rememberCoroutineScope()
    val cafe = LocalCafeColors.current
    val week = state.week
    Row(Modifier.fillMaxSize().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(if (compact) "جدول هفته" else "جدول هفتگی شعبه", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                if (horizontal.maxValue > 0) {
                    TextButton(onClick = { scope.launch { horizontal.animateScrollTo(0) } }) { Text("صبح") }
                    TextButton(onClick = { scope.launch { horizontal.animateScrollTo(horizontal.maxValue / 2) } }) { Text("میانی") }
                    TextButton(onClick = { scope.launch { horizontal.animateScrollTo(horizontal.maxValue) } }) { Text("شب") }
                }
            }
            Surface(
                shape = RoundedCornerShape(20.dp), color = cafe.card, tonalElevation = 0.dp,
                border = BorderStroke(1.dp, cafe.border), modifier = Modifier.weight(1f, fill = false),
            ) {
                BoxWithConstraints {
                    val dayWidth = if (compact) 136.dp else 148.dp
                    val width = maxOf(98.dp, (maxWidth - dayWidth) / weeklyColumns.size)
                    Column {
                        Row {
                            Column(Modifier.width(dayWidth).height(84.dp).padding(12.dp),
                                verticalArrangement = Arrangement.Center) {
                                Text("روز هفته", style = MaterialTheme.typography.titleMedium)
                                Text("۷ روز · ۱۷ ایستگاه", style = MaterialTheme.typography.labelSmall)
                            }
                            Column(Modifier.horizontalScroll(horizontal)) {
                                Row {
                                    GroupTitle("شیفت صبح · ۵ نفر", width * 5, StationType.OpenSupervisor)
                                    GroupTitle("شیفت میانی · ۱ تا ۴ نفر", width * 4, StationType.BakerOpen)
                                    GroupTitle("شیفت شب · ۷ تا ۸ نفر", width * 8, StationType.CloseBar)
                                }
                                Row {
                                    weeklyColumns.forEach { column ->
                                        val label = when (column.station) {
                                            StationType.Middle -> "\u200E${column.timeLabel}"
                                            StationType.Salon -> "${column.stationLabel()}\n(۱۴:۳۰)"
                                            else -> column.stationLabel()
                                        }
                                        Box(Modifier.width(width).height(48.dp).background(stationColor(column.station))
                                            .border(0.5.dp, cafe.border), contentAlignment = Alignment.Center) {
                                            Text(label, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
                                        }
                                    }
                                }
                            }
                        }
                        Column(Modifier.verticalScroll(rememberScrollState())) {
                            scheduleDays.forEach { day ->
                                HorizontalDivider(color = cafe.border)
                                Row(Modifier.height(80.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.width(dayWidth).padding(horizontal = 5.dp)) {
                                        Text("${day.label} ${week.dates.getValue(day).label}",
                                            style = MaterialTheme.typography.titleSmall)
                                        DayOptions(state, model, day)
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            StrengthBadge(state.diagnostic(day, Shift.Morning), compact = true)
                                            StrengthBadge(state.diagnostic(day, Shift.Night), compact = true)
                                        }
                                    }
                                    Row(Modifier.horizontalScroll(horizontal)) {
                                        weeklyColumns.forEach { column ->
                                            val entry = state.schedule.days.getValue(day).slotFor(column)
                                            MatrixCell(column, width, day, entry,
                                                state.roster.find { it.id == entry?.staffId },
                                                state.selectedSlot == (day to entry?.slot?.id)) {
                                                if (entry != null) model.selectSlot(day, entry.slot.id)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Text("؟  جایگاه خالی     —  غیرفعال در این روز", Modifier.padding(top = 8.dp),
                style = MaterialTheme.typography.labelMedium)
        }
        if (!compact && state.selectedSlot != null) {
            Surface(Modifier.width(320.dp), shape = RoundedCornerShape(20.dp), color = cafe.card,
                border = BorderStroke(1.dp, cafe.border), tonalElevation = 0.dp) {
                CandidateAssistantPanel(state, model)
            }
        }
    }
}

@Composable
private fun GroupTitle(label: String, width: Dp, tint: StationType) {
    Box(Modifier.width(width).height(36.dp).background(stationColor(tint)), contentAlignment = Alignment.Center) {
        Text(label, style = MaterialTheme.typography.titleSmall)
    }
}

@Composable
private fun MatrixCell(
    column: StationSlot,
    width: Dp,
    day: ScheduleDay,
    entry: SlotAssignment?,
    person: BranchStaffProfile?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val cafe = LocalCafeColors.current
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(10.dp)
    val color = when (column.station) {
        StationType.BakerOpen -> cafe.warningAccent
        StationType.OpenSupervisor, StationType.CloseSupervisor -> scheme.primary
        else -> cafe.border
    }
    val outline = if (selected) Modifier.border(2.dp, scheme.primary, shape) else if (person != null) Modifier.border(1.dp, color, shape) else Modifier.drawBehind {
        val dash = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))
        drawRoundRect(color, cornerRadius = androidx.compose.ui.geometry.CornerRadius(10.dp.toPx()),
            style = Stroke(1.dp.toPx(), pathEffect = dash))
    }
    val cell = Modifier.width(width).fillMaxHeight().padding(5.dp)
    if (entry != null) {
        Box(cell.background(stationColor(column.station), shape).then(outline)
            .semantics { contentDescription = "${day.label}، ${column.stationLabel()}، ${column.timeLabel}، ${person?.displayName ?: "خالی"}" }
            .clickable(onClick = onClick), contentAlignment = Alignment.Center) {
            AssignmentLabel(person, entry.locked, stacked = true)
        }
    } else {
        Box(cell.background(scheme.onSurface.copy(alpha = 0.045f), shape), contentAlignment = Alignment.Center) {
            Text("—", color = scheme.onSurfaceVariant.copy(alpha = 0.55f))
        }
    }
}
