package io.github.andoryu07.meridiem.ui

import android.graphics.RectF
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.andoryu07.meridiem.core.TimeBand
import io.github.andoryu07.meridiem.core.TimeText
import io.github.andoryu07.meridiem.data.DayPlan
import io.github.andoryu07.meridiem.data.TaskItem
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** What a list of tasks needs from the app around it. */
class RowActions(
    val stage: SkyStage,
    val is24: Boolean,
    val listLabel: (Long?) -> String?,
    val open: (TaskItem) -> Unit,
    val complete: (TaskItem, () -> Offset) -> Unit,
    val reopen: (TaskItem) -> Unit,
    val tomorrow: (TaskItem) -> Unit,
)

@Composable
fun ActionRow(item: TaskItem, now: LocalDateTime, actions: RowActions, modifier: Modifier = Modifier, featured: Boolean = false, showDay: Boolean = false) {
    TaskRow(
        item, now, actions.is24, actions.listLabel(item.task.listId),
        completing = !item.task.done && actions.stage.isCompleting(item.task.id),
        onOpen = { actions.open(item) },
        onCheck = { from -> if (item.task.done) actions.reopen(item) else actions.complete(item, from) },
        onTomorrow = if (item.task.done) null else ({ actions.tomorrow(item) }),
        modifier = modifier, featured = featured, showDay = showDay,
    )
}

@Composable
fun TodayScreen(
    plan: DayPlan,
    now: LocalDateTime,
    actions: RowActions,
    bottomInset: PaddingValues,
    onLateToToday: (List<TaskItem>) -> Unit,
) {
    val density = LocalDensity.current
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val tall = top + 244.dp
    val short = top + 92.dp
    val range = with(density) { (tall - short).toPx() }
    var fold by rememberSaveable { mutableFloatStateOf(0f) }
    val scroll = remember(range) {
        object : NestedScrollConnection {
            fun move(dy: Float): Offset {
                val before = fold
                fold = (fold - dy).coerceIn(0f, range)
                return Offset(0f, before - fold)
            }
            override fun onPreScroll(available: Offset, source: NestedScrollSource) =
                if (available.y < 0) move(available.y) else Offset.Zero
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource) =
                if (available.y > 0) move(available.y) else Offset.Zero
        }
    }
    var showDone by rememberSaveable { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(LocalTones.current.bg)) {
        SkyHeader(plan, now, actions, Modifier.height(tall - with(density) { fold.toDp() }), 1f - fold / range, tall)
        LazyColumn(Modifier.fillMaxSize().nestedScroll(scroll), contentPadding = bottomInset) {
            if (plan.openCount == 0) {
                item(key = "empty") {
                    if (plan.done.isEmpty()) {
                        EmptyNote("Nothing due today", "Add a task and it takes on the color of its hour. Finish it and it becomes a star.", Modifier.animateItem())
                    } else {
                        EmptyNote("All done", "Everything for today is up in the sky.", Modifier.animateItem())
                    }
                }
            }
            if (plan.late.isNotEmpty()) {
                val old = plan.late.filter { it.task.date != now.toLocalDate() }
                item(key = "late") {
                    Column(Modifier.animateItem()) {
                        SectionHeader(
                            "Past due", color = LocalTones.current.late,
                            trailing = if (old.isNotEmpty()) "Move to today" else null,
                            onTrailing = if (old.isNotEmpty()) ({ onLateToToday(old) }) else null,
                        )
                    }
                }
                tasks(plan.late, now, actions)
                item(key = "now") { NowLine(now, actions.is24, Modifier.animateItem()) }
            }
            plan.bands.forEachIndexed { index, section ->
                item(key = "band-${section.label}") {
                    Column(Modifier.animateItem()) { SectionHeader(section.label, section.band) }
                }
                tasks(section.items, now, actions, featuredId = if (index == 0) plan.next?.task?.id else null)
            }
            if (plan.anytime.isNotEmpty()) {
                item(key = "anytime") { Column(Modifier.animateItem()) { SectionHeader("Anytime today", TimeBand.ANYTIME) } }
                tasks(plan.anytime, now, actions)
            }
            if (plan.done.isNotEmpty()) {
                item(key = "done") {
                    Column(Modifier.animateItem()) {
                        SectionHeader(
                            "Finished, ${plan.done.size}", trailing = if (showDone) "Hide" else "Show",
                            onTrailing = { showDone = !showDone },
                        )
                    }
                }
                if (showDone) tasks(plan.done, now, actions)
            }
        }
    }
}

fun androidx.compose.foundation.lazy.LazyListScope.tasks(
    list: List<TaskItem>, now: LocalDateTime, actions: RowActions, featuredId: Long? = null, showDay: Boolean = false,
) = items(list, key = { "${it.task.id}-${it.task.done}" }) { item ->
    ActionRow(
        item, now, actions,
        Modifier.animateItem(
            fadeOutSpec = tween(160),
            placementSpec = spring(Spring.DampingRatioLowBouncy, Spring.StiffnessMediumLow),
        ),
        featured = item.task.id == featuredId, showDay = showDay,
    )
}

