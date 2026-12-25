package io.github.andoryu07.meridiem.data

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import io.github.andoryu07.meridiem.core.Repeat
import io.github.andoryu07.meridiem.core.TimeBand
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Dates and times are wall-clock values: a task at 9:00 stays at 9:00 when the
 * phone changes time zone.
 */
@Entity(tableName = "tasks", indices = [Index("listId"), Index("done")])
data class Task(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val notes: String = "",
    val listId: Long? = null,
    /** Epoch day, or null when no date is set. */
    val day: Long? = null,
    /** Minute of the day, or null for "anytime". */
    val minute: Int? = null,
    val repeat: String? = null,
    /** Comma-separated minutes before the due time. */
    val reminders: String = "",
    val starred: Boolean = false,
    val done: Boolean = false,
    val completedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val snoozeUntil: Long? = null,
) {
    val date: LocalDate? get() = day?.let(LocalDate::ofEpochDay)
    val due: LocalDateTime? get() = minute?.let { m -> date?.atTime(m / 60, m % 60) }
    val band: TimeBand get() = TimeBand.of(minute)
    val repeatRule: Repeat? get() = Repeat.decode(repeat)
    val reminderOffsets: List<Int> get() = reminders.split(",").mapNotNull { it.trim().toIntOrNull() }

    fun isLate(now: LocalDateTime): Boolean {
        val d = date ?: return false
        if (done) return false
        return d < now.toLocalDate() || (due?.let { it < now.withSecond(0).withNano(0) } ?: false)
    }

    fun completedAtLocal(zone: ZoneId = ZoneId.systemDefault()): LocalDateTime? =
        completedAt?.let { LocalDateTime.ofInstant(Instant.ofEpochMilli(it), zone) }
}

@Entity(tableName = "steps", indices = [Index("taskId")])
data class Step(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val taskId: Long = 0,
    val title: String,
    val done: Boolean = false,
    val position: Int = 0,
)

@Entity(tableName = "lists")
data class TaskList(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val emoji: String,
    val position: Int = 0,
)

data class TaskItem(
    @Embedded val task: Task,
    @Relation(parentColumn = "id", entityColumn = "taskId") val steps: List<Step> = emptyList(),
)
