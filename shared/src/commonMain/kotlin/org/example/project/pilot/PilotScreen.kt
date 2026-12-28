package org.example.project.pilot

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentDataType
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.autofill.FillableData
import androidx.compose.ui.autofill.createFromText
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalAutofillManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDataType
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.fillableData
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import org.example.project.domain.*
import org.example.project.ui.auth.LaunchLoaderScreen
import org.example.project.ui.components.CafeEmptyStateCard
import org.example.project.ui.components.CafeIcons
import org.example.project.ui.components.CafeInlineErrorBanner
import org.example.project.ui.components.SkajLogo
import org.example.project.ui.staff.*
import org.example.project.ui.theme.LightForeground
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

private val PasswordKey = ImageVector.Builder("PasswordKey", 20.dp, 20.dp, 24f, 24f)
    .addPath(
        pathData = PathParser().parsePathString(
            "M15.5 3a5.5 5.5 0 0 0-5.2 7.3L3 17.6V21h3.4l1.8-1.8v-2.4h2.4l2.4-2.4A5.5 5.5 0 1 0 15.5 3Z M16.5 7.5h.01",
        ).toNodes(),
        stroke = SolidColor(LightForeground),
        strokeLineWidth = 1.8f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
    )
    .build()

@Composable
private fun AuthRoleSelector(selected: UserRole, enabled: Boolean, onSelect: (UserRole) -> Unit) {
    val colors = LocalCafeColors.current
    Row(
        Modifier.fillMaxWidth().background(colors.tile, RoundedCornerShape(12.dp))
            .padding(4.dp).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        for (role in listOf(UserRole.Staff, UserRole.Manager)) {
            val active = role == selected
            val shape = RoundedCornerShape(12.dp)
            val selection = if (active) {
                Modifier.background(colors.selectedTile).border(1.dp, colors.selectedTileBorder, shape)
            } else Modifier
            Row(
                Modifier.weight(1f).heightIn(min = 44.dp).clip(shape).then(selection)
                    .selectable(active, enabled = enabled, role = Role.Tab, onClick = { onSelect(role) })
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val manager = role == UserRole.Manager
                val ink = if (active) MaterialTheme.colorScheme.onPrimaryContainer else colors.mutedForeground
                Icon(if (manager) CafeIcons.Shield else CafeIcons.Person, null, tint = ink)
                Text(if (manager) "مدیر" else "پرسنل", color = ink, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun AuthField(
    label: String,
    value: String,
    hint: ContentType?,
    busy: Boolean,
    submit: (() -> Unit)? = null,
    onChange: (String) -> Unit,
) {
    val secret = hint != ContentType.Username
    var visible by remember { mutableStateOf(false) }
    val typography = MaterialTheme.typography
    val colors = LocalCafeColors.current
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth().semantics {
            if (hint != null) contentType = hint else contentDataType = ContentDataType.None
        },
        readOnly = busy,
        singleLine = true,
        label = { Text(label, style = typography.bodyMedium) },
        textStyle = typography.bodyMedium.copy(textDirection = TextDirection.Ltr, textAlign = TextAlign.Start),
        leadingIcon = { Icon(if (secret) CafeIcons.Lock else CafeIcons.Person, null) },
        trailingIcon = if (secret) {
            {
                IconButton(
                    onClick = { visible = !visible },
                    modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                    enabled = !busy,
                ) {
                    val action = if (visible) "پنهان کردن" else "نمایش"
                    Icon(if (visible) CafeIcons.EyeOff else CafeIcons.Eye, "$action $label")
                }
            }
        } else null,
        visualTransformation = if (secret && !visible) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (secret) KeyboardType.Password else KeyboardType.Ascii,
            imeAction = if (submit == null) ImeAction.Next else ImeAction.Done,
            autoCorrectEnabled = false,
        ),
        keyboardActions = KeyboardActions(onDone = { submit?.invoke() }),
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = colors.tile,
            unfocusedContainerColor = colors.tile,
            unfocusedBorderColor = colors.tileBorder,
        ),
    )
}

@Composable
private fun AuthNotice(message: String, error: Boolean = true) {
    val scheme = MaterialTheme.colorScheme
    val colors = LocalCafeColors.current
    val ink = if (error) scheme.error else scheme.onPrimaryContainer
    val container = if (error) scheme.error.copy(alpha = 0.12f).compositeOver(colors.card) else colors.selectedTile
    Row(
        Modifier.fillMaxWidth().background(container, RoundedCornerShape(12.dp))
            .semantics { liveRegion = LiveRegionMode.Polite }.padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(if (error) CafeIcons.AlertCircle else CafeIcons.CheckCircle, null, tint = ink)
        Text(message, color = ink, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun PasswordRequirement(label: String, met: Boolean) {
    val ink = if (met) MaterialTheme.colorScheme.onPrimaryContainer else LocalCafeColors.current.mutedForeground
    Row(
        Modifier.semantics(mergeDescendants = true) {
            stateDescription = if (met) "برآورده شده" else "برآورده نشده"
        },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(if (met) CafeIcons.CheckCircle else CafeIcons.Info, null, tint = ink)
        Text(label, color = ink, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun AuthAction(label: String, busy: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Button(
        onClick,
        Modifier.fillMaxWidth().heightIn(min = 48.dp),
        enabled = enabled && !busy,
        shape = RoundedCornerShape(12.dp),
        elevation = null,
    ) {
        if (busy) {
            CircularProgressIndicator(Modifier.size(18.dp), color = LocalContentColor.current, strokeWidth = 2.dp)
            Spacer(Modifier.width(8.dp))
        }
        Text(label)
    }
}

@Composable
internal fun PilotScreen(dark: Boolean, toggle: () -> Unit) {
    val api = remember { PilotApi() }
    val scope = rememberCoroutineScope()
    val autofillManager = LocalAutofillManager.current
    var access by remember { mutableStateOf<Access?>(null) }
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }
    var restoreFailed by remember { mutableStateOf(false) }
    var passwordChanged by remember { mutableStateOf(false) }
    var selectedRole by rememberSaveable { mutableStateOf(UserRole.Staff) }

    suspend fun endSession() {
        autofillManager?.cancel()
        access = Access.SignedOut
        notice = null
        passwordChanged = false
        restoreFailed = false
        try {
            api.logout()
        } catch (failure: Exception) {
            currentCoroutineContext().ensureActive()
            notice = "پایان نشست تأیید نشد. اتصال را بررسی کنید."
        }
    }

    fun logout() {
        if (busy) return
        busy = true
        scope.launch {
            try {
                endSession()
            } finally {
                busy = false
            }
        }
    }

    fun restore() {
        if (busy) return
        busy = true
        scope.launch {
            try {
                access = api.restore(withContext(Dispatchers.Default) { storedSession() })
                restoreFailed = false
                notice = null
            } catch (failure: Exception) {
                currentCoroutineContext().ensureActive()
                if ((failure as? ApiFailure)?.status == 401) {
                    endSession()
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
            null -> if (restoreFailed) {
                Column(
                    Modifier.widthIn(max = 430.dp).fillMaxSize().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    SkajLogo()
                    Panel {
                        AuthNotice(notice.orEmpty().ifBlank { "بازیابی نشست انجام نشد. دوباره تلاش کنید." })
                        Action("تلاش دوباره", !busy, ::restore)
                        TextButton(
                            onClick = ::logout,
                            enabled = !busy,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) { Text("خروج از حساب") }
                    }
                }
            } else {
                LaunchLoaderScreen(modifier = Modifier.fillMaxSize())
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
                val code = remember { api.currentCode }
                val initial = trimPasswordInput(password)
                val newPassword = trimPasswordInput(next)
                val longEnough = newPassword.length >= 8
                val different = initial.isNotEmpty() && newPassword.isNotEmpty() && newPassword != initial
                val matches = newPassword.isNotEmpty() && newPassword == trimPasswordInput(repeat)
                val canChange = longEnough && newPassword.length <= 128 && different && matches
                val action = when {
                    gate -> "تغییر رمز و بازگشت به ورود"
                    selectedRole == UserRole.Manager -> "ورود مدیر"
                    else -> "ورود پرسنل"
                }

                fun submit() {
                    if (busy || (gate && !canChange)) return
                    val loginCode = if (gate) code else runCatching { normalizeCode(identifier) }.getOrNull()
                    passwordChanged = false
                    notice = when {
                        loginCode == null -> "کد پرسنلی معتبر وارد کنید."
                        initial.isEmpty() -> "رمز عبور را وارد کنید."
                        else -> null
                    }
                    if (loginCode == null || notice != null) return

                    // Keep the autofill values identical to the credentials sent to the server.
                    identifier = loginCode
                    password = initial
                    if (gate) {
                        next = newPassword
                        repeat = newPassword
                    }
                    busy = true
                    val role = selectedRole
                    scope.launch {
                        try {
                            val result = if (gate) api.changePassword(initial, newPassword) else api.login(loginCode, initial, role)
                            autofillManager?.commit()
                            access = result
                            passwordChanged = gate
                        } catch (failure: Exception) {
                            currentCoroutineContext().ensureActive()
                            val status = (failure as? ApiFailure)?.status
                            notice = when {
                                failure is RolePathMismatch -> {
                                    autofillManager?.cancel()
                                    failure.messageFa
                                }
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

                val typography = MaterialTheme.typography
                val colors = LocalCafeColors.current
                Column(
                    Modifier.widthIn(max = 430.dp).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (!gate) {
                        SkajLogo()
                        Text("اسکج", style = typography.headlineLarge)
                        Text("مدیریت شیفت و هماهنگی تیم کافه", color = colors.mutedForeground, style = typography.bodyMedium)
                    }
                    Panel {
                        if (gate) {
                            Box(
                                Modifier.size(40.dp).background(colors.selectedTile, RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(PasswordKey, null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                            Text("تغییر رمز عبور اولیه", Modifier.semantics { heading() }, style = typography.headlineLarge)
                            Text(
                                "برای امنیت حساب، در نخستین ورود یک رمز عبور شخصی تعیین کنید.",
                                color = colors.mutedForeground,
                                style = typography.bodyMedium,
                            )
                            Text(
                                "کد پرسنلی: \u2066$code\u2069",
                                Modifier.semantics {
                                    contentType = ContentType.Username
                                    contentDataType = ContentDataType.Text
                                    // Save the account identifier without making it editable.
                                    FillableData.createFromText(code)?.let { fillableData = it }
                                },
                                color = colors.mutedForeground,
                                style = typography.labelMedium,
                            )
                            AuthField("رمز عبور اولیه", password, null, busy) { password = it }
                            AuthField("رمز جدید (حداقل ۸ نویسه)", next, ContentType.NewPassword, busy) { next = it }
                            AuthField("تکرار رمز جدید", repeat, null, busy, ::submit) { repeat = it }
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                PasswordRequirement("حداقل ۸ نویسه", longEnough)
                                PasswordRequirement("متفاوت از رمز عبور اولیه", different)
                                PasswordRequirement("یکسان بودن رمز جدید و تکرار آن", matches)
                            }
                            if (newPassword.length > 128) {
                                Text("رمز جدید حداکثر ۱۲۸ نویسه است.", style = typography.bodyMedium)
                            }
                        } else {
                            AuthRoleSelector(selectedRole, !busy) {
                                selectedRole = it
                                notice = null
                            }
                            Text("ورود به اسکج", Modifier.semantics { heading() }, style = typography.headlineLarge)
                            AuthField("کد پرسنلی", identifier, ContentType.Username, busy) { identifier = it }
                            AuthField("رمز عبور", password, ContentType.Password, busy, ::submit) { password = it }
                        }
                        notice?.let { AuthNotice(it) }
                        if (passwordChanged) AuthNotice("رمز تغییر کرد. با رمز جدید وارد شوید.", error = false)
                        AuthAction(action, busy, !gate || canChange, ::submit)
                        if (gate) OutlinedButton(
                            onClick = ::logout,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            enabled = !busy,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, colors.selectedTileBorder),
                        ) {
                            Icon(CafeIcons.Logout, null)
                            Spacer(Modifier.width(8.dp))
                            Text("خروج از حساب")
                        }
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
        if (current != null && error != null) {
            CafeInlineErrorBanner(
                message = error.orEmpty(),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                retryLabel = "تلاش دوباره",
                onRetry = { load(current.active?.id) },
                onDismiss = { error = null },
                retryEnabled = !loading,
            )
        }
        if (current == null || (!admin && live == null)) {
            if (loading && current == null) {
                WorkspaceLoadingSkeleton()
            } else if (!loading) {
                Column(
                    Modifier.fillMaxSize().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                ) {
                    if (current == null && error != null) {
                        Panel {
                            AuthNotice(error.orEmpty())
                            Action("تلاش دوباره", !loading) { load(null) }
                            TextButton(
                                onClick = logout,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            ) { Text("خروج از حساب") }
                        }
                    } else {
                        CafeEmptyStateCard(
                            title = "هفته‌ای برای ثبت درخواست باز نیست",
                            description = "هنوز هفته‌ای از سوی مدیر باز نشده است. کمی بعد دوباره بررسی کنید.",
                            icon = CafeIcons.Clock,
                            actionLabel = "به‌روزرسانی",
                            onAction = { load(null) },
                            actionEnabled = !loading,
                        )
                        TextButton(
                            onClick = logout,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) { Text("خروج از حساب") }
                    }
                }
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

@Composable
private fun WorkspaceLoadingSkeleton() {
    val cafe = LocalCafeColors.current
    Column(
        Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        repeat(3) { index ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = cafe.card,
                tonalElevation = 0.dp,
            ) {
                Column(
                    Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(if (index == 0) 0.55f else 0.42f)
                            .height(18.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(cafe.tile),
                    )
                    Box(
                        Modifier
                            .fillMaxWidth(if (index == 0) 0.85f else 0.92f)
                            .height(14.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(cafe.tile),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        repeat(3) {
                            Box(
                                Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(cafe.tile),
                            )
                        }
                    }
                }
            }
        }
    }
}
