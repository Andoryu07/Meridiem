package io.github.andoryu07.meridiem.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import io.github.andoryu07.meridiem.R
import io.github.andoryu07.meridiem.core.ParsedField
import io.github.andoryu07.meridiem.core.ParsedTask
import io.github.andoryu07.meridiem.core.QuickParse
import io.github.andoryu07.meridiem.core.Repeat
import io.github.andoryu07.meridiem.core.TimeBand
import io.github.andoryu07.meridiem.core.TimeText
import io.github.andoryu07.meridiem.data.Prefs
import io.github.andoryu07.meridiem.data.Step
import io.github.andoryu07.meridiem.data.Task
import io.github.andoryu07.meridiem.data.TaskItem
import io.github.andoryu07.meridiem.data.TaskList
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.format.TextStyle as DayStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/** What the editor was opened for. */
data class EditorRequest(val item: TaskItem? = null, val day: LocalDate? = null, val listId: Long? = null)

/**
 * The form behind the editor. For a new task every field follows the typed text
 * until it is set by hand; from then on the text no longer touches it.
 */
private class Draft(request: EditorRequest, private val prefs: Prefs, private val lists: List<TaskList>) {
    val original = request.item?.task
    private val preset = request.day
    private val presetList = request.listId
    val isNew = original == null

    var text by mutableStateOf(original?.title.orEmpty())
    var notes by mutableStateOf(original?.notes.orEmpty())
    val steps = mutableStateListOf<Step>().apply { addAll(request.item?.steps.orEmpty().sortedBy { it.position }) }

    private var byHand by mutableStateOf(if (isNew) emptySet() else ParsedField.entries.toSet())
    private var handDate by mutableStateOf(original?.date)
    private var handMinute by mutableStateOf(original?.minute)
    private var handRepeat by mutableStateOf(original?.repeatRule)
    private var handList by mutableStateOf(original?.listId)
    private var handStar by mutableStateOf(original?.starred ?: false)
    private var handReminders by mutableStateOf(original?.reminderOffsets?.toSet())

    val parsed: ParsedTask
        get() = if (isNew) QuickParse.parse(text, LocalDateTime.now(), byHand) else ParsedTask(text.trim())

    var date: LocalDate?
        get() {
            if (ParsedField.DATE in byHand) return handDate
            val p = parsed
            val today = LocalDate.now()
            return when {
                ParsedField.DATE in p.spans || preset == null -> p.date
                preset == today || p.repeat != null -> p.date ?: preset
                else -> preset
            }
        }
        set(value) {
            handDate = value
            byHand = byHand + ParsedField.DATE
            if (value == null) {
                minute = null
                repeat = null
            }
        }

    var minute: Int?
        get() = if (ParsedField.TIME in byHand) handMinute else parsed.minute
        set(value) {
            if (value != null && date == null) date = LocalDate.now()
            handMinute = value
            byHand = byHand + ParsedField.TIME
        }

    var repeat: Repeat?
        get() = if (ParsedField.REPEAT in byHand) handRepeat else parsed.repeat
        set(value) {
            if (value != null && date == null) date = LocalDate.now()
            handRepeat = value
            byHand = byHand + ParsedField.REPEAT
        }

    var listId: Long?
        get() = if (ParsedField.LIST in byHand) handList else {
            val name = parsed.listName
            if (name == null) presetList else lists.firstOrNull { it.name.replace(" ", "").equals(name, true) }?.id
        }
        set(value) {
            handList = value
            byHand = byHand + ParsedField.LIST
        }

    /** A `#name` that doesn't exist yet. It's created on save. */
    val newList: String?
        get() = if (ParsedField.LIST in byHand || listId != null) null else parsed.listName

    var starred: Boolean
        get() = if (ParsedField.STAR in byHand) handStar else parsed.starred
        set(value) {
            handStar = value
            byHand = byHand + ParsedField.STAR
        }

    var reminders: Set<Int>
        get() = handReminders ?: listOfNotNull(prefs.defaultReminder).toSet()
        set(value) {
            handReminders = value
        }

    fun toTask(): Task {
        val day = date
        val rule = repeat?.let {
            if (it.unit == Repeat.Unit.MONTH || it.unit == Repeat.Unit.YEAR) {
                it.copy(anchorDay = if (day == original?.date && it.anchorDay > 0) it.anchorDay else day?.dayOfMonth ?: 0)
            } else it
        }
        return (original ?: Task(title = "")).copy(
            title = parsed.title,
            notes = notes.trim(),
            listId = listId,
            day = day?.toEpochDay(),
            minute = minute.takeIf { day != null },
            repeat = rule?.encode().takeIf { day != null },
            reminders = if (minute != null && day != null) reminders.sorted().joinToString(",") else "",
            starred = starred,
        )
    }
}

