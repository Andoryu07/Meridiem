package io.github.andoryu07.meridiem.data

import java.time.LocalDate

data class Stats(val total: Int, val thisWeek: Int, val streak: Int, val best: Int) {
    companion object {
        /** A streak stays alive through today until the day is over. */
        fun of(completedOn: List<LocalDate>, today: LocalDate): Stats {
            val days = completedOn.toSortedSet()
            var best = 0
            var run = 0
            var previous: LocalDate? = null
            for (day in days) {
                run = if (previous?.plusDays(1) == day) run + 1 else 1
                best = maxOf(best, run)
                previous = day
            }
            val alive = days.isNotEmpty() && days.last() >= today.minusDays(1)
            val weekStart = today.minusDays(6)
            return Stats(completedOn.size, completedOn.count { it in weekStart..today }, if (alive) run else 0, best)
        }
    }
}
