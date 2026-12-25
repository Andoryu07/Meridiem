package io.github.andoryu07.meridiem.ui

import android.graphics.Path as NativePath
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.andoryu07.meridiem.R
import io.github.andoryu07.meridiem.core.TimeBand
import io.github.andoryu07.meridiem.core.TimeText
import io.github.andoryu07.meridiem.data.TaskItem
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/** The square of sky that says when a task is due: hue and glyph for the part of day, digits for the time. */
@Composable
fun SkyTile(band: TimeBand, minute: Int?, is24: Boolean, size: Dp, modifier: Modifier = Modifier) {
    Column(
        modifier.size(size).clip(RoundedCornerShape(size * 0.3f)).background(band.brush),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (minute == null) {
            Icon(painterResource(band.glyph), null, Modifier.size(size * 0.5f), tint = band.ink)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(band.glyph), null, Modifier.size(size * 0.34f), tint = band.ink)
                if (!is24) {
                    Text(
                        if (minute < 720) " AM" else " PM",
                        color = band.ink, fontSize = (size.value * 0.17f).sp, lineHeight = (size.value * 0.2f).sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Text(
                TimeText.clock(minute, is24).substringBefore(' '),
                color = band.ink, fontFamily = Narrow, fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.33f).sp, lineHeight = (size.value * 0.37f).sp, maxLines = 1,
            )
        }
    }
}

