package io.github.andoryu07.meridiem.ui

import android.graphics.RectF
import android.provider.Settings
import android.view.View
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import io.github.andoryu07.meridiem.core.TimeBand
import io.github.andoryu07.meridiem.data.Task
import io.github.andoryu07.meridiem.data.UndoToken
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

/** A star on its way from a checkbox to its place in the sky. */
class Flight(
    val task: Task,
    val from: Offset,
    val to: Offset,
    /** Whether it ends in the sky rather than on the Sky tab. */
    val toSky: Boolean,
    val progress: Animatable<Float, AnimationVector1D> = Animatable(0f),
)

/** Runs the finishing sequence: check, burst, flight, landing. */
class SkyStage(private val scope: CoroutineScope, private val feedback: Feedback, view: View) {
    private val completing = mutableStateMapOf<Long, Unit>()
    val flights = mutableStateListOf<Flight>()

    /** Star field of the Today header, in root coordinates. Null while another screen is open. */
    var field by mutableStateOf<Rect?>(null)
    var skyTab by mutableStateOf(Offset.Zero)
    val tabPulse = Animatable(1f)
    val meteors = Animatable(0f)

    /** Follows the system's animation setting, including "remove animations". */
    private val speed = Settings.Global.getFloat(
        view.context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f,
    )

    fun isCompleting(id: Long) = id in completing

    /** Undo puts the task back at once, even while its star is still flying. */
    fun release(id: Long) {
        completing.remove(id)
    }

    /** For animations that should outlive the row or screen that started them. */
    fun launch(block: suspend CoroutineScope.() -> Unit) = scope.launch(block = block)

    fun complete(
        task: Task,
        finishedToday: Int,
        from: () -> Offset,
        commit: suspend () -> UndoToken?,
        isClear: suspend () -> Boolean,
        /** Returns once the list on screen shows the change. */
        listed: suspend () -> Unit,
    ) {
        if (task.id in completing) return
        completing[task.id] = Unit
        scope.launch {
            feedback.press()
            pause(CHECK_MS * 0.18f)
            feedback.confirm(finishedToday)
            pause(CHECK_MS * 0.82f)
            val start = from()
            // The row stays finished until the list has caught up. Otherwise it would flash back to open.
            try {
                val finished = commit()?.finished ?: return@launch
                val shown = launch { listed() }
                fly(finished, start)
                shown.join()
            } finally {
                completing.remove(task.id)
            }
            if (isClear()) {
                feedback.allClear()
                meteors.snapTo(0f)
                meteors.animateTo(1f, tween(2600, easing = LinearEasing))
                meteors.snapTo(0f)
            }
        }
    }

    private suspend fun fly(task: Task, start: Offset) {
        if (start == Offset.Zero) return
        val sky = field
        val target = sky?.let {
            val p = SkyGeometry.star(task, RectF(it.left, it.top, it.right, it.bottom))
            Offset(p.x, p.y)
        } ?: skyTab
        val flight = Flight(task, start, target, toSky = sky != null)
        flights += flight
        try {
            flight.progress.animateTo(1f, tween(FLIGHT_MS, easing = CubicBezierEasing(0.45f, 0f, 0.3f, 1f)))
        } finally {
            flights -= flight
        }
        feedback.land()
        if (sky == null) {
            tabPulse.snapTo(1.45f)
            tabPulse.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow))
        }
    }

    private suspend fun pause(ms: Float) = delay((ms * speed).toLong())

    companion object {
        const val CHECK_MS = 640
        const val FLIGHT_MS = 620
    }
}

/** Everything that flies above the screens. */
@Composable
fun SkyOverlay(stage: SkyStage, modifier: Modifier = Modifier) {
    val painter = remember { SkyPainter() }
    Canvas(modifier) {
        for (flight in stage.flights) {
            val t = flight.progress.value
            val lift = Offset(
                (flight.from.x + flight.to.x) / 2 - 70.dp.toPx(),
                minOf(flight.from.y, flight.to.y) + (flight.from.y - flight.to.y) * 0.25f,
            )
            fun at(p: Float): Offset {
                val q = 1 - p
                return flight.from * (q * q) + lift * (2 * q * p) + flight.to * (p * p)
            }
            val tail = flight.task.band.solid
            for (i in 1..14) {
                val p = t - i * 0.018f
                if (p <= 0f) break
                drawCircle(tail, radius = (5f - i * 0.3f).dp.toPx(), center = at(p), alpha = 0.42f * (1 - i / 15f))
            }
            val here = at(t)
            val size = (15f - 6f * t + 7f * sin(PI.toFloat() * t)).dp.toPx()
            drawIntoCanvas {
                it.nativeCanvas.save()
                it.nativeCanvas.rotate(t * 180f, here.x, here.y)
                val light = if (flight.toSky) ((t - 0.5f) / 0.35f).coerceIn(0f, 1f) else 0f
                painter.star(it.nativeCanvas, here.x, here.y, size, flight.task.band, light = light)
                it.nativeCanvas.restore()
            }
        }

        val shower = stage.meteors.value
        if (shower > 0f) {
            val bands = TimeBand.entries
            for (i in 0 until 16) {
                val local = (shower * 2.4f - i * 0.095f).coerceIn(0f, 1f)
                if (local <= 0f || local >= 1f) continue
                val startX = size.width * (((i * 0.618f) % 1f) * 1.3f)
                val start = Offset(startX, -40.dp.toPx() + (i % 4) * 36.dp.toPx())
                val travel = Offset(-size.width * 0.75f, size.height * 0.62f)
                val head = start + travel * local
                val back = start + travel * (local - 0.16f).coerceAtLeast(0f)
                val fade = sin(PI.toFloat() * local)
                val color = Color(SkyColors.mix(bands[i % 5].colors.top, argb(0xFFFFFFFF), 0.3f))
                drawLine(
                    Brush.linearGradient(listOf(color.copy(alpha = 0f), color.copy(alpha = fade)), back, head),
                    back, head, strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round,
                )
                drawIntoCanvas { painter.star(it.nativeCanvas, head.x, head.y, 9.dp.toPx() * fade, bands[i % 5], fade) }
            }
        }
    }
}
