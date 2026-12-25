package io.github.andoryu07.meridiem.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.andoryu07.meridiem.R
import io.github.andoryu07.meridiem.core.TimeBand
import io.github.andoryu07.meridiem.core.TimeText
import io.github.andoryu07.meridiem.data.DayPlan
import io.github.andoryu07.meridiem.data.TaskItem
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.time.temporal.WeekFields
import java.util.Locale

private const val MIDDLE = 1200
private val monthTitle = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)
private val spoken = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ENGLISH)

@Composable
fun CalendarScreen(
    items: List<TaskItem>, selected: LocalDate, onSelect: (LocalDate) -> Unit, now: LocalDateTime, actions: RowActions, bottomInset: PaddingValues,
) {
    val tones = LocalTones.current
    val today = now.toLocalDate()
    val anchor = remember { YearMonth.now() }
    val pager = rememberPagerState(MIDDLE + ChronoUnit.MONTHS.between(anchor, YearMonth.from(selected)).toInt()) { MIDDLE * 2 }
    val scope = rememberCoroutineScope()
    val byDay = remember(items) { items.filter { !it.task.done && it.task.day != null }.groupBy { it.task.day!! } }
    val plan = remember(items, selected, now) { DayPlan.of(items, selected, now) }

    Column(Modifier.fillMaxSize().background(tones.bg).statusBarsPadding()) {
        val month = anchor.plusMonths((pager.currentPage - MIDDLE).toLong())
        Row(Modifier.padding(start = 20.dp, end = 8.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(month.format(monthTitle), Modifier.weight(1f), style = MaterialTheme.typography.displaySmall, color = tones.ink)
            if (selected != today || month != anchor) {
                Pill("Today") {
                    onSelect(today)
                    scope.launch { pager.animateScrollToPage(MIDDLE) }
                }
            }
            GlyphButton(R.drawable.ic_left, "Previous month") { scope.launch { pager.animateScrollToPage(pager.currentPage - 1) } }
            GlyphButton(R.drawable.ic_right, "Next month") { scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } }
        }
        val first = remember { WeekFields.of(Locale.getDefault()).firstDayOfWeek }
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
            for (i in 0L until 7) {
                Text(
                    first.plus(i).getDisplayName(TextStyle.SHORT, Locale.ENGLISH), Modifier.weight(1f).padding(vertical = 6.dp),
                    style = MaterialTheme.typography.labelSmall, color = tones.muted, textAlign = TextAlign.Center,
                )
            }
        }
        HorizontalPager(pager, verticalAlignment = Alignment.Top) { page ->
            MonthGrid(anchor.plusMonths((page - MIDDLE).toLong()), first, today, selected, byDay, onSelect)
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = bottomInset) {
            item(key = "title") { SectionHeader(TimeText.day(selected, today), color = tones.ink) }
            tasks(plan.late.filter { it.task.date == selected } + plan.upcoming + plan.anytime, now, actions)
            if (plan.openCount == 0 && plan.done.isEmpty()) {
                item(key = "empty") { EmptyNote("Nothing planned", "Tap + to add something for this day.") }
            }
            if (plan.done.isNotEmpty()) {
                item(key = "done") { SectionHeader("Finished, ${plan.done.size}") }
                tasks(plan.done, now, actions)
            }
        }
    }
}

@Composable
private fun MonthGrid(
    month: YearMonth, first: DayOfWeek, today: LocalDate, selected: LocalDate, byDay: Map<Long, List<TaskItem>>, onSelect: (LocalDate) -> Unit,
) {
    val lead = Math.floorMod(month.atDay(1).dayOfWeek.value - first.value, 7)
    // Six rows always, so the list below doesn't jump between months.
    Column(Modifier.padding(horizontal = 12.dp)) {
        for (week in 0 until 6) {
            Row(Modifier.fillMaxWidth()) {
                for (column in 0 until 7) {
                    val n = week * 7 + column - lead + 1
                    Box(Modifier.weight(1f).height(46.dp), contentAlignment = Alignment.Center) {
                        if (n in 1..month.lengthOfMonth()) {
                            val day = month.atDay(n)
                            Day(day, day == today, day == selected, byDay[day.toEpochDay()].orEmpty()) { onSelect(day) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Day(day: LocalDate, isToday: Boolean, isSelected: Boolean, items: List<TaskItem>, onClick: () -> Unit) {
    val tones = LocalTones.current
    Column(
        Modifier
            .size(width = 44.dp, height = 44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (isSelected) tones.ink else if (isToday) tones.raised else Color.Transparent)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics {
                selected = isSelected
                contentDescription = "${day.format(spoken)}, ${items.size} tasks"
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            "${day.dayOfMonth}", style = MaterialTheme.typography.titleSmall,
            color = if (isSelected) tones.bg else tones.ink,
        )
        // One segment per part of the day that has something in it, in day order.
        val bands = items.map { it.task.band }.distinct().sortedBy { it.ordinal }
        Canvas(Modifier.padding(top = 2.dp).size(width = 30.dp, height = 5.dp)) {
            val step = 6.dp.toPx()
            val start = size.width / 2 - step * (bands.size - 1) / 2
            bands.forEachIndexed { i, band: TimeBand -> drawCircle(band.solid, 2.4.dp.toPx(), Offset(start + i * step, size.height / 2)) }
        }
    }
}
