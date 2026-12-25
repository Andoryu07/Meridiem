package io.github.andoryu07.meridiem

import io.github.andoryu07.meridiem.core.TimeBand
import io.github.andoryu07.meridiem.core.TimeText
import io.github.andoryu07.meridiem.data.DayPlan
import io.github.andoryu07.meridiem.data.ReminderPlan
import io.github.andoryu07.meridiem.data.Task
import io.github.andoryu07.meridiem.data.TaskItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

class PlanTest {
    private val now = LocalDateTime.of(2026, 12, 25, 12, 0)
    private val today = now.toLocalDate().toEpochDay()
    private fun item(id: Long, minute: Int?, day: Long? = today) =
        TaskItem(Task(id = id, title = "t$id", day = day, minute = minute))

    @Test fun bandsCoverTheWholeDay() {
        assertEquals(TimeBand.NIGHT, TimeBand.of(0))
        assertEquals(TimeBand.DAWN, TimeBand.of(300))
        assertEquals(TimeBand.MIDDAY, TimeBand.of(540))
        assertEquals(TimeBand.GOLDEN, TimeBand.of(840))
        assertEquals(TimeBand.DUSK, TimeBand.of(1319))
        assertEquals(TimeBand.NIGHT, TimeBand.of(1320))
        assertTrue((0 until 1440).none { TimeBand.of(it) == TimeBand.ANYTIME })
    }

    @Test fun splitsTheDay() {
        val plan = DayPlan.of(
            listOf(
                item(1, 9 * 60), item(2, null, today - 2), item(3, 12 * 60), item(4, 19 * 60),
                item(5, null), item(6, 8 * 60, today + 1), item(7, null, null),
            ),
            now.toLocalDate(), now,
        )
        assertEquals(listOf(2L, 1L), plan.late.map { it.task.id })
        assertEquals(listOf(TimeBand.MIDDAY, TimeBand.DUSK), plan.bands.map { it.band })
        assertEquals(3L, plan.next?.task?.id)
        assertEquals(listOf(5L), plan.anytime.map { it.task.id })
        assertEquals(5, plan.openCount)
    }

    @Test fun reminderWindowIsHalfOpen() {
        val zone = ZoneOffset.UTC
        val task = Task(id = 1, title = "t", day = today, minute = 720, reminders = "0,10")
        val due = now.toInstant(zone).toEpochMilli()
        assertEquals(listOf(due, due - 600_000), ReminderPlan.fireTimes(task, zone))
        assertEquals(1, ReminderPlan.dueBetween(listOf(task), due - 1, due, zone).size)
        assertEquals(0, ReminderPlan.dueBetween(listOf(task), due, due + 1, zone).size)
        assertEquals(due, ReminderPlan.nextAfter(listOf(task), due - 600_000, zone))
        assertNull(ReminderPlan.nextAfter(listOf(task.copy(done = true)), 0, zone))
    }

    @Test fun dailyBriefSurvivesDaylightSaving() {
        val prague = ZoneId.of("Europe/Prague")
        val after = LocalDateTime.of(2027, 3, 27, 9, 0).atZone(prague).toInstant().toEpochMilli()
        val next = ReminderPlan.nextDaily(8 * 60, after, prague)
        assertEquals(LocalDateTime.of(2027, 3, 28, 8, 0).atZone(prague).toInstant().toEpochMilli(), next)
    }

    @Test fun relativeText() {
        assertEquals("in 25 min", TimeText.relative(now.plusMinutes(25), now))
        assertEquals("2 h late", TimeText.relative(now.minusHours(2), now))
        assertEquals("in 1 h 30 min", TimeText.relative(now.plusMinutes(90), now))
        assertEquals("now", TimeText.relative(now, now))
    }
}