@Composable
fun TaskRow(
    item: TaskItem,
    now: LocalDateTime,
    is24: Boolean,
    listLabel: String?,
    completing: Boolean,
    onOpen: () -> Unit,
    onCheck: (from: () -> Offset) -> Unit,
    onTomorrow: (() -> Unit)?,
    modifier: Modifier = Modifier,
    featured: Boolean = false,
    showDay: Boolean = false,
) {
    val tones = LocalTones.current
    val task = item.task
    val band = task.band
    val late = task.isLate(now)
    val progress = remember { Animatable(0f) }
    LaunchedEffect(completing) {
        if (completing) progress.animateTo(1f, tween(SkyStage.CHECK_MS, easing = LinearEasing)) else progress.snapTo(0f)
    }

    var checkAt by remember { mutableStateOf<LayoutCoordinates?>(null) }
    fun checkCenter(): Offset = checkAt?.takeIf { it.isAttached }
        ?.let { it.positionInRoot() + Offset(it.size.width / 2f, it.size.height / 2f) } ?: Offset.Zero

    // Swipe left to push the task to tomorrow.
    val scope = rememberCoroutineScope()
    val shift = remember { Animatable(0f) }
    val threshold = with(LocalDensity.current) { 96.dp.toPx() }
    val tomorrow by rememberUpdatedState(onTomorrow)
    val swipe = if (onTomorrow == null || completing) Modifier else Modifier.pointerInput(task.id) {
        detectHorizontalDragGestures(
            onDragEnd = {
                scope.launch {
                    if (shift.value < -threshold) {
                        shift.animateTo(-size.width.toFloat(), tween(180))
                        tomorrow?.invoke()
                        shift.snapTo(0f)
                    } else {
                        shift.animateTo(0f, spring())
                    }
                }
            },
            onDragCancel = { scope.launch { shift.animateTo(0f) } },
        ) { change, amount ->
            change.consume()
            scope.launch { shift.snapTo((shift.value + amount).coerceAtMost(0f)) }
        }
    }

    Box(modifier.fillMaxWidth()) {
        if (shift.value < 0f) {
            Row(
                Modifier.align(Alignment.CenterEnd).padding(end = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val armed = shift.value < -threshold
                val color = if (armed) tones.ink else tones.muted
                Text("Tomorrow", style = MaterialTheme.typography.labelLarge, color = color)
                Spacer(Modifier.width(8.dp))
                Icon(painterResource(R.drawable.ic_tomorrow), null, Modifier.size(20.dp), tint = color)
            }
        }
        Row(
            Modifier
                .offset { IntOffset(shift.value.roundToInt(), 0) }
                .then(swipe)
                .fillMaxWidth()
                .background(tones.bg)
                .drawBehind {
                    // A wash of the task's own color, spreading from the check.
                    val p = progress.value
                    if (p > 0f) {
                        val reach = size.width * 1.1f * easeOut(((p - 0.15f) / 0.6f).coerceIn(0f, 1f))
                        val fade = 1f - ((p - 0.45f) / 0.55f).coerceIn(0f, 1f)
                        clipRectTo { drawCircle(band.solid, reach, Offset(size.width - 40.dp.toPx(), size.height / 2), 0.3f * fade) }
                    }
                }
                .clickable(onClickLabel = "Edit", onClick = onOpen)
                .semantics {
                    if (onTomorrow != null) {
                        customActions = listOf(CustomAccessibilityAction("Move to tomorrow") { onTomorrow(); true })
                    }
                }
                .padding(start = 20.dp, end = 8.dp, top = if (featured) 12.dp else 8.dp, bottom = if (featured) 12.dp else 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SkyTile(band, task.minute, is24, if (featured) 68.dp else 52.dp)
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (task.starred) {
                        Icon(
                            painterResource(R.drawable.ic_star), "Important",
                            Modifier.padding(end = 6.dp).size(16.dp), tint = TimeBand.GOLDEN.textColor(),
                        )
                    }
                    StruckText(
                        task.title,
                        amount = if (task.done) 1f else ((progress.value - 0.2f) / 0.4f).coerceIn(0f, 1f),
                        featured = featured,
                    )
                }
                val today = now.toLocalDate()
                val relative = task.due?.takeIf { !task.done && it.toLocalDate() == today }?.let { TimeText.relative(it, now) }
                val dayText = task.date?.takeIf { !task.done && (showDay || it != today && late) }?.let { TimeText.day(it, today) }
                val doneText = task.completedAtLocal()?.takeIf { task.done }
                    ?.let { "Done at ${TimeText.clock(it.hour * 60 + it.minute, is24)}" }
                val quiet = listOfNotNull(
                    listLabel,
                    item.steps.takeIf { it.isNotEmpty() }?.let { s -> "${s.count { it.done }}/${s.size} steps" },
                )
                Row(
                    Modifier.padding(top = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val timing = listOfNotNull(dayText, relative, doneText).joinToString(", ")
                    if (timing.isNotEmpty()) {
                        Text(
                            timing,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (late) tones.late else if (task.done) tones.muted else band.textColor(),
                            maxLines = 1,
                        )
                    }
                    if (task.repeat != null) {
                        Icon(painterResource(R.drawable.ic_repeat), "Repeats", Modifier.size(14.dp), tint = tones.muted)
                    }
                    if (task.reminders.isNotEmpty() && !task.done) {
                        Icon(painterResource(R.drawable.ic_bell), "Reminder set", Modifier.size(14.dp), tint = tones.muted)
                    }
                    if (quiet.isNotEmpty()) {
                        Text(
                            quiet.joinToString("  "),
                            style = MaterialTheme.typography.bodySmall, color = tones.muted,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Box(
                Modifier
                    .size(52.dp)
                    .onGloballyPositioned { checkAt = it }
                    .clickable(remember { MutableInteractionSource() }, indication = null) { onCheck(::checkCenter) }
                    .semantics {
                        role = Role.Checkbox
                        toggleableState = ToggleableState(task.done || completing)
                        contentDescription = if (task.done) "Reopen ${task.title}" else "Complete ${task.title}"
                    },
                contentAlignment = Alignment.Center,
            ) {
                StarCheck(if (task.done) 1f else progress.value, band, settled = task.done)
            }
        }
    }
}

private inline fun DrawScope.clipRectTo(block: DrawScope.() -> Unit) {
    drawContext.canvas.save()
    drawContext.canvas.clipRect(0f, 0f, size.width, size.height)
    block()
    drawContext.canvas.restore()
}

/** Text with a strike that is drawn along each line, as if by pen. */
@Composable
private fun StruckText(text: String, amount: Float, featured: Boolean) {
    val tones = LocalTones.current
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    Text(
        text,
        style = if (featured) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodyLarge,
        color = lerp(tones.ink, tones.muted, amount),
        maxLines = 3,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { layout = it },
        modifier = Modifier.drawWithContent {
            drawContent()
            val lines = layout ?: return@drawWithContent
            if (amount <= 0f) return@drawWithContent
            val total = (0 until lines.lineCount).sumOf { (lines.getLineRight(it) - lines.getLineLeft(it)).toDouble() }.toFloat()
            var left = total * amount
            for (i in 0 until lines.lineCount) {
                val start = lines.getLineLeft(i)
                val length = minOf(left, lines.getLineRight(i) - start)
                if (length <= 0f) break
                val y = lines.getLineTop(i) + (lines.getLineBottom(i) - lines.getLineTop(i)) * 0.56f
                drawLine(tones.muted, Offset(start, y), Offset(start + length, y), 1.6.dp.toPx(), StrokeCap.Round)
                left -= length
            }
        },
    )
}

private fun easeOut(t: Float) = 1 - (1 - t).pow(3)
private fun overshoot(t: Float): Float {
    val s = 2.6f
    val u = t - 1
    return u * u * ((s + 1) * u + s) + 1
}
private fun part(p: Float, from: Float, to: Float) = ((p - from) / (to - from)).coerceIn(0f, 1f)

/**
 * The checkbox. As [progress] runs 0 to 1 the ring tightens under the finger,
 * fills with the color of its hour, throws off sparks while the tick is drawn,
 * then folds into a four-pointed star ready to fly.
 */
@Composable
fun StarCheck(progress: Float, band: TimeBand, settled: Boolean = false) {
    val native = remember { NativePath() }
    val tick = remember { Path() }
    val drawn = remember { Path() }
    val measure = remember { PathMeasure() }
    val color = band.solid
    val ring = band.textColor()
    Canvas(Modifier.size(28.dp)) {
        val r = size.minDimension / 2
        val c = center
        if (progress <= 0f) {
            drawCircle(ring, r - 1.dp.toPx(), c, style = Stroke(2.2.dp.toPx()))
            return@Canvas
        }
        if (settled) {
            SkyGeometry.superellipse(native, r, SkyGeometry.STAR, c.x, c.y)
            drawPath(native.asComposePath(), color)
            return@Canvas
        }

        val squeeze = 1f - 0.22f * sin(PI.toFloat() * part(progress, 0f, 0.3f))
        val filled = part(progress, 0.12f, 0.42f)
        val fold = easeOut(part(progress, 0.66f, 1f))

        if (filled < 1f) {
            drawCircle(ring, (r - 1.dp.toPx()) * squeeze, c, style = Stroke(2.2.dp.toPx()))
        }

        // Shock ring
        val shock = part(progress, 0.2f, 0.72f)
        if (shock > 0f && shock < 1f) {
            drawCircle(color, r * (1f + 1.5f * easeOut(shock)), c, 1f - shock, Stroke(3.dp.toPx() * (1f - shock) + 0.5f))
        }
        // Sparks, alternating long and short, tinted across the band's gradient
        val spark = part(progress, 0.18f, 0.88f)
        if (spark > 0f && spark < 1f) {
            for (i in 0 until 12) {
                val angle = (2 * PI * i / 12 + 0.26).toFloat()
                val far = if (i % 2 == 0) 2.5f else 1.75f
                val d = r * (0.8f + far * easeOut(spark))
                val fall = r * 0.7f * spark * spark
                val at = c + Offset(cos(angle) * d, sin(angle) * d + fall)
                val tint = if (i % 2 == 0) Color(band.colors.top) else Color(band.colors.bottom)
                val s = (if (i % 2 == 0) 3.6.dp else 2.4.dp).toPx() * (1f - spark * spark)
                if (i % 3 == 0) {
                    SkyGeometry.superellipse(native, s * 1.9f, SkyGeometry.STAR, at.x, at.y)
                    drawPath(native.asComposePath(), tint)
                } else {
                    drawCircle(tint, s, at)
                }
            }
        }
        // Body: circle, then star
        if (filled > 0f) {
            val grow = overshoot(filled) * (1f + 0.25f * fold)
            val k = 2f + (SkyGeometry.STAR - 2f) * fold
            SkyGeometry.superellipse(native, r * grow, k, c.x, c.y)
            drawPath(native.asComposePath(), color)
        }
        // Tick
        val write = easeOut(part(progress, 0.3f, 0.55f))
        val tickAlpha = 1f - part(progress, 0.68f, 0.82f)
        if (write > 0f && tickAlpha > 0f) {
            tick.rewind()
            tick.moveTo(c.x - r * 0.42f, c.y + r * 0.04f)
            tick.lineTo(c.x - r * 0.1f, c.y + r * 0.36f)
            tick.lineTo(c.x + r * 0.46f, c.y - r * 0.32f)
            measure.setPath(tick, false)
            drawn.rewind()
            measure.getSegment(0f, measure.length * write, drawn, true)
            drawPath(drawn, band.ink, tickAlpha, Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}
