package io.github.andoryu07.meridiem

import io.github.andoryu07.meridiem.core.Repeat
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime

class RepeatTest {
    private val friday = LocalDate.of(2026, 12, 25)

    @Test fun roundTrips() {
        listOf(
            Repeat(Repeat.Unit.DAY, 3),
            Repeat(Repeat.Unit.WEEK, 2, setOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY)),
            Repeat(Repeat.Unit.MONTH, 1, anchorDay = 31),
            Repeat(Repeat.Unit.YEAR, 1, anchorDay = 29),
        ).forEach { assertEquals(it, Repeat.decode(it.encode())) }
    }

    @Test fun weeklyPicksNextListedDay() {
        val rule = Repeat(Repeat.Unit.WEEK, 1, setOf(DayOfWeek.MONDAY, DayOfWeek.SUNDAY))
        assertEquals(LocalDate.of(2026, 12, 27), rule.next(friday))
        assertEquals(LocalDate.of(2026, 12, 28), rule.next(LocalDate.of(2026, 12, 27)))
    }

    @Test fun everyOtherWeekSkipsAWeek() {
        val rule = Repeat(Repeat.Unit.WEEK, 2, setOf(DayOfWeek.FRIDAY))
        assertEquals(LocalDate.of(2027, 1, 8), rule.next(friday))
    }

    @Test fun monthEndReturnsToAnchor() {
        val rule = Repeat(Repeat.Unit.MONTH, 1, anchorDay = 31)
        val feb = rule.next(LocalDate.of(2027, 1, 31))
        assertEquals(LocalDate.of(2027, 2, 28), feb)
        assertEquals(LocalDate.of(2027, 3, 31), rule.next(feb))
    }

    @Test fun completionSkipsMissedDays() {
        val daily = Repeat(Repeat.Unit.DAY)
        val now = LocalDateTime.of(2026, 12, 25, 12, 0)
        assertEquals(friday.plusDays(1), daily.nextAfterCompletion(friday.minusDays(4), 9 * 60, now))
        assertEquals(friday, daily.nextAfterCompletion(friday.minusDays(4), 18 * 60, now))
        assertEquals(friday.plusDays(1), daily.nextAfterCompletion(friday, 18 * 60, now))
    }

    @Test fun describes() {
        assertEquals("Every weekday", Repeat(Repeat.Unit.WEEK, 1, DayOfWeek.entries.take(5).toSet()).describe())
        assertEquals("Every 2 days", Repeat(Repeat.Unit.DAY, 2).describe())
        assertEquals("Every Mon, Thu", Repeat(Repeat.Unit.WEEK, 1, setOf(DayOfWeek.THURSDAY, DayOfWeek.MONDAY)).describe())
    }
}
