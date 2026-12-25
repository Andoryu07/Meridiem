package io.github.andoryu07.meridiem.ui

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import androidx.core.graphics.withSave
import io.github.andoryu07.meridiem.core.TimeBand
import io.github.andoryu07.meridiem.data.Task
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/** A finished task in the sky. [appear] runs 0 to 1 and may overshoot while it lands. */
class SkyStar(val task: Task, val appear: Float = 1f)

/** An open task, waiting on the sun's path. */
class SkyMark(val minute: Int, val band: TimeBand)

object SkyGeometry {
    private fun hash(id: Long, salt: Int): Float {
        var x = id * 1_103_515_245L + salt * 12_345L
        x = x xor (x ushr 13)
        x *= 0x5bd1e995L
        x = x xor (x ushr 15)
        return (abs(x) % 1000) / 1000f
    }

    fun xOf(minute: Float, width: Float): Float = width * (0.05f + 0.9f * minute / 1440f)

    /** Where a finished task's star sits. Stable for a given task. */
    fun star(task: Task, field: RectF): PointF {
        val minute = task.minute ?: task.completedAtLocal()?.let { it.hour * 60 + it.minute } ?: 720
        val x = xOf(minute.toFloat(), field.width()) + (hash(task.id, 1) - 0.5f) * field.width() * 0.09f
        return PointF(
            field.left + x.coerceIn(field.width() * 0.03f, field.width() * 0.97f),
            field.top + hash(task.id, 2) * field.height(),
        )
    }

    /**
     * A superellipse. [k] = 2 is a circle; below 1 the sides cave in and it turns
     * into a four-pointed star, which is how a finished checkbox becomes one.
     */
    fun superellipse(path: Path, radius: Float, k: Float, cx: Float = 0f, cy: Float = 0f) {
        path.rewind()
        val steps = 72
        for (i in 0 until steps) {
            val a = 2 * PI * i / steps
            val c = abs(cos(a)).toFloat()
            val s = abs(sin(a)).toFloat()
            val r = radius * (c.pow(k) + s.pow(k)).pow(-1f / k)
            val x = cx + r * cos(a).toFloat()
            val y = cy + r * sin(a).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
    }

    const val STAR = 0.55f
}

/** Draws the day as a sky. Used by the Today header and by the Sky widget. */
class SkyPainter {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val unitStar = Path().also { SkyGeometry.superellipse(it, 1f, SkyGeometry.STAR) }
    private val arc = Path()
    private val moon = Path()
    private val bite = Path()

    fun background(canvas: Canvas, w: Float, h: Float, minute: Float) {
        val c = SkyColors.at(minute)
        fill.shader = LinearGradient(0f, 0f, 0f, h, c, floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, fill)
        fill.shader = null
    }

    fun draw(
        canvas: Canvas,
        w: Float,
        dp: Float,
        minute: Float,
        field: RectF,
        arcTop: Float,
        arcBottom: Float,
        stars: List<SkyStar>,
        marks: List<SkyMark>,
        twinkle: Float = 0f,
        alpha: Float = 1f,
    ) {
        if (alpha <= 0.01f) return
        dust(canvas, w, arcBottom, dp, minute, twinkle, alpha)
        path(canvas, w, dp, minute, arcTop, arcBottom, marks, alpha)
        constellation(canvas, dp, field, stars, twinkle, alpha)
    }

    private fun dust(canvas: Canvas, w: Float, h: Float, dp: Float, minute: Float, twinkle: Float, alpha: Float) {
        val night = when {
            minute < 290 || minute > 1290 -> 1f
            minute < 430 -> (430 - minute) / 140f
            minute > 1080 -> (minute - 1080) / 210f
            else -> 0f
        }
        if (night <= 0f) return
        for (i in 0 until 46) {
            val x = (i * 0.6180340f + 0.13f) % 1f
            val y = (i * 0.7548777f + 0.31f) % 1f
            val pulse = 0.65f + 0.35f * sin(2 * PI.toFloat() * (twinkle + i * 0.17f))
            fill.color = argb(0xFFFFFFFF)
            fill.alpha = (255 * night * alpha * pulse * (0.18f + 0.4f * ((i * 7) % 10) / 10f)).toInt()
            canvas.drawCircle(x * w, y * h, (0.6f + (i % 3) * 0.35f) * dp, fill)
        }
    }

    private fun arcY(x: Float, w: Float, top: Float, bottom: Float) = bottom - (bottom - top) * sin(PI.toFloat() * x / w)

