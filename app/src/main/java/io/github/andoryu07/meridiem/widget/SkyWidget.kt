package io.github.andoryu07.meridiem.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Path
import android.graphics.RectF
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.createBitmap
import androidx.datastore.preferences.core.Preferences
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.currentState
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import io.github.andoryu07.meridiem.core.TimeText
import io.github.andoryu07.meridiem.data.DayPlan
import io.github.andoryu07.meridiem.meridiem
import io.github.andoryu07.meridiem.ui.SkyMark
import io.github.andoryu07.meridiem.ui.SkyPainter
import io.github.andoryu07.meridiem.ui.SkyStar
import java.time.LocalDateTime

/** The Today header as a widget, drawn by the same painter. */
class SkyWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = context.meridiem.repo
        val first = repo.all()
        provideContent {
            val items by repo.items.collectAsState(first)
            currentState<Preferences>()[WidgetKeys.tick]
            val now = LocalDateTime.now()
            val plan = DayPlan.of(items, now.toLocalDate(), now)
            val size = LocalSize.current
            val summary = when {
                plan.openCount == 0 && plan.done.isNotEmpty() -> "Clear sky"
                plan.openCount == 0 -> "Nothing due"
                else -> "${plan.openCount} left"
            }
            val next = plan.next?.task?.let { "${TimeText.clock(it.minute!!, is24())}  ${it.title}" }
            Box(GlanceModifier.fillMaxSize().clickable(openApp())) {
                Image(
                    ImageProvider(render(plan, now, size.width.value, size.height.value)),
                    "$summary, ${plan.done.size} finished", GlanceModifier.fillMaxSize(), ContentScale.FillBounds,
                )
                Column(GlanceModifier.padding(start = 16.dp, top = 12.dp, end = 16.dp)) {
                    Text(summary, style = TextStyle(WidgetTones.white, 18.sp, FontWeight.Bold), maxLines = 1)
                    if (next != null) Text(next, style = TextStyle(WidgetTones.white, 13.sp), maxLines = 1)
                }
            }
        }
    }

    /** Kept small: a widget's bitmaps have to fit in one update. */
    private fun render(plan: DayPlan, now: LocalDateTime, widthDp: Float, heightDp: Float): Bitmap {
        val w = widthDp.coerceIn(120f, 420f)
        val h = heightDp.coerceIn(70f, 420f)
        val scale = 2f
        val bitmap = createBitmap((w * scale).toInt(), (h * scale).toInt())
        val canvas = Canvas(bitmap)
        canvas.clipPath(Path().apply { addRoundRect(RectF(0f, 0f, w * scale, h * scale), 26 * scale, 26 * scale, Path.Direction.CW) })
        val minute = now.hour * 60f + now.minute
        val painter = SkyPainter()
        painter.background(canvas, w * scale, h * scale, minute)
        val fieldTop = minOf(58f, h * 0.45f)
        val fieldBottom = maxOf(fieldTop + 8f, h * 0.62f)
        painter.draw(
            canvas, w * scale, scale, minute,
            field = RectF(0f, fieldTop * scale, w * scale, fieldBottom * scale),
            arcTop = minOf(fieldBottom + 10f, h - 26f) * scale, arcBottom = (h - 12f) * scale,
            stars = plan.done.map { SkyStar(it.task) },
            marks = plan.open.filter { it.task.date == now.toLocalDate() }.mapNotNull { o -> o.task.minute?.let { SkyMark(it, o.task.band) } },
        )
        return bitmap
    }
}

class SkyWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = SkyWidget()
}
