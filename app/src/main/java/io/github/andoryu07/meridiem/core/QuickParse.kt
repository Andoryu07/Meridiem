package io.github.andoryu07.meridiem.core

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.TemporalAdjusters

enum class ParsedField { DATE, TIME, REPEAT, LIST, STAR }

data class ParsedTask(
    val title: String,
    val date: LocalDate? = null,
    val minute: Int? = null,
    val repeat: Repeat? = null,
    val listName: String? = null,
    val starred: Boolean = false,
    /** Which characters of the input each value came from. */
    val spans: Map<ParsedField, List<IntRange>> = emptyMap(),
)

/** Reads dates, times, repeats, `#lists` and `!` out of what the user typed. */
object QuickParse {
    private val days = DayOfWeek.entries.associateBy { it.name.lowercase() }
    private const val DAY = "monday|tuesday|wednesday|thursday|friday|saturday|sunday"
    private val months = listOf("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec")
    private const val MONTH =
        "(jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)(?:uary|ruary|ch|il|e|y|ust|tember|ober|ember)?"

    private fun rx(pattern: String) = Regex("(?<![\\p{L}\\p{N}#])(?:$pattern)(?![\\p{L}\\p{N}])", RegexOption.IGNORE_CASE)

    private val everyDays = rx("every ((?:$DAY)(?:(?:,? and |, ?| )(?:$DAY))*)")
    private val everyN = rx("every (?:(\\d{1,2}|other) )?(day|week|month|year)s?")
    private val everyWeekday = rx("every weekday|weekdays")
    private val adverb = rx("daily|weekly|monthly|yearly")

    private val inN = rx("in (\\d{1,3}|an?) (minute|min|hour|day|week|month)s?")
    private val dayWord = rx("day after tomorrow|today|tomorrow|tmrw|tonight")
    private val weekday = rx("(?:(next|on|this) )?($DAY)")
    private val dayMonth = rx("(?:on )?(\\d{1,2})(?:st|nd|rd|th)? $MONTH(?: (\\d{4}))?")
    private val monthDay = rx("(?:on )?$MONTH (\\d{1,2})(?:st|nd|rd|th)?(?:,? (\\d{4}))?")
    private val iso = rx("(\\d{4})-(\\d{2})-(\\d{2})")
    private val dotted = Regex("(?<![\\p{L}\\p{N}.])(\\d{1,2})\\. ?(\\d{1,2})\\.(?: ?(\\d{4}))?(?![\\p{L}\\p{N}])")

    private val clock = rx("(?:at )?([01]?\\d|2[0-3]):([0-5]\\d) ?(am|pm)?")
    private val amPm = rx("(?:at )?(1[0-2]|0?[1-9]) ?(am|pm)")
    private val atHour = rx("at ([01]?\\d|2[0-3])")
    private val timeWord = rx("(?:at )?(noon|midnight)|(?:in the )(morning|afternoon|evening)")

    private val list = Regex("(?<!\\S)#([\\p{L}\\p{N}_-]+)")
    private val star = Regex("(?<!\\S)!+(?!\\S)")

