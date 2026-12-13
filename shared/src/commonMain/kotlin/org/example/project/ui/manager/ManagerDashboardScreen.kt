package org.example.project.ui.manager

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import org.example.project.domain.AuthenticatedUser
import org.example.project.domain.DemoAuthRepository
import org.example.project.domain.currentEpochMillis
import org.example.project.domain.persianDigits
import org.example.project.domain.schedulingWeek
import org.example.project.ui.components.RestDayCount
import org.example.project.ui.components.CafeIconAction
import org.example.project.ui.components.CafeIcons
import org.example.project.ui.theme.CafeTheme
import org.example.project.ui.theme.LocalCafeColors

private data class StaffSubmissionSummary(
    val id: String,
    val name: String,
    val roleTitle: String,
    val targetShifts: Int,
    val offDays: Int,
    val submitted: Boolean,
)

private val DemoStaffSubmissions = listOf(
    StaffSubmissionSummary("s1", "سارا محمدی", "باریستا ارشد", targetShifts = 5, offDays = 2, submitted = true),
    StaffSubmissionSummary("s2", "نیما کریمی", "باریستا", targetShifts = 6, offDays = 1, submitted = true),
    StaffSubmissionSummary("s3", "مهسا احمدی", "صندوقدار و سالن", targetShifts = 5, offDays = 2, submitted = true),
    StaffSubmissionSummary("s4", "پارسا نادری", "کمک‌باریستا", targetShifts = 4, offDays = 3, submitted = false),
)

@Composable
fun ManagerDashboardScreen(
    user: AuthenticatedUser,
    darkTheme: Boolean,
    onThemeToggle: () -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val cafe = LocalCafeColors.current
    val week = remember { schedulingWeek(currentEpochMillis()) }
    val submittedCount = DemoStaffSubmissions.count { it.submitted }

    Column(modifier = modifier.fillMaxSize().background(scheme.background)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(scheme.background)
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "پنل مدیریت شیفت",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${user.displayName} • ${week.rangeLabel}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = cafe.mutedForeground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                CafeIconAction(
                    icon = if (darkTheme) CafeIcons.Sun else CafeIcons.Moon,
                    label = if (darkTheme) "حالت روشن" else "حالت تیره",
                    fill = cafe.tile,
                    ink = scheme.onSurface,
                    onClick = onThemeToggle,
                    modifier = Modifier.size(36.dp),
                    borderColor = cafe.tileBorder,
                )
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

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        ) {
            item(key = "overview") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = cafe.card,
                    contentColor = scheme.onSurface,
                    border = BorderStroke(1.dp, cafe.border),
                    tonalElevation = 0.dp,
                    shadowElevation = 2.dp,
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "وضعیت ثبت برنامهٔ هفته",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            )
                            Text(
                                text = "${submittedCount.persianDigits()} از ${DemoStaffSubmissions.size.persianDigits()} نفر",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = scheme.primary,
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = if (week.isLocked) CafeIcons.Lock else CafeIcons.Clock,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = if (week.isLocked) cafe.warningForeground else cafe.mutedForeground,
                            )
                            Text(
                                text = week.statusLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = if (week.isLocked) cafe.warningForeground else cafe.mutedForeground,
                            )
                        }
                    }
                }
            }

            items(DemoStaffSubmissions, key = { it.id }) { staff ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = cafe.card,
                    contentColor = scheme.onSurface,
                    border = BorderStroke(1.dp, cafe.border),
                    tonalElevation = 0.dp,
                    shadowElevation = 2.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = staff.name,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "${staff.roleTitle} • ${staff.targetShifts.persianDigits()} شیفت",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = cafe.mutedForeground,
                                )
                                RestDayCount(staff.offDays.persianDigits(), color = cafe.mutedForeground)
                            }
                        }
                        val pillFill = if (staff.submitted) cafe.selectedTile else cafe.warning
                        val pillInk = if (staff.submitted) scheme.onPrimary else cafe.warningForeground
                        val pillText = if (staff.submitted) "ثبت شده" else "در انتظار ثبت"
                        Text(
                            text = pillText,
                            color = pillInk,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            modifier = Modifier
                                .background(pillFill, RoundedCornerShape(999.dp))
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
            }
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
