package io.github.andoryu07.meridiem.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.andoryu07.meridiem.R
import io.github.andoryu07.meridiem.core.TimeBand
import io.github.andoryu07.meridiem.data.TaskItem
import io.github.andoryu07.meridiem.data.TaskList
import java.time.LocalDateTime

/** Which tasks a list page shows. */
sealed interface ListPage {
    data object All : ListPage
    data object NoDate : ListPage
    data object Loose : ListPage
    data class One(val id: Long) : ListPage
}

private fun ListPage.matches(item: TaskItem) = when (this) {
    ListPage.All -> true
    ListPage.NoDate -> item.task.day == null
    ListPage.Loose -> item.task.listId == null
    is ListPage.One -> item.task.listId == id
}

@Composable
fun ListsScreen(
    items: List<TaskItem>, lists: List<TaskList>, now: LocalDateTime, actions: RowActions, bottomInset: PaddingValues,
    onOpen: (ListPage) -> Unit, onSaveList: (TaskList) -> Unit,
) {
    val tones = LocalTones.current
    var query by rememberSaveable { mutableStateOf("") }
    var creating by remember { mutableStateOf(false) }
    val open = items.filter { !it.task.done }

    Column(Modifier.fillMaxSize().background(tones.bg).statusBarsPadding()) {
        Row(
            Modifier.padding(horizontal = 20.dp, vertical = 12.dp).fillMaxWidth().heightIn(min = 52.dp)
                .clip(RoundedCornerShape(18.dp)).background(tones.surface).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Glyph(R.drawable.ic_search, null, 22.dp, tones.muted)
            BasicTextField(
                query, { query = it }, Modifier.weight(1f).padding(horizontal = 10.dp).semantics { contentDescription = "Search tasks" },
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = tones.ink), cursorBrush = SolidColor(tones.ink), singleLine = true,
                decorationBox = { inner ->
                    Box {
                        if (query.isEmpty()) Text("Search tasks, notes and steps", style = MaterialTheme.typography.bodyLarge, color = tones.muted)
                        inner()
                    }
                },
            )
            if (query.isNotEmpty()) GlyphButton(R.drawable.ic_close, "Clear search", tones.muted) { query = "" }
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = bottomInset) {
            if (query.isNotBlank()) {
                val q = query.trim()
                val hits = items.filter { (t, steps) ->
                    t.title.contains(q, true) || t.notes.contains(q, true) || steps.any { it.title.contains(q, true) }
                }.sortedWith(compareBy({ it.task.done }, { it.task.day ?: Long.MAX_VALUE }, { it.task.minute ?: 1440 }))
                if (hits.isEmpty()) item { EmptyNote("No matches", "Nothing mentions “$q”.") }
                tasks(hits, now, actions, showDay = true)
            } else {
                item { ListLine("🌍", "Everything", open.size) { onOpen(ListPage.All) } }
                item { ListLine("🌫️", "No date yet", open.count { it.task.day == null }) { onOpen(ListPage.NoDate) } }
                item { SectionHeader("Lists", color = tones.ink, trailing = "New list", onTrailing = { creating = true }) }
                items(lists, key = { it.id }) { list ->
                    ListLine(list.emoji, list.name, open.count { it.task.listId == list.id }) { onOpen(ListPage.One(list.id)) }
                }
                item { ListLine("🍃", "Not in a list", open.count { it.task.listId == null }) { onOpen(ListPage.Loose) } }
            }
        }
    }
    if (creating) ListDialog(null, { creating = false }) { name, emoji -> onSaveList(TaskList(name = name, emoji = emoji, position = lists.size)) }
}

@Composable
private fun ListLine(emoji: String, name: String, count: Int, onClick: () -> Unit) {
    val tones = LocalTones.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 60.dp).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(tones.raised), contentAlignment = Alignment.Center) {
            Text(emoji, fontSize = 20.sp)
        }
        Text(name, Modifier.weight(1f).padding(horizontal = 14.dp), style = MaterialTheme.typography.titleMedium, color = tones.ink)
        if (count > 0) Text("$count", style = MaterialTheme.typography.titleLarge, color = tones.muted)
    }
}

