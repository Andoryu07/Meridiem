package io.github.andoryu07.meridiem

import android.app.Application
import android.content.Context
import io.github.andoryu07.meridiem.data.MeridiemDb
import io.github.andoryu07.meridiem.data.Repository
import io.github.andoryu07.meridiem.data.Settings
import io.github.andoryu07.meridiem.reminders.Notifier
import io.github.andoryu07.meridiem.reminders.ReminderScheduler
import io.github.andoryu07.meridiem.widget.refreshWidgets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class MeridiemApp : Application() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val settings by lazy { Settings(this) }
    val notifier by lazy { Notifier(this) }
    private val db by lazy { MeridiemDb.open(this) }
    val scheduler by lazy { ReminderScheduler(this, db.dao(), settings, notifier) }
    val repo by lazy {
        Repository(db, object : Repository.Hooks {
            override suspend fun beforeChange() = scheduler.fireDue()
            override suspend fun afterChange() {
                scheduler.scheduleNext()
                notifier.clearFinished(db.dao().open())
                scope.launch { refreshWidgets(this@MeridiemApp) }
            }
        })
    }

    override fun onCreate() {
        super.onCreate()
        notifier.createChannels()
        scope.launch {
            scheduler.fireDue()
            scheduler.scheduleNext()
        }
    }
}

val Context.meridiem: MeridiemApp get() = applicationContext as MeridiemApp
