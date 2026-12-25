package io.github.andoryu07.meridiem.core

/**
 * The part of the day a task belongs to. Hue always means "what time of day",
 * in the app, in widgets and in notifications.
 */
enum class TimeBand(val label: String, val start: Int, val end: Int) {
    DAWN("Dawn", 5 * 60, 9 * 60),
    MIDDAY("Midday", 9 * 60, 14 * 60),
    GOLDEN("Golden hour", 14 * 60, 18 * 60),
    DUSK("Dusk", 18 * 60, 22 * 60),
    NIGHT("Night", 22 * 60, 5 * 60),
    ANYTIME("Anytime", 0, 0);

    companion object {
        fun of(minute: Int?): TimeBand = when (minute) {
            null -> ANYTIME
            in DAWN.start until DAWN.end -> DAWN
            in MIDDAY.start until MIDDAY.end -> MIDDAY
            in GOLDEN.start until GOLDEN.end -> GOLDEN
            in DUSK.start until DUSK.end -> DUSK
            else -> NIGHT
        }
    }
}