@Composable
fun ListPageScreen(
    page: ListPage, items: List<TaskItem>, lists: List<TaskList>, now: LocalDateTime, actions: RowActions, bottomInset: PaddingValues,
    onBack: () -> Unit, onSaveList: (TaskList) -> Unit, onDeleteList: (Long) -> Unit,
) {
    val tones = LocalTones.current
    val list = (page as? ListPage.One)?.let { p -> lists.firstOrNull { it.id == p.id } }
    var editing by remember { mutableStateOf(false) }
    val title = when (page) {
        ListPage.All -> "Everything"
        ListPage.NoDate -> "No date yet"
        ListPage.Loose -> "Not in a list"
        is ListPage.One -> list?.let { "${it.emoji} ${it.name}" }.orEmpty()
    }
    val today = now.toLocalDate()
    val order = compareBy<TaskItem>({ it.task.day ?: Long.MAX_VALUE }, { it.task.minute ?: 1440 }, { !it.task.starred })
    val open = items.filter { !it.task.done && page.matches(it) }.sortedWith(order)
    val done = items.filter { it.task.done && page.matches(it) }.sortedByDescending { it.task.completedAt }.take(50)
    val groups = open.groupBy {
        val d = it.task.date
        when {
            d == null -> "No date"
            it.task.isLate(now) -> "Past due"
            d == today -> "Today"
            d == today.plusDays(1) -> "Tomorrow"
            d < today.plusDays(7) -> "This week"
            else -> "Later"
        }
    }

    Column(Modifier.fillMaxSize().background(tones.bg).statusBarsPadding()) {
        Row(Modifier.padding(start = 6.dp, end = 12.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            GlyphButton(R.drawable.ic_left, "Back", onClick = onBack)
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.displaySmall, color = tones.ink, maxLines = 1)
            if (list != null) Pill("Edit") { editing = true }
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = bottomInset) {
            if (open.isEmpty()) item { EmptyNote("Nothing open here", "Tap + to add a task.") }
            groups.forEach { (name, group) ->
                item(key = "g-$name") {
                    SectionHeader(name, color = if (name == "Past due") tones.late else tones.muted)
                }
                tasks(group, now, actions, showDay = name in setOf("Past due", "This week", "Later"))
            }
            if (done.isNotEmpty()) {
                item(key = "done") { SectionHeader("Finished") }
                tasks(done, now, actions)
            }
        }
    }
    if (editing && list != null) {
        ListDialog(list, { editing = false }, onDelete = {
            onDeleteList(list.id)
            onBack()
        }) { name, emoji -> onSaveList(list.copy(name = name, emoji = emoji)) }
    }
}

private val emojis = listOf(
    "🏡", "💼", "🎓", "🛒", "💪", "🩺", "💰", "✈️", "🎨", "🎵", "📚", "🍳",
    "🐾", "🌱", "🔧", "🎮", "🎁", "❤️", "☕", "🧹", "📷", "🚗", "⚽", "✨",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ListDialog(list: TaskList?, onDismiss: () -> Unit, onDelete: (() -> Unit)? = null, onSave: (String, String) -> Unit) {
    val tones = LocalTones.current
    var name by remember { mutableStateOf(list?.name.orEmpty()) }
    var emoji by remember { mutableStateOf(list?.emoji ?: emojis.last()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (list == null) "New list" else "Edit list", style = MaterialTheme.typography.headlineMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    emojis.forEach {
                        Box(
                            Modifier.size(40.dp).clip(RoundedCornerShape(12.dp))
                                .background(if (it == emoji) TimeBand.MIDDAY.solid else tones.raised)
                                .clickable(role = Role.RadioButton) { emoji = it },
                            contentAlignment = Alignment.Center,
                        ) { Text(it, fontSize = 18.sp) }
                    }
                }
                if (onDelete != null) {
                    TextButton({
                        onDismiss()
                        onDelete()
                    }) { Text("Delete list, keep its tasks", color = tones.late) }
                }
            }
        },
        confirmButton = {
            TextButton({
                onSave(name.trim(), emoji)
                onDismiss()
            }, enabled = name.isNotBlank()) { Text(if (list == null) "Create list" else "Save") }
        },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
    )
}
