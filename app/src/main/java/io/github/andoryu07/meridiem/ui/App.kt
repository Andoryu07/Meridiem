package io.github.andoryu07.meridiem.ui

import android.Manifest
import android.os.Build
import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.andoryu07.meridiem.R
import io.github.andoryu07.meridiem.core.TimeBand
import io.github.andoryu07.meridiem.data.DayPlan
import io.github.andoryu07.meridiem.meridiem
import kotlinx.coroutines.delay
import java.time.LocalDate

enum class Tab(val label: String, val icon: Int) {
    TODAY("Today", R.drawable.ic_today),
    CALENDAR("Calendar", R.drawable.ic_calendar),
    LISTS("Lists", R.drawable.ic_lists),
    SKY("Sky", R.drawable.ic_sky),
}

/** Something outside the app (widget, shortcut, notification) asking for a screen. */
sealed interface Launch {
    data object NewTask : Launch
    data class Open(val id: Long) : Launch
}

/** The rounded square between a circle and a square, for the add button. */
private object Squircle : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val path = android.graphics.Path()
        SkyGeometry.superellipse(path, size.minDimension / 2, 3.6f, size.width / 2, size.height / 2)
        return Outline.Generic(path.asComposePath())
    }
}

@Composable
fun MeridiemRoot(vm: MainViewModel, launch: Launch?, onLaunchHandled: () -> Unit, onLightStatusIcons: (Boolean) -> Unit) {
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    MeridiemTheme(prefs.theme) {
        val tones = LocalTones.current
        val context = LocalContext.current
        val view = LocalView.current
        val scope = rememberCoroutineScope()
        val now by rememberNow()
        val items by vm.items.collectAsStateWithLifecycle()
        val lists by vm.lists.collectAsStateWithLifecycle()
        val notice by vm.notice.collectAsStateWithLifecycle()
        val is24 = DateFormat.is24HourFormat(context)

        val feedback = remember { Feedback(view, scope) { vm.prefs.value } }
        val stage = remember { SkyStage(scope, feedback, view) }

        var tab by rememberSaveable { mutableStateOf(Tab.TODAY) }
        var listPage by remember { mutableStateOf<ListPage?>(null) }
        var settings by rememberSaveable { mutableStateOf(false) }
        var editor by remember { mutableStateOf<EditorRequest?>(null) }
        var calendarDay by remember { mutableStateOf(LocalDate.now()) }

        var allowed by remember { mutableStateOf(context.meridiem.notifier.allowed()) }
        LifecycleResumeEffect(Unit) {
            allowed = context.meridiem.notifier.allowed()
            onPauseOrDispose { }
        }
        val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed = it }

        LaunchedEffect(launch, items != null) {
            val all = items ?: return@LaunchedEffect
            when (launch) {
                Launch.NewTask -> editor = EditorRequest(day = LocalDate.now())
                is Launch.Open -> all.firstOrNull { it.task.id == launch.id }?.let { editor = EditorRequest(it) }
                null -> return@LaunchedEffect
            }
            onLaunchHandled()
        }
        LaunchedEffect(tab, tones.dark) { onLightStatusIcons(tab == Tab.TODAY || tones.dark) }
        BackHandler(settings || listPage != null || tab != Tab.TODAY) {
            when {
                settings -> settings = false
                listPage != null -> listPage = null
                else -> tab = Tab.TODAY
            }
        }

        val all = items
        val actions = remember(is24, lists, all) {
            RowActions(
                stage, is24,
                listLabel = { id -> lists.firstOrNull { it.id == id }?.let { "${it.emoji} ${it.name}" } },
                open = { editor = EditorRequest(it) },
                complete = { item, from ->
                    val today = LocalDate.now()
                    val finished = all.orEmpty().count { it.task.done && it.task.completedAtLocal()?.toLocalDate() == today }
                    // Only finishing something that was due can clear the day.
                    val wasDue = item.task.day?.let { it <= today.toEpochDay() } ?: false
                    stage.complete(
                        item.task, finished, from,
                        commit = { vm.complete(item.task.id) },
                        isClear = { wasDue && vm.isTodayClear() },
                        listed = { vm.awaitListed(item.task) },
                    )
                },
                reopen = { vm.reopen(it.task.id) },
                tomorrow = { vm.toTomorrow(it.task.id) },
            )
        }
        val bottom = PaddingValues(bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 112.dp)

        Box(Modifier.fillMaxSize().background(tones.bg)) {
            if (all != null) {
                AnimatedContent(
                    Triple(tab, listPage, settings), label = "screen",
                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                ) { (shown, page, inSettings) ->
                    when (shown) {
                        Tab.TODAY -> TodayScreen(DayPlan.of(all, now.toLocalDate(), now), now, actions, bottom, vm::lateToToday)
                        Tab.CALENDAR -> CalendarScreen(all, calendarDay, { calendarDay = it }, now, actions, bottom)
                        Tab.LISTS -> if (page == null) {
                            ListsScreen(all, lists, now, actions, bottom, { listPage = it }, vm::saveList)
                        } else {
                            ListPageScreen(page, all, lists, now, actions, bottom, { listPage = null }, vm::saveList, vm::deleteList)
                        }
                        Tab.SKY -> if (inSettings) {
                            SettingsScreen(prefs, is24, allowed, bottom, { settings = false }, vm::setPrefs, vm::export, vm::import)
                        } else {
                            SkyScreen(all, now.toLocalDate(), is24, bottom) { settings = true }
                        }
                    }
                }
            }

            Column(Modifier.align(Alignment.BottomCenter)) {
                NoticePill(notice, { vm.notice.value = null }) {
                    stage.release(it.before.task.id)
                    vm.undo(it)
                }
                BottomBar(tab, stage, TimeBand.of(now.hour * 60 + now.minute), {
                    if (tab == it) {
                        listPage = null
                        settings = false
                    }
                    tab = it
                }) {
                    editor = when (tab) {
                        Tab.CALENDAR -> EditorRequest(day = calendarDay)
                        Tab.LISTS -> when (val page = listPage) {
                            is ListPage.One -> EditorRequest(listId = page.id)
                            ListPage.NoDate, ListPage.Loose -> EditorRequest()
                            else -> EditorRequest(day = LocalDate.now())
                        }
                        else -> EditorRequest(day = LocalDate.now())
                    }
                }
            }
            SkyOverlay(stage, Modifier.fillMaxSize())
        }

        editor?.let { request ->
            EditorSheet(
                request, lists, prefs, is24, feedback,
                onDismiss = { editor = null },
                onSave = { task, steps, newList ->
                    vm.save(task, steps, newList)
                    // Asked for the first time it matters, not on launch.
                    if (task.reminders.isNotEmpty() && !allowed && Build.VERSION.SDK_INT >= 33) {
                        askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                },
                onDelete = { vm.delete(it) },
            )
        }
    }
}

