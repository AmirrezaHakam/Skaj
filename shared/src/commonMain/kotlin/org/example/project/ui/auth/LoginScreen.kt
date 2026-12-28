package org.example.project.ui.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import org.example.project.domain.UserRole
import org.example.project.ui.components.CafeIcons
import org.example.project.ui.components.SkajLogo
import org.example.project.ui.components.isolated
import org.example.project.ui.theme.CafeTheme
import org.example.project.ui.theme.LocalCafeColors

@Composable
fun LoginScreen(
    form: LoginFormState,
    onRoleSelected: (UserRole) -> Unit,
    onStaffIdentifierChange: (String) -> Unit,
    onStaffPasswordChange: (String) -> Unit,
    onSubmitStaffLogin: () -> Unit,
    onDemoStaffLogin: () -> Unit,
    onManagerIdentifierChange: (String) -> Unit,
    onManagerPasswordChange: (String) -> Unit,
    onSubmitManagerLogin: () -> Unit,
    onDemoManagerLogin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val cafe = LocalCafeColors.current
    val scrollState = rememberScrollState()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(scheme.background)
            .verticalScroll(scrollState)
            .padding(horizontal = 16.dp, vertical = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 430.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = cafe.card,
            contentColor = scheme.onSurface,
            border = BorderStroke(1.dp, cafe.border),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                SkajLogo(size = 56.dp)

                Spacer(Modifier.height(12.dp))

                Text(
                    text = "اسکج",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = scheme.onSurface,
                )

                Spacer(Modifier.height(4.dp))

                Text(
                    text = "مدیریت شیفت و هماهنگی تیم کافه",
                    style = MaterialTheme.typography.bodySmall,
                    color = cafe.mutedForeground,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Spacer(Modifier.height(18.dp))

                RoleSegmentedSwitcher(
                    selectedRole = form.selectedRole,
                    enabled = !form.isSigningIn,
                    onRoleSelected = onRoleSelected,
                )

                if (form.errorMessage != null) {
                    Spacer(Modifier.height(12.dp))
                    InlineErrorBanner(message = form.errorMessage)
                }

                Spacer(Modifier.height(14.dp))

                when (form.selectedRole) {
                    UserRole.Staff -> StaffLoginSection(
                        form = form,
                        onIdentifierChange = onStaffIdentifierChange,
                        onPasswordChange = onStaffPasswordChange,
                        onSubmitLogin = onSubmitStaffLogin,
                        onDemoLogin = onDemoStaffLogin,
                    )
                    UserRole.Manager -> ManagerLoginSection(
                        form = form,
                        onIdentifierChange = onManagerIdentifierChange,
                        onPasswordChange = onManagerPasswordChange,
                        onSubmitLogin = onSubmitManagerLogin,
                        onDemoLogin = onDemoManagerLogin,
                    )
                }
            }
        }
    }
}

@Composable
private fun RoleSegmentedSwitcher(
    selectedRole: UserRole,
    enabled: Boolean,
    onRoleSelected: (UserRole) -> Unit,
) {
    val cafe = LocalCafeColors.current
    val scheme = MaterialTheme.colorScheme
    val trackShape = RoundedCornerShape(14.dp)
    val itemShape = RoundedCornerShape(12.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(trackShape)
            .background(cafe.tile)
            .border(1.dp, cafe.tileBorder, trackShape)
            .padding(3.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        for (role in UserRole.entries) {
            val active = role == selectedRole
            val icon = if (role == UserRole.Staff) CafeIcons.Person else CafeIcons.Shield
            val ink = if (active) scheme.onPrimary else scheme.onSurface

            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
                    .clip(itemShape)
                    .background(if (active) scheme.primary else Color.Transparent)
                    .selectable(
                        selected = active,
                        enabled = enabled,
                        role = Role.Tab,
                        onClick = { onRoleSelected(role) },
                    )
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp), tint = ink)
                Spacer(Modifier.width(6.dp))
                Text(
                    text = role.label,
                    color = ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    ),
                )
            }
        }
    }
}