/** Separates what's behind from what's ahead. */
@Composable
private fun NowLine(now: LocalDateTime, is24: Boolean, modifier: Modifier) {
    val tones = LocalTones.current
    Row(modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            "Now ${TimeText.clock(now.hour * 60 + now.minute, is24)}",
            style = MaterialTheme.typography.labelLarge, color = tones.ink,
        )
        HorizontalDivider(Modifier.padding(start = 10.dp), thickness = 1.5.dp, color = tones.ink)
    }
}

private val weekday = DateTimeFormatter.ofPattern("EEEE", Locale.ENGLISH)
private val date = DateTimeFormatter.ofPattern("d MMMM", Locale.ENGLISH)

@Composable
private fun SkyHeader(
    plan: DayPlan, now: LocalDateTime, actions: RowActions, modifier: Modifier, open: Float, tall: androidx.compose.ui.unit.Dp,
) {
    val painter = remember { SkyPainter() }
    val stage = actions.stage
    val density = LocalDensity.current
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val twinkle by rememberInfiniteTransition(label = "sky").animateFloat(
        0f, 1f, infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart), label = "twinkle",
    )

    // Stars already there when the screen opens are simply shown; later ones land.
    val appear = remember { mutableStateMapOf<Long, Animatable<Float, androidx.compose.animation.core.AnimationVector1D>>() }
    var primed by remember { mutableStateOf(false) }
    val ids = plan.done.map { it.task.id }
    LaunchedEffect(ids) {
        for (id in ids) if (id !in appear) {
            val value = Animatable(if (primed) 0f else 1f)
            appear[id] = value
            if (primed) stage.launch {
                delay(SkyStage.FLIGHT_MS - 40L)
                value.animateTo(1f, spring(dampingRatio = 0.32f, stiffness = 260f))
            }
        }
        appear.keys.retainAll(ids.toSet())
        primed = true
    }
    DisposableEffect(Unit) { onDispose { stage.field = null } }

    val fieldTop = with(density) { (top + 92.dp).toPx() }
    val fieldHeight = with(density) { 56.dp.toPx() }
    val summary = when {
        plan.openCount == 0 && plan.done.isNotEmpty() -> "Clear sky"
        plan.openCount == 0 -> "A clear day so far"
        else -> {
            val left = if (plan.openCount == 1) "1 task left" else "${plan.openCount} tasks left"
            plan.next?.task?.let { "$left, next at ${TimeText.clock(it.minute!!, actions.is24)}" } ?: left
        }
    }

    Box(
        modifier
            .fillMaxWidth()
            .onGloballyPositioned {
                val at = it.positionInRoot()
                // When folded the field is hidden, so stars head for where it would be, inside the header.
                val y = minOf(at.y + fieldTop, at.y + it.size.height * 0.5f)
                stage.field = Rect(at.x, y, at.x + it.size.width, y + fieldHeight * open.coerceAtLeast(0.1f))
            }
            .semantics { contentDescription = "$summary. ${plan.done.size} finished today." },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val minute = now.hour * 60f + now.minute
            drawIntoCanvas {
                val canvas = it.nativeCanvas
                canvas.save()
                canvas.clipRect(0f, 0f, size.width, size.height)
                painter.background(canvas, size.width, size.height, minute)
                painter.draw(
                    canvas, size.width, density.density, minute,
                    field = RectF(0f, fieldTop, size.width, fieldTop + fieldHeight),
                    arcTop = fieldTop + fieldHeight + 14.dp.toPx(),
                    arcBottom = tall.toPx() - 14.dp.toPx(),
                    stars = plan.done.map { d -> SkyStar(d.task, appear[d.task.id]?.value ?: if (primed) 0f else 1f) },
                    marks = plan.open.filter { o -> o.task.date == now.toLocalDate() }
                        .mapNotNull { o -> o.task.minute?.let { m -> SkyMark(m, o.task.band) } },
                    twinkle = twinkle,
                    alpha = ((open - 0.25f) / 0.75f).coerceIn(0f, 1f),
                )
                canvas.restore()
            }
        }
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = top + 12.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(now.format(weekday), Modifier.alignByBaseline(), style = MaterialTheme.typography.displayMedium, color = Color.White)
                Text(
                    now.format(date), Modifier.alignByBaseline().padding(start = 10.dp),
                    style = MaterialTheme.typography.titleLarge, color = Color.White.copy(alpha = 0.85f),
                )
            }
            Text(summary, style = MaterialTheme.typography.bodyLarge, color = Color.White.copy(alpha = 0.92f))
        }
    }
}