    fun parse(input: String, now: LocalDateTime, ignore: Set<ParsedField> = emptySet()): ParsedTask {
        val today = now.toLocalDate()
        val spans = mutableMapOf<ParsedField, MutableList<IntRange>>()
        // Matched text is blanked so that a later rule can't read it again.
        val text = StringBuilder(input)
        fun take(field: ParsedField, range: IntRange) {
            spans.getOrPut(field) { mutableListOf() } += range
            for (i in range) text[i] = '\u0000'
        }

        var date: LocalDate? = null
        var minute: Int? = null
        var repeat: Repeat? = null
        var listName: String? = null
        var starred = false

        if (ParsedField.LIST !in ignore) list.find(text)?.let {
            listName = it.groupValues[1]
            take(ParsedField.LIST, it.range)
        }
        if (ParsedField.STAR !in ignore) star.find(text)?.let {
            starred = true
            take(ParsedField.STAR, it.range)
        }

        if (ParsedField.REPEAT !in ignore) {
            val byDay = everyDays.find(text)
            val weekdays = everyWeekday.find(text)
            val interval = everyN.find(text)
            val word = adverb.find(text)
            when {
                byDay != null -> {
                    val set = Regex(DAY, RegexOption.IGNORE_CASE).findAll(byDay.groupValues[1])
                        .map { days.getValue(it.value.lowercase()) }.toSet()
                    repeat = Repeat(Repeat.Unit.WEEK, days = set)
                    take(ParsedField.REPEAT, byDay.range)
                }
                weekdays != null -> {
                    repeat = Repeat(Repeat.Unit.WEEK, days = DayOfWeek.entries.take(5).toSet())
                    take(ParsedField.REPEAT, weekdays.range)
                }
                interval != null -> {
                    val n = interval.groupValues[1].let { if (it.equals("other", true)) 2 else it.toIntOrNull() ?: 1 }
                    val unit = Repeat.Unit.entries.first { it.noun == interval.groupValues[2].lowercase() }
                    repeat = Repeat(unit, n.coerceAtLeast(1))
                    take(ParsedField.REPEAT, interval.range)
                }
                word != null -> {
                    val unit = when (word.value.lowercase()) {
                        "daily" -> Repeat.Unit.DAY
                        "weekly" -> Repeat.Unit.WEEK
                        "monthly" -> Repeat.Unit.MONTH
                        else -> Repeat.Unit.YEAR
                    }
                    repeat = Repeat(unit)
                    take(ParsedField.REPEAT, word.range)
                }
            }
        }

        if (ParsedField.DATE !in ignore) {
            fun safeDate(year: String, month: Int, day: String): LocalDate? = runCatching {
                val explicit = year.toIntOrNull()
                val parsed = LocalDate.of(explicit ?: today.year, month, day.toInt())
                if (explicit == null && parsed < today) parsed.plusYears(1) else parsed
            }.getOrNull()

            fun attempt(match: MatchResult?, build: (MatchResult) -> LocalDate?) {
                if (date != null || match == null) return
                build(match)?.let {
                    date = it
                    take(ParsedField.DATE, match.range)
                }
            }
            attempt(iso.find(text)) { m -> runCatching { LocalDate.parse(m.value) }.getOrNull() }
            attempt(dotted.find(text)) { m -> safeDate(m.groupValues[3], m.groupValues[2].toInt(), m.groupValues[1]) }
            attempt(dayMonth.find(text)) { m ->
                safeDate(m.groupValues[3], months.indexOf(m.groupValues[2].lowercase()) + 1, m.groupValues[1])
            }
            attempt(monthDay.find(text)) { m ->
                safeDate(m.groupValues[3], months.indexOf(m.groupValues[1].lowercase()) + 1, m.groupValues[2])
            }
            attempt(inN.find(text)) { m ->
                val n = m.groupValues[1].toLongOrNull() ?: 1
                when (m.groupValues[2].lowercase()) {
                    "day" -> today.plusDays(n)
                    "week" -> today.plusWeeks(n)
                    "month" -> today.plusMonths(n)
                    else -> if (ParsedField.TIME in ignore) null else {
                        val at = if (m.groupValues[2].lowercase() == "hour") now.plusHours(n) else now.plusMinutes(n)
                        minute = at.hour * 60 + at.minute
                        at.toLocalDate()
                    }
                }
            }
            attempt(dayWord.find(text)) { m ->
                when (m.value.lowercase()) {
                    "today" -> today
                    "tonight" -> {
                        if (ParsedField.TIME !in ignore) minute = 20 * 60
                        today
                    }
                    "day after tomorrow" -> today.plusDays(2)
                    else -> today.plusDays(1)
                }
            }
            attempt(weekday.find(text)) { m ->
                val day = days.getValue(m.groupValues[2].lowercase())
                if (m.groupValues[1].equals("this", true)) today.with(TemporalAdjusters.nextOrSame(day))
                else today.with(TemporalAdjusters.next(day))
            }
        }

        if (ParsedField.TIME !in ignore) {
            val exact = clock.find(text)
            val half = amPm.find(text)
            val hour = atHour.find(text)
            val word = timeWord.find(text)
            fun to24(h: Int, suffix: String) = when (suffix.lowercase()) {
                "am" -> h % 12
                "pm" -> if (h < 12) h + 12 else h
                else -> h
            }
            when {
                exact != null -> {
                    minute = to24(exact.groupValues[1].toInt(), exact.groupValues[3]) * 60 + exact.groupValues[2].toInt()
                    take(ParsedField.TIME, exact.range)
                }
                half != null -> {
                    minute = to24(half.groupValues[1].toInt(), half.groupValues[2]) * 60
                    take(ParsedField.TIME, half.range)
                }
                hour != null -> {
                    minute = hour.groupValues[1].toInt() * 60
                    take(ParsedField.TIME, hour.range)
                }
                word != null -> {
                    minute = when (word.groupValues[1].lowercase() + word.groupValues[2].lowercase()) {
                        "noon" -> 12 * 60
                        "midnight" -> 0
                        "morning" -> 8 * 60
                        "afternoon" -> 15 * 60
                        else -> 19 * 60
                    }
                    take(ParsedField.TIME, word.range)
                }
            }
        }

        // A repeat or a bare time still needs a first day.
        if (date == null && ParsedField.DATE !in ignore) {
            val rule = repeat
            val passed = minute?.let { it <= now.hour * 60 + now.minute } ?: false
            date = when {
                rule != null && rule.days.isNotEmpty() ->
                    if (today.dayOfWeek in rule.days && !passed) today else rule.next(today)
                rule != null -> if (passed) today.plusDays(1) else today
                minute != null -> if (passed) today.plusDays(1) else today
                else -> null
            }
        }

        val title = text.toString().replace("\u0000", "").replace(Regex("\\s+"), " ").trim().trimEnd(',')
        return ParsedTask(title, date, minute, repeat, listName, starred, spans)
    }
}
