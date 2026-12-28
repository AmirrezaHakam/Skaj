package org.example.project.ui.staff

import androidx.compose.foundation.background
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import org.example.project.ui.components.CafeIconAction
import org.example.project.ui.components.CafeIcons
import org.example.project.ui.components.CafeInlineErrorBanner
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
import androidx.compose.animation.Crossfade
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import org.example.project.ui.components.ValidationFooterBar

@Composable
fun StaffScheduleFlow(
    darkTheme: Boolean,
    onThemeToggle: () -> Unit,
    modifier: Modifier = Modifier,
    onLogout: (() -> Unit)? = null,
    user: AuthenticatedUser = DemoAuthRepository.DemoStaffUser,
    model: StaffScheduleViewModel = viewModel { StaffScheduleViewModel(staffId = user.id, isDemo = user.isDemo) },
) {
    LaunchedEffect(model) {
        while (isActive) {
            delay(1_000)
            model.refreshClock()
        }
    }
    val state by model.state.collectAsStateWithLifecycle()
    val holder = rememberSaveableStateHolder()
    Crossfade(state.reviewing, modifier.fillMaxSize(), label = "schedule_review") { reviewing ->
        holder.SaveableStateProvider(reviewing) {
            if (reviewing) {
                ScheduleConfirmationScreen(state, user.displayName,
                    onEdit = model::returnToEditor,
                    onConfirm = { model.confirm(state.week.startsAtMillis) },
                )
            } else {
                StaffScheduleScreen(state, darkTheme, onThemeToggle, onLogout, user, model)
            }
        }
    }
}

