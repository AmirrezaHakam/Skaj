package org.example.project.ui.manager

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import org.example.project.domain.persianDigits
import org.example.project.domain.scheduling.*
import org.example.project.ui.components.isolated
import org.example.project.ui.theme.LocalCafeColors

@Suppress("DEPRECATION")
@Composable
internal fun SchedulePublishDialog(
    state: ManagerScheduleState,
    onClose: () -> Unit,
    onPublish: () -> Unit,
    onUnpublish: () -> Unit,
) {
    val cafe = LocalCafeColors.current
    val scheme = MaterialTheme.colorScheme
    val summary = remember(state.schedule, state.roster, state.submissions) {
        SchedulePublishSummary(state.schedule, state.roster, state.submissions)
    }
    val clipboard = LocalClipboardManager.current
    var notice by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(notice) {
        if (notice != null) {
            delay(2600)
            notice = null
        }
    }
    fun copy(text: String, message: String) {
        notice = try {
            clipboard.setText(AnnotatedString(text))
            message
        } catch (_: Exception) {
            "کپی انجام نشد؛ دسترسی به کلیپ‌بورد را بررسی کنید"
        }
    }

    Dialog(
        onDismissRequest = { if (!state.savingPublication) onClose() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.padding(12.dp).widthIn(max = 480.dp).fillMaxWidth().fillMaxHeight(0.92f),
            shape = RoundedCornerShape(24.dp), color = cafe.card, contentColor = scheme.onSurface,
            border = BorderStroke(1.dp, cafe.border), tonalElevation = 0.dp,
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(if (state.published) "برنامه منتشر شده" else "بازبینی پیش از انتشار",
                            style = MaterialTheme.typography.headlineMedium)
                        Text(state.week.rangeLabel, style = MaterialTheme.typography.labelMedium)
                    }
                    TextButton(onClick = onClose, enabled = !state.savingPublication) { Text("بستن") }
                }
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Metric("جایگاه تکمیل‌شده", "${summary.filledSlots.persianDigits()}/${summary.totalSlots.persianDigits()}".isolated())
                        Metric("جایگاه خالی ؟", summary.unassignedCount.persianDigits())
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Metric("کمبود نیرو", summary.understaffedBlocks.size.persianDigits())
                        Metric("ترکیب جایگزین", summary.fallbackBlocks.size.persianDigits())
                    }
                    state.continuityWarnings.forEach {
                        Text(it, color = cafe.warningForeground, style = MaterialTheme.typography.bodyMedium)
                    }
                    for ((day, plan) in state.schedule.days) {
                        plan.midPriorityNote(state.roster)?.let {
                            Text("${day.label} · $it", color = cafe.warningForeground, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    if (summary.hardConflicts.isNotEmpty()) {
                        Column(
                            Modifier.fillMaxWidth().background(cafe.warning, RoundedCornerShape(12.dp)).padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text("پیش از انتشار، این تداخل‌ها را برطرف کنید",
                                color = cafe.warningForeground, style = MaterialTheme.typography.titleSmall)
                            for (conflict in summary.hardConflicts) {
                                val slot = conflict.slot
                                Text(
                                    "${conflict.day.label} · ${slot.stationLabel()} · ${slot.timeLabel.isolated()}\n" +
                                        "${conflict.staffName} · ${conflict.reason}",
                                    color = cafe.warningForeground, style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                    }
                    for ((day, diagnostic) in summary.understaffedBlocks + summary.fallbackBlocks) {
                        Row(verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(day.label, style = MaterialTheme.typography.labelMedium)
                            StrengthBadge(diagnostic, compact = true)
                            Text(diagnostic.summary.substringBefore(" · "), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    HorizontalDivider(color = cafe.border)
                    Text("شیفت هفتگی اعضای تیم", style = MaterialTheme.typography.titleMedium)
                    summary.staffLoadDeviation.forEach { load ->
                        val delta = load.deviation
                        Row(Modifier.fillMaxWidth().background(if (delta == 0) cafe.tile else cafe.warning,
                            RoundedCornerShape(10.dp)).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(load.staff.displayName, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                            if (delta != 0) {
                                Text(if (delta < 0) "کمتر از هدف" else "بیش از هدف", Modifier.padding(end = 8.dp),
                                    style = MaterialTheme.typography.labelSmall, color = cafe.warningForeground)
                            }
                            Text("${"${load.assignedShifts.persianDigits()}/${load.targetShifts.persianDigits()}".isolated()} شیفت",
                                style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    WorkbookButton(
                        ScheduleWorkbook(state.schedule, state.roster, state.submissions, state.submissionCounts,
                            1, if (state.published) "منتشرشده" else "پیش‌نویس", branch = "شعبهٔ نمایشی"),
                        enabled = !state.savingPublication && state.roster.isNotEmpty(),
                    )
                    Text("انتشار در این نسخه فقط در پنل مدیر ثبت می‌شود.", style = MaterialTheme.typography.labelSmall)
                }
                HorizontalDivider(color = cafe.border)
                notice?.let {
                    Text(it, Modifier.fillMaxWidth().background(scheme.inverseSurface, RoundedCornerShape(10.dp))
                        .padding(8.dp), color = scheme.inverseOnSurface, style = MaterialTheme.typography.labelMedium)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(modifier = Modifier.weight(1f), contentPadding = PaddingValues(4.dp), onClick = {
                        copy(formatAsTelegramSummary(state.schedule, state.roster), "خلاصه متنی کپی شد")
                    }) { Text("کپی خلاصه متنی", style = MaterialTheme.typography.labelMedium) }
                    OutlinedButton(modifier = Modifier.weight(1f), contentPadding = PaddingValues(4.dp), onClick = {
                        copy(formatAsCsv(state.schedule, state.roster), "جدول CSV کپی شد")
                    }) { Text("کپی جدول CSV (اکسل)", style = MaterialTheme.typography.labelMedium) }
                }
                state.bannerMessage?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                if (!state.published && state.hasPublishedSchedule) {
                    TextButton(onClick = onUnpublish, enabled = !state.savingPublication) { Text("لغو انتشار نسخه قبلی") }
                }
                Button(onClick = if (state.published) onUnpublish else onPublish,
                    enabled = !state.savingPublication && (state.published || (state.schedule.continuity.available && summary.hardConflicts.isEmpty())),
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                    Text(when {
                        state.savingPublication -> "در حال ذخیره"
                        state.published -> "بازگشت به پیش‌نویس"
                        else -> "انتشار نهایی برنامه"
                    })
                }
            }
        }
    }
}

@Composable
private fun RowScope.Metric(label: String, value: String) {
    Column(Modifier.weight(1f).background(LocalCafeColors.current.tile, RoundedCornerShape(12.dp)).padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.headlineMedium)
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}
