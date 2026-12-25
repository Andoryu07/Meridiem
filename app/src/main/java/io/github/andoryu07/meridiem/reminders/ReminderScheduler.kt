package io.github.andoryu07.meridiem.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import io.github.andoryu07.meridiem.data.DayPlan
import io.github.andoryu07.meridiem.data.MeridiemDao
import io.github.andoryu07.meridiem.data.ReminderPlan
import io.github.andoryu07.meridiem.data.Settings
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Keeps exactly one exact alarm set, for the next reminder of any task. When it
 * goes off, everything that came due since the last one is shown, so nothing is
 * lost if the phone was off or an alarm arrived late.
 */
class ReminderScheduler(
    private val context: Context,
    private val dao: MeridiemDao,
    private val settings: Settings,
    private val notifier: Notifier,
) {
    private val lock = Mutex()
    private val alarms = context.getSystemService(AlarmManager::class.java)
    private val zone get() = ZoneId.systemDefault()

    /** Shows everything due since the last check. */
    suspend fun fireDue() = lock.withLock {
        val now = System.currentTimeMillis()
        val stored = settings.lastFired
        // First run, or the clock was moved back.
        val from = if (stored == 0L || stored > now) now else maxOf(stored, now - CATCH_UP)
        val open = dao.open()
        ReminderPlan.dueBetween(open, from, now, zone).forEach(notifier::remind)

        val prefs = settings.prefs.value
        if (prefs.briefOn && ReminderPlan.nextDaily(prefs.briefMinute, from, zone) <= now) {
            val at = LocalDateTime.now()
            notifier.brief(DayPlan.of(dao.all(), at.toLocalDate(), at))
        }
        settings.lastFired = now
    }

    suspend fun scheduleNext() = lock.withLock {
        val now = settings.lastFired.takeIf { it > 0 } ?: System.currentTimeMillis()
        val open = dao.open()
        val prefs = settings.prefs.value
        val next = listOfNotNull(
            ReminderPlan.nextAfter(open, now, zone),
            if (prefs.briefOn) ReminderPlan.nextDaily(prefs.briefMinute, now, zone) else null,
        ).minOrNull()
        val fire = pending(ReminderReceiver.FIRE, 1)
        if (next == null) alarms.cancel(fire) else setExact(next, fire)

        // Widgets need a nudge when a task turns late and when the day changes. This one doesn't wake the phone.
        val dueSoon = open.mapNotNull { it.due?.atZone(zone)?.toInstant()?.toEpochMilli() }
            .map { it + 60_000 }.filter { it > now }
        val tick = (dueSoon + ReminderPlan.nextDaily(0, now, zone)).min()
        alarms.set(AlarmManager.RTC, tick, pending(ReminderReceiver.TICK, 2))
    }

    fun canBeExact(): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()

    private fun setExact(at: Long, intent: PendingIntent) {
        if (canBeExact()) alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent)
        else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent)
    }

    private fun pending(action: String, code: Int) = PendingIntent.getBroadcast(
        context, code,
        Intent(context, ReminderReceiver::class.java).setAction(action),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private companion object {
        const val CATCH_UP = 24 * 60 * 60_000L
    }
}
