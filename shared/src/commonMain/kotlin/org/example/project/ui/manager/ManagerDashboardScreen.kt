package org.example.project.ui.manager

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay
import org.example.project.domain.*
import org.example.project.domain.scheduling.BranchStaffProfile
import org.example.project.domain.scheduling.SlotAssignment
import org.example.project.domain.scheduling.StationSlot
import org.example.project.ui.components.CafeIconAction
import org.example.project.ui.components.CafeIcons
import org.example.project.ui.components.CafeInlineErrorBanner
import org.example.project.ui.components.CafePillSwitch
import org.example.project.ui.components.isolated
import org.example.project.ui.theme.CafeTheme
import org.example.project.ui.theme.LocalCafeColors

private enum class ManagerTab(val label: String, val icon: ImageVector) {
    Schedule("چیدمان", CafeIcons.Clock),
    Requests("درخواست‌ها", CafeIcons.Note),
    Team("تیم و قوانین", CafeIcons.Person),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManagerDashboardScreen(
    user: AuthenticatedUser,
    darkTheme: Boolean,
    onThemeToggle: () -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
    model: ManagerScheduleViewModel = viewModel(key = "manager:${user.id}") { ManagerScheduleViewModel() },
) {
    val scheme = MaterialTheme.colorScheme
    val cafe = LocalCafeColors.current
    val state by model.state.collectAsStateWithLifecycle()
    val week = state.week
    LaunchedEffect(model) {
        while (true) {
            delay(60_000)
            model.refreshRequests()
        }
    }
    var tabIndex by rememberSaveable(user.id) { mutableStateOf(0) }
    var selectedDay by rememberSaveable { mutableStateOf(0) }
    var matrix by rememberSaveable { mutableStateOf(false) }
    var reviewing by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(state.bannerMessage, reviewing) {
        if (state.bannerMessage != null && !reviewing) {
            delay(3000)
            model.dismissBanner()
        }
    }
    if (state.setupOpen) {
        AutoScheduleSetupScreen(state, model::closeAutoSetup, model::autoGenerate, modifier)
        return
    }
    if (reviewing) {
        SchedulePublishDialog(
            state = state,
            onClose = { reviewing = false },
            onPublish = {
                model.publishSchedule()
            },
            onUnpublish = {
                model.unpublishSchedule()
            },
        )
    }
    val tab = ManagerTab.entries[tabIndex]
    val pendingRequests = (state.roster.size - state.submissions.size).coerceAtLeast(0)
    val selectTab: (Int) -> Unit = { model.clearSelection(); tabIndex = it }

    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val expanded = maxWidth >= 680.dp
        val wide = maxWidth >= 1200.dp
        val landscapeCompact = expanded && maxHeight < 500.dp
        val shell = if (expanded) Modifier else Modifier.widthIn(max = 430.dp)

        Column(shell.fillMaxSize()) {
            when {
                landscapeCompact -> {
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 52.dp).background(cafe.muted)
                            .padding(horizontal = 12.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column(Modifier.widthIn(min = 96.dp)) {
                            Text(
                                "اسکج · مدیریت",
                                maxLines = 1,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            )
                            Text(
                                week.rangeLabel,
                                color = cafe.mutedForeground,
                                maxLines = 1,
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            )
                        }
                        val wideEnoughForSpacer = this@BoxWithConstraints.maxWidth >= 780.dp
                        ManagerTabs(
                            selected = tabIndex,
                            onSelect = selectTab,
                            modifier = if (wideEnoughForSpacer) Modifier.width(264.dp) else Modifier.weight(1f),
                            pendingRequestsCount = pendingRequests,
                            compact = true,
                        )
                        if (wideEnoughForSpacer || tab != ManagerTab.Schedule) {
                            Spacer(Modifier.weight(1f))
                        }
                        if (tab == ManagerTab.Schedule) {
                            ScheduleActions(
                                state = state,
                                model = model,
                                showCount = false,
                                compact = true,
                                onReview = { reviewing = true },
                            )
                        }
                        CafeIconAction(
                            icon = if (darkTheme) CafeIcons.Sun else CafeIcons.Moon,
                            label = if (darkTheme) "حالت روشن" else "حالت تیره",
                            fill = cafe.card,
                            ink = scheme.onSurface,
                            onClick = onThemeToggle,
                            modifier = Modifier.size(48.dp),
                            borderColor = cafe.border,
                        )
                        CafeIconAction(
                            icon = CafeIcons.Logout,
                            label = "خروج از حساب",
                            fill = cafe.card,
                            ink = scheme.onSurface,
                            onClick = onLogout,
                            modifier = Modifier.size(48.dp),
                            borderColor = cafe.border,
                        )
                    }
                    HorizontalDivider(color = cafe.border)
                }

                expanded -> {
                    Column(Modifier.fillMaxWidth().background(cafe.muted).padding(horizontal = 16.dp, vertical = 10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("اسکج · پنل مدیریت", style = MaterialTheme.typography.headlineMedium)
                                Text(
                                    week.rangeLabel,
                                    color = cafe.mutedForeground,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                )
                            }
                            if (wide) {
                                ManagerTabs(
                                    selected = tabIndex,
                                    onSelect = selectTab,
                                    modifier = Modifier.width(360.dp),
                                    pendingRequestsCount = pendingRequests,
                                )
                            }
                            if (tab == ManagerTab.Schedule) {
                                ScheduleActions(
                                    state = state,
                                    model = model,
                                    showCount = this@BoxWithConstraints.maxWidth >= 900.dp,
                                    onReview = { reviewing = true },
                                )
                            }
                            CafeIconAction(
                                icon = if (darkTheme) CafeIcons.Sun else CafeIcons.Moon,
                                label = if (darkTheme) "حالت روشن" else "حالت تیره",
                                fill = cafe.card,
                                ink = scheme.onSurface,
                                onClick = onThemeToggle,
                                modifier = Modifier.size(48.dp),
                                borderColor = cafe.border,
                            )
                            CafeIconAction(
                                icon = CafeIcons.Logout,
                                label = "خروج از حساب",
                                fill = cafe.card,
                                ink = scheme.onSurface,
                                onClick = onLogout,
                                modifier = Modifier.size(48.dp),
                                borderColor = cafe.border,
                            )
                        }
                        if (!wide) {
                            ManagerTabs(
                                selected = tabIndex,
                                onSelect = selectTab,
                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                                pendingRequestsCount = pendingRequests,
                            )
                        }
                    }
                    HorizontalDivider(color = cafe.border)
                }

                else -> {
                    Column(Modifier.fillMaxWidth().background(scheme.background)) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "پنل مدیریت · ${tab.label}",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                )
                                Text(
                                    week.rangeLabel,
                                    color = cafe.mutedForeground,
                                    maxLines = 1,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                )
                            }
                            if (tab == ManagerTab.Schedule) {
                                CafeIconAction(
                                    icon = if (matrix) CafeIcons.DayList else CafeIcons.Matrix,
                                    label = if (matrix) "نمای روزانه" else "نمای جدول هفتگی",
                                    fill = if (matrix) scheme.primary else cafe.card,
                                    ink = if (matrix) scheme.onPrimary else scheme.onSurface,
                                    onClick = { matrix = !matrix },
                                    modifier = Modifier.size(48.dp),
                                    borderColor = if (matrix) scheme.primary else cafe.border,
                                )
                            }
                            CafeIconAction(
                                icon = if (darkTheme) CafeIcons.Sun else CafeIcons.Moon,
                                label = if (darkTheme) "حالت روشن" else "حالت تیره",
                                fill = cafe.card,
                                ink = scheme.onSurface,
                                onClick = onThemeToggle,
                                modifier = Modifier.size(48.dp),
                                borderColor = cafe.border,
                            )
                            CafeIconAction(
                                icon = CafeIcons.Logout,
                                label = "خروج از حساب",
                                fill = cafe.card,
                                ink = scheme.onSurface,
                                onClick = onLogout,
                                modifier = Modifier.size(48.dp),
                                borderColor = cafe.border,
                            )
                        }
                        if (tab == ManagerTab.Schedule && matrix) {
                            Row(
                                Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                CompactScheduleActionRow(state, model) { reviewing = true }
                            }
                        }
                    }
                }
            }

            state.refreshError?.let { refreshErr ->
                CafeInlineErrorBanner(
                    message = refreshErr,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    onRetry = model::refreshRequests,
                    onDismiss = model::dismissRefreshError,
                    retryEnabled = !state.savingPublication,
                )
            }

            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (tab) {
                    ManagerTab.Schedule -> if (expanded) {
                        BranchMatrixGrid(state, model, landscapeCompact = landscapeCompact)
                    } else {
                        if (matrix) {
                            BranchMatrixGrid(state, model, compact = true)
                        } else {
                            CompactSchedule(
                                state = state,
                                model = model,
                                selected = selectedDay,
                                onSelect = { selectedDay = it },
                                onReview = { reviewing = true },
                            )
                        }
                        if (state.selectedSlot != null) {
                            ModalBottomSheet(
                                onDismissRequest = model::clearSelection,
                                sheetState = rememberBottomSheetState(
                                    initialValue = SheetValue.Hidden,
                                    enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
                                ),
                                containerColor = cafe.card,
                                tonalElevation = 0.dp,
                                sheetMaxWidth = 430.dp,
                            ) { CandidateAssistantPanel(state, model) }
                        }
                    }
                    ManagerTab.Requests -> RequestsOverview(state, model, expanded)
                    ManagerTab.Team -> StaffOverview(state, model, expanded)
                }
                state.bannerMessage?.let { message ->
                    Surface(
                        Modifier.align(Alignment.BottomCenter).padding(12.dp).clickable { model.dismissBanner() },
                        color = scheme.inverseSurface,
                        contentColor = scheme.inverseOnSurface,
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text(
                            message,
                            Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        )
                    }
                }
            }

            if (!expanded) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .dropShadow(
                            RectangleShape,
                            Shadow(24.dp, cafe.dockShadow, offset = DpOffset(0.dp, (-8).dp)),
                        ),
                    color = cafe.muted,
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                ) {
                    Column(Modifier.fillMaxWidth()) {
                        HorizontalDivider(color = cafe.border, thickness = 1.dp)
                        ManagerTabs(
                            selected = tabIndex,
                            onSelect = selectTab,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            dock = true,
                            pendingRequestsCount = pendingRequests,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScheduleActions(
    state: ManagerScheduleState,
    model: ManagerScheduleViewModel,
    showCount: Boolean,
    compact: Boolean = false,
    onReview: () -> Unit,
) {
    val cafe = LocalCafeColors.current
    val scheme = MaterialTheme.colorScheme
    if (showCount) {
        val submitted = state.submissions.size.persianDigits()
        val total = state.roster.size.persianDigits()
        Text(
            "${"$submitted/$total".isolated()} ثبت‌شده",
            color = cafe.mutedForeground,
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
        )
    }
    TextButton(
        onClick = model::clearUnlocked,
        enabled = !state.savingPublication,
        contentPadding = PaddingValues(horizontal = if (compact) 6.dp else 8.dp, vertical = 2.dp),
        modifier = Modifier.heightIn(min = 44.dp),
    ) {
        Text(
            "پاک‌سازی",
            maxLines = 1,
            softWrap = false,
            color = cafe.mutedForeground,
            style = MaterialTheme.typography.labelMedium,
        )
    }
    Button(
        onClick = model::openAutoSetup,
        enabled = !state.savingPublication,
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(horizontal = if (compact) 10.dp else 12.dp, vertical = 6.dp),
        modifier = Modifier.heightIn(min = 44.dp),
        colors = ButtonDefaults.buttonColors(containerColor = scheme.primary, contentColor = scheme.onPrimary),
    ) {
        Icon(CafeIcons.Bolt, null, Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text("چیدمان خودکار", maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelMedium)
    }
    val publishFill = if (state.published) scheme.primaryContainer else cafe.tile
    val publishBorder = if (state.published) scheme.primary.copy(alpha = 0.35f) else cafe.border
    val publishInk = if (state.published) scheme.onPrimaryContainer else scheme.onSurface
    Surface(
        onClick = onReview,
        shape = RoundedCornerShape(999.dp),
        color = publishFill,
        contentColor = publishInk,
        border = BorderStroke(1.dp, publishBorder),
        tonalElevation = 0.dp,
        modifier = Modifier.heightIn(min = 44.dp),
    ) {
        Row(
            Modifier.padding(horizontal = if (compact) 10.dp else 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (state.published) Icon(CafeIcons.CheckCircle, null, Modifier.size(15.dp), tint = scheme.primary)
            Text(
                if (state.published) "منتشر شده" else if (compact) "ثبت و انتشار" else "ثبت و انتشار برنامه",
                maxLines = 1,
                softWrap = false,
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}

@Composable
private fun CompactScheduleActionRow(
    state: ManagerScheduleState,
    model: ManagerScheduleViewModel,
    onReview: () -> Unit,
) {
    val cafe = LocalCafeColors.current
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Button(
            onClick = model::openAutoSetup,
            enabled = !state.savingPublication,
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            modifier = Modifier.heightIn(min = 44.dp),
            colors = ButtonDefaults.buttonColors(containerColor = scheme.primary, contentColor = scheme.onPrimary),
        ) {
            Icon(CafeIcons.Bolt, null, Modifier.size(16.dp))
            Spacer(Modifier.width(5.dp))
            Text("چیدمان خودکار", maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelMedium)
        }
        Spacer(Modifier.weight(1f))
        val publishFill = if (state.published) scheme.primaryContainer else cafe.tile
        val publishBorder = if (state.published) scheme.primary.copy(alpha = 0.35f) else cafe.border
        val publishInk = if (state.published) scheme.onPrimaryContainer else scheme.onSurface
        Surface(
            onClick = onReview,
            shape = RoundedCornerShape(999.dp),
            color = publishFill,
            contentColor = publishInk,
            border = BorderStroke(1.dp, publishBorder),
            tonalElevation = 0.dp,
            modifier = Modifier.heightIn(min = 44.dp),
        ) {
            Row(
                Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (state.published) Icon(CafeIcons.CheckCircle, null, Modifier.size(15.dp), tint = scheme.primary)
                Text(
                    if (state.published) "منتشر شده" else "ثبت و انتشار",
                    maxLines = 1,
                    softWrap = false,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
        TextButton(
            onClick = model::clearUnlocked,
            enabled = !state.savingPublication,
            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
            modifier = Modifier.heightIn(min = 44.dp),
        ) {
            Text(
                "پاک‌سازی",
                maxLines = 1,
                softWrap = false,
                color = cafe.mutedForeground,
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}

@Composable
private fun ManagerTabs(
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier,
    dock: Boolean = false,
    pendingRequestsCount: Int = 0,
    compact: Boolean = false,
) {
    val cafe = LocalCafeColors.current
    val scheme = MaterialTheme.colorScheme
    val track = if (dock) {
        modifier
    } else {
        modifier
            .clip(RoundedCornerShape(999.dp))
            .background(cafe.tile)
            .border(1.dp, cafe.border, RoundedCornerShape(999.dp))
            .padding(3.dp)
    }
    Row(track.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        ManagerTab.entries.forEachIndexed { index, tab ->
            val active = index == selected
            val bg = when {
                dock && active -> scheme.primaryContainer
                active -> scheme.primary
                else -> Color.Transparent
            }
            val iconInk = when {
                dock && active -> scheme.primary
                active -> scheme.onPrimary
                else -> cafe.mutedForeground
            }
            val textInk = when {
                dock && active -> scheme.onPrimaryContainer
                active -> scheme.onPrimary
                else -> cafe.mutedForeground
            }
            val badgeInk = scheme.onTertiary
            val shape = if (dock) RoundedCornerShape(12.dp) else RoundedCornerShape(999.dp)
            val item = Modifier
                .weight(1f)
                .heightIn(min = if (compact) 44.dp else 48.dp)
                .clip(shape)
                .background(bg)
                .selectable(active, role = Role.Tab) { onSelect(index) }
                .padding(vertical = if (dock) 7.dp else if (compact) 4.dp else 6.dp, horizontal = 4.dp)

            if (dock) {
                Column(item, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Box(contentAlignment = Alignment.TopEnd) {
                        Icon(tab.icon, null, Modifier.padding(horizontal = 8.dp).size(20.dp), tint = iconInk)
                        if (tab == ManagerTab.Requests && pendingRequestsCount > 0) {
                            Box(
                                Modifier
                                    .size(16.dp)
                                    .background(scheme.tertiary, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    pendingRequestsCount.persianDigits(),
                                    color = badgeInk,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum",
                                    ),
                                )
                            }
                        }
                    }
                    Text(
                        tab.label,
                        color = textInk,
                        maxLines = 1,
                        softWrap = false,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        ),
                    )
                }
            } else {
                Row(
                    item,
                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (!compact) Icon(tab.icon, null, Modifier.size(16.dp), tint = iconInk)
                    Text(
                        tab.label,
                        color = textInk,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        ),
                    )
                    if (tab == ManagerTab.Requests && pendingRequestsCount > 0) {
                        Box(
                            Modifier
                                .background(scheme.tertiary, CircleShape)
                                .padding(horizontal = 5.dp, vertical = 1.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                pendingRequestsCount.persianDigits(),
                                color = badgeInk,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum",
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactSchedule(
    state: ManagerScheduleState,
    model: ManagerScheduleViewModel,
    selected: Int,
    onSelect: (Int) -> Unit,
    onReview: () -> Unit,
) {
    val week = state.week
    val scheme = MaterialTheme.colorScheme
    val cafe = LocalCafeColors.current
    val day = scheduleDays[selected]
    val labels = listOf("شن", "یک", "دو", "سه", "چهار", "پنج", "جمع")

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        val controlShape = RoundedCornerShape(16.dp)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = controlShape,
            color = cafe.card,
            contentColor = scheme.onSurface,
            border = BorderStroke(1.dp, cafe.border),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CompactScheduleActionRow(state, model, onReview)

                Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    scheduleDays.forEachIndexed { i, date ->
                        val active = selected == i
                        val isHolidayOrFriday = date in state.holidays || date == WeekendDay.Friday
                        val hasVacancies = state.schedule.days.getValue(date).unassignedCount > 0
                        val fill = when {
                            active -> scheme.primary
                            isHolidayOrFriday -> cafe.warning
                            else -> cafe.tile
                        }
                        val borderColor = when {
                            active -> scheme.primary
                            isHolidayOrFriday -> cafe.warningAccent
                            else -> cafe.border
                        }
                        val ink = when {
                            active -> scheme.onPrimary
                            isHolidayOrFriday -> cafe.warningForeground
                            else -> scheme.onSurface
                        }
                        val dotColor = when {
                            active && hasVacancies -> cafe.warningAccent
                            active -> scheme.onPrimary
                            hasVacancies -> scheme.tertiary
                            else -> scheme.primary
                        }
                        val dayShape = RoundedCornerShape(12.dp)
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = dayShape,
                            color = fill,
                            contentColor = ink,
                            border = BorderStroke(1.dp, borderColor),
                            tonalElevation = 0.dp,
                        ) {
                            Column(
                                Modifier
                                    .heightIn(min = 48.dp)
                                    .semantics { contentDescription = date.label }
                                    .selectable(active, role = Role.Tab) { onSelect(i) }
                                    .padding(vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    labels[i],
                                    color = ink.copy(alpha = if (active) 0.92f else 0.78f),
                                    style = MaterialTheme.typography.labelSmall,
                                )
                                Text(
                                    week.dates.getValue(date).day.persianDigits(),
                                    color = ink,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum",
                                    ),
                                )
                                Box(Modifier.size(6.dp).background(dotColor, CircleShape))
                            }
                        }
                    }
                }

                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CafePillSwitch(
                        label = "تعطیل رسمی",
                        checked = day in state.holidays,
                        enabled = true,
                        onChange = { model.toggleHoliday(day) },
                        warning = day in state.holidays,
                    )
                    if (day != WeekendDay.Friday && day !in state.holidays) {
                        CafePillSwitch(
                            label = "سالن ۲",
                            checked = day in state.extraSalonDays,
                            enabled = true,
                            onChange = { model.toggleExtraSalon(day) },
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    val dayVacancies = state.schedule.days.getValue(day).unassignedCount
                    Text(
                        if (dayVacancies == 0) "${day.label} · تکمیل ✓" else "${day.label} · ${dayVacancies.persianDigits()} خالی",
                        color = if (dayVacancies == 0) scheme.primary else scheme.tertiary,
                        maxLines = 1,
                        softWrap = false,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                        ),
                    )
                }
            }
        }

        val rosterById = remember(state.roster) { state.roster.associateBy { it.id } }
        val shiftGroups = remember(state.schedule, day) {
            state.schedule.days.getValue(day).assignments.groupBy { it.slot.station.shift }
        }
        val diagnostics = remember(state.schedule, state.roster, day) {
            mapOf(
                Shift.Morning to state.diagnostic(day, Shift.Morning),
                Shift.Night to state.diagnostic(day, Shift.Night),
            )
        }

        shiftGroups.forEach { (shift, entries) ->
            ShiftBlockCard(
                shift = shift,
                entries = entries,
                diagnostic = diagnostics[shift],
                rosterById = rosterById,
                onSelectSlot = { slotId -> model.selectSlot(day, slotId) },
            )
        }
    }
}

private data class ShiftHeaderMeta(val icon: ImageVector, val title: String, val time: String)

@Composable
private fun ShiftBlockCard(
    shift: Shift,
    entries: List<SlotAssignment>,
    diagnostic: org.example.project.domain.scheduling.ShiftBlockDiagnostic?,
    rosterById: Map<String, BranchStaffProfile>,
    onSelectSlot: (String) -> Unit,
) {
    val cafe = LocalCafeColors.current
    val scheme = MaterialTheme.colorScheme
    val meta = when (shift) {
        Shift.Morning -> ShiftHeaderMeta(CafeIcons.Sunrise, "شیفت صبح", "۶:۳۰ تا ۱۵:۰۰".isolated())
        Shift.Mid -> ShiftHeaderMeta(CafeIcons.Sun, "شیفت میانی", (if (entries.size > 1) "۸:۰۰ تا ۲۲:۰۰" else "۱۰:۰۰ تا ۱۸:۰۰").isolated())
        Shift.Night -> ShiftHeaderMeta(CafeIcons.Moon, "شیفت شب", "۱۵:۰۰ تا ۰۰:۰۰".isolated())
        Shift.Open -> ShiftHeaderMeta(CafeIcons.CheckCircle, "شیفت آزاد", "همه")
    }
    val shiftIcon = meta.icon
    val shiftTitle = meta.title
    val shiftTime = meta.time
    val cardShape = RoundedCornerShape(16.dp)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = cardShape,
        color = cafe.card,
        contentColor = scheme.onSurface,
        border = BorderStroke(1.dp, cafe.border),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(cafe.tile)
                        .border(1.dp, cafe.border, RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(shiftIcon, null, Modifier.size(18.dp), tint = scheme.primary)
                }
                Column(Modifier.weight(1f)) {
                    Text(shiftTitle, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "$shiftTime · ${entries.size.persianDigits()} نفر",
                        color = cafe.mutedForeground,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    )
                }
                if (diagnostic != null) {
                    StrengthBadge(diagnostic)
                }
            }

            entries.forEach { entry ->
                CompactStationRow(
                    slot = entry.slot,
                    locked = entry.locked,
                    person = entry.staffId?.let { rosterById[it] },
                    onClick = { onSelectSlot(entry.slot.id) },
                )
            }
        }
    }
}

@Composable
private fun CompactStationRow(
    slot: StationSlot,
    locked: Boolean,
    person: BranchStaffProfile?,
    onClick: () -> Unit,
) {
    val cafe = LocalCafeColors.current
    val scheme = MaterialTheme.colorScheme
    val rowShape = RoundedCornerShape(12.dp)
    if (person != null) {
        Surface(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
            shape = rowShape,
            color = cafe.tile,
            contentColor = scheme.onSurface,
            border = BorderStroke(1.dp, cafe.border),
            tonalElevation = 0.dp,
        ) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 44.dp).padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StationRolePill(slot)
                Text(
                    person.displayName,
                    Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelMedium,
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = cafe.card,
                    border = BorderStroke(1.dp, cafe.border),
                    tonalElevation = 0.dp,
                ) {
                    Text(
                        "${person.starRating.persianDigits()}★",
                        Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        color = scheme.onSurface,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    )
                }
                if (locked) {
                    Icon(CafeIcons.Lock, "قفل شده", Modifier.size(15.dp), tint = scheme.primary)
                }
            }
        }
    } else {
        val dashColor = scheme.tertiary
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp)
                .clip(rowShape)
                .background(scheme.tertiaryContainer)
                .drawWithCache {
                    val dash = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))
                    val stroke = Stroke(1.dp.toPx(), pathEffect = dash)
                    val radius = CornerRadius(12.dp.toPx())
                    onDrawBehind {
                        drawRoundRect(dashColor, cornerRadius = radius, style = stroke)
                    }
                }
                .clickable(onClick = onClick)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StationRolePill(slot)
            Text(
                "انتخاب پرسنل...",
                Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = scheme.onTertiaryContainer,
                style = MaterialTheme.typography.bodyMedium,
            )
            Box(
                Modifier
                    .size(24.dp)
                    .background(cafe.muted, CircleShape)
                    .border(1.dp, scheme.tertiary, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "؟",
                    color = scheme.tertiary,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                )
            }
        }
    }
}

@Composable
internal fun SummaryCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    val cafe = LocalCafeColors.current
    val shape = RoundedCornerShape(16.dp)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = cafe.card,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, cafe.border),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"))
            content()
        }
    }
}

@Preview(name = "Manager Dashboard · Light", widthDp = 412, heightDp = 760)
@Composable
private fun ManagerDashboardLightPreview() {
    CafeTheme(darkTheme = false) {
        ManagerDashboardScreen(
            user = DemoAuthRepository.DemoManagerUser,
            darkTheme = false,
            onThemeToggle = {},
            onLogout = {},
        )
    }
}
