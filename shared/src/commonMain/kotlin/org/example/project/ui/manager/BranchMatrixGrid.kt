package org.example.project.ui.manager

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.example.project.domain.*
import org.example.project.domain.scheduling.*
import org.example.project.ui.components.isolated
import org.example.project.ui.theme.LocalCafeColors

@Composable
private fun matrixColumnFill(station: StationType): Color {
    val scheme = MaterialTheme.colorScheme
    val cafe = LocalCafeColors.current
    return when (station) {
        StationType.OpenSupervisor, StationType.CloseSupervisor -> scheme.primaryContainer.copy(alpha = 0.25f)
        StationType.BakerOpen -> cafe.warning.copy(alpha = 0.55f)
        else -> cafe.tile
    }
}

@Composable
internal fun BranchMatrixGrid(
    state: ManagerScheduleState,
    model: ManagerScheduleViewModel,
    compact: Boolean = false,
    landscapeCompact: Boolean = false,
) {
    val horizontal = rememberScrollState()
    val scope = rememberCoroutineScope()
    val cafe = LocalCafeColors.current
    val scheme = MaterialTheme.colorScheme
    val week = state.week
    val rosterById = remember(state.roster) { state.roster.associateBy { it.id } }
    val diagnostics = remember(state.schedule, state.roster) {
        buildMap {
            for (day in scheduleDays) {
                put(day to Shift.Morning, state.diagnostic(day, Shift.Morning))
                put(day to Shift.Night, state.diagnostic(day, Shift.Night))
            }
        }
    }
    val outerHorizontal = 16.dp
    val outerVertical = if (landscapeCompact) 6.dp else 12.dp

    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = outerHorizontal, vertical = outerVertical)) {
        val sidePanelWidth = if (maxWidth < 960.dp) 272.dp else 320.dp
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(if (landscapeCompact) 4.dp else 8.dp)) {
                if (!landscapeCompact) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (compact) "جدول هفته" else "جدول هفتگی شعبه",
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        if (horizontal.maxValue > 0) {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                MatrixJumpChip("صبح") { scope.launch { horizontal.animateScrollTo(0) } }
                                MatrixJumpChip("میانی") { scope.launch { horizontal.animateScrollTo(horizontal.maxValue / 2) } }
                                MatrixJumpChip("شب") { scope.launch { horizontal.animateScrollTo(horizontal.maxValue) } }
                            }
                        }
                    }
                }
                val tableShape = RoundedCornerShape(16.dp)
                Surface(
                    shape = tableShape,
                    color = cafe.card,
                    tonalElevation = 0.dp,
                    border = BorderStroke(1.dp, cafe.border),
                    modifier = Modifier.weight(1f, fill = false),
                ) {
                    BoxWithConstraints {
                        val dayWidth = when {
                            compact -> 128.dp
                            landscapeCompact -> 136.dp
                            else -> 150.dp
                        }
                        val width = maxOf(if (landscapeCompact) 92.dp else 98.dp, (maxWidth - dayWidth) / weeklyColumns.size)
                        val groupHeight = if (landscapeCompact) 26.dp else 32.dp
                        val colHeaderHeight = if (landscapeCompact) 36.dp else 44.dp
                        val rowHeight = if (landscapeCompact) 64.dp else 76.dp
                        Column {
                            Row {
                                Column(
                                    Modifier.width(dayWidth).height(groupHeight + colHeaderHeight)
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    Text("روز هفته", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                    Text(
                                        "۷ روز · ۱۷ ایستگاه",
                                        color = cafe.mutedForeground,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    )
                                }
                                Column(Modifier.horizontalScroll(horizontal)) {
                                    Row {
                                        GroupTitle(
                                            "شیفت صبح · ۵ نفر",
                                            width * 5,
                                            groupHeight,
                                            scheme.primaryContainer.copy(alpha = 0.40f),
                                            scheme.onPrimaryContainer,
                                        )
                                        GroupTitle(
                                            "شیفت میانی · ۱ تا ۴ نفر",
                                            width * 4,
                                            groupHeight,
                                            cafe.warning.copy(alpha = 0.65f),
                                            cafe.warningForeground,
                                        )
                                        GroupTitle(
                                            "شیفت شب · ۷ تا ۸ نفر",
                                            width * 8,
                                            groupHeight,
                                            cafe.card,
                                            scheme.onSurface,
                                        )
                                    }
                                    Row {
                                        weeklyColumns.forEach { column ->
                                            val label = when (column.station) {
                                                StationType.Middle -> column.timeLabel.isolated()
                                                StationType.Salon -> "${column.stationLabel()} ${"(۱۴:۳۰)".isolated()}"
                                                else -> column.stationLabel()
                                            }
                                            Box(
                                                Modifier.width(width).height(colHeaderHeight)
                                                    .background(matrixColumnFill(column.station))
                                                    .border(0.5.dp, cafe.border)
                                                    .padding(horizontal = 4.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    label,
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontWeight = FontWeight.SemiBold,
                                                        fontFeatureSettings = "tnum",
                                                    ),
                                                    textAlign = TextAlign.Center,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            Column(Modifier.verticalScroll(rememberScrollState())) {
                                scheduleDays.forEach { day ->
                                    HorizontalDivider(color = cafe.border)
                                    val isHolidayOrFriday = day in state.holidays || day == WeekendDay.Friday
                                    Row(
                                        Modifier.height(IntrinsicSize.Min).heightIn(min = rowHeight)
                                            .background(if (isHolidayOrFriday) cafe.warning.copy(alpha = 0.22f) else Color.Transparent),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(
                                            Modifier.width(dayWidth).padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalArrangement = Arrangement.spacedBy(3.dp),
                                        ) {
                                            Text(
                                                "${day.label} ${week.dates.getValue(day).label}",
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    fontFeatureSettings = "tnum",
                                                ),
                                            )
                                            MatrixDayOptionChips(state, model, day)
                                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                StrengthBadge(diagnostics.getValue(day to Shift.Morning), compact = true)
                                                StrengthBadge(diagnostics.getValue(day to Shift.Night), compact = true)
                                            }
                                        }
                                        Row(Modifier.horizontalScroll(horizontal)) {
                                            val daySchedule = state.schedule.days.getValue(day)
                                            weeklyColumns.forEach { column ->
                                                val entry = daySchedule.slotFor(column)
                                                MatrixCell(
                                                    column = column,
                                                    width = width,
                                                    day = day,
                                                    entry = entry,
                                                    person = entry?.staffId?.let { rosterById[it] },
                                                    selected = state.selectedSlot == (day to entry?.slot?.id),
                                                    compactPadding = landscapeCompact,
                                                ) {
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
                if (!landscapeCompact) {
                    Text(
                        "؟  جایگاه خالی     —  غیرفعال در این روز",
                        color = cafe.mutedForeground,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
            if (!compact && state.selectedSlot != null) {
                Surface(
                    Modifier.width(sidePanelWidth),
                    shape = RoundedCornerShape(16.dp),
                    color = cafe.card,
                    border = BorderStroke(1.dp, cafe.border),
                    tonalElevation = 0.dp,
                ) {
                    CandidateAssistantPanel(state, model)
                }
            }
        }
    }
}

@Composable
private fun MatrixJumpChip(label: String, onClick: () -> Unit) {
    val cafe = LocalCafeColors.current
    val shape = RoundedCornerShape(999.dp)
    Box(
        modifier = Modifier
            .widthIn(min = 44.dp)
            .heightIn(min = 44.dp)
            .clip(shape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            modifier = Modifier
                .clip(shape)
                .background(cafe.tile)
                .border(1.dp, cafe.border, shape)
                .padding(horizontal = 10.dp, vertical = 4.dp),
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.labelSmall,
        )
    }
}

@Composable
private fun MatrixDayOptionChips(state: ManagerScheduleState, model: ManagerScheduleViewModel, day: ScheduleDay) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        TinyDayChip(
            label = "تعطیل",
            checked = day in state.holidays,
            warm = true,
            onToggle = { model.toggleHoliday(day) },
        )
        if (day != WeekendDay.Friday && day !in state.holidays) {
            TinyDayChip(
                label = "سالن ۲",
                checked = day in state.extraSalonDays,
                warm = false,
                onToggle = { model.toggleExtraSalon(day) },
            )
        }
    }
}

private data class ChipColors(val fill: Color, val border: Color, val ink: Color)

@Composable
private fun TinyDayChip(label: String, checked: Boolean, warm: Boolean, onToggle: () -> Unit) {
    val cafe = LocalCafeColors.current
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(999.dp)
    val colors = when {
        checked && warm -> ChipColors(cafe.warning, cafe.warningAccent, cafe.warningForeground)
        checked -> ChipColors(scheme.primaryContainer, scheme.primary.copy(alpha = 0.45f), scheme.onPrimaryContainer)
        else -> ChipColors(cafe.tile, cafe.border, cafe.mutedForeground)
    }
    Box(
        modifier = Modifier
            .widthIn(min = 44.dp)
            .heightIn(min = 44.dp)
            .clip(shape)
            .toggleable(checked, role = Role.Switch) { onToggle() },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            modifier = Modifier
                .clip(shape)
                .background(colors.fill)
                .border(1.dp, colors.border, shape)
                .padding(horizontal = 7.dp, vertical = 1.dp),
            color = colors.ink,
            maxLines = 1,
            softWrap = false,
            style = MaterialTheme.typography.labelSmall,
        )
    }
}

@Composable
private fun GroupTitle(label: String, width: Dp, height: Dp, fill: Color, ink: Color) {
    Box(
        Modifier.width(width).height(height).background(fill).border(0.5.dp, LocalCafeColors.current.border),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum",
            ),
        )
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
    compactPadding: Boolean,
    onClick: () -> Unit,
) {
    val cafe = LocalCafeColors.current
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(10.dp)
    val cellPadding = if (compactPadding) 3.dp else 5.dp
    val cell = Modifier.width(width).fillMaxHeight().padding(cellPadding)
    if (entry != null) {
        val fill = if (person != null) matrixColumnFill(column.station) else scheme.tertiaryContainer.copy(alpha = 0.7f)
        val borderColor = when {
            selected -> scheme.primary
            person == null -> scheme.tertiary
            column.station == StationType.BakerOpen -> cafe.warningAccent
            column.station.isSupervisor -> scheme.primary.copy(alpha = 0.45f)
            else -> cafe.border
        }
        val outline = if (selected) {
            Modifier.border(2.dp, scheme.primary, shape)
        } else if (person != null) {
            Modifier.border(1.dp, borderColor, shape)
        } else {
            Modifier.drawWithCache {
                val dash = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))
                val stroke = Stroke(1.dp.toPx(), pathEffect = dash)
                val radius = CornerRadius(10.dp.toPx())
                onDrawBehind {
                    drawRoundRect(borderColor, cornerRadius = radius, style = stroke)
                }
            }
        }
        Box(
            cell.clip(shape).background(fill, shape).then(outline)
                .semantics {
                    contentDescription = "${day.label}، ${column.stationLabel()}، ${column.timeLabel.isolated()}، ${person?.displayName ?: "خالی"}"
                }
                .clickable(onClick = onClick)
                .padding(horizontal = 3.dp),
            contentAlignment = Alignment.Center,
        ) {
            AssignmentLabel(person, entry.locked, stacked = true)
        }
    } else {
        Box(
            cell.clip(shape).background(scheme.onSurface.copy(alpha = 0.04f), shape),
            contentAlignment = Alignment.Center,
        ) {
            Text("—", color = cafe.mutedForeground.copy(alpha = 0.55f))
        }
    }
}
