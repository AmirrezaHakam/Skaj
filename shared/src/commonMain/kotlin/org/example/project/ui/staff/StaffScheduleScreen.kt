package org.example.project.ui.staff

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import androidx.compose.ui.Alignment
import org.example.project.ui.theme.LocalCafeColors
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import org.example.project.domain.*
import org.example.project.ui.components.DayShiftCard
import org.example.project.ui.components.LockedWeekendCard
import org.example.project.ui.components.ShiftCountSegmentedControl
import org.example.project.ui.components.ValidationFooterBar

@Composable
fun StaffScheduleScreen(
    modifier: Modifier = Modifier,
    model: StaffScheduleViewModel = viewModel { StaffScheduleViewModel() },
) {
    LaunchedEffect(model) {
        while (isActive) {
            model.refreshClock()
            delay(1_000)
        }
    }
    val state by model.state.collectAsStateWithLifecycle()
    val draft = state.draft
    val week = state.week
    val enabled = !week.isLocked
    val error = draft.errors().firstOrNull()
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    Column(modifier.fillMaxSize()) {
        val offCount = draft.offDays.size
        val scheme = MaterialTheme.colorScheme
        val cafe = LocalCafeColors.current
        Column(
            Modifier.fillMaxWidth().background(scheme.background).padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = week.rangeLabel,
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
            )
            Text(
                text = week.statusLabel,
                modifier = Modifier.background(
                    if (enabled) cafe.muted else cafe.warning,
                    RoundedCornerShape(8.dp),
                ).padding(horizontal = 10.dp, vertical = 4.dp),
                color = if (enabled) cafe.mutedForeground else cafe.warningForeground,
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            )
            ShiftCountSegmentedControl(
                selectedCount = draft.target,
                onCountChange = { count -> model.edit(week.startsAtMillis) { it.copy(target = count) } },
                enabled = enabled,
            )
            Text(
                text = "آف: ${offCount.persianDigits()} از ${draft.offQuota.persianDigits()}",
                modifier = Modifier.align(Alignment.Start).background(cafe.muted, RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                color = if (offCount > draft.offQuota) scheme.error else scheme.onSurface,
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
            )
        }
        LazyColumn(
            state = list, modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(16.dp),
        ) {
            items(scheduleDays, key = { "${week.startsAtMillis}:${it.label}" }) { day ->
                val selection = draft[day]
                val shiftChange = { shift: Shift, selected: Boolean ->
                    model.edit(week.startsAtMillis) { it.setShift(day, shift, selected) }
                }
                val offChange = { off: Boolean -> model.edit(week.startsAtMillis) { it.setOff(day, off) } }
                val noteChange = { note: String -> model.edit(week.startsAtMillis) { it.setNote(day, note) } }
                when (day) {
                    is Weekday -> {
                        var expanded by rememberSaveable { mutableStateOf(false) }
                        DayShiftCard(day, selection.shifts, selection.off, expanded, selection.note,
                            shiftChange, offChange, { expanded = it }, noteChange,
                            dateLabel = week.dates.getValue(day).label, enabled = enabled,
                        )
                    }
                    is WeekendDay -> LockedWeekendCard(
                        day, selection.specialConditions, selection.note,
                        { enabled -> model.edit(week.startsAtMillis) { it.setSpecialConditions(day, enabled) } }, noteChange,
                        selectedShifts = selection.shifts, off = selection.off,
                        onShiftChange = shiftChange, onOffChange = offChange,
                        dateLabel = week.dates.getValue(day).label, enabled = enabled,
                    )
                }
            }
        }
        ValidationFooterBar(
            validationError = error?.let {
                val reason = when (it.violation) {
                    Violation.OffQuota -> "سهمیهٔ روزهای تعطیل پر شده است."
                    Violation.MissingNote -> "توضیح شرایط خاص را بنویسید."
                    Violation.TooFewShifts -> "حداقل ۲ شیفت یا گزینهٔ آزاد را انتخاب کنید."
                }
                "${it.day.label} — $reason"
            },
            onSubmit = {
                model.submit(week.startsAtMillis)?.let { issue ->
                    scope.launch { list.animateScrollToItem(scheduleDays.indexOf(issue.day)) }
                }
            },
            submitted = state.submittedDraft == draft,
            resubmitting = state.submittedDraft != null && state.submittedDraft != draft,
            enabled = enabled,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
    }
}


