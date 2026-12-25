package io.github.andoryu07.meridiem.reminders

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.os.Build
import android.text.format.DateFormat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.createBitmap
import io.github.andoryu07.meridiem.MainActivity
import io.github.andoryu07.meridiem.R
import io.github.andoryu07.meridiem.core.TimeBand
import io.github.andoryu07.meridiem.core.TimeText
import io.github.andoryu07.meridiem.data.DayPlan
import io.github.andoryu07.meridiem.data.Task
import io.github.andoryu07.meridiem.meridiem
import io.github.andoryu07.meridiem.ui.colors
import io.github.andoryu07.meridiem.ui.glyph
import java.time.LocalDateTime
import java.time.ZoneId

class Notifier(private val context: Context) {
    private val manager = NotificationManagerCompat.from(context)

    fun createChannels() {
        val system = context.getSystemService(NotificationManager::class.java)
        system.createNotificationChannel(
            NotificationChannel(REMINDERS, "Task reminders", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "When a task is due, or shortly before"
                enableVibration(true)
            },
        )
        system.createNotificationChannel(
            NotificationChannel(BRIEF, "Morning brief", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "What's ahead today"
            },
        )
    }

    fun allowed(): Boolean = manager.areNotificationsEnabled() &&
        (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(
            context, Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED)

    fun remind(task: Task) {
        val now = LocalDateTime.now()
        val is24 = DateFormat.is24HourFormat(context)
        val due = task.due
        val line = when {
            due == null -> task.date?.let { TimeText.day(it, now.toLocalDate()) } ?: "Reminder"
            else -> {
                val clock = TimeText.clock(task.minute!!, is24)
                val day = task.date!!.takeIf { it != now.toLocalDate() }?.let { TimeText.day(it, now.toLocalDate()) + ", " }
                "${day.orEmpty()}$clock · ${TimeText.relative(due, now)}"
            }
        }
        val snooze = context.meridiem.settings.prefs.value.snoozeMinutes
        val builder = NotificationCompat.Builder(context, REMINDERS)
            .setSmallIcon(R.drawable.ic_notification)
            .setLargeIcon(tile(task.band))
            .setColor(task.band.colors.onLight)
            .setContentTitle(task.title)
            .setContentText(line)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(open(task.id))
            .addAction(0, "Done", action(ReminderReceiver.DONE, task.id))
            .addAction(0, "Snooze ${TimeText.span(snooze.toLong())}", action(ReminderReceiver.SNOOZE, task.id))
            .addAction(0, "Tomorrow", action(ReminderReceiver.TOMORROW, task.id))
        due?.let { builder.setWhen(it.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()).setShowWhen(false) }
        if (task.notes.isNotBlank()) {
            builder.setStyle(NotificationCompat.BigTextStyle().bigText("$line\n${task.notes}"))
        }
        post(task.id.toInt(), builder)
    }

    fun brief(plan: DayPlan) {
        if (plan.openCount == 0) return
        val is24 = DateFormat.is24HourFormat(context)
        val count = if (plan.openCount == 1) "1 task today" else "${plan.openCount} tasks today"
        val first = plan.next?.task
        val lines = NotificationCompat.InboxStyle()
        plan.open.take(6).forEach { item ->
            val time = item.task.minute?.let { TimeText.clock(it, is24) + "  " }.orEmpty()
            lines.addLine(time + item.task.title)
        }
        post(
            BRIEF_ID,
            NotificationCompat.Builder(context, BRIEF)
                .setSmallIcon(R.drawable.ic_notification)
                .setLargeIcon(tile(TimeBand.DAWN))
                .setColor(TimeBand.DAWN.colors.onLight)
                .setContentTitle(count)
                .setContentText(first?.let { "First up at ${TimeText.clock(it.minute!!, is24)}: ${it.title}" } ?: plan.open.first().task.title)
                .setStyle(lines)
                .setAutoCancel(true)
                .setContentIntent(open(null)),
        )
    }

    /** Removes reminders whose task was finished or deleted somewhere else. */
    fun clearFinished(open: List<Task>) {
        val ids = open.mapTo(HashSet()) { it.id.toInt() }
        context.getSystemService(NotificationManager::class.java).activeNotifications
            .filter { it.notification.channelId == REMINDERS && it.id !in ids }
            .forEach { manager.cancel(it.id) }
    }

    fun cancel(taskId: Long) = manager.cancel(taskId.toInt())

    @Suppress("MissingPermission") // checked by allowed()
    private fun post(id: Int, builder: NotificationCompat.Builder) {
        if (allowed()) manager.notify(id, builder.build())
    }

    private fun open(taskId: Long?): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        taskId?.let { intent.setAction("open:$it").putExtra(MainActivity.EXTRA_TASK, it) }
        return PendingIntent.getActivity(
            context, taskId?.toInt() ?: BRIEF_ID, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun action(action: String, taskId: Long): PendingIntent = PendingIntent.getBroadcast(
        context, taskId.toInt(),
        Intent(context, ReminderReceiver::class.java).setAction(action).putExtra(ReminderReceiver.TASK, taskId),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    /** The same sky tile the task has in the app. */
    private fun tile(band: TimeBand): Bitmap {
        val size = 128
        val bitmap = createBitmap(size, size)
        val canvas = Canvas(bitmap)
        val colors = band.colors
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, 0f, size.toFloat(), colors.top, colors.bottom, Shader.TileMode.CLAMP)
        }
        canvas.drawRoundRect(0f, 0f, size.toFloat(), size.toFloat(), 36f, 36f, paint)
        ContextCompat.getDrawable(context, band.glyph)?.mutate()?.apply {
            setTint(colors.ink)
            setBounds(28, 28, size - 28, size - 28)
            draw(canvas)
        }
        return bitmap
    }

    private companion object {
        const val REMINDERS = "reminders"
        const val BRIEF = "brief"
        const val BRIEF_ID = -1
    }
}
