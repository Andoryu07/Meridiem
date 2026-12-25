package io.github.andoryu07.meridiem

import io.github.andoryu07.meridiem.data.Stats
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class StatsTest {
    private val today = LocalDate.of(2026, 12, 25)
    private fun ago(vararg days: Long) = days.map { today.minusDays(it) }

    @Test fun streakSurvivesUntilTheDayEnds() {
        assertEquals(3, Stats.of(ago(1, 2, 3), today).streak)
        assertEquals(4, Stats.of(ago(0, 0, 1, 2, 3), today).streak)
        assertEquals(0, Stats.of(ago(2, 3), today).streak)
    }

    @Test fun countsAndBest() {
        val stats = Stats.of(ago(0, 0, 9, 10, 11, 12), today)
        assertEquals(Stats(total = 6, thisWeek = 2, streak = 1, best = 4), stats)
        assertEquals(Stats(0, 0, 0, 0), Stats.of(emptyList(), today))
    }
}