@Composable
private fun StaffLoginSection(
    form: LoginFormState,
    onIdentifierChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onSubmitLogin: () -> Unit,
    onDemoLogin: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val cafe = LocalCafeColors.current
    val enabled = !form.isSigningIn
    var passwordVisible by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        AuthTextField(
            value = form.staffIdentifier,
            onValueChange = onIdentifierChange,
            label = "کد پرسنلی یا شماره موبایل",
            placeholder = "۰۹۱۲۳۴۵۶۷۸۹".isolated(),
            leadingIcon = CafeIcons.Person,
            enabled = enabled,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Text,
                imeAction = ImeAction.Next,
            ),
        )

        AuthPasswordField(
            value = form.staffPassword,
            onValueChange = onPasswordChange,
            label = "رمز عبور",
            visible = passwordVisible,
            onToggleVisibility = { passwordVisible = !passwordVisible },
            enabled = enabled,
            onDone = onSubmitLogin,
        )

        Button(
            onClick = onSubmitLogin,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = scheme.primary,
                contentColor = scheme.onPrimary,
                disabledContainerColor = cafe.tile,
                disabledContentColor = cafe.mutedForeground,
            ),
        ) {
            if (form.signingInAction == SigningInAction.StaffCredentials) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = cafe.mutedForeground,
                )
                Spacer(Modifier.width(8.dp))
                Text("در حال بررسی...", fontWeight = FontWeight.Bold)
            } else {
                Text("ورود پرسنل", fontWeight = FontWeight.Bold)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            HorizontalDivider(modifier = Modifier.weight(1f), color = cafe.border)
            Text(
                text = "یا دسترسی سریع دمو",
                style = MaterialTheme.typography.labelSmall,
                color = cafe.mutedForeground,
            )
            HorizontalDivider(modifier = Modifier.weight(1f), color = cafe.border)
        }

        OutlinedButton(
            onClick = onDemoLogin,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, cafe.warningAccent),
            contentPadding = PaddingValues(horizontal = 14.dp),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = cafe.warning,
                contentColor = cafe.warningForeground,
                disabledContainerColor = cafe.muted,
                disabledContentColor = cafe.mutedForeground,
            ),
        ) {
            if (form.signingInAction == SigningInAction.StaffDemo) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = cafe.mutedForeground,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "در حال ورود به پنل پرسنل...",
                    fontWeight = FontWeight.Bold,
                )
            } else {
                Icon(CafeIcons.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "ورود سریع نسخه دمو (پنل پرسنل)",
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Text(
            text = "ورود فوری با حساب نمونه برای مشاهده و ثبت برنامهٔ شیفت",
            style = MaterialTheme.typography.labelSmall,
            color = cafe.mutedForeground,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun ManagerLoginSection(
    form: LoginFormState,
    onIdentifierChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onSubmitLogin: () -> Unit,
    onDemoLogin: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val cafe = LocalCafeColors.current
    val enabled = !form.isSigningIn
    var passwordVisible by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        AuthTextField(
            value = form.managerIdentifier,
            onValueChange = onIdentifierChange,
            label = "ایمیل یا نام کاربری",
            placeholder = "manager@skaj.cafe",
            leadingIcon = CafeIcons.Shield,
            enabled = enabled,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Next,
            ),
        )

        AuthPasswordField(
            value = form.managerPassword,
            onValueChange = onPasswordChange,
            label = "رمز عبور",
            visible = passwordVisible,
            onToggleVisibility = { passwordVisible = !passwordVisible },
            enabled = enabled,
            onDone = onSubmitLogin,
        )

        Button(
            onClick = onSubmitLogin,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = scheme.primary,
                contentColor = scheme.onPrimary,
                disabledContainerColor = cafe.tile,
                disabledContentColor = cafe.mutedForeground,
            ),
        ) {
            if (form.signingInAction == SigningInAction.ManagerCredentials) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = cafe.mutedForeground,
                )
                Spacer(Modifier.width(8.dp))
                Text("در حال ورود...", fontWeight = FontWeight.Bold)
            } else {
                Text("ورود مدیر", fontWeight = FontWeight.Bold)
            }
        }

        OutlinedButton(
            onClick = onDemoLogin,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, cafe.tileBorder),
            contentPadding = PaddingValues(horizontal = 14.dp),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = cafe.secondary,
                contentColor = scheme.onSurface,
                disabledContainerColor = cafe.muted,
                disabledContentColor = cafe.mutedForeground,
            ),
        ) {
            if (form.signingInAction == SigningInAction.ManagerDemo) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = cafe.mutedForeground,
                )
                Spacer(Modifier.width(8.dp))
                Text("در حال ورود دمو مدیر...", fontWeight = FontWeight.Medium)
            } else {
                Text("ورود سریع دمو مدیر", fontWeight = FontWeight.Medium)
            }
        }

        Text(
            text = "حساب دمو مدیر: manager@skaj.cafe  |  رمز: ۱۲۳۴۵۶",
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            color = cafe.mutedForeground,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun AuthTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector,
    enabled: Boolean,
    keyboardOptions: KeyboardOptions,
) {
    val cafe = LocalCafeColors.current
    val scheme = MaterialTheme.colorScheme
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        enabled = enabled,
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        label = { Text(label) },
        placeholder = {
            Text(
                placeholder,
                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                color = cafe.mutedForeground.copy(alpha = 0.7f),
            )
        },
        leadingIcon = {
            Icon(leadingIcon, contentDescription = null, modifier = Modifier.size(18.dp), tint = cafe.mutedForeground)
        },
        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
        keyboardOptions = keyboardOptions,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = scheme.primary,
            unfocusedBorderColor = cafe.tileBorder,
            focusedContainerColor = cafe.tile,
            unfocusedContainerColor = cafe.tile,
            focusedLabelColor = scheme.primary,
            unfocusedLabelColor = cafe.mutedForeground,
            cursorColor = scheme.primary,
        ),
    )
}

