# Meridiem

A task tracker for Android where time has a color. Every task sits on a tile of sky from the hour it's due, so you can tell a dawn task from a dusk one before reading a word. Finish it, and it becomes a star in that day's constellation.

**[Download the latest APK](https://github.com/Andoryu07/Meridiem/releases/latest)** (Android 8.0 or newer)

## What it does

**Shows when, at a glance.** Dawn is coral, midday blue, golden hour amber, dusk magenta, night indigo. Each part of the day also has its own glyph, so color is never the only cue. Overdue tasks are grouped above a line marking the present, and the next task up is drawn larger.

**Makes finishing feel good.** The ring tightens, fills with the color of its hour and throws off sparks while the title is struck through. Then it folds into a star and flies up into the sky. The chime climbs one note with each task you finish that day. Clear the whole day and you get a meteor shower.

**Understands what you type.** `Call the dentist tomorrow 14:30 every month #Work !` sets the date, time, repeat, list and star. Or drag along the sky strip to pick a time.

**Reminds you.** Exact alarms that survive a reboot, with Done, Snooze and Tomorrow on the notification. A morning brief is optional.

**Lives on your home screen.** Three resizable widgets:

- **Today**: the day's tasks, finished with a tap
- **Next up**: the next task on the sky of its hour
- **Sky**: the sun's position, what's ahead and the stars so far

Also: repeating tasks, steps, notes, lists, search, a month calendar, a two-week star chart, streaks, undo for everything, light and dark themes, and backup to a JSON file.

Meridiem works offline. It has no account, ads, tracking or paid tier, and it doesn't ask for internet access.

## Install

1. Download `Meridiem-x.y.z.apk` from [Releases](https://github.com/Andoryu07/Meridiem/releases/latest) on your phone.
2. Open it, and allow your browser or file manager to install apps when Android asks.
3. For widgets, long-press the home screen, choose Widgets and look for Meridiem.

If reminders arrive late, set Meridiem's battery use to Unrestricted. Some manufacturers put background apps to sleep.

## Build

Open the project in Android Studio, or with Gradle 9.9 and JDK 21:

```
gradle assembleDebug
```

Kotlin, Jetpack Compose, Room and Glance. The time, repeat and parsing logic in `core` has no Android dependencies and is covered by unit tests. The device tests in `app/src/androidTest` run the app, its notifications and widgets on an emulator.

The typeface is [Bricolage Grotesque](https://github.com/ateliertriay/bricolage) (SIL Open Font License 1.1), fetched during the build.
