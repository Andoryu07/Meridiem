package io.github.andoryu07.meridiem.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.andoryu07.meridiem.meridiem
import io.github.andoryu07.meridiem.widget.refreshWidgets
import kotlinx.coroutines.launch
import java.time.LocalDate

private fun BroadcastReceiver.async(context: Context, block: suspend () -> Unit) {
    val result = goAsync()
    context.meridiem.scope.launch {
        try {
            block()
        } finally {
            result.finish()
        }
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.meridiem
        val id = intent.getLongExtra(TASK, -1)
        async(context) {
            when (intent.action) {
                FIRE -> {
                    app.scheduler.fireDue()
                    app.scheduler.scheduleNext()
                }
                TICK -> {
                    app.scheduler.scheduleNext()
                    refreshWidgets(app)
                }
                DONE -> {
                    app.notifier.cancel(id)
                    app.repo.complete(id)
                }
                SNOOZE -> {
                    app.notifier.cancel(id)
                    app.repo.snooze(id, app.settings.prefs.value.snoozeMinutes)
                }
                TOMORROW -> {
                    app.notifier.cancel(id)
                    app.repo.moveTo(id, LocalDate.now().plusDays(1))
                }
            }
        }
    }

    companion object {
        const val FIRE = "io.github.andoryu07.meridiem.FIRE"
        const val TICK = "io.github.andoryu07.meridiem.TICK"
        const val DONE = "io.github.andoryu07.meridiem.DONE"
        const val SNOOZE = "io.github.andoryu07.meridiem.SNOOZE"
        const val TOMORROW = "io.github.andoryu07.meridiem.TOMORROW"
        const val TASK = "task"
    }
}

/** Alarms don't survive a reboot, and wall-clock times shift with the clock and zone. */
class SystemEventReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = async(context) {
        context.meridiem.scheduler.fireDue()
        context.meridiem.scheduler.scheduleNext()
        refreshWidgets(context.meridiem)
    }
}
