package org.example.project.ui.staff

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import org.example.project.ui.components.RestDayCount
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
    model: StaffScheduleViewModel = viewModel { StaffScheduleViewModel() },
) {
    LaunchedEffect(model) {
        while (isActive) {
            model.refreshClock()
            delay(1_000)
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
    val deadlineLocked = week.isLocked
    val errors = draft.errors()
    val error = errors.firstOrNull()
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize()) {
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
                Text(
                    user.displayName,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
                CafeIconAction(
                    icon = CafeIcons.Person,
                    label = "پروفایل",
                    fill = cafe.card,
                    ink = scheme.onSurface,
                    onClick = { showProfile = true },
                    modifier = Modifier.size(36.dp),
                    borderColor = cafe.tileBorder,
                )
                CafeIconAction(
                    icon = CafeIcons.Lock,
                    label = if (state.simulateLock) "پایان شبیه‌سازی قفل" else "شبیه‌سازی قفل چهارشنبه",
                    fill = if (state.simulateLock) cafe.warning else cafe.card,
                    ink = if (state.simulateLock) cafe.warningForeground else scheme.onSurface,
                    onClick = { model.setSimulatedLock(!state.simulateLock) },
                    modifier = Modifier.size(36.dp),
                    borderColor = if (state.simulateLock) cafe.warningAccent else cafe.tileBorder,
                )
                CafeIconAction(
                    icon = if (darkTheme) CafeIcons.Sun else CafeIcons.Moon,
                    label = if (darkTheme) "حالت روشن" else "حالت تیره",
                    fill = cafe.card,
                    ink = scheme.onSurface,
                    onClick = onThemeToggle,
                    modifier = Modifier.size(36.dp),
                    borderColor = cafe.tileBorder,
                )
                if (onLogout != null) {
                    CafeIconAction(
                        icon = CafeIcons.Logout,
                        label = "خروج از حساب",
                        fill = cafe.card,
                        ink = scheme.onSurface,
                        onClick = onLogout,
                        modifier = Modifier.size(36.dp),
                        borderColor = cafe.tileBorder,
                    )
                }
            }
            val controlShape = RoundedCornerShape(20.dp)
            Column(
                Modifier.fillMaxWidth()
                    .dropShadow(controlShape, Shadow(14.dp, cafe.controlShadow, offset = DpOffset(0.dp, 4.dp)))
                    .background(cafe.card, controlShape).border(1.dp, cafe.border, controlShape).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        week.rangeLabel,
                        modifier = Modifier.weight(1f, fill = false).padding(end = 8.dp),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum",
                        ),
                    )
                    Row(
                        Modifier.background(cafe.warning, RoundedCornerShape(999.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp).semantics { contentDescription = week.statusLabel },
                        horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val ink = cafe.warningForeground
                        Icon(if (deadlineLocked) CafeIcons.Lock else CafeIcons.Clock, null, Modifier.size(16.dp), tint = ink)
                        Text(week.compactStatusLabel, maxLines = 1, softWrap = false, color = ink,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"))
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
                    RestDayCount(
                        text = "${offCount.persianDigits()}/${draft.offQuota.persianDigits()}",
                        modifier = Modifier
                            .clip(pillShape)
                            .background(cafe.tile)
                            .border(1.dp, cafe.tileBorder, pillShape)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        color = if (submitAttempted && offCount > draft.offQuota) scheme.error else scheme.onSurface,
                    )
                }
            }
        }
        LazyColumn(
            state = list, modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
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
                val morningBlocked = draft.isMorningBlocked(day)
                when (day) {
                    is Weekday -> {
                        var expanded by rememberSaveable { mutableStateOf(false) }
                        DayShiftCard(day, selection.shifts, selection.off, expanded, selection.note,
                            shiftChange, offChange, { expanded = it }, noteChange,
                            dateLabel = week.dates.getValue(day).label, enabled = enabled,
                            morningBlocked = morningBlocked,
                        )
                    }
                    is WeekendDay -> LockedWeekendCard(
                        day, selection.specialConditions, selection.note,
                        { special -> model.edit(week.startsAtMillis) { it.setSpecialConditions(day, special) } }, noteChange,
                        selectedShifts = selection.shifts, off = selection.off,
                        onShiftChange = shiftChange, onOffChange = offChange,
                        dateLabel = week.dates.getValue(day).label, enabled = enabled, showError = showError,
                        morningBlocked = morningBlocked,
                    )
                }
            }
        }
        ValidationFooterBar(
            validationError = error?.let {
                val reason = when (it.violation) {
                    Violation.OffQuota -> "سهمیهٔ روزهای تعطیل پر شده است."
                    Violation.MissingNote -> "توضیح شرایط خاص را بنویسید."
                    Violation.MorningAfterNight -> "شیفت شبِ روز قبل را بردارید یا شیفت‌های این روز را تغییر دهید."
                    Violation.TooFewShifts -> "حداقل ۲ شیفت یا گزینهٔ آزاد را انتخاب کنید."
                }
                "${it.day.label} — $reason"
            },
            onSubmit = {
                if (errors.isEmpty() && state.canEdit && state.submittedDraft != draft) {
                    model.review(week.startsAtMillis)
                } else {
                    submitAttempted = true
                    error?.let { issue ->
                        scope.launch { list.animateScrollToItem(scheduleDays.indexOf(issue.day)) }
                    }
                }
            },
            submitted = state.submittedDraft == draft,
            resubmitting = state.submittedDraft != null && state.submittedDraft != draft,
            enabled = enabled,
            editLimitReached = state.isLockedByEditLimit,
            highlightError = submitAttempted,
        )
        if (showProfile) {
            StaffProfileDialog(
                user = user,
                draft = draft,
                week = week,
                state = state,
                onDismiss = { showProfile = false },
            )
        }
    }
}