private enum class Panel { REPEAT, REMIND, LIST }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditorSheet(
    request: EditorRequest,
    lists: List<TaskList>,
    prefs: Prefs,
    is24: Boolean,
    feedback: Feedback,
    onDismiss: () -> Unit,
    onSave: (Task, List<Step>, String?) -> Unit,
    onDelete: (Long) -> Unit,
) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val tones = LocalTones.current
    val draft = remember(request) { Draft(request, prefs, lists) }
    var panel by remember { mutableStateOf<Panel?>(null) }
    var pickDate by remember { mutableStateOf(false) }
    var pickTime by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    val today = LocalDate.now()

    fun close(then: () -> Unit = {}) {
        scope.launch {
            sheet.hide()
            onDismiss()
            then()
        }
    }
    fun save() {
        val task = draft.toTask()
        if (task.title.isBlank()) return
        val steps = draft.steps.toList()
        val newList = draft.newList
        close { onSave(task, steps, newList) }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss, sheetState = sheet, containerColor = tones.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        if (draft.isNew) LaunchedEffect(Unit) {
            delay(120)
            runCatching { focus.requestFocus() }
        }
        val date = draft.date
        val minute = draft.minute
        val band = TimeBand.of(minute)
        Column(Modifier.imePadding().navigationBarsPadding()) {
            Column(
                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Field(
                        draft.text, { draft.text = it.replace("\n", " ") },
                        hint = if (draft.isNew) "Call the dentist tomorrow 14:30" else "Task",
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.weight(1f).focusRequester(focus).semantics { contentDescription = "Task title" },
                        transform = highlight(draft.parsed, band.textColor()),
                        ime = ImeAction.Done, onIme = ::save,
                    )
                    GlyphButton(
                        R.drawable.ic_star, if (draft.starred) "Remove star" else "Mark important",
                        tint = if (draft.starred) TimeBand.GOLDEN.textColor() else tones.hairline,
                    ) { draft.starred = !draft.starred }
                }

                Row(Modifier.bleed(20.dp).horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val weekend = today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SATURDAY))
                    val monday = today.with(TemporalAdjusters.next(DayOfWeek.MONDAY))
                    val quick = listOf("Today" to today, "Tomorrow" to today.plusDays(1), "Saturday" to weekend, "Next Monday" to monday)
                        .distinctBy { it.second }
                    if (date != null && quick.none { it.second == date }) {
                        Pill(TimeText.day(date, today), true, R.drawable.ic_calendar) { pickDate = true }
                    }
                    quick.forEach { (label, day) -> Pill(label, day == date) { draft.date = day } }
                    Pill("Pick a date", icon = R.drawable.ic_calendar) { pickDate = true }
                    Pill("No date", date == null) { draft.date = null }
                }

                Column {
                    Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Row(
                            Modifier.clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClickLabel = "Set exact time") { pickTime = true }
                                .padding(vertical = 4.dp).weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Glyph(band.glyph, null, 26.dp, band.textColor())
                            Text(
                                minute?.let { TimeText.clock(it, is24) } ?: "Anytime",
                                Modifier.padding(start = 10.dp), style = MaterialTheme.typography.displaySmall, color = band.textColor(),
                            )
                            if (minute != null) {
                                Text(band.label, Modifier.padding(start = 10.dp), style = MaterialTheme.typography.bodyMedium, color = tones.muted)
                            }
                        }
                        if (minute != null) GlyphButton(R.drawable.ic_close, "Clear time", tones.muted) { draft.minute = null }
                    }
                    SkySlider(minute, is24, feedback::tick, { draft.minute = it })
                }

                Column(Modifier.clip(RoundedCornerShape(18.dp)).background(tones.bg)) {
                    fun toggle(p: Panel) { panel = if (panel == p) null else p }
                    if (minute != null) {
                        val chosen = draft.reminders.sorted()
                        OptionRow(
                            R.drawable.ic_bell, "Remind me",
                            if (chosen.isEmpty()) "Never" else chosen.joinToString(", ") { TimeText.reminder(it) },
                        ) { toggle(Panel.REMIND) }
                        AnimatedVisibility(panel == Panel.REMIND) {
                            Options {
                                (listOf(0, 5, 10, 30, 60, 24 * 60) + chosen).distinct().sorted().forEach { offset ->
                                    Pill(TimeText.reminder(offset), offset in chosen) {
                                        draft.reminders = if (offset in chosen) draft.reminders - offset else draft.reminders + offset
                                    }
                                }
                            }
                        }
                    }
                    OptionRow(R.drawable.ic_repeat, "Repeat", draft.repeat?.describe() ?: "Never") { toggle(Panel.REPEAT) }
                    AnimatedVisibility(panel == Panel.REPEAT) { RepeatOptions(draft.repeat, date ?: today) { draft.repeat = it } }
                    val list = lists.firstOrNull { it.id == draft.listId }
                    OptionRow(
                        R.drawable.ic_lists, "List",
                        list?.let { "${it.emoji} ${it.name}" } ?: draft.newList?.let { "New list: $it" } ?: "None",
                    ) { toggle(Panel.LIST) }
                    AnimatedVisibility(panel == Panel.LIST) {
                        Options {
                            Pill("None", draft.listId == null && draft.newList == null) { draft.listId = null }
                            lists.forEach { l -> Pill("${l.emoji} ${l.name}", l.id == draft.listId) { draft.listId = l.id } }
                        }
                    }
                }

                Steps(draft.steps)

                Row(verticalAlignment = Alignment.Top) {
                    Glyph(R.drawable.ic_note, null, 22.dp, tones.muted, Modifier.padding(top = 2.dp))
                    Field(
                        draft.notes, { draft.notes = it }, "Notes", MaterialTheme.typography.bodyLarge,
                        Modifier.padding(start = 12.dp, bottom = 8.dp).fillMaxWidth().semantics { contentDescription = "Notes" },
                    )
                }
            }

            Row(Modifier.padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                draft.original?.let { task ->
                    GlyphButton(R.drawable.ic_trash, "Delete task", tones.late) { close { onDelete(task.id) } }
                }
                val ready = draft.parsed.title.isNotBlank()
                Box(
                    Modifier
                        .weight(1f).heightIn(min = 54.dp).clip(RoundedCornerShape(18.dp))
                        .then(if (ready) Modifier.background(band.brush) else Modifier.background(tones.raised))
                        .clickable(enabled = ready, role = Role.Button, onClick = ::save),
                    contentAlignment = Alignment.Center,
                ) {
                    val whenText = date?.let { d -> TimeText.day(d, today) + (minute?.let { " at ${TimeText.clock(it, is24)}" } ?: "") }
                    Text(
                        if (!draft.isNew) "Save" else if (whenText != null) "Add for ${whenText.replaceFirstChar { if (whenText.startsWith("To")) it.lowercase() else it.toString() }}" else "Add without a date",
                        style = MaterialTheme.typography.titleMedium, color = if (ready) band.ink else tones.muted,
                    )
                }
            }
        }
    }

    if (pickDate) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = (draft.date ?: today).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton({
                    state.selectedDateMillis?.let { draft.date = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
                    pickDate = false
                }) { Text("Set date") }
            },
            dismissButton = { TextButton({ pickDate = false }) { Text("Cancel") } },
        ) { DatePicker(state) }
    }
    if (pickTime) TimeDialog(draft.minute ?: (LocalDateTime.now().hour * 60 + 60) % 1440, is24, { pickTime = false }) { draft.minute = it }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeDialog(initial: Int, is24: Boolean, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    val state = rememberTimePickerState(initial / 60, initial % 60, is24)
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton({
                onPick(state.hour * 60 + state.minute)
                onDismiss()
            }) { Text("Set time") }
        },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
        text = { TimePicker(state) },
    )
}

