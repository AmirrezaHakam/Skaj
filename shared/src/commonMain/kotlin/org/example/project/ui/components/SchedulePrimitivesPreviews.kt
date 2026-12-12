package org.example.project.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import org.example.project.ui.theme.CafeTheme

@Composable
private fun Gallery(dark: Boolean, content: @Composable () -> Unit) {
    CafeTheme(darkTheme = dark) {
        Column(
            modifier = Modifier.background(MaterialTheme.colorScheme.background).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) { content() }
    }
}

@Composable
private fun DayExample(shifts: Set<Shift>, off: Boolean = false, expanded: Boolean = false) {
    DayShiftCard(
        day = Weekday.Saturday, dateLabel = "۲۸ آذر", showError = true, selectedShifts = shifts, off = off, noteExpanded = expanded,
        note = if (expanded) "صبح زود در دسترسم." else "",
        onShiftChange = { _, _ -> }, onOffChange = {}, onNoteExpandedChange = {}, onNoteChange = {},
    )
}

@Composable
private fun WeekendExamples(unlocked: Boolean, note: String = "") {
    for (day in WeekendDay.entries) {
        LockedWeekendCard(
            day, unlocked, note, onSpecialConditionsChange = {}, onNoteChange = {},
            dateLabel = if (day == WeekendDay.Thursday) "۳ دی" else "۴ دی", showError = true,
            selectedShifts = if (unlocked) setOf(Shift.Open) else emptySet(),
        )
    }
}

@Preview(name = "Shift count · light", widthDp = 360)
@Composable
private fun CountLightPreview() {
    Gallery(dark = false) { for (count in 4..6) ShiftCountSegmentedControl(count, onCountChange = {}) }
}

@Preview(name = "Shift count · dark", widthDp = 360)
@Composable
private fun CountDarkPreview() {
    Gallery(dark = true) { for (count in 4..6) ShiftCountSegmentedControl(count, onCountChange = {}) }
}

@Preview(name = "Weekday · valid · light", widthDp = 360)
@Composable
private fun ValidLightPreview() {
    Gallery(dark = false) { DayExample(setOf(Shift.Morning, Shift.Mid), expanded = true) }
}

@Preview(name = "Weekday · valid · dark", widthDp = 360)
@Composable
private fun ValidDarkPreview() {
    Gallery(dark = true) { DayExample(setOf(Shift.Morning, Shift.Mid), expanded = true) }
}

@Preview(name = "Weekday · one shift · light", widthDp = 360)
@Composable
private fun OneShiftLightPreview() {
    Gallery(dark = false) { DayExample(setOf(Shift.Night)) }
}

@Preview(name = "Weekday · one shift · dark", widthDp = 360)
@Composable
private fun OneShiftDarkPreview() {
    Gallery(dark = true) { DayExample(setOf(Shift.Night)) }
}

@Preview(name = "Weekday · off · light", widthDp = 360)
@Composable
private fun OffLightPreview() {
    Gallery(dark = false) { DayExample(emptySet(), off = true) }
}

@Preview(name = "Weekday · off · dark", widthDp = 360)
@Composable
private fun OffDarkPreview() {
    Gallery(dark = true) { DayExample(emptySet(), off = true) }
}

@Preview(name = "Thu and Fri · locked · light", widthDp = 360)
@Composable
private fun LockedLightPreview() {
    Gallery(dark = false) { WeekendExamples(unlocked = false) }
}

@Preview(name = "Thu and Fri · locked · dark", widthDp = 360)
@Composable
private fun LockedDarkPreview() {
    Gallery(dark = true) { WeekendExamples(unlocked = false) }
}

@Preview(name = "Thu and Fri · missing note · light", widthDp = 360)
@Composable
private fun MissingNoteLightPreview() {
    Gallery(dark = false) { WeekendExamples(unlocked = true) }
}

@Preview(name = "Thu and Fri · missing note · dark", widthDp = 360)
@Composable
private fun MissingNoteDarkPreview() {
    Gallery(dark = true) { WeekendExamples(unlocked = true) }
}

@Preview(name = "Thu and Fri · valid · light", widthDp = 360)
@Composable
private fun WeekendValidLightPreview() {
    Gallery(dark = false) { WeekendExamples(unlocked = true, note = "تنها در شیفت شب در دسترسم.") }
}

@Preview(name = "Thu and Fri · valid · dark", widthDp = 360)
@Composable
private fun WeekendValidDarkPreview() {
    Gallery(dark = true) { WeekendExamples(unlocked = true, note = "تنها در شیفت شب در دسترسم.") }
}

@Preview(name = "Footer · valid · light", widthDp = 360)
@Composable
private fun FooterValidLightPreview() {
    Gallery(dark = false) { ValidationFooterBar(null, onSubmit = {}) }
}

@Preview(name = "Footer · valid · dark", widthDp = 360)
@Composable
private fun FooterValidDarkPreview() {
    Gallery(dark = true) { ValidationFooterBar(null, onSubmit = {}) }
}

@Preview(name = "Footer · invalid · light", widthDp = 360)
@Composable
private fun FooterInvalidLightPreview() {
    Gallery(dark = false) { ValidationFooterBar("حداقل ۲ شیفت انتخاب کنید.", onSubmit = {}) }
}

@Preview(name = "Footer · invalid · dark", widthDp = 360)
@Composable
private fun FooterInvalidDarkPreview() {
    Gallery(dark = true) { ValidationFooterBar("حداقل ۲ شیفت انتخاب کنید.", onSubmit = {}) }
}
