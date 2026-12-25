package io.github.andoryu07.meridiem.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class ThemeMode(val label: String) { SYSTEM("System"), LIGHT("Light"), DARK("Dark") }

data class Prefs(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val sound: Boolean = true,
    val haptics: Boolean = true,
    /** Reminder offset given to new timed tasks, or null for none. */
    val defaultReminder: Int? = 0,
    val briefOn: Boolean = false,
    val briefMinute: Int = 8 * 60,
    val snoozeMinutes: Int = 10,
)

class Settings(context: Context) {
    private val store = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(read())
    val prefs: StateFlow<Prefs> = state

    /** Reminders up to this moment have been shown. */
    var lastFired: Long
        get() = store.getLong("lastFired", 0)
        set(value) = store.edit { putLong("lastFired", value) }

    private fun read() = Prefs(
        theme = ThemeMode.entries.firstOrNull { it.name == store.getString("theme", null) } ?: ThemeMode.SYSTEM,
        sound = store.getBoolean("sound", true),
        haptics = store.getBoolean("haptics", true),
        defaultReminder = store.getInt("defaultReminder", 0).takeIf { it >= 0 },
        briefOn = store.getBoolean("briefOn", false),
        briefMinute = store.getInt("briefMinute", 8 * 60),
        snoozeMinutes = store.getInt("snoozeMinutes", 10),
    )

    fun update(change: (Prefs) -> Prefs) {
        val next = change(state.value)
        store.edit {
            putString("theme", next.theme.name)
            putBoolean("sound", next.sound)
            putBoolean("haptics", next.haptics)
            putInt("defaultReminder", next.defaultReminder ?: -1)
            putBoolean("briefOn", next.briefOn)
            putInt("briefMinute", next.briefMinute)
            putInt("snoozeMinutes", next.snoozeMinutes)
        }
        state.value = next
    }
}
