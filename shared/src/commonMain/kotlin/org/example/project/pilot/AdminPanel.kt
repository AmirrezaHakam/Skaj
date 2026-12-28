package org.example.project.pilot

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import kotlin.uuid.Uuid
import kotlinx.coroutines.*
import kotlinx.serialization.json.*
import org.example.project.domain.*
import org.example.project.domain.scheduling.*
import org.example.project.ui.components.CafeEmptyStateCard
import org.example.project.ui.components.CafeIcons
import org.example.project.ui.components.CafeInlineErrorBanner
import org.example.project.ui.components.CafeSearchField
import org.example.project.ui.manager.WorkbookButton
import org.example.project.ui.theme.LocalCafeColors

@Composable
internal fun AdminPanel(
    client: BranchClient, data: BranchData, loading: Boolean,
    refresh: (String?) -> Unit, logout: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val live = data.active
    val manager = client.member.role == "manager"
    var edit by remember { mutableStateOf<Person?>(null) }
    var form by remember { mutableStateOf(false) }
    var secret by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var messageIsError by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val enabled = !busy && !loading
    var preview by remember(data) { mutableStateOf<BranchWeekSchedule?>(null) }
    var confirmedEmpty by remember(data) { mutableStateOf(false) }
    var confirmClone by remember(data) { mutableStateOf(false) }
    var confirmArchive by remember(data) { mutableStateOf(false) }
    var scheduleTab by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    fun runAction(action: suspend () -> Unit) {
        if (!enabled) return
        busy = true
        message = null
        messageIsError = false
        scope.launch {
            try {
                action()
            } catch (failure: Exception) {
                currentCoroutineContext().ensureActive()
                if ((failure as? ApiFailure)?.status == 401) logout()
                else {
                    messageIsError = true
                    message = when {
                        failure is OffDayQuotaExceeded ->
                            "${failure.staffName} · تعداد روزهای استراحت درخواست از سهمیه بیشتر است."
                        failure is IllegalArgumentException -> "قفل‌ها و پیش‌انتخاب‌ها را با شیفت جمعهٔ قبل و درخواست‌ها تطبیق دهید."
                        (failure as? ApiFailure)?.status == 409 -> "برنامه یا درخواست‌ها تغییر کرده‌اند. به‌روزرسانی و دوباره چیدمان کنید."
                        else -> failure.messageFa()
                    }
                }
            } finally {
                busy = false
            }
        }
    }

    if (manager && live != null && (confirmClone || confirmArchive)) {
        val clone = confirmClone
        val next = live.week.shiftedByWeeks(1, client.now())
        fun dismiss() {
            confirmClone = false
            confirmArchive = false
        }
        AlertDialog(
            onDismissRequest = ::dismiss,
            title = { Text(if (clone) "ساخت هفتهٔ جدید از هفتهٔ قبل" else "بایگانی هفته") },
            text = {
                Text(if (clone) "${next.rangeLabel} · ${next.statusLabel}\nقوانین و تنظیمات ثابت منتقل می‌شوند. درخواست‌ها، تعطیلی‌ها و شیفت‌ها خالی خواهند بود."
                    else "${live.week.rangeLabel} · پس از بایگانی فقط مشاهده و دریافت خروجی ممکن است.")
            },
            confirmButton = {
                TextButton(enabled = enabled, onClick = {
                    dismiss()
                    runAction {
                        if (clone) refresh(client.cloneWeek(live)) else {
                            client.archive(live)
                            refresh(live.id)
                        }
                    }
                }) { Text(if (clone) "ساخت هفته" else "بایگانی") }
            },
            dismissButton = { TextButton(onClick = ::dismiss) { Text("انصراف") } },
        )
    }

    secret?.let { password ->
        val clipboard = LocalClipboardManager.current
        var copied by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = {},
            title = { Text("رمز عبور اولیه") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("این رمز فقط یک بار نمایش داده می‌شود. آن را خصوصی به همکار تحویل دهید.")
                    SelectionContainer { Text(password, style = MaterialTheme.typography.titleMedium) }
                }
            },
            confirmButton = { TextButton(onClick = { secret = null }) { Text("بستن") } },
            dismissButton = {
                TextButton(onClick = { clipboard.setText(AnnotatedString(password)); copied = true }) {
                    Text(if (copied) "کپی شد" else "کپی رمز")
                }
            },
        )
    }

    if (form) {
        StaffEditor(edit, manager, enabled, message, data::defaultOffDays, { form = false; message = null }) {
                profile, code, offDaysOverride, request ->
            val original = edit
            runAction {
                if (original == null) {
                    val response = client.api.create(profile.staffPayload(offDaysOverride, code), request)
                    secret = response["temporary_password"]?.jsonPrimitive?.contentOrNull
                    message = if (secret == null) "حساب قبلاً ساخته شده است. برای دریافت رمز با مدیر سامانه تماس بگیرید." else null
                } else {
                    client.update(original, profile, offDaysOverride)
                    message = "تغییرات ذخیره شد."
                }
                form = false
                refresh(live?.id)
            }
        }
        return
    }

    val submittedCount = remember(data.roster, data.submissions) {
        data.roster.count { it.profile.id in data.submissions }
    }
    val filteredRoster = remember(data.roster, searchQuery) {
        val needle = searchQuery.normalizePersianForSearch()
        if (needle.isEmpty()) data.roster
        else data.roster.filter { person ->
            person.profile.displayName.normalizePersianForSearch().contains(needle) ||
                person.profile.role.label.normalizePersianForSearch().contains(needle) ||
                person.code?.normalizePersianForSearch()?.contains(needle) == true ||
                "${person.profile.starRating} ستاره".normalizePersianForSearch().contains(needle)
        }
    }
    val proposal = preview
    val activeSchedule = remember(data, proposal, scheduleTab) {
        if (scheduleTab && live != null) proposal ?: data.review() else null
    }
    val activeWorkbook = remember(data, activeSchedule, proposal != null) {
        activeSchedule?.let { data.workbook(it, proposal != null) }
    }
    val activeStaffById = remember(activeWorkbook) {
        activeWorkbook?.roster?.associateBy { it.id }.orEmpty()
    }
    val activeConflicts = remember(activeSchedule, activeWorkbook) {
        if (activeSchedule != null && activeWorkbook != null) {
            activeSchedule.hardConflicts(activeWorkbook.roster, activeWorkbook.submissions)
        } else {
            emptyList()
        }
    }
    val hasAnyAssignments = remember(activeSchedule) {
        activeSchedule != null && scheduleDays.any { activeSchedule.days.getValue(it).assignments.isNotEmpty() }
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item(key = "header") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(client.member.user.displayName, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                TextButton(onClick = { refresh(live?.id) }, enabled = enabled) { Text("به‌روزرسانی") }
                TextButton(onClick = logout, enabled = !busy) { Text("خروج") }
            }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            message?.let { notice ->
                if (messageIsError) {
                    CafeInlineErrorBanner(
                        message = notice,
                        modifier = Modifier.padding(top = 8.dp),
                        retryLabel = "به‌روزرسانی",
                        onRetry = {
                            message = null
                            messageIsError = false
                            refresh(live?.id)
                        },
                        onDismiss = {
                            message = null
                            messageIsError = false
                        },
                        retryEnabled = enabled,
                    )
                } else {
                    Text(notice, Modifier.padding(vertical = 8.dp))
                }
            }
        }
        item(key = "week_panel") {
            Panel {
                Text(live?.week?.rangeLabel ?: "هفتهٔ فعالی وجود ندارد", style = MaterialTheme.typography.titleMedium)
                live?.let { Text(it.week.statusLabel, style = MaterialTheme.typography.bodyMedium) }
                if (data.weeks.size > 1) {
                    var expanded by remember { mutableStateOf(false) }
                    Box {
                        TextButton(onClick = { expanded = true }, enabled = enabled) { Text("انتخاب هفته") }
                        DropdownMenu(expanded, { expanded = false }) {
                            data.weeks.forEach { option ->
                                DropdownMenuItem(text = { Text(option.week.rangeLabel + if (option.archived) " · بایگانی" else "") }, onClick = {
                                    expanded = false
                                    refresh(option.id)
                                })
                            }
                        }
                    }
                }
                val next = schedulingWeek(client.now())
                if (manager && data.weeks.none { it.week.startsAtMillis == next.startsAtMillis }) {
                    Action("ایجاد هفتهٔ ${next.rangeLabel}", enabled) {
                        runAction { refresh(client.createWeek(data.roster.map { it.profile })) }
                    }
                }
                if (manager && live != null && preview == null) {
                    val following = live.week.shiftedByWeeks(1, client.now())
                    if (data.weeks.none { it.week.startsAtMillis == following.startsAtMillis }) {
                        TextButton(onClick = { confirmClone = true }, enabled = enabled) {
                            Text("ساخت هفتهٔ جدید از هفتهٔ قبل")
                        }
                    }
                    if (live.isPublished && !live.archived && following.startsAtMillis <= client.now()) {
                        TextButton(onClick = { confirmArchive = true }, enabled = enabled) { Text("بایگانی هفته") }
                    }
                }
                if (live != null) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(!scheduleTab, { scheduleTab = false }, { Text("درخواست‌ها") }, Modifier.heightIn(min = 44.dp))
                    FilterChip(scheduleTab, { scheduleTab = true }, { Text("برنامهٔ شیفت‌ها") }, Modifier.heightIn(min = 44.dp))
                }
            }
        }
        if (scheduleTab && live != null && activeSchedule != null && activeWorkbook != null) {
            val schedule = activeSchedule
            val published = live.isPublished
            val history = data.continuity
            val requiresBaseline = history.previousVersion == 0L && live.predecessor != 0L
            val verified = history.available && (!requiresBaseline || confirmedEmpty)
            val stale = !published && data.assignments.isNotEmpty() && live.predecessor != history.previousVersion
            val workbook = activeWorkbook
            val staff = workbook.roster
            val staffById = activeStaffById
            val conflicts = activeConflicts
            item(key = "schedule_controls") {
                Text(when {
                    live.archived -> "برنامهٔ بایگانی‌شده"
                    proposal != null -> "پیش‌نمایش ثبت‌نشده"
                    published -> "برنامهٔ منتشرشده"
                    else -> "پیش‌نویس برنامه"
                }, style = MaterialTheme.typography.titleMedium)
                if (!history.available) {
                    Text("دریافت برنامهٔ هفته‌های مجاور ممکن نشد. برای چیدمان و انتشار دوباره به‌روزرسانی کنید.")
                } else if (requiresBaseline && !live.archived) {
                    Text("هفتهٔ قبل برنامهٔ منتشرشده ندارد. پیش از چیدمان، وضعیت جمعه را بررسی کنید.")
                    FilterChip(confirmedEmpty, { confirmedEmpty = !confirmedEmpty },
                        { Text("تأیید می‌کنم جمعهٔ قبل شیفتی نبوده است") }, enabled = enabled,
                        modifier = Modifier.heightIn(min = 44.dp))
                }
                if (history.available && stale && proposal == null) Text("پیش‌نویس باید با برنامهٔ هفتهٔ قبل دوباره چیده شود.")
                staff.forEach { person ->
                    schedule.continuityNotes(person).forEach { Text("${person.displayName} · $it") }
                }
                conflicts.forEach { Text("${it.day.label} · ${it.staffName} · ${it.reason}", color = MaterialTheme.colorScheme.error) }
                if (proposal != null || data.assignments.isNotEmpty()) {
                    WorkbookButton(workbook, enabled)
                }
                if (!live.archived) Action("چیدمان با درخواست‌های ثبت‌شده", enabled && verified && data.submissions.isNotEmpty()) {
                    runAction { preview = withContext(Dispatchers.Default) { data.generate() } }
                }
                if (proposal != null) {
                    Action("ذخیرهٔ پیش‌نویس", enabled && verified && conflicts.isEmpty()) {
                        runAction {
                            client.saveDraft(live, proposal)
                            message = "پیش‌نویس ذخیره شد."
                            refresh(live.id)
                        }
                    }
                    TextButton(onClick = { preview = null }, enabled = enabled) { Text("لغو تغییرات") }
                } else if (!live.archived && !published && data.assignments.isNotEmpty()) {
                    Action("انتشار برنامه برای پرسنل", enabled && verified && !stale && conflicts.isEmpty()) {
                        runAction {
                            client.publish(live)
                            message = "برنامه منتشر شد."
                            refresh(live.id)
                        }
                    }
                }
            }
            if (!hasAnyAssignments) {
                item(key = "schedule_empty") {
                    CafeEmptyStateCard(
                        title = "هنوز برنامه‌ای چیده نشده است",
                        description = if (data.submissions.isEmpty()) {
                            "پس از ثبت درخواست‌های پرسنل، می‌توانید چیدمان خودکار هفته را اجرا کنید."
                        } else {
                            "برای ساخت پیش‌نویس شیفت‌ها، دکمهٔ «چیدمان با درخواست‌های ثبت‌شده» را بزنید."
                        },
                        icon = CafeIcons.Clock,
                    )
                }
            } else {
                items(scheduleDays, key = { "day:${it.label}" }) { day ->
                    val daySchedule = schedule.days.getValue(day)
                    val entries = daySchedule.assignments
                    if (entries.isNotEmpty()) Panel {
                        Text(day.label, style = MaterialTheme.typography.titleMedium)
                        val midNote = remember(daySchedule, staff) { daySchedule.midPriorityNote(staff) }
                        midNote?.let {
                            Text(it, style = MaterialTheme.typography.bodyMedium)
                        }
                        entries.forEach { seat ->
                            val name = seat.staffId?.let { staffById[it]?.displayName }
                            Text("${seat.slot.station.label}  ⁦${seat.slot.timeLabel.toPersianDigits()}⁩  ·  ${name ?: "خالی"}")
                        }
                    }
                }
            }
        } else {
            item(key = "requests_header") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Action("افزودن پرسنل", enabled) {
                        edit = null
                        message = null
                        messageIsError = false
                        form = true
                    }
                    if (live != null) Text("${submittedCount.persianDigits()} از ${data.roster.size.persianDigits()} نفر ثبت کرده‌اند",
                        style = MaterialTheme.typography.titleMedium)
                    if (data.roster.isNotEmpty()) {
                        CafeSearchField(
                            query = searchQuery,
                            onQueryChange = { searchQuery = it },
                            placeholder = "جستجوی پرسنل یا کد پرسنلی...",
                        )
                    }
                }
            }
            if (data.roster.isEmpty()) {
                item(key = "roster_empty") {
                    CafeEmptyStateCard(
                        title = "هنوز پرسنلی ثبت نشده است",
                        description = "برای شروع برنامه‌ریزی شعبه، نخستین عضو تیم را اضافه کنید.",
                        icon = CafeIcons.Person,
                        actionLabel = "افزودن پرسنل",
                        onAction = {
                            edit = null
                            message = null
                            messageIsError = false
                            form = true
                        },
                        actionEnabled = enabled,
                    )
                }
            } else if (filteredRoster.isEmpty()) {
                item(key = "roster_search_empty") {
                    CafeEmptyStateCard(
                        title = "نتیجه‌ای پیدا نشد",
                        description = "پرسنلی با عبارت جستجو‌شده در فهرست این شعبه یافت نشد.",
                        icon = CafeIcons.Person,
                        actionLabel = "پاک کردن جستجو",
                        onAction = { searchQuery = "" },
                    )
                }
            } else {
                items(filteredRoster, key = { it.profile.id }) { person ->
                val staff = person.profile
                val submission = data.submissions[staff.id]
                var expanded by remember(data) { mutableStateOf(false) }
                Panel {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(staff.displayName, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        if (live != null) Surface(
                            shape = MaterialTheme.shapes.small,
                            color = if (submission != null) LocalCafeColors.current.selectedTile else MaterialTheme.colorScheme.background,
                        ) {
                            Text(if (submission != null) "ثبت‌شده" else "در انتظار ثبت",
                                Modifier.padding(8.dp), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    Text("${staff.role.label} · ${staff.starRating.persianDigits()} ستاره" +
                        (person.code?.let { " · ⁦$it⁩" } ?: ""))
                    Row {
                        if (staff.role != StaffRole.Manager && (manager || staff.role != StaffRole.AssistantManager)) {
                            TextButton(enabled = enabled, onClick = { edit = person; form = true; message = null }) { Text("ویرایش") }
                        }
                        if (submission != null) TextButton(onClick = { expanded = !expanded }) {
                            Text(if (expanded) "بستن درخواست" else "مشاهدهٔ درخواست")
                        }
                    }
                    if (expanded && submission != null) {
                        val draft = remember(submission, data.policy) { submission.draft(data.policy) }
                        Text("هدف هفتگی · ${draft.target.persianDigits()} شیفت")
                        scheduleDays.forEach { day ->
                            val choice = draft[day]
                            val default = day is WeekendDay && !choice.specialConditions
                            val shifts = when {
                                default -> "پیش‌فرض"
                                choice.off -> "استراحت"
                                else -> choice.shifts.joinToString("، ") { it.label }
                            }
                            Text("${day.label} · $shifts")
                            if (!default && choice.note.isNotBlank()) Text(choice.note)
                        }
                    }
                }
            }
            }
        }
    }
}

