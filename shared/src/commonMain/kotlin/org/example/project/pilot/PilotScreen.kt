package org.example.project.pilot

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import org.example.project.domain.*
import org.example.project.ui.staff.*
import org.example.project.ui.theme.LocalCafeColors

internal fun Exception.messageFa() = when ((this as? ApiFailure)?.status) {
    400, 422 -> "اطلاعات واردشده را بررسی کنید."
    401 -> "نشست پایان یافته است. دوباره وارد شوید."
    403 -> "دسترسی به این بخش مجاز نیست."
    409 -> "اطلاعات تغییر کرده یا تکراری است. به‌روزرسانی کنید."
    429 -> "کمی صبر کنید و دوباره تلاش کنید."
    else -> "ارتباط با سرور برقرار نشد. دوباره تلاش کنید."
}

@Composable
internal fun Action(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    Button(onClick, Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = enabled,
        shape = RoundedCornerShape(12.dp), elevation = null) { Text(label) }
}

@Composable
internal fun Field(label: String, value: String, secret: Boolean = false, change: (String) -> Unit) {
    OutlinedTextField(value, change, Modifier.fillMaxWidth(), singleLine = true,
        label = { Text(label) }, shape = RoundedCornerShape(12.dp),
        visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None)
}

@Composable
internal fun Panel(content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = LocalCafeColors.current.card) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

@Composable
internal fun PilotScreen(dark: Boolean, toggle: () -> Unit) {
    val api = remember { PilotApi() }
    val scope = rememberCoroutineScope()
    var access by remember { mutableStateOf<Access?>(null) }
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }
    var restoreFailed by remember { mutableStateOf(false) }

    fun logout() {
        access = Access.SignedOut
        notice = null
        restoreFailed = false
        busy = true
        scope.launch {
            try {
                api.logout()
            } catch (failure: Exception) {
                currentCoroutineContext().ensureActive()
                notice = "پایان نشست تأیید نشد. اتصال را بررسی کنید."
            } finally {
                busy = false
            }
        }
    }

    fun restore() {
        busy = true
        scope.launch {
            try {
                access = api.restore(withContext(Dispatchers.Default) { storedSession() })
                restoreFailed = false
                notice = null
            } catch (failure: Exception) {
                currentCoroutineContext().ensureActive()
                if ((failure as? ApiFailure)?.status == 401) {
                    logout()
                } else {
                    notice = failure.messageFa()
                    restoreFailed = true
                }
            } finally {
                busy = false
            }
        }
    }
    LaunchedEffect(api) { restore() }
    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding().imePadding(), contentAlignment = Alignment.TopCenter) {
        val width = if (maxWidth >= 680.dp) 1080.dp else 430.dp
        when (val state = access) {
            null -> Column(Modifier.widthIn(max = 430.dp).padding(16.dp)) {
                if (restoreFailed) {
                    Text(notice.orEmpty())
                    Action("تلاش دوباره", !busy, ::restore)
                    TextButton(onClick = ::logout, enabled = !busy) { Text("خروج از حساب") }
                } else LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            is Access.Member -> key(state) {
                val client = remember { BranchClient(api, state) }
                Box(Modifier.widthIn(max = width).fillMaxSize()) {
                    Workspace(client, dark, toggle, ::logout)
                }
            }
            else -> key(state) {
                val gate = state == Access.ChangePassword
                var identifier by remember { mutableStateOf("") }
                var password by remember { mutableStateOf("") }
                var next by remember { mutableStateOf("") }
                var repeat by remember { mutableStateOf("") }
                Column(Modifier.widthIn(max = 430.dp).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)) {
                    Text(if (gate) "تغییر رمز عبور اولیه" else "ورود به اسکج", style = MaterialTheme.typography.headlineSmall)
                    Panel {
                        if (!gate) Field("کد پرسنلی", identifier) { identifier = it }
                        Field(if (gate) "رمز عبور اولیه" else "رمز عبور", password, true) { password = it }
                        if (gate) {
                            Field("رمز جدید (حداقل ۸ نویسه)", next, true) { next = it }
                            Field("تکرار رمز جدید", repeat, true) { repeat = it }
                        }
                        notice?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                        Action(if (gate) "تغییر رمز و بازگشت به ورود" else "ورود", !busy) {
                            notice = when {
                                !gate && runCatching { normalizeCode(identifier) }.isFailure -> "کد پرسنلی معتبر وارد کنید."
                                password.isEmpty() -> "رمز عبور را وارد کنید."
                                gate && next.length !in 8..128 -> "رمز جدید باید ۸ تا ۱۲۸ نویسه باشد."
                                gate && next != repeat -> "تکرار رمز با رمز جدید یکسان نیست."
                                gate && next == password -> "رمز جدید باید با رمز اولیه متفاوت باشد."
                                else -> null
                            }
                            if (notice == null) {
                                busy = true
                                scope.launch {
                                    try {
                                        access = if (gate) api.changePassword(password, next) else api.login(identifier, password)
                                        notice = if (gate) "رمز تغییر کرد. با رمز جدید وارد شوید." else null
                                    } catch (failure: Exception) {
                                        currentCoroutineContext().ensureActive()
                                        val status = (failure as? ApiFailure)?.status
                                        notice = when {
                                            !gate && status in listOf(400, 401, 403, 422) -> "کد پرسنلی یا رمز عبور نادرست است یا حساب غیرفعال است."
                                            gate && status in listOf(400, 403) -> "رمز اولیه و شرایط رمز جدید را بررسی کنید."
                                            gate -> "تغییر رمز تأیید نشد. دوباره وارد شوید یا با مدیر تماس بگیرید."
                                            else -> failure.messageFa()
                                        }
                                    } finally {
                                        busy = false
                                    }
                                }
                            }
                        }
                        if (gate) TextButton(onClick = ::logout, enabled = !busy) { Text("خروج از حساب") }
                    }
                }
            }
        }
    }
}

