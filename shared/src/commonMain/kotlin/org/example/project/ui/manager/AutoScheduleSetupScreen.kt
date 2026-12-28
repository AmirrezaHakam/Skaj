package org.example.project.ui.manager

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.example.project.domain.*
import org.example.project.domain.scheduling.*
import org.example.project.ui.components.CafePillSwitch
import org.example.project.ui.components.isolated
import org.example.project.ui.theme.LocalCafeColors

internal fun ManagerScheduleState.setupOptions(
    person: BranchStaffProfile,
    day: ScheduleDay,
    reserved: Map<SlotRef, String>,
): List<StationSlot> {
    val worked = reserved.filterValues { it == person.id }.keys.associate {
        it.day to assignment(it.day, it.slotId).slot.station.shift
    }
    val draft = submissions[person.id]
    if (worked.size >= person.target(draft)) return emptyList()
    return schedule.days.getValue(day).assignments.map { it.slot }.filter { slot ->
        SlotRef(day, slot.id) !in reserved &&
            person.conflict(draft, day, slot.station, schedule.continuity) { worked[it] } == null
    }
}

// Opening setup starts a fresh draft. Other callers can still inherit the week's hall settings.
internal fun initialAutoSetupConfig() = AutoScheduleConfig(secondHallDays = emptySet())

@Composable
internal fun AutoScheduleSetupScreen(
    state: ManagerScheduleState,
    onCancel: () -> Unit,
    onGenerate: (AutoScheduleConfig) -> Unit,
    modifier: Modifier = Modifier,
) {
    val leaders = remember(state.roster) { state.roster.filter { it.role.hasFixedFourShiftCap } }
    var config by remember(state.week, state.schedule, state.roster) {
        mutableStateOf(initialAutoSetupConfig())
    }
    var hallEnabled by remember(state.week, state.schedule, state.roster) { mutableStateOf(false) }
    val days = config.secondHallDays.orEmpty()
    val preview = remember(state, days) { state.previewSecondHall(days) }
    val locks = remember(preview) { preview.setupLocks() }
    val reserved = remember(locks, config.leadershipPreAssignments) {
        buildMap {
            putAll(locks)
            config.leadershipPreAssignments.forEach { (id, slots) -> slots.forEach { put(it, id) } }
        }
    }
    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val wide = maxWidth >= 680.dp
        Column(Modifier.widthIn(max = if (wide) 960.dp else 430.dp).fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("تنظیمات چیدمان خودکار", style = MaterialTheme.typography.headlineSmall)
                Text(state.week.rangeLabel, style = MaterialTheme.typography.titleMedium)
                Text("حضور مدیر و دستیار مدیر", style = MaterialTheme.typography.titleMedium)
                val cafe = LocalCafeColors.current
                Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = cafe.muted) {
                    Column(Modifier.padding(horizontal = 12.dp)) {
                        if (leaders.isEmpty()) Text("مدیر یا دستیار مدیر در فهرست این هفته نیست.",
                            Modifier.padding(vertical = 12.dp))
                        leaders.forEachIndexed { index, leader ->
                            if (index > 0) HorizontalDivider(color = cafe.border)
                            key(leader.id) {
                                val id = leader.id
                                LeaderSetup(preview, leader, config.modeFor(id), reserved, locks.keys,
                                    onMode = { mode ->
                                        config = config.copy(
                                            leadershipModes = config.leadershipModes + (id to mode),
                                            leadershipPreAssignments = config.leadershipPreAssignments - id,
                                        )
                                    },
                                    onPick = { day, slot ->
                                        val picks = config.leadershipPreAssignments[id].orEmpty()
                                            .filterNot { it.day == day }.toMutableSet()
                                        if (slot != null) picks.add(SlotRef(day, slot.id))
                                        config = config.copy(leadershipPreAssignments =
                                            config.leadershipPreAssignments + (id to picks))
                                    })
                            }
                        }
                    }
                }
                Text("قفل‌های معتبر حفظ می‌شوند و جزو سقف ۴ شیفت هستند. شیفت‌های بدون قفل دوباره چیده می‌شوند.",
                    style = MaterialTheme.typography.bodySmall, color = cafe.mutedForeground)
                SecondHallCard(state.week, hallEnabled, days, onToggle = { enabled ->
                    hallEnabled = enabled
                    if (!enabled) config = config.copy(secondHallDays = emptySet())
                }) { day ->
                    config = config.copy(secondHallDays = if (day in days) days - day else days + day)
                }
            }
            val total = remember(preview) { preview.schedule.days.values.sumOf { it.assignments.size } }
            Text("ظرفیت هفته · ${total.persianDigits()} جایگاه", style = MaterialTheme.typography.titleSmall)
            val released = state.lockCount() - locks.size
            if (released > 0) Text("با اجرای چیدمان، ${released.persianDigits()} قفل ناسازگار باز می‌شود.",
                color = LocalCafeColors.current.warningForeground, style = MaterialTheme.typography.labelMedium)
            var generating by remember { mutableStateOf(false) }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onCancel, enabled = !generating, modifier = Modifier.heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp)) { Text("انصراف") }
                Button(
                    onClick = {
                        if (generating) return@Button
                        generating = true
                        onGenerate(config)
                    },
                    enabled = !generating && (!hallEnabled || days.isNotEmpty()),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                ) { Text("اجرای چیدمان خودکار") }
            }
        }
    }
}

