package org.example.project.domain

enum class Shift(val label: String) {
    Morning("صبح"), Mid("میانی"), Night("شب"), Open("آزاد"),
}

sealed interface ScheduleDay { val label: String }

enum class Weekday(override val label: String) : ScheduleDay {
    Saturday("شنبه"), Sunday("یکشنبه"), Monday("دوشنبه"), Tuesday("سه‌شنبه"), Wednesday("چهارشنبه"),
}

enum class WeekendDay(override val label: String) : ScheduleDay {
    Thursday("پنجشنبه"), Friday("جمعه"),
}
