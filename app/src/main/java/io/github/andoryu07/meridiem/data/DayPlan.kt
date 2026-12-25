package io.github.andoryu07.meridiem.data

import io.github.andoryu07.meridiem.core.TimeBand
import java.time.LocalDate
import java.time.LocalDateTime

/** One day's tasks, in the order they need attention. */
data class DayPlan(
    val late: List<TaskItem>,
    val bands: List<Section>,
    val anytime: List<TaskItem>,
    val done: List<TaskItem>,
) {
    data class Section(val band: TimeBand, val label: String, val items: List<TaskItem>)

    val upcoming: List<TaskItem> get() = bands.flatMap { it.items }
    val open: List<TaskItem> get() = late + upcoming + anytime
    val openCount: Int get() = late.size + bands.sumOf { it.items.size } + anytime.size
    val next: TaskItem? get() = bands.firstOrNull()?.items?.firstOrNull()

    companion object {
        private val byTime = compareBy<TaskItem>(
            { it.task.day }, { it.task.minute ?: Int.MAX_VALUE }, { !it.task.starred }, { it.task.id },
        )

        fun of(items: List<TaskItem>, day: LocalDate, now: LocalDateTime): DayPlan {
            val today = now.toLocalDate()
            val epoch = day.toEpochDay()
            val open = items.filter { !it.task.done && it.task.day != null }
            val late = if (day == today) open.filter { it.task.isLate(now) }.sortedWith(byTime) else emptyList()
            val lateIds = late.mapTo(HashSet()) { it.task.id }
            val rest = open.filter { it.task.day == epoch && it.task.id !in lateIds }.sortedWith(byTime)
            val sections = rest.filter { it.task.minute != null }
                .groupBy { item ->
                    // Night wraps around midnight, so its early hours are a section of their own.
                    val early = item.task.minute!! < TimeBand.DAWN.start
                    item.task.band to if (early) "Small hours" else item.task.band.label
                }
                .map { (key, group) -> Section(key.first, key.second, group) }
            val done = items.filter { it.task.done && it.task.completedAtLocal()?.toLocalDate() == day }
                .sortedByDescending { it.task.completedAt }
            return DayPlan(late, sections, rest.filter { it.task.minute == null }, done)
        }
    }
}
