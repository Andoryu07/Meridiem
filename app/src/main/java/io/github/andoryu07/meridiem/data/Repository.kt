package io.github.andoryu07.meridiem.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.LocalDateTime

/** Everything needed to put a task back the way it was. */
data class UndoToken(
    val before: TaskItem,
    /** Row created for the finished occurrence of a repeating task. */
    val historyId: Long? = null,
    /** The task as it now stands in the sky, when this was a completion. */
    val finished: Task? = null,
)

class Repository(private val db: MeridiemDb, private val hooks: Hooks) {
    /** Reminders and widgets follow every change made here. */
    interface Hooks {
        suspend fun beforeChange()
        suspend fun afterChange()
    }

    private val dao = db.dao()

    val items: Flow<List<TaskItem>> = dao.observeAll()
    val lists: Flow<List<TaskList>> = dao.observeLists()

    suspend fun all() = dao.all()
    suspend fun allLists() = dao.lists()
    suspend fun item(id: Long) = dao.item(id)

    private suspend fun <T> change(block: suspend () -> T): T {
        hooks.beforeChange()
        val result = db.withTransaction { block() }
        hooks.afterChange()
        return result
    }

    suspend fun save(task: Task, steps: List<Step>): Long = change {
        val clean = task.copy(snoozeUntil = null)
        val id = if (clean.id == 0L) dao.insert(clean) else clean.id.also { dao.upsert(clean) }
        dao.deleteSteps(id)
        dao.insertSteps(
            steps.filter { it.title.isNotBlank() }.mapIndexed { i, s -> s.copy(id = 0, taskId = id, position = i) },
        )
        id
    }

    suspend fun complete(id: Long, now: LocalDateTime = LocalDateTime.now()): UndoToken? = change {
        val item = dao.item(id)?.takeIf { !it.task.done } ?: return@change null
        val task = item.task
        val stamp = System.currentTimeMillis()
        val rule = task.repeatRule
        val finished = task.copy(done = true, completedAt = stamp, repeat = null, snoozeUntil = null)
        if (rule == null) {
            dao.upsert(finished)
            UndoToken(item, finished = finished)
        } else {
            val historyId = dao.insert(finished.copy(id = 0))
            dao.insertSteps(item.steps.map { it.copy(id = 0, taskId = historyId) })
            val due = task.date ?: now.toLocalDate()
            val next = rule.nextAfterCompletion(due, task.minute, now)
            dao.upsert(task.copy(day = next.toEpochDay(), snoozeUntil = null))
            dao.insertSteps(item.steps.map { it.copy(done = false) })
            UndoToken(item, historyId, finished.copy(id = historyId))
        }
    }

    suspend fun reopen(id: Long) = change {
        dao.item(id)?.let { dao.upsert(it.task.copy(done = false, completedAt = null)) }
        Unit
    }

    suspend fun delete(id: Long): UndoToken? = change {
        val item = dao.item(id) ?: return@change null
        dao.deleteTask(id)
        dao.deleteSteps(id)
        UndoToken(item)
    }

    suspend fun moveTo(id: Long, date: LocalDate): UndoToken? = change {
        val item = dao.item(id) ?: return@change null
        dao.upsert(item.task.copy(day = date.toEpochDay(), snoozeUntil = null))
        UndoToken(item)
    }

    suspend fun undo(token: UndoToken) = change {
        token.historyId?.let {
            dao.deleteTask(it)
            dao.deleteSteps(it)
        }
        dao.upsert(token.before.task)
        dao.deleteSteps(token.before.task.id)
        dao.insertSteps(token.before.steps)
    }

    suspend fun setStepDone(id: Long, done: Boolean) = change { dao.setStepDone(id, done) }

    suspend fun snooze(id: Long, minutes: Int) = change {
        dao.snooze(id, System.currentTimeMillis() + minutes * 60_000L)
    }

    suspend fun saveList(list: TaskList): Long = change { dao.upsertList(list) }

    suspend fun deleteList(id: Long) = change {
        dao.clearList(id)
        dao.deleteList(id)
    }

    suspend fun replaceAll(backup: Backup) = change {
        dao.wipeSteps()
        dao.wipeTasks()
        dao.wipeLists()
        backup.lists.forEach { dao.upsertList(it) }
        backup.items.forEach { dao.insert(it.task) }
        dao.insertSteps(backup.items.flatMap { it.steps })
    }
}
