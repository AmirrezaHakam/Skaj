package org.example.project.ui.manager

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import org.example.project.domain.*
import org.example.project.domain.scheduling.stationLabel
import org.example.project.ui.components.CafeIconAction
import org.example.project.ui.components.CafeIcons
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
    LaunchedEffect(state.bannerMessage) {
        if (state.bannerMessage != null) {
            delay(3000)
            model.dismissBanner()
        }
    }
    var tabIndex by rememberSaveable(user.id) { mutableStateOf(0) }
    var selectedDay by rememberSaveable { mutableStateOf(0) }
    var matrix by rememberSaveable { mutableStateOf(false) }
    var reviewing by rememberSaveable { mutableStateOf(false) }
    if (reviewing) {
        SchedulePublishDialog(state, onClose = { reviewing = false }, onPublish = {
            model.publishSchedule()
            reviewing = false
        }, onUnpublish = {
            model.unpublishSchedule()
            reviewing = false
        })
    }
    val tab = ManagerTab.entries[tabIndex]
    val selectTab: (Int) -> Unit = { model.clearSelection(); tabIndex = it }
    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val expanded = maxWidth >= 680.dp
        val wide = maxWidth >= 1200.dp
        val shell = if (expanded) Modifier else Modifier.widthIn(max = 430.dp)
        Column(shell.fillMaxSize()) {
            Column(Modifier.fillMaxWidth().background(cafe.muted).padding(horizontal = 16.dp, vertical = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(if (expanded) "اسکج · پنل مدیریت" else "پنل مدیریت · ${tab.label}",
                            style = MaterialTheme.typography.headlineMedium)
                        Text(week.rangeLabel, style = MaterialTheme.typography.labelMedium)
                    }
                    if (wide) ManagerTabs(tabIndex, selectTab, Modifier.width(378.dp))
                    if (expanded && tab == ManagerTab.Schedule) {
                        ScheduleActions(state, model, showCount = this@BoxWithConstraints.maxWidth >= 820.dp) { reviewing = true }
                    }
                    if (!expanded && tab == ManagerTab.Schedule) {
                        CafeIconAction(
                            icon = if (matrix) CafeIcons.DayList else CafeIcons.Matrix,
                            label = if (matrix) "نمای روزانه" else "نمای جدول هفتگی",
                            fill = if (matrix) scheme.primary else cafe.tile,
                            ink = if (matrix) scheme.onPrimary else scheme.onSurface,
                            onClick = { matrix = !matrix },
                            modifier = Modifier.size(40.dp),
                            borderColor = cafe.tileBorder,
                        )
                    }
                    CafeIconAction(
                        icon = if (darkTheme) CafeIcons.Sun else CafeIcons.Moon,
                        label = if (darkTheme) "حالت روشن" else "حالت تیره",
                        fill = cafe.tile,
                        ink = scheme.onSurface,
                        onClick = onThemeToggle,
                        modifier = Modifier.size(40.dp),
                        borderColor = cafe.tileBorder,
                    )
                    CafeIconAction(
                        icon = CafeIcons.Logout,
                        label = "خروج از حساب",
                        fill = cafe.tile,
                        ink = scheme.onSurface,
                        onClick = onLogout,
                        modifier = Modifier.size(40.dp),
                        borderColor = cafe.tileBorder,
                    )
                }
                if (expanded && !wide) ManagerTabs(tabIndex, selectTab, Modifier.fillMaxWidth().padding(top = 6.dp))
                if (!expanded && tab == ManagerTab.Schedule) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically) {
                        ScheduleActions(state, model, showCount = false, compact = true) { reviewing = true }
                    }
                }
            }
            HorizontalDivider(color = cafe.border)
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (tab) {
                    ManagerTab.Schedule -> if (expanded) {
                        BranchMatrixGrid(state, model)
                    } else {
                        if (matrix) BranchMatrixGrid(state, model, compact = true)
                        else CompactSchedule(state, model, selectedDay) { selectedDay = it }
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
                    ManagerTab.Requests -> StaffOverview(state, model, expanded, showRules = false)
                    ManagerTab.Team -> StaffOverview(state, model, expanded, showRules = true)
                }
                state.bannerMessage?.let { message ->
                    Surface(Modifier.align(Alignment.BottomCenter).padding(8.dp).clickable { model.dismissBanner() },
                        color = scheme.inverseSurface, contentColor = scheme.inverseOnSurface, shape = RoundedCornerShape(14.dp)) {
                        Text(message, Modifier.padding(10.dp), style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            if (!expanded) {
                Column(Modifier.shadow(6.dp, ambientColor = cafe.dockShadow, spotColor = cafe.dockShadow)
                    .background(cafe.muted)) {
                    HorizontalDivider(color = cafe.border, thickness = 1.dp)
                    ManagerTabs(tabIndex, selectTab, Modifier.padding(horizontal = 16.dp, vertical = 8.dp), dock = true)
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
    if (showCount) {
        val submitted = state.submissions.size.persianDigits()
        val total = state.roster.size.persianDigits()
        Text("\u200E$submitted/$total ثبت‌شده", style = MaterialTheme.typography.labelMedium)
    }
    val padding = PaddingValues(horizontal = if (compact) 6.dp else 10.dp)
    TextButton(onClick = model::clearUnlocked, contentPadding = PaddingValues(4.dp)) {
        Text("پاک‌سازی", style = MaterialTheme.typography.labelMedium)
    }
    OutlinedButton(onClick = model::autoGenerate, contentPadding = padding, shape = RoundedCornerShape(14.dp)) {
        if (!compact) Icon(CafeIcons.Bolt, null, Modifier.size(18.dp))
        Text("چیدمان خودکار", style = MaterialTheme.typography.labelMedium)
    }
    Button(onClick = onReview, contentPadding = padding, shape = RoundedCornerShape(14.dp)) {
        if (state.published) Icon(CafeIcons.CheckCircle, null, Modifier.size(16.dp))
        Text(if (state.published) "منتشر شده" else "ثبت و انتشار برنامه", style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun ManagerTabs(selected: Int, onSelect: (Int) -> Unit, modifier: Modifier, dock: Boolean = false) {
    val cafe = LocalCafeColors.current
    val scheme = MaterialTheme.colorScheme
    val track = if (dock) modifier else modifier.clip(RoundedCornerShape(50)).background(cafe.card).padding(4.dp)
    Row(track.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        ManagerTab.entries.forEachIndexed { index, tab ->
            val active = index == selected
            val ink = if (active) scheme.onPrimary else scheme.onSurfaceVariant
            val item = Modifier.weight(1f).clip(if (dock) RoundedCornerShape(14.dp) else RoundedCornerShape(50))
                .then(if (active) Modifier.background(scheme.primary) else Modifier)
                .selectable(active, role = Role.Tab) { onSelect(index) }.padding(vertical = 7.dp)
            if (dock) {
                Column(item, horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(tab.icon, null, Modifier.size(21.dp), tint = ink)
                    Text(tab.label, color = ink, style = MaterialTheme.typography.labelMedium)
                }
            } else {
                Row(item, horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically) {
                    Icon(tab.icon, null, Modifier.size(17.dp), tint = ink)
                    Text(tab.label, color = ink, style = MaterialTheme.typography.labelMedium)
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
) {
    val week = state.week
    val scheme = MaterialTheme.colorScheme
    val day = scheduleDays[selected]
    val labels = listOf("شن", "یک", "دو", "سه", "چها", "پنج", "جمع")
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            scheduleDays.forEachIndexed { i, date ->
                val active = selected == i
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    color = if (active) scheme.primary else scheme.surfaceVariant,
                    border = BorderStroke(1.dp, if (active) scheme.primary else scheme.outlineVariant),
                    tonalElevation = 0.dp,
                ) {
                    Column(Modifier.semantics { contentDescription = date.label }
                        .selectable(active, role = Role.Tab) { onSelect(i) }.padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(labels[i], style = MaterialTheme.typography.labelSmall)
                        Text(week.dates.getValue(date).day.persianDigits(), style = MaterialTheme.typography.titleSmall)
                    }
                }
            }
        }
        DayOptions(state, model, day)
        state.schedule.days.getValue(day).assignments.groupBy { it.slot.station.shift }.forEach { (shift, entries) ->
            SummaryCard("شیفت ${shift.label} · ${entries.size.persianDigits()} نفر") {
                if (shift != Shift.Mid) StrengthBadge(state.diagnostic(day, shift))
                entries.forEach { entry ->
                    val slot = entry.slot
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(stationColor(slot.station))
                        .clickable { model.selectSlot(day, slot.id) }.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(slot.stationLabel(), style = MaterialTheme.typography.labelMedium)
                            Text("\u200E${slot.timeLabel}", style = MaterialTheme.typography.labelSmall)
                        }
                        AssignmentLabel(state.roster.find { it.id == entry.staffId }, entry.locked)
                    }
                }
            }
        }
    }
}

@Composable
internal fun DayOptions(state: ManagerScheduleState, model: ManagerScheduleViewModel, day: ScheduleDay) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        DayOption("تعطیل", day in state.holidays) { model.toggleHoliday(day) }
        if (day is Weekday && day !in state.holidays) {
            DayOption("سالن ۲", day in state.extraSalonDays) { model.toggleExtraSalon(day) }
        }
    }
}

@Composable
private fun DayOption(label: String, checked: Boolean, toggle: () -> Unit) {
    Row(Modifier.toggleable(checked, role = Role.Switch) { toggle() }.padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked, onCheckedChange = null, modifier = Modifier.size(20.dp))
        Text(label, Modifier.padding(start = 3.dp), style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
internal fun SummaryCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    val cafe = LocalCafeColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = cafe.card,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, cafe.border),
        tonalElevation = 0.dp,
        shadowElevation = 2.dp,
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