@Composable
private fun AuthPasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    visible: Boolean,
    onToggleVisibility: () -> Unit,
    enabled: Boolean,
    onDone: () -> Unit,
) {
    val cafe = LocalCafeColors.current
    val scheme = MaterialTheme.colorScheme
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        enabled = enabled,
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        label = { Text(label) },
        leadingIcon = {
            Icon(CafeIcons.Lock, contentDescription = null, modifier = Modifier.size(18.dp), tint = cafe.mutedForeground)
        },
        trailingIcon = {
            IconButton(
                onClick = onToggleVisibility,
                enabled = enabled,
                modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
            ) {
                Icon(
                    imageVector = if (visible) CafeIcons.EyeOff else CafeIcons.Eye,
                    contentDescription = if (visible) "پنهان کردن رمز عبور" else "نمایش رمز عبور",
                    modifier = Modifier.size(18.dp),
                    tint = cafe.mutedForeground,
                )
            }
        },
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Password,
            imeAction = ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = scheme.primary,
            unfocusedBorderColor = cafe.tileBorder,
            focusedContainerColor = cafe.tile,
            unfocusedContainerColor = cafe.tile,
            focusedLabelColor = scheme.primary,
            unfocusedLabelColor = cafe.mutedForeground,
            cursorColor = scheme.primary,
        ),
    )
}

@Composable
private fun InlineErrorBanner(message: String) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(scheme.error.copy(alpha = 0.10f))
            .border(1.dp, scheme.error.copy(alpha = 0.45f), shape)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = CafeIcons.AlertCircle,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = scheme.error,
        )
        Text(
            text = message,
            color = scheme.error,
            style = MaterialTheme.typography.bodySmall.copy(
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = "tnum",
            ),
            modifier = Modifier.weight(1f),
        )
    }
}

@Preview(name = "Login · Staff Tab · Light", widthDp = 412, heightDp = 760)
@Composable
private fun LoginStaffLightPreview() {
    CafeTheme(darkTheme = false) {
        LoginScreen(
            form = LoginFormState(selectedRole = UserRole.Staff),
            onRoleSelected = {},
            onStaffIdentifierChange = {},
            onStaffPasswordChange = {},
            onSubmitStaffLogin = {},
            onDemoStaffLogin = {},
            onManagerIdentifierChange = {},
            onManagerPasswordChange = {},
            onSubmitManagerLogin = {},
            onDemoManagerLogin = {},
        )
    }
}

@Preview(name = "Login · Manager Tab Error · Light", widthDp = 412, heightDp = 760)
@Composable
private fun LoginManagerErrorLightPreview() {
    CafeTheme(darkTheme = false) {
        LoginScreen(
            form = LoginFormState(
                selectedRole = UserRole.Manager,
                managerIdentifier = "manager@skaj.cafe",
                managerPassword = "wrong",
                errorMessage = "نام کاربری یا رمز عبور مدیر نادرست است.",
            ),
            onRoleSelected = {},
            onStaffIdentifierChange = {},
            onStaffPasswordChange = {},
            onSubmitStaffLogin = {},
            onDemoStaffLogin = {},
            onManagerIdentifierChange = {},
            onManagerPasswordChange = {},
            onSubmitManagerLogin = {},
            onDemoManagerLogin = {},
        )
    }
}
