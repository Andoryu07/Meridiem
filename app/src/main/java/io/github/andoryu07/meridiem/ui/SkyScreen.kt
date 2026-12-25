package io.github.andoryu07.meridiem.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import io.github.andoryu07.meridiem.R
import io.github.andoryu07.meridiem.core.TimeBand
import io.github.andoryu07.meridiem.core.TimeText
import io.github.andoryu07.meridiem.data.Stats
import io.github.andoryu07.meridiem.data.TaskItem
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val DAYS = 14
private val rowDay = DateTimeFormatter.ofPattern("EEE d", Locale.ENGLISH)

@Composable
fun SkyScreen(items: List<TaskItem>, today: LocalDate, is24: Boolean, bottomInset: PaddingValues, onSettings: () -> Unit) {
    val tones = LocalTones.current
    val finished = remember(items) { items.mapNotNull { item -> item.task.completedAtLocal()?.takeIf { item.task.done }?.let { item.task to it } } }
    val stats = remember(finished, today) { Stats.of(finished.map { it.second.toLocalDate() }, today) }

    Column(
        Modifier.fillMaxSize().background(tones.bg).statusBarsPadding().verticalScroll(rememberScrollState()).padding(bottomInset),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Row(Modifier.padding(start = 20.dp, end = 8.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Your sky", Modifier.weight(1f), style = MaterialTheme.typography.displaySmall, color = tones.ink)
            GlyphButton(R.drawable.ic_settings, "Settings", onClick = onSettings)
        }
        Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.Bottom) {
            Text("${stats.streak}", Modifier.alignByBaseline(), style = MaterialTheme.typography.displayLarge, color = TimeBand.GOLDEN.textColor())
            Text(
                (if (stats.streak == 1) "day in a row" else "days in a row") + if (stats.best > stats.streak) ". Your best is ${stats.best}." else "",
                Modifier.alignByBaseline().padding(start = 10.dp), style = MaterialTheme.typography.bodyLarge, color = tones.ink,
            )
        }

        val measurer = rememberTextMeasurer()
        val label = MaterialTheme.typography.labelSmall.copy(color = Color.White.copy(alpha = 0.7f))
        val painter = remember { SkyPainter() }
        val rows = remember(finished, today) {
            (0 until DAYS).map { back ->
                val day = today.minusDays(back.toLong())
                day to finished.filter { it.second.toLocalDate() == day }.sortedBy { it.second }
            }
        }
        Canvas(
            Modifier
                .padding(horizontal = 12.dp).fillMaxWidth().height(28.dp * DAYS + 44.dp)
                .clip(RoundedCornerShape(26.dp))
                .semantics { contentDescription = "Star chart of the last two weeks: ${rows.sumOf { it.second.size }} finished tasks" },
        ) {
            drawRect(Brush.verticalGradient(listOf(Color(0xFF0D1236), Color(0xFF1D2560), Color(0xFF3B3A80))))
            val left = 62.dp.toPx()
            val right = size.width - 18.dp.toPx()
            val top = 38.dp.toPx()
            val step = 28.dp.toPx()
            fun x(minute: Int) = left + (right - left) * minute / 1440f
            for (h in listOf(0, 6, 12, 18)) {
                drawLine(Color.White.copy(alpha = 0.1f), Offset(x(h * 60), top - 8.dp.toPx()), Offset(x(h * 60), size.height - 12.dp.toPx()), 1.dp.toPx())
                val text = measurer.measure(TimeText.clock(h * 60, is24).let { if (is24) it else it.replace(":00", "") }, label)
                drawText(text, topLeft = Offset(x(h * 60) - if (h == 0) 0f else text.size.width / 2f, 12.dp.toPx()))
            }
            rows.forEachIndexed { i, (day, done) ->
                val y = top + step * i + step / 2
                val name = measurer.measure(if (i == 0) "Today" else day.format(rowDay), label)
                drawText(name, topLeft = Offset(14.dp.toPx(), y - name.size.height / 2f))
                val points = done.mapIndexed { n, (task, at) ->
                    // A slight sway keeps a day from reading as a ruled line.
                    Offset(x(at.hour * 60 + at.minute), y + (if (n % 2 == 0) -1 else 1) * ((task.id % 4) + 1) * 1.2.dp.toPx())
                }
                points.zipWithNext { a, b -> drawLine(Color.White.copy(alpha = 0.4f), a, b, 1.dp.toPx()) }
                drawIntoCanvas { canvas ->
                    points.forEachIndexed { n, p ->
                        val task = done[n].first
                        painter.star(canvas.nativeCanvas, p.x, p.y, (if (task.starred) 9.dp else 7.dp).toPx(), task.band)
                    }
                }
            }
        }
        Text(
            when (stats.total) {
                0 -> "Finish a task and its star shows up here, at the hour you did it."
                1 -> "One star so far, ${stats.thisWeek} in the last 7 days."
                else -> "${stats.total} stars in all, ${stats.thisWeek} in the last 7 days. Color shows when each task was due."
            },
            Modifier.padding(horizontal = 20.dp), style = MaterialTheme.typography.bodyMedium, color = tones.muted,
        )
    }
}