private fun highlight(parsed: ParsedTask, color: Color) = VisualTransformation { text ->
    val styles = parsed.spans.values.flatten().filter { it.last < text.length }.map {
        AnnotatedString.Range(SpanStyle(color = color, textDecoration = TextDecoration.Underline), it.first, it.last + 1)
    }
    TransformedText(AnnotatedString(text.text, styles), OffsetMapping.Identity)
}

@Composable
private fun Field(
    value: String, onChange: (String) -> Unit, hint: String, style: TextStyle, modifier: Modifier = Modifier,
    transform: VisualTransformation = VisualTransformation.None, ime: ImeAction = ImeAction.Default, onIme: () -> Unit = {},
) {
    val tones = LocalTones.current
    BasicTextField(
        value, onChange, modifier,
        textStyle = style.copy(color = tones.ink), cursorBrush = SolidColor(tones.ink), visualTransformation = transform,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ime),
        keyboardActions = KeyboardActions(onAny = { onIme() }),
        decorationBox = { inner ->
            Box {
                if (value.isEmpty()) Text(hint, style = style, color = tones.muted.copy(alpha = 0.7f))
                inner()
            }
        },
    )
}

@Composable
private fun OptionRow(icon: Int, label: String, value: String, onClick: () -> Unit) {
    val tones = LocalTones.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Glyph(icon, null, 20.dp, tones.muted)
        Text(label, Modifier.padding(start = 12.dp), style = MaterialTheme.typography.bodyLarge, color = tones.ink)
        Text(
            value, Modifier.weight(1f).padding(start = 16.dp), style = MaterialTheme.typography.labelLarge, color = tones.muted,
            textAlign = androidx.compose.ui.text.style.TextAlign.End, maxLines = 2,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Options(content: @Composable () -> Unit) {
    FlowRow(
        Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
    ) { content() }
}

@Composable
private fun RepeatOptions(rule: Repeat?, day: LocalDate, onChange: (Repeat?) -> Unit) {
    val tones = LocalTones.current
    Column {
        Options {
            Pill("Never", rule == null) { onChange(null) }
            Repeat.Unit.entries.forEach { unit ->
                val label = when (unit) {
                    Repeat.Unit.DAY -> "Daily"
                    Repeat.Unit.WEEK -> "Weekly"
                    Repeat.Unit.MONTH -> "Monthly"
                    Repeat.Unit.YEAR -> "Yearly"
                }
                Pill(label, rule?.unit == unit) {
                    onChange(Repeat(unit, days = if (unit == Repeat.Unit.WEEK) setOf(day.dayOfWeek) else emptySet()))
                }
            }
        }
        if (rule != null) {
            Row(Modifier.padding(start = 14.dp, end = 6.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (rule.every == 1) "Every ${rule.unit.noun}" else "Every ${rule.every} ${rule.unit.noun}s",
                    Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = tones.ink,
                )
                GlyphButton(R.drawable.ic_left, "Shorter interval", tones.muted) { onChange(rule.copy(every = (rule.every - 1).coerceAtLeast(1))) }
                GlyphButton(R.drawable.ic_right, "Longer interval", tones.muted) { onChange(rule.copy(every = (rule.every + 1).coerceAtMost(99))) }
            }
        }
        if (rule?.unit == Repeat.Unit.WEEK) {
            Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                DayOfWeek.entries.forEach { d ->
                    val on = d in rule.days
                    Box(
                        Modifier.size(40.dp).clip(CircleShape).background(if (on) tones.ink else tones.raised)
                            .clickable(role = Role.Checkbox) {
                                val days = if (on) rule.days - d else rule.days + d
                                if (days.isNotEmpty()) onChange(rule.copy(days = days))
                            }
                            .semantics { contentDescription = d.getDisplayName(DayStyle.FULL, Locale.ENGLISH) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            d.getDisplayName(DayStyle.SHORT, Locale.ENGLISH).take(2),
                            style = MaterialTheme.typography.labelMedium, color = if (on) tones.bg else tones.ink,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Steps(steps: androidx.compose.runtime.snapshots.SnapshotStateList<Step>) {
    val tones = LocalTones.current
    var entry by remember { mutableStateOf("") }
    fun add() {
        if (entry.isNotBlank()) steps += Step(title = entry.trim())
        entry = ""
    }
    Row(verticalAlignment = Alignment.Top) {
        Glyph(R.drawable.ic_steps, null, 22.dp, tones.muted, Modifier.padding(top = 10.dp))
        Column(Modifier.padding(start = 4.dp)) {
            steps.forEachIndexed { i, step ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(44.dp).clip(CircleShape)
                            .clickable(role = Role.Checkbox) { steps[i] = step.copy(done = !step.done) }
                            .semantics { contentDescription = if (step.done) "Undo ${step.title}" else "Finish ${step.title}" },
                        contentAlignment = Alignment.Center,
                    ) { androidx.compose.foundation.layout.Box(Modifier.size(22.dp)) { StarCheck(if (step.done) 1f else 0f, TimeBand.ANYTIME, step.done) } }
                    Field(
                        step.title, { steps[i] = step.copy(title = it) }, "Step",
                        MaterialTheme.typography.bodyLarge.copy(textDecoration = if (step.done) TextDecoration.LineThrough else null),
                        Modifier.weight(1f),
                    )
                    GlyphButton(R.drawable.ic_close, "Remove step", tones.muted) { steps.removeAt(i) }
                }
            }
            Row(Modifier.heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
                Field(
                    entry, { entry = it }, "Add a step", MaterialTheme.typography.bodyLarge,
                    Modifier.padding(start = 8.dp).weight(1f).semantics { contentDescription = "Add a step" }, ime = ImeAction.Next, onIme = ::add,
                )
                if (entry.isNotBlank()) GlyphButton(R.drawable.ic_check, "Add step", onClick = ::add)
            }
        }
    }
}