@Composable
private fun StaffScheduleScreen(
    state: StaffScheduleState,
    darkTheme: Boolean,
    onThemeToggle: () -> Unit,
    onLogout: (() -> Unit)?,
    user: AuthenticatedUser,
    model: StaffScheduleViewModel,
) {
    val draft = state.draft
    val week = state.week
    var submitAttempted by rememberSaveable(week.startsAtMillis) { mutableStateOf(false) }
    var showProfile by rememberSaveable { mutableStateOf(false) }
    val enabled = state.canEdit
    val errors = remember(draft) { draft.errors() }
    val error = errors.firstOrNull()
    val selectedCount = remember(draft) { draft.selectedCount }
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 680.dp
        val cafe = LocalCafeColors.current
        val scheme = MaterialTheme.colorScheme
        val toolbar = remember { AccountScroll() }
        Column(Modifier.fillMaxSize().nestedScroll(toolbar)) {
            Row(
                Modifier.fillMaxWidth().clipToBounds().layout { measurable, constraints ->
                    val bar = measurable.measure(constraints)
                    toolbar.height = bar.height
                    val hidden = toolbar.hidden.roundToInt().coerceIn(0, bar.height)
                    layout(bar.width, bar.height - hidden) { bar.place(0, -hidden) }
                }.padding(horizontal = 16.dp, vertical = 6.dp).heightIn(min = 48.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    user.displayName,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                )
                CafeIconAction(
                    icon = CafeIcons.Person,
                    label = "پروفایل",
                    fill = cafe.card,
                    ink = scheme.onSurface,
                    onClick = {
                        model.refreshPublishedSchedules()
                        showProfile = true
                    },
                    modifier = Modifier.size(44.dp),
                    borderColor = cafe.tileBorder,
                )
                if (user.isDemo) CafeIconAction(
                    icon = CafeIcons.Lock,
                    label = if (state.simulateLock) "پایان شبیه‌سازی قفل" else "شبیه‌سازی قفل چهارشنبه",
                    fill = if (state.simulateLock) cafe.selectedTile else cafe.card,
                    ink = scheme.onSurface,
                    onClick = { model.setSimulatedLock(!state.simulateLock) },
                    modifier = Modifier.size(44.dp),
                    borderColor = if (state.simulateLock) cafe.selectedTileBorder else cafe.tileBorder,
                )
                CafeIconAction(
                    icon = if (darkTheme) CafeIcons.Sun else CafeIcons.Moon,
                    label = if (darkTheme) "حالت روشن" else "حالت تیره",
                    fill = cafe.card,
                    ink = scheme.onSurface,
                    onClick = onThemeToggle,
                    modifier = Modifier.size(44.dp),
                    borderColor = cafe.tileBorder,
                )
                if (onLogout != null) {
                    CafeIconAction(
                        icon = CafeIcons.Logout,
                        label = "خروج از حساب",
                        fill = cafe.card,
                        ink = scheme.onSurface,
                        onClick = onLogout,
                        modifier = Modifier.size(44.dp),
                        borderColor = cafe.tileBorder,
                    )
                }
            }
            WeekHeader(state, wide) { count ->
                model.edit(week.startsAtMillis) { it.copy(target = count) }
            }
            state.refreshError?.let { refreshErr ->
                CafeInlineErrorBanner(
                    message = refreshErr,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
                    onRetry = model::refreshPublishedSchedules,
                    onDismiss = model::dismissRefreshError,
                )
            }
            LazyColumn(
                state = list, modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 24.dp),
            ) {
                items(scheduleDays, key = { "${week.startsAtMillis}:${it.label}" }) { day ->
                    val selection = draft[day]
                    val showError = enabled && submitAttempted
                    val shiftChange = { shift: Shift, selected: Boolean ->
                        model.edit(week.startsAtMillis) { it.setShift(day, shift, selected) }
                    }
                    val offChange = { off: Boolean ->
                        model.edit(week.startsAtMillis) { it.setOff(day, off) } }
                    val noteChange = { note: String ->
                        model.edit(week.startsAtMillis) { it.setNote(day, note) } }
                    val morningBlocked = remember(draft, day) { draft.isMorningBlocked(day) }
                    when (day) {
                        is Weekday -> {
                            var expanded by rememberSaveable { mutableStateOf(false) }
                            DayShiftCard(day, selection.shifts, selection.off, expanded, selection.note,
                                shiftChange, offChange, { expanded = it }, noteChange,
                                dateLabel = week.dates.getValue(day).label, enabled = enabled,
                                morningBlocked = morningBlocked, wide = wide,
                            )
                        }
                        is WeekendDay -> LockedWeekendCard(
                            day, selection.specialConditions, selection.note,
                            { special -> model.edit(week.startsAtMillis) { it.setSpecialConditions(day, special) } }, noteChange,
                            selectedShifts = selection.shifts, off = selection.off,
                            onShiftChange = shiftChange, onOffChange = offChange,
                            dateLabel = week.dates.getValue(day).label, enabled = enabled, showError = showError,
                            morningBlocked = morningBlocked, wide = wide,
                        )
                    }
                }
            }
            ValidationFooterBar(
                validationError = state.submissionError ?: error?.let {
                    when (it.violation) {
                        Violation.OffQuota -> "${it.day.label} — سهمیهٔ روزهای تعطیل پر شده است."
                        Violation.MissingNote -> "${it.day.label} — توضیح شرایط خاص را بنویسید."
                        Violation.MorningAfterNight -> if (it.day == Weekday.Saturday) "به‌دلیل شیفت شب جمعهٔ قبل، صبح شنبه را بردارید."
                            else "${it.day.label} — شیفت شبِ روز قبل را بردارید یا شیفت‌های این روز را تغییر دهید."
                        Violation.TooFewShifts -> "${it.day.label} — حداقل ۱ شیفت یا گزینهٔ آزاد را انتخاب کنید."
                        Violation.MissingMidShift -> "حداقل یک شیفت میانی در طول هفته انتخاب کنید."
                    }
                },
                onSubmit = {
                    if (errors.isEmpty() && state.canEdit && state.submittedDraft != draft) {
                        model.review(week.startsAtMillis)
                    } else {
                        submitAttempted = true
                        error?.let { issue ->
                            scope.launch {
                                list.animateScrollToItem(scheduleDays.indexOf(issue.day))
                            }
                        }
                    }
                },
                submitted = state.submittedDraft == draft,
                resubmitting = state.submittedDraft != null && state.submittedDraft != draft,
                enabled = enabled,
                editLimitReached = state.isLockedByEditLimit,
                highlightError = submitAttempted || state.submissionError != null,
                progress = "${selectedCount.persianDigits()} شیفت انتخاب‌شده · " + when {
                    error == null -> "آمادهٔ بررسی برنامه"
                    error.violation == Violation.MissingMidShift -> "حداقل یک شیفت میانی انتخاب کنید"
                    else -> "${error.day.label} را بررسی کنید"
                },
            )
            if (showProfile) {
                StaffProfileDialog(
                    user = user,
                    draft = draft,
                    week = week,
                    state = state,
                    onRetryRefresh = model::refreshPublishedSchedules,
                    onDismiss = { showProfile = false },
                )
            }
        }
    }
}

