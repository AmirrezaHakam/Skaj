package org.example.project.ui.staff

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import org.example.project.ui.components.CafeIconAction
import org.example.project.ui.components.CafeIcons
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
    darkTheme: Boolean,
    onThemeToggle: () -> Unit,
    modifier: Modifier = Modifier,
    onLogout: (() -> Unit)? = null,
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
    var touchedDays by rememberSaveable(week.startsAtMillis) { mutableIntStateOf(0) }
    var submitAttempted by rememberSaveable(week.startsAtMillis) { mutableStateOf(false) }
    val enabled = !week.isLocked
    val errors = draft.errors()
    val error = if (submitAttempted) errors.firstOrNull() else
        errors.firstOrNull { it.violation == Violation.OffQuota } ?: errors.firstOrNull()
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
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(week.rangeLabel, style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum",
                    ))
                    Row(
                        Modifier.background(if (enabled) scheme.background else cafe.warning, RoundedCornerShape(8.dp))
                            .semantics { contentDescription = week.statusLabel },
                        horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val ink = if (enabled) cafe.mutedForeground else cafe.warningForeground
                        Icon(if (enabled) CafeIcons.Clock else CafeIcons.Lock, null, Modifier.size(16.dp), tint = ink)
                        Text(week.compactStatusLabel, color = ink,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"))
                    }
                }
                CafeIconAction(
                    icon = CafeIcons.Lock,
                    label = if (state.simulateLock) "پایان شبیه‌سازی قفل" else "شبیه‌سازی قفل چهارشنبه",
                    fill = if (state.simulateLock) cafe.warning else cafe.tile,
                    ink = if (state.simulateLock) cafe.warningForeground else scheme.onSurface,
                    onClick = { model.setSimulatedLock(!state.simulateLock) },
                    modifier = Modifier.size(36.dp),
                    borderColor = if (state.simulateLock) cafe.warningAccent else cafe.tileBorder,
                )
                CafeIconAction(
                    icon = if (darkTheme) CafeIcons.Sun else CafeIcons.Moon,
                    label = if (darkTheme) "حالت روشن" else "حالت تیره",
                    fill = cafe.tile,
                    ink = scheme.onSurface,
                    onClick = onThemeToggle,
                    modifier = Modifier.size(36.dp),
                    borderColor = cafe.tileBorder,
                )
                if (onLogout != null) {
                    CafeIconAction(
                        icon = CafeIcons.Logout,
                        label = "خروج از حساب",
                        fill = cafe.tile,
                        ink = scheme.onSurface,
                        onClick = onLogout,
                        modifier = Modifier.size(36.dp),
                        borderColor = cafe.tileBorder,
                    )
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                ShiftCountSegmentedControl(
                    selectedCount = draft.target,
                    onCountChange = { count -> model.edit(week.startsAtMillis) { it.copy(target = count) } },
                    modifier = Modifier.weight(1f), enabled = enabled,
                )
                val pillShape = RoundedCornerShape(999.dp)
                Text(
                    text = "آف: ${offCount.persianDigits()}/${draft.offQuota.persianDigits()}",
                    modifier = Modifier
                        .clip(pillShape)
                        .background(cafe.tile)
                        .border(1.dp, cafe.tileBorder, pillShape)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    color = if (offCount > draft.offQuota) scheme.error else scheme.onSurface,
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                )
            }
        }
        LazyColumn(
            state = list, modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        ) {
            items(scheduleDays, key = { "${week.startsAtMillis}:${it.label}" }) { day ->
                val selection = draft[day]
                val dayBit = 1 shl scheduleDays.indexOf(day)
                fun touch() { touchedDays = touchedDays or dayBit }
                val showError = enabled && (submitAttempted || (touchedDays and dayBit) != 0)
                val shiftChange = { shift: Shift, selected: Boolean ->
                    touch()
                    model.edit(week.startsAtMillis) { it.setShift(day, shift, selected) }
                }
                val offChange = { off: Boolean ->
                    touch()
                    model.edit(week.startsAtMillis) { it.setOff(day, off) } }
                val noteChange = { note: String ->
                    touch()
                    model.edit(week.startsAtMillis) { it.setNote(day, note) } }
                when (day) {
                    is Weekday -> {
                        var expanded by rememberSaveable { mutableStateOf(false) }
                        DayShiftCard(day, selection.shifts, selection.off, expanded, selection.note,
                            shiftChange, offChange, { touch(); expanded = it }, noteChange,
                            dateLabel = week.dates.getValue(day).label, enabled = enabled, showError = showError,
                        )
                    }
                    is WeekendDay -> LockedWeekendCard(
                        day, selection.specialConditions, selection.note,
                        { special -> touch(); model.edit(week.startsAtMillis) { it.setSpecialConditions(day, special) } }, noteChange,
                        selectedShifts = selection.shifts, off = selection.off,
                        onShiftChange = shiftChange, onOffChange = offChange,
                        dateLabel = week.dates.getValue(day).label, enabled = enabled, showError = showError,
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
                submitAttempted = true
                model.submit(week.startsAtMillis)?.let { issue ->
                    scope.launch { list.animateScrollToItem(scheduleDays.indexOf(issue.day)) }
                }
            },
            submitted = state.submittedDraft == draft,
            resubmitting = state.submittedDraft != null && state.submittedDraft != draft,
            enabled = enabled,
            highlightError = submitAttempted || offCount > draft.offQuota,
        )
    }
}