@Composable
private fun LeaderSetup(
    state: ManagerScheduleState,
    leader: BranchStaffProfile,
    mode: LeadershipScheduleMode,
    reserved: Map<SlotRef, String>,
    locked: Set<SlotRef>,
    onMode: (LeadershipScheduleMode) -> Unit,
    onPick: (ScheduleDay, StationSlot?) -> Unit,
) {
    val cafe = LocalCafeColors.current
    val scheme = MaterialTheme.colorScheme
    val mine = reserved.filterValues { it == leader.id }.keys
    val manual = mode == LeadershipScheduleMode.ManualPreAssign
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(leader.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                val count = if (manual || mine.isNotEmpty()) " • ${"${mine.size.persianDigits()}/۴".isolated()}" else ""
                Text(leader.role.label + count, color = cafe.mutedForeground,
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"))
            }
            Box {
                var open by remember { mutableStateOf(false) }
                Surface(onClick = { open = true }, shape = RoundedCornerShape(12.dp),
                    color = if (mode == LeadershipScheduleMode.Exclude) cafe.tile else scheme.primaryContainer,
                    border = BorderStroke(1.dp, if (mode == LeadershipScheduleMode.Exclude) cafe.tileBorder else scheme.primary)) {
                    Box(Modifier.heightIn(min = 44.dp).padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                        Text(when (mode) {
                            LeadershipScheduleMode.Exclude -> "انتخاب دستی ▾"
                            LeadershipScheduleMode.ManualPreAssign -> "شیفت‌های ثابت ▾"
                            LeadershipScheduleMode.AutoInclude -> "چیدمان خودکار ▾"
                        }, style = MaterialTheme.typography.labelMedium)
                    }
                }
                DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                    for (choice in LeadershipScheduleMode.entries) {
                        val active = choice == mode
                        DropdownMenuItem(
                            text = {
                                Text(when (choice) {
                                    LeadershipScheduleMode.Exclude -> "انتخاب دستی پس از چیدمان"
                                    LeadershipScheduleMode.ManualPreAssign -> "فقط شیفت‌های تعیین‌شده"
                                    LeadershipScheduleMode.AutoInclude -> "چیدمان خودکار تا ۴ شیفت"
                                }, style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal)
                            },
                            trailingIcon = { if (active) Text("✓", color = scheme.primary) },
                            onClick = {
                                open = false
                                if (!active) onMode(choice)
                            },
                        )
                    }
                }
            }
        }
        if (manual) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (day in scheduleDays) key(day) {
                    val picked = mine.firstOrNull { it.day == day }
                    val current = picked?.let { state.assignment(day, it.slotId).slot }
                    if (picked != null && picked in locked) {
                        Box(Modifier.heightIn(min = 44.dp), contentAlignment = Alignment.CenterStart) {
                            Text("${day.label} · ${requireNotNull(current).setupLabel()} · قفل",
                                style = MaterialTheme.typography.bodySmall, color = cafe.mutedForeground)
                        }
                    } else {
                        val options = state.setupOptions(leader, day, if (picked == null) reserved else reserved - picked)
                        var expanded by remember { mutableStateOf(false) }
                        Box {
                            OutlinedButton(onClick = { expanded = true }, enabled = options.isNotEmpty() || picked != null,
                                modifier = Modifier.heightIn(min = 44.dp), shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp)) {
                                val label = when {
                                    current != null -> "${day.label} · ${current.setupLabel()} ▾"
                                    options.isEmpty() -> day.label
                                    else -> "${day.label} ▾"
                                }
                                Text(label, style = MaterialTheme.typography.labelMedium)
                            }
                            DropdownMenu(expanded, onDismissRequest = { expanded = false }) {
                                if (picked != null) DropdownMenuItem(text = { Text("حذف انتخاب") },
                                    onClick = { onPick(day, null); expanded = false })
                                for (slot in options) DropdownMenuItem(text = { Text(slot.setupLabel()) },
                                    onClick = { onPick(day, slot); expanded = false })
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun StationSlot.setupLabel(): String {
    val number = if (station == StationType.OpenBar || station == StationType.CloseBar ||
        station == StationType.Middle) " ${index.persianDigits()}" else ""
    return "${station.label}$number · ${timeLabel.isolated()}"
}

private fun ManagerScheduleState.setupLocks() = buildMap {
    for ((day, entries) in validLocks().first) {
        for ((slot, id) in entries) put(SlotRef(day, slot), id)
    }
}

@Composable
private fun SecondHallCard(
    week: SchedulingWeek,
    enabled: Boolean,
    selectedDays: Set<ScheduleDay>,
    onToggle: (Boolean) -> Unit,
    onDay: (ScheduleDay) -> Unit,
) {
    val cafe = LocalCafeColors.current
    val scheme = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = cafe.muted) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("نیاز به سالن دوم دارید؟", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                CafePillSwitch(if (enabled) "بله" else "خیر", enabled, enabled = true, onChange = onToggle)
            }
            if (enabled) {
                Text("کدام روز(ها)؟", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (day in scheduleDays) {
                        val selected = day in selectedDays
                        Surface(selected = selected, onClick = { onDay(day) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) scheme.primaryContainer else cafe.tile,
                            border = BorderStroke(1.dp, if (selected) scheme.primary else cafe.tileBorder)) {
                            Row(Modifier.heightIn(min = 44.dp).padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Text("${day.label} ${week.dates.getValue(day).label}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"))
                                if (selected) Text(" ✓", color = scheme.primary)
                            }
                        }
                    }
                }
            }
        }
    }
}
