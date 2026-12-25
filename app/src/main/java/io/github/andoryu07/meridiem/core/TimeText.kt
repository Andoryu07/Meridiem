package io.github.andoryu07.meridiem.core

import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

object TimeText {
    private val weekday = DateTimeFormatter.ofPattern("EEEE", Locale.ENGLISH)
    private val short = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)
    private val withYear = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)

    fun clock(minute: Int, is24: Boolean): String {
        val h = minute / 60
        val m = minute % 60
        return if (is24) "%d:%02d".format(Locale.ROOT, h, m)
        else "%d:%02d %s".format(Locale.ROOT, if (h % 12 == 0) 12 else h % 12, m, if (h < 12) "AM" else "PM")
    }

    fun day(date: LocalDate, today: LocalDate): String {
        val diff = date.toEpochDay() - today.toEpochDay()
        return when {
            diff == 0L -> "Today"
            diff == 1L -> "Tomorrow"
            diff == -1L -> "Yesterday"
            diff in 2..6 -> date.format(weekday)
            date.year == today.year || diff in 0..180 -> date.format(short)
            else -> date.format(withYear)
        }
    }

    /** "in 25 min", "now", "2 h late". */
    fun relative(due: LocalDateTime, now: LocalDateTime): String {
        val minutes = Duration.between(now.withSecond(0).withNano(0), due).toMinutes()
        if (minutes == 0L) return "now"
        val span = span(kotlin.math.abs(minutes))
        return if (minutes > 0) "in $span" else "$span late"
    }

    fun span(minutes: Long): String = when {
        minutes < 60 -> "$minutes min"
        minutes < 24 * 60 -> {
            val h = minutes / 60
            val m = minutes % 60
            if (h < 4 && m >= 5) "$h h $m min" else "$h h"
        }
        minutes < 48 * 60 -> "1 day"
        else -> "${minutes / (24 * 60)} days"
    }

    fun reminder(before: Int): String = when {
        before == 0 -> "On time"
        before % (24 * 60) == 0 -> if (before == 24 * 60) "1 day before" else "${before / (24 * 60)} days before"
        before % 60 == 0 -> "${before / 60} h before"
        else -> "$before min before"
    }
}