    private fun path(
        canvas: Canvas, w: Float, dp: Float, minute: Float, top: Float, bottom: Float, marks: List<SkyMark>, alpha: Float,
    ) {
        val nowX = SkyGeometry.xOf(minute, w)
        fun trace(until: Float) {
            arc.rewind()
            var x = 0f
            arc.moveTo(0f, arcY(0f, w, top, bottom))
            while (x < until) {
                x = minOf(x + w / 48, until)
                arc.lineTo(x, arcY(x, w, top, bottom))
            }
        }
        line.color = argb(0xFFFFFFFF)
        line.strokeWidth = 1.5f * dp
        line.alpha = (80 * alpha).toInt()
        trace(w)
        canvas.drawPath(arc, line)
        line.alpha = (190 * alpha).toInt()
        trace(nowX)
        canvas.drawPath(arc, line)

        for (mark in marks) {
            val x = SkyGeometry.xOf(mark.minute.toFloat(), w)
            val y = arcY(x, w, top, bottom)
            fill.color = argb(0xFFFFFFFF)
            fill.alpha = (255 * alpha).toInt()
            canvas.drawCircle(x, y, 6f * dp, fill)
            fill.color = mark.band.colors.let { SkyColors.mix(it.top, it.bottom, 0.5f) }
            fill.alpha = (255 * alpha).toInt()
            canvas.drawCircle(x, y, 4.2f * dp, fill)
        }

        val y = arcY(nowX, w, top, bottom)
        val isMoon = minute < 5 * 60 || minute >= 20 * 60 + 30
        val glow = if (isMoon) argb(0xFFDDE3FF) else argb(0xFFFFE9A8)
        val reach = 38 * dp
        fill.shader = RadialGradient(
            nowX, y, reach,
            intArrayOf(SkyColors.mix(glow and 0x00FFFFFF, glow, 0.75f * alpha), glow and 0x00FFFFFF),
            null, Shader.TileMode.CLAMP,
        )
        fill.alpha = 255
        canvas.drawCircle(nowX, y, reach, fill)
        fill.shader = null
        fill.color = if (isMoon) argb(0xFFF2F0E2) else argb(0xFFFFF1C2)
        fill.alpha = (255 * alpha).toInt()
        if (isMoon) {
            moon.rewind()
            moon.addCircle(nowX, y, 10 * dp, Path.Direction.CW)
            bite.rewind()
            bite.addCircle(nowX + 5 * dp, y - 3.5f * dp, 8.5f * dp, Path.Direction.CW)
            moon.op(bite, Path.Op.DIFFERENCE)
            canvas.drawPath(moon, fill)
        } else {
            canvas.drawCircle(nowX, y, 10 * dp, fill)
        }
    }

    private fun constellation(
        canvas: Canvas, dp: Float, field: RectF, stars: List<SkyStar>, twinkle: Float, alpha: Float,
    ) {
        if (stars.isEmpty()) return
        val placed = stars.map { it to SkyGeometry.star(it.task, field) }.sortedBy { it.second.x }
        line.color = argb(0xFFFFFFFF)
        line.strokeWidth = 1.1f * dp
        for (i in 1 until placed.size) {
            val (a, from) = placed[i - 1]
            val (b, to) = placed[i]
            val shown = minOf(a.appear, b.appear).coerceIn(0f, 1f)
            line.alpha = (120 * shown * alpha).toInt()
            canvas.drawLine(from.x, from.y, from.x + (to.x - from.x) * shown, from.y + (to.y - from.y) * shown, line)
        }
        placed.forEachIndexed { i, (item, at) ->
            val pulse = 1f + 0.1f * sin(2 * PI.toFloat() * (twinkle + i * 0.23f))
            star(canvas, at.x, at.y, (if (item.task.starred) 11f else 8.5f) * dp * item.appear * pulse, item.task.band, alpha)
        }
    }

    /** [light] is how far the star is bleached. Against the sky it glows; over a pale screen it needs its full color. */
    fun star(canvas: Canvas, x: Float, y: Float, radius: Float, band: TimeBand, alpha: Float = 1f, light: Float = 1f) {
        if (radius <= 0.1f) return
        val full = SkyColors.mix(band.colors.top, band.colors.bottom, 0.6f)
        val color = SkyColors.mix(full, SkyColors.mix(band.colors.top, argb(0xFFFFFFFF), 0.45f), light)
        val clear = color and 0x00FFFFFF
        fill.shader = RadialGradient(
            x, y, radius * 1.9f, intArrayOf(SkyColors.mix(clear, color, 0.55f), clear), null, Shader.TileMode.CLAMP,
        )
        fill.alpha = (255 * alpha).toInt()
        canvas.drawCircle(x, y, radius * 1.9f, fill)
        fill.shader = null
        fill.color = color
        fill.alpha = (255 * alpha).toInt()
        canvas.withSave {
            translate(x, y)
            scale(radius, radius)
            drawPath(unitStar, fill)
        }
    }
}
