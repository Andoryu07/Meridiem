package io.github.andoryu07.meridiem.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.andoryu07.meridiem.data.Backup
import io.github.andoryu07.meridiem.data.DayPlan
import io.github.andoryu07.meridiem.data.Prefs
import io.github.andoryu07.meridiem.data.Step
import io.github.andoryu07.meridiem.data.Task
import io.github.andoryu07.meridiem.data.TaskItem
import io.github.andoryu07.meridiem.data.TaskList
import io.github.andoryu07.meridiem.data.UndoToken
import io.github.andoryu07.meridiem.meridiem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import java.time.LocalDateTime

/** A short message at the bottom of the screen, with an optional way back. */
data class Notice(val text: String, val undo: UndoToken? = null, val key: Long = System.nanoTime())

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val meridiem = app.meridiem
    private val repo = meridiem.repo
    val prefs: StateFlow<Prefs> = meridiem.settings.prefs

    /** Null until the database has answered. */
    val items: StateFlow<List<TaskItem>?> = repo.items.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val lists: StateFlow<List<TaskList>> = repo.lists.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val notice = MutableStateFlow<Notice?>(null)

    suspend fun complete(id: Long): UndoToken? {
        meridiem.notifier.cancel(id)
        return repo.complete(id)?.also { token ->
            val next = token.before.task.takeIf { it.repeat != null }?.let { repo.item(it.id)?.task?.date }
            val text = next?.let { "Done. Next: ${io.github.andoryu07.meridiem.core.TimeText.day(it, LocalDate.now())}" } ?: "Done"
            notice.value = Notice(text, token)
        }
    }

    /** Waits until the list no longer has [task] open on its old day. */
    suspend fun awaitListed(task: Task) {
        withTimeoutOrNull(2000) {
            items.first { all -> all.orEmpty().none { it.task.id == task.id && !it.task.done && it.task.day == task.day } }
        }
    }

    suspend fun isTodayClear(): Boolean {
        val now = LocalDateTime.now()
        return DayPlan.of(repo.all(), now.toLocalDate(), now).openCount == 0
    }

    fun undo(token: UndoToken) = run {
        notice.value = null
        viewModelScope.launch { repo.undo(token) }
    }

    fun reopen(id: Long) = viewModelScope.launch { repo.reopen(id) }

    fun save(task: Task, steps: List<Step>, newList: String?) = viewModelScope.launch {
        val listId = newList?.let { repo.saveList(TaskList(name = it, emoji = "✨", position = lists.value.size)) }
        repo.save(if (listId != null) task.copy(listId = listId) else task, steps)
    }

    fun delete(id: Long) = viewModelScope.launch {
        meridiem.notifier.cancel(id)
        repo.delete(id)?.let { notice.value = Notice("Task deleted", it) }
    }

    fun toTomorrow(id: Long) = viewModelScope.launch {
        meridiem.notifier.cancel(id)
        repo.moveTo(id, LocalDate.now().plusDays(1))?.let { notice.value = Notice("Moved to tomorrow", it) }
    }

    /** Moves every late task to today, keeping times that are still ahead. */
    fun lateToToday(late: List<TaskItem>) = viewModelScope.launch {
        val now = LocalDateTime.now()
        val minute = now.hour * 60 + now.minute
        late.forEach { (task, steps) ->
            repo.save(
                task.copy(day = now.toLocalDate().toEpochDay(), minute = task.minute?.takeIf { it > minute }),
                steps,
            )
        }
        notice.value = Notice("Moved to today")
    }

    fun setStep(id: Long, done: Boolean) = viewModelScope.launch { repo.setStepDone(id, done) }
    fun saveList(list: TaskList) = viewModelScope.launch { repo.saveList(list) }
    fun deleteList(id: Long) = viewModelScope.launch { repo.deleteList(id) }

    fun setPrefs(change: (Prefs) -> Prefs) {
        meridiem.settings.update(change)
        meridiem.scope.launch { meridiem.scheduler.scheduleNext() }
    }

    fun export(uri: Uri) = viewModelScope.launch {
        val ok = runCatching {
            val json = Backup(repo.allLists(), repo.all()).toJson()
            withContext(Dispatchers.IO) {
                getApplication<Application>().contentResolver.openOutputStream(uri, "wt")!!.use { it.write(json.toByteArray()) }
            }
        }.isSuccess
        notice.value = Notice(if (ok) "Backup saved" else "Couldn't write to that file")
    }

    fun import(uri: Uri) = viewModelScope.launch {
        val text = runCatching {
            val json = withContext(Dispatchers.IO) {
                getApplication<Application>().contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() }
            }
            val backup = Backup.parse(json)
            repo.replaceAll(backup)
            "Restored ${backup.items.size} tasks"
        }.getOrDefault("That file isn't a Meridiem backup. Nothing was changed.")
        notice.value = Notice(text)
    }
}
