package io.github.andoryu07.meridiem.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextDecoration
import androidx.glance.text.TextStyle
import io.github.andoryu07.meridiem.R
import io.github.andoryu07.meridiem.core.TimeBand
import io.github.andoryu07.meridiem.core.TimeText
import io.github.andoryu07.meridiem.data.TaskItem
import io.github.andoryu07.meridiem.meridiem
import io.github.andoryu07.meridiem.ui.card
import io.github.andoryu07.meridiem.ui.glyph
import java.time.LocalDateTime

class NextWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = context.meridiem.repo
        val first = repo.all()
        provideContent {
            val items by repo.items.collectAsState(first)
            val state = currentState<Preferences>()
            state[WidgetKeys.tick]
            Content(next(items, LocalDateTime.now()), LocalDateTime.now(), state[WidgetKeys.finishing])
        }
    }

    /** The nearest timed task still ahead, today or later. */
    private fun next(items: List<TaskItem>, now: LocalDateTime): TaskItem? = items
        .filter { !it.task.done && it.task.due != null && !it.task.isLate(now) }
        .minByOrNull { it.task.due!! }

    @Composable
    private fun Content(item: TaskItem?, now: LocalDateTime, finishing: Long?) {
        if (item == null) {
            val band = TimeBand.of(now.hour * 60 + now.minute)
            Column(
                GlanceModifier.fillMaxSize().background(ImageProvider(band.card)).padding(16.dp).clickable(openApp(newTask = true)),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(ImageProvider(band.glyph), null, GlanceModifier.size(28.dp), colorFilter = ColorFilter.tint(WidgetTones.ink(band)))
                Text("Nothing ahead", GlanceModifier.padding(top = 8.dp), TextStyle(WidgetTones.ink(band), 17.sp, FontWeight.Bold))
                Text("Tap to add a task", style = TextStyle(WidgetTones.ink(band), 13.sp))
            }
            return
        }
        val task = item.task
        val band = task.band
        val ink = WidgetTones.ink(band)
        val done = task.id == finishing
        Column(GlanceModifier.fillMaxSize().background(ImageProvider(band.card)).padding(start = 16.dp, top = 12.dp, end = 8.dp, bottom = 12.dp)) {
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Image(ImageProvider(band.glyph), band.label, GlanceModifier.size(20.dp), colorFilter = ColorFilter.tint(ink))
                val today = now.toLocalDate()
                Text(
                    if (task.date == today) band.label else TimeText.day(task.date!!, today),
                    GlanceModifier.defaultWeight().padding(start = 6.dp), TextStyle(ink, 13.sp, FontWeight.Medium), maxLines = 1,
                )
                Box(GlanceModifier.size(44.dp).clickable(finish(task.id, FinishAction.NEXT)), contentAlignment = Alignment.Center) {
                    Image(
                        ImageProvider(if (done) R.drawable.ic_star else R.drawable.ring), "Complete ${task.title}",
                        GlanceModifier.size(if (done) 34.dp else 26.dp), colorFilter = ColorFilter.tint(ink),
                    )
                }
            }
            Column(GlanceModifier.fillMaxWidth().defaultWeight().clickable(openApp(task.id))) {
                Text(TimeText.clock(task.minute!!, is24()), style = TextStyle(ink, 30.sp, FontWeight.Bold), maxLines = 1)
                Spacer(GlanceModifier.defaultWeight())
                Text(
                    task.title, maxLines = 2,
                    style = TextStyle(
                        ink, 15.sp, FontWeight.Medium,
                        textDecoration = if (done) TextDecoration.LineThrough else TextDecoration.None,
                    ),
                )
            }
        }
    }
}

class NextWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = NextWidget()
}
