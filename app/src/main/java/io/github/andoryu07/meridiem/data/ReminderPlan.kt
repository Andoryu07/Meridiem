package io.github.andoryu07.meridiem.data

import java.time.LocalDate
import java.time.ZoneId

/** Works out when reminders should fire. No Android types, so it can be unit tested. */
object ReminderPlan {
    fun fireTimes(task: Task, zone: ZoneId): List<Long> {
        if (task.done) return emptyList()
        val due = task.due?.atZone(zone)?.toInstant()?.toEpochMilli()
        val times = due?.let { at -> task.reminderOffsets.map { at - it * 60_000L } }.orEmpty()
        return times + listOfNotNull(task.snoozeUntil)
    }

    /** Tasks with a reminder in the window `(from, to]`. */
    fun dueBetween(tasks: List<Task>, from: Long, to: Long, zone: ZoneId): List<Task> =
        tasks.filter { task -> fireTimes(task, zone).any { it > from && it <= to } }

    fun nextAfter(tasks: List<Task>, after: Long, zone: ZoneId): Long? =
        tasks.flatMap { fireTimes(it, zone) }.filter { it > after }.minOrNull()

    /** Next time [minute] of the day comes around after [after]. */
    fun nextDaily(minute: Int, after: Long, zone: ZoneId): Long {
        val day = java.time.Instant.ofEpochMilli(after).atZone(zone).toLocalDate()
        fun at(d: LocalDate) = d.atTime(minute / 60, minute % 60).atZone(zone).toInstant().toEpochMilli()
        return at(day).takeIf { it > after } ?: at(day.plusDays(1))
    }
}