@Composable
private fun NoticePill(notice: Notice?, onTimeout: () -> Unit, onUndo: (io.github.andoryu07.meridiem.data.UndoToken) -> Unit) {
    val tones = LocalTones.current
    var last by remember { mutableStateOf(notice) }
    if (notice != null) last = notice
    LaunchedEffect(notice?.key) {
        if (notice != null) {
            delay(5000)
            onTimeout()
        }
    }
    AnimatedVisibility(
        notice != null, Modifier.fillMaxWidth(),
        enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut(),
    ) {
        val shown = last ?: return@AnimatedVisibility
        Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
            Row(
                Modifier.clip(RoundedCornerShape(16.dp)).background(tones.ink).padding(start = 18.dp, end = if (shown.undo != null) 6.dp else 18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(shown.text, Modifier.padding(vertical = 12.dp), style = MaterialTheme.typography.labelLarge, color = tones.bg)
                shown.undo?.let { token ->
                    Text(
                        "Undo",
                        Modifier.padding(start = 6.dp).clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button) { onUndo(token) }.padding(12.dp),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (tones.dark) TimeBand.GOLDEN.colors.onLight.let { androidx.compose.ui.graphics.Color(it) }
                        else androidx.compose.ui.graphics.Color(TimeBand.GOLDEN.colors.onDark),
                    )
                }
            }
        }
    }
}

@Composable
private fun BottomBar(tab: Tab, stage: SkyStage, band: TimeBand, onTab: (Tab) -> Unit, onAdd: () -> Unit) {
    val tones = LocalTones.current
    Box(Modifier.fillMaxWidth().background(tones.surface).navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().height(68.dp), verticalAlignment = Alignment.CenterVertically) {
            Tab.entries.forEachIndexed { i, entry ->
                if (i == 2) {
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        Box(
                            Modifier.size(56.dp).shadow(6.dp, Squircle).background(band.brush, Squircle).clip(Squircle)
                                .clickable(role = Role.Button, onClick = onAdd),
                            contentAlignment = Alignment.Center,
                        ) { Glyph(R.drawable.ic_add, "New task", 28.dp, band.ink) }
                    }
                }
                val on = entry == tab
                Column(
                    Modifier.weight(1f).height(68.dp)
                        .clickable(remember { MutableInteractionSource() }, null, role = Role.Tab) { onTab(entry) }
                        .semantics {
                            selected = on
                            contentDescription = entry.label
                        },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                ) {
                    val color = if (on) tones.ink else tones.muted
                    val pulse = if (entry == Tab.SKY) stage.tabPulse.value else 1f
                    Glyph(
                        entry.icon, null, 24.dp, if (pulse > 1.02f) TimeBand.GOLDEN.textColor() else color,
                        Modifier.scale(pulse).onGloballyPositioned {
                            if (entry == Tab.SKY) stage.skyTab = it.positionInRoot() + Offset(it.size.width / 2f, it.size.height / 2f)
                        },
                    )
                    Text(entry.label, Modifier.padding(top = 3.dp), style = MaterialTheme.typography.labelSmall, color = color)
                }
            }
        }
    }
}