// Collapse the account bar first and reveal it only when the list returns to its start.
private class AccountScroll : NestedScrollConnection {
    var height = 0
    var hidden by mutableFloatStateOf(0f)
        private set

    private fun consume(delta: Float): Offset {
        val before = hidden
        hidden = (before - delta).coerceIn(0f, height.toFloat())
        return Offset(0f, before - hidden)
    }

    override fun onPreScroll(available: Offset, source: NestedScrollSource) =
        consume(available.y.coerceAtMost(0f))

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource) =
        consume(available.y.coerceAtLeast(0f))
}

@Composable
private fun WeekHeader(state: StaffScheduleState, wide: Boolean, onTarget: (Int) -> Unit) {
    val cafe = LocalCafeColors.current
    val draft = state.draft
    val type = MaterialTheme.typography
    val group = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
        .background(cafe.card, RoundedCornerShape(16.dp)).padding(10.dp)
    val gap = Arrangement.spacedBy(8.dp)
    val settings: @Composable RowScope.() -> Unit = {
        if (wide) Text("هدف شیفت", style = type.labelMedium, fontWeight = FontWeight.Bold)
        Column(Modifier.weight(1f)) {
            if (!wide) Text("هدف شیفت", style = type.labelMedium, fontWeight = FontWeight.Bold)
            ShiftCountSegmentedControl(draft.target, onTarget, Modifier.fillMaxWidth(), state.canEdit)
        }
        Column {
            Text("سهمیه استراحت", style = type.labelSmall, color = cafe.mutedForeground)
            Text("${draft.offDays.size.persianDigits()} از ${draft.offQuota.persianDigits()} روز",
                style = type.labelMedium, fontWeight = FontWeight.Bold)
        }
    }
    if (wide) {
        Row(group, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = gap) {
            Column(Modifier.weight(0.7f)) {
                Text(state.week.rangeLabel, style = type.titleMedium, fontWeight = FontWeight.Bold)
                Deadline(state.week)
            }
            settings()
        }
    } else {
        Column(group, verticalArrangement = gap) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = gap) {
                Text(state.week.rangeLabel, Modifier.weight(1f), style = type.titleMedium, fontWeight = FontWeight.Bold)
                Deadline(state.week)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = gap, content = settings)
        }
    }
}

@Composable
private fun Deadline(week: SchedulingWeek) {
    val cafe = LocalCafeColors.current
    Row(
        Modifier.background(cafe.warning, RoundedCornerShape(8.dp)).padding(6.dp)
            .semantics { contentDescription = week.statusLabel.replace("۲۳:۵۹", "\u2066۲۳:۵۹\u2069") + " به وقت تهران" },
        horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(if (week.isLocked) CafeIcons.Lock else CafeIcons.Clock, null,
            Modifier.size(16.dp), tint = cafe.warningForeground)
        Text(if (week.isLocked) week.compactStatusLabel else TehranDeadline,
            color = cafe.warningForeground, style = MaterialTheme.typography.labelSmall)
    }
}
