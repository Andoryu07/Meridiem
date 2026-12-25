package io.github.andoryu07.meridiem.widget

import android.content.Context
import android.content.Intent
import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.LocalContext
import androidx.glance.action.Action
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.color.ColorProvider
import androidx.glance.unit.ColorProvider as Fixed
import io.github.andoryu07.meridiem.MainActivity
import io.github.andoryu07.meridiem.core.TimeBand
import io.github.andoryu07.meridiem.meridiem
import io.github.andoryu07.meridiem.ui.colors
import kotlinx.coroutines.delay

internal object WidgetKeys {
    /** Changes on every refresh, so that the content is composed again with the current time. */
    val tick = longPreferencesKey("tick")

    /** The task being finished right now, while its star is showing. */
    val finishing = longPreferencesKey("finishing")
}

internal object WidgetTones {
    val ink = ColorProvider(day = Color(0xFF1B2145), night = Color(0xFFE9ECF8))
    val muted = ColorProvider(day = Color(0xFF5D6685), night = Color(0xFF9AA3C2))
    val late = ColorProvider(day = Color(0xFFBF2431), night = Color(0xFFFF8A80))
    val white = Fixed(Color.White)
    fun band(band: TimeBand) = ColorProvider(day = Color(band.colors.onLight), night = Color(band.colors.onDark))
    fun ink(band: TimeBand) = Fixed(Color(band.colors.ink))
}

private val widgets: List<GlanceAppWidget> = listOf(TodayWidget(), NextWidget(), SkyWidget())

suspend fun refreshWidgets(context: Context) {
    val manager = GlanceAppWidgetManager(context)
    for (widget in widgets) {
        for (id in manager.getGlanceIds(widget.javaClass)) {
            runCatching {
                updateAppWidgetState(context, id) { it[WidgetKeys.tick] = System.nanoTime() }
                widget.update(context, id)
            }
        }
    }
}

@Composable
internal fun is24(): Boolean = DateFormat.is24HourFormat(LocalContext.current)

@Composable
internal fun openApp(taskId: Long? = null, newTask: Boolean = false): Action {
    val intent = Intent(LocalContext.current, MainActivity::class.java)
        .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    if (newTask) intent.action = MainActivity.ACTION_NEW
    if (taskId != null) intent.setAction("open:$taskId").putExtra(MainActivity.EXTRA_TASK, taskId)
    return actionStartActivity(intent)
}

internal val taskKey = ActionParameters.Key<Long>("task")
internal val kindKey = ActionParameters.Key<Int>("kind")

internal fun finish(taskId: Long, widget: Int): Action =
    actionRunCallback<FinishAction>(actionParametersOf(taskKey to taskId, kindKey to widget))

/** Finishes a task from a widget: the ring turns into a star and the title is struck before the row leaves. */
class FinishAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val id = parameters[taskKey] ?: return
        val widget = widgets[parameters[kindKey] ?: 0]
        updateAppWidgetState(context, glanceId) { it[WidgetKeys.finishing] = id }
        widget.update(context, glanceId)
        delay(700)
        try {
            context.meridiem.notifier.cancel(id)
            context.meridiem.repo.complete(id)
        } finally {
            updateAppWidgetState(context, glanceId) { it.remove(WidgetKeys.finishing) }
            widget.update(context, glanceId)
        }
    }

    internal companion object {
        const val TODAY = 0
        const val NEXT = 1
    }
}