@Composable
private fun StaffEditor(
    person: Person?, manager: Boolean, enabled: Boolean, error: String?,
    defaultOffDays: (Int, String?) -> Int, cancel: () -> Unit,
    save: (BranchStaffProfile, String, Int?, String) -> Unit,
) {
    var staff by remember { mutableStateOf(person?.profile ?: BranchStaffProfile("", "", StaffRole.Barista, 3)) }
    var code by remember { mutableStateOf(person?.code.orEmpty()) }
    var attempted by remember { mutableStateOf(false) }
    val valid = staff.displayName.trim().length in 1..120 &&
        (person != null || runCatching { normalizeCode(code) }.isSuccess)
    var offDaysOverride by remember { mutableStateOf(person?.offDaysOverride) }
    val request = remember(staff, code, offDaysOverride) { Uuid.random().toString() }
    val fixed = staff.role.hasFixedFourShiftCap
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(if (person == null) "افزودن پرسنل" else "ویرایش پرسنل", style = MaterialTheme.typography.titleLarge)
        Panel {
            Field("نام و نام خانوادگی", staff.displayName) { staff = staff.copy(displayName = it) }
            if (person == null) {
                Field("کد پرسنلی", code) { code = it }
                val options = roles.values.filter { it != StaffRole.Manager && (manager || it != StaffRole.AssistantManager) }
                Column(Modifier.selectableGroup()) {
                    options.forEach { role ->
                        val selected = staff.role == role
                        val onSelect = {
                            val target = if (role.hasFixedFourShiftCap) 4 else 5
                            offDaysOverride = offDaysOverride?.coerceAtMost(maxPersonalOffDays(target))
                            staff = staff.copy(role = role, starRating = if (role.isLeadership) 5 else 3,
                                defaultTargetShifts = target,
                                canCashier = !role.hasFixedFourShiftCap, canFloor = !role.hasFixedFourShiftCap)
                        }
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .selectable(selected, enabled = enabled, role = Role.RadioButton, onClick = onSelect),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            RadioButton(selected = selected, onClick = null, enabled = enabled)
                            Text(role.label)
                        }
                    }
                }
            } else Text(staff.role.label + (person.code?.let { " · ⁦$it⁩" } ?: ""))
            if (!staff.role.isLeadership) NumberChoices("تعداد ستاره", 1..5, staff.starRating) {
                staff = staff.copy(starRating = it, canCashier = it > 1, canFloor = it > 1)
            } else Text("۵ ستاره")
            if (!fixed) NumberChoices("هدف هفتگی", shiftTargets, staff.defaultTargetShifts) {
                offDaysOverride = offDaysOverride?.coerceAtMost(maxPersonalOffDays(it))
                staff = staff.copy(defaultTargetShifts = it)
            } else Text("هدف هفتگی · ۴ شیفت")
            val target = staff.defaultTargetShifts
            Text("سهمیه مرخصی هفتگی")
            FlowRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(offDaysOverride == null, { offDaysOverride = null }, { Text("پیش‌فرض") },
                    enabled = enabled, modifier = Modifier.sizeIn(minWidth = 44.dp, minHeight = 44.dp))
                (0..maxPersonalOffDays(target)).forEach { days ->
                    FilterChip(offDaysOverride == days, { offDaysOverride = days }, { Text(days.persianDigits()) },
                        enabled = enabled, modifier = Modifier.sizeIn(minWidth = 44.dp, minHeight = 44.dp))
                }
            }
            if (offDaysOverride == null) {
                val days = defaultOffDays(target, person?.profile?.id).persianDigits()
                Text("پیش‌فرض ($days روز)", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Skill("بیکر اوپن", staff.canBakerOpen) { staff = staff.copy(canBakerOpen = it) }
            if (!fixed) {
                Skill("صندوق", staff.canCashier) { staff = staff.copy(canCashier = it) }
                Skill("سالن", staff.canFloor) { staff = staff.copy(canFloor = it) }
            }
        }
        if (attempted && !valid) Text("نام و کد پرسنلی معتبر وارد کنید.", color = MaterialTheme.colorScheme.error)
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (!enabled) LinearProgressIndicator(Modifier.fillMaxWidth())
        Action(if (person == null) "ایجاد حساب" else "ذخیرهٔ تغییرات", enabled) {
            attempted = true
            if (valid) save(staff, code, offDaysOverride, request)
        }
        TextButton(onClick = cancel, enabled = enabled) { Text("انصراف") }
    }
}

@Composable
private fun NumberChoices(label: String, range: IntRange, value: Int, change: (Int) -> Unit) {
    Text(label)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        range.forEach { number ->
            FilterChip(number == value, { change(number) }, { Text(number.persianDigits()) },
                Modifier.weight(1f).heightIn(min = 44.dp))
        }
    }
}

@Composable
private fun Skill(label: String, value: Boolean, change: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(value = value, role = Role.Switch, onValueChange = change),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f))
        Switch(checked = value, onCheckedChange = null)
    }
}
