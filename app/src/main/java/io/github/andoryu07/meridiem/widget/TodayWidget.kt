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
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextDecoration
import androidx.glance.text.TextStyle
import io.github.andoryu07.meridiem.R
import io.github.andoryu07.meridiem.core.TimeBand
import io.github.andoryu07.meridiem.core.TimeText
import io.github.andoryu07.meridiem.data.DayPlan
import io.github.andoryu07.meridiem.data.TaskItem
import io.github.andoryu07.meridiem.meridiem
import io.github.andoryu07.meridiem.ui.glyph
import io.github.andoryu07.meridiem.ui.tile
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

class TodayWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = context.meridiem.repo
        val first = repo.all()
        provideContent {
            val items by repo.items.collectAsState(first)
            val state = currentState<Preferences>()
            state[WidgetKeys.tick]
            Content(items, LocalDateTime.now(), state[WidgetKeys.finishing])
        }
    }

    @Composable
    private fun Content(items: List<TaskItem>, now: LocalDateTime, finishing: Long?) {
        val plan = DayPlan.of(items, now.toLocalDate(), now)
        val open = plan.open
        Column(GlanceModifier.fillMaxSize().background(ImageProvider(R.drawable.widget_bg)).padding(top = 12.dp, start = 14.dp, end = 10.dp)) {
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(GlanceModifier.defaultWeight().clickable(openApp())) {
                    Text(
                        now.format(DateTimeFormatter.ofPattern("EEEE d MMM", Locale.ENGLISH)),
                        style = TextStyle(WidgetTones.ink, 18.sp, FontWeight.Bold), maxLines = 1,
                    )
                    Text(
                        when {
                            open.isEmpty() && plan.done.isNotEmpty() -> "Clear sky"
                            open.isEmpty() -> "Nothing due"
                            else -> "${open.size} left, ${plan.done.size} finished"
                        },
                        style = TextStyle(WidgetTones.muted, 13.sp), maxLines = 1,
                    )
                }
                val band = TimeBand.of(now.hour * 60 + now.minute)
                Box(
                    GlanceModifier.size(44.dp).background(ImageProvider(band.tile)).clickable(openApp(newTask = true)),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(ImageProvider(R.drawable.ic_add), "New task", GlanceModifier.size(24.dp), colorFilter = ColorFilter.tint(WidgetTones.ink(band)))
                }
            }
            if (open.isEmpty()) {
                Box(GlanceModifier.fillMaxSize().clickable(openApp()), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Image(ImageProvider(R.drawable.ic_star), null, GlanceModifier.size(28.dp), colorFilter = ColorFilter.tint(WidgetTones.band(TimeBand.GOLDEN)))
                        Text(
                            if (plan.done.isEmpty()) "Tap + to plan something" else "${plan.done.size} in the sky today",
                            GlanceModifier.padding(top = 6.dp), TextStyle(WidgetTones.muted, 14.sp, textAlign = TextAlign.Center),
                        )
                    }
                }
            } else {
                LazyColumn(GlanceModifier.fillMaxSize().padding(top = 8.dp)) {
                    items(open, { it.task.id }) { Line(it, now, it.task.id == finishing) }
                }
            }
        }
    }

    @Composable
    private fun Line(item: TaskItem, now: LocalDateTime, finishing: Boolean) {
        val task = item.task
        val band = task.band
        val late = task.isLate(now)
        Row(GlanceModifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(GlanceModifier.defaultWeight().clickable(openApp(task.id)), verticalAlignment = Alignment.CenterVertically) {
                Column(
                    GlanceModifier.size(48.dp, 44.dp).background(ImageProvider(band.tile)),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalAlignment = Alignment.CenterVertically,
                ) {
                    val minute = task.minute
                    Image(
                        ImageProvider(band.glyph), band.label, GlanceModifier.size(if (minute == null) 24.dp else 15.dp),
                        colorFilter = ColorFilter.tint(WidgetTones.ink(band)),
                    )
                    if (minute != null) {
                        val is24 = is24()
                        Text(
                            TimeText.clock(minute, is24).let { if (is24) it else it.replace(" AM", "a").replace(" PM", "p") },
                            style = TextStyle(WidgetTones.ink(band), 13.sp, FontWeight.Bold), maxLines = 1,
                        )
                    }
                }
                Column(GlanceModifier.defaultWeight().padding(start = 10.dp)) {
                    Text(
                        task.title, maxLines = 1,
                        style = TextStyle(
                            if (finishing) WidgetTones.muted else WidgetTones.ink, 15.sp, FontWeight.Medium,
                            textDecoration = if (finishing) TextDecoration.LineThrough else TextDecoration.None,
                        ),
                    )
                    val detail = when {
                        late && task.date != now.toLocalDate() -> "Past due, ${TimeText.day(task.date!!, now.toLocalDate())}"
                        late -> "Past due"
                        else -> band.label
                    }
                    Text(detail, style = TextStyle(if (late) WidgetTones.late else WidgetTones.band(band), 12.sp, FontWeight.Medium), maxLines = 1)
                }
            }
            Box(
                GlanceModifier.size(48.dp).clickable(finish(task.id, FinishAction.TODAY)),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    ImageProvider(if (finishing) R.drawable.ic_star else R.drawable.ring), "Complete ${task.title}",
                    GlanceModifier.size(if (finishing) 34.dp else 26.dp), colorFilter = ColorFilter.tint(WidgetTones.band(band)),
                )
            }
        }
    }
}

class TodayWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = TodayWidget()
}
