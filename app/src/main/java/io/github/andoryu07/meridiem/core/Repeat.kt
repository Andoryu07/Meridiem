package io.github.andoryu07.meridiem.core

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/** A repeat rule, stored as a short string such as `W:1:135` (every week on Mon, Wed, Fri). */
data class Repeat(
    val unit: Unit,
    val every: Int = 1,
    val days: Set<DayOfWeek> = emptySet(),
    /** Preferred day of month, so a task due on the 31st returns to the 31st after February. */
    val anchorDay: Int = 0,
) {
    enum class Unit(val code: Char, val noun: String) {
        DAY('D', "day"), WEEK('W', "week"), MONTH('M', "month"), YEAR('Y', "year")
    }

    fun encode(): String {
        val extra = when (unit) {
            Unit.WEEK -> days.sorted().joinToString("") { it.value.toString() }
            Unit.MONTH, Unit.YEAR -> anchorDay.toString()
            Unit.DAY -> ""
        }
        return "${unit.code}:$every:$extra"
    }

    /** First occurrence strictly after [date]. */
    fun next(date: LocalDate): LocalDate = when (unit) {
        Unit.DAY -> date.plusDays(every.toLong())
        Unit.WEEK -> {
            val weekdays = days.ifEmpty { setOf(date.dayOfWeek) }
            val monday = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            fun inWeek(start: LocalDate) = weekdays.map { start.plusDays(it.value - 1L) }
            inWeek(monday).filter { it > date }.minOrNull() ?: inWeek(monday.plusWeeks(every.toLong())).min()
        }
        Unit.MONTH -> YearMonth.from(date).plusMonths(every.toLong()).clampedDay(date)
        Unit.YEAR -> YearMonth.from(date).plusYears(every.toLong()).clampedDay(date)
    }

    private fun YearMonth.clampedDay(from: LocalDate): LocalDate =
        atDay((if (anchorDay > 0) anchorDay else from.dayOfMonth).coerceAtMost(lengthOfMonth()))

    /** Next occurrence after finishing the one due on [due], skipping any that already passed. */
    fun nextAfterCompletion(due: LocalDate, minute: Int?, now: LocalDateTime): LocalDate {
        val today = now.toLocalDate()
        val nowMinute = now.hour * 60 + now.minute
        var candidate = next(due)
        while (candidate < today || (candidate == today && minute != null && minute <= nowMinute)) {
            candidate = next(candidate)
        }
        return candidate
    }

    fun describe(locale: Locale = Locale.ENGLISH): String {
        val weekdays = setOf(
            DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY,
        )
        val base = if (every == 1) "Every ${unit.noun}" else "Every $every ${unit.noun}s"
        if (unit != Unit.WEEK || days.isEmpty()) return base
        if (every == 1 && days == weekdays) return "Every weekday"
        val names = days.sorted().joinToString(", ") { it.getDisplayName(TextStyle.SHORT, locale) }
        return if (every == 1) "Every $names" else "$base on $names"
    }

    companion object {
        fun decode(text: String?): Repeat? {
            val parts = text?.split(":") ?: return null
            val unit = Unit.entries.firstOrNull { it.code.toString() == parts[0] } ?: return null
            val every = parts.getOrNull(1)?.toIntOrNull()?.coerceAtLeast(1) ?: 1
            val extra = parts.getOrNull(2).orEmpty()
            return when (unit) {
                Unit.DAY -> Repeat(unit, every)
                Unit.WEEK -> Repeat(
                    unit, every,
                    extra.mapNotNull { it.digitToIntOrNull() }.filter { it in 1..7 }.map(DayOfWeek::of).toSet(),
                )
                else -> Repeat(unit, every, anchorDay = extra.toIntOrNull() ?: 0)
            }
        }
    }
}