@Composable
private fun Workspace(client: BranchClient, dark: Boolean, toggle: () -> Unit, logout: () -> Unit) {
    val scope = rememberCoroutineScope()
    var data by remember { mutableStateOf<BranchData?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val admin = client.member.user.role == UserRole.Manager
    fun load(id: String?) {
        if (loading) return
        loading = true
        error = null
        scope.launch {
            try {
                data = client.load(id)
            } catch (failure: Exception) {
                currentCoroutineContext().ensureActive()
                if ((failure as? ApiFailure)?.status == 401) logout() else error = failure.messageFa()
            } finally {
                loading = false
            }
        }
    }
    LaunchedEffect(client) { load(null) }
    Column(Modifier.fillMaxSize()) {
        val current = data
        val live = current?.active
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        error?.let { Text(it, Modifier.padding(16.dp), color = MaterialTheme.colorScheme.error) }
        if (current == null || (!admin && live == null)) {
            if (!loading) Column(Modifier.padding(16.dp)) {
                if (current != null) Text("هنوز هفته‌ای برای ثبت درخواست باز نشده است.")
                Action("به‌روزرسانی") { load(null) }
                TextButton(onClick = logout) { Text("خروج از حساب") }
            }
        } else if (admin) {
            AdminPanel(client, current, loading, ::load, logout)
        } else if (live != null) {
            key(current) {
                val sessionScope = rememberCoroutineScope()
                val initial = remember { current.staffState(client.member) }
                val model = remember {
                    StaffScheduleViewModel(client::now, current.policy, client.member.user.id, false, null,
                        live = client, liveWeekId = live.id, liveScope = sessionScope,
                        initial = initial, onExpired = logout)
                }
                val state by model.state.collectAsState()
                val dirty = state.draft != (state.submittedDraft ?: initial.draft)
                var discard by remember { mutableStateOf(false) }
                if (discard) AlertDialog(
                    onDismissRequest = { discard = false },
                    text = { Text("تغییرات ثبت‌نشده کنار گذاشته شود؟") },
                    confirmButton = { TextButton(onClick = { discard = false; load(null) }) { Text("به‌روزرسانی") } },
                    dismissButton = { TextButton(onClick = { discard = false }) { Text("انصراف") } },
                )
                if (!state.reviewing) Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(if (state.publishedSchedules.isNotEmpty()) "برنامهٔ منتشرشده در پروفایل" else "درخواست هفتگی",
                        Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
                    TextButton(enabled = !loading && !state.savingSubmission, onClick = {
                        if (dirty) discard = true else load(null)
                    }) { Text("به‌روزرسانی") }
                }
                if (state.week.isLocked && state.submittedDraft == null) {
                    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(state.week.rangeLabel, style = MaterialTheme.typography.titleLarge)
                        Text(state.week.statusLabel)
                        if (state.publishedSchedules.isEmpty()) Text("برنامه هنوز منتشر نشده است.")
                        state.publishedSchedules.forEach { schedule ->
                            Panel {
                                Text("برنامهٔ من · ${schedule.week.rangeLabel}", style = MaterialTheme.typography.titleMedium)
                                scheduleDays.forEach { day ->
                                    val shifts = schedule.days.getValue(day).assignments.joinToString("، ") {
                                        "${it.slot.station.label} ⁦${it.slot.timeLabel.toPersianDigits()}⁩"
                                    }
                                    Text("${day.label} · ${schedule.week.dates.getValue(day).label} · ${shifts.ifEmpty { "بدون شیفت" }}")
                                }
                            }
                        }
                        TextButton(onClick = logout) { Text("خروج از حساب") }
                    }
                } else StaffScheduleFlow(dark, toggle, Modifier.weight(1f), logout, client.member.user, model)
            }
        }
    }
}
