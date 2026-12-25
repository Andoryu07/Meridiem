# Meridiem

A task tracker for Android where time has a color. Every task sits on a tile of sky from the hour it's due, so you can tell a dawn task from a dusk one before reading a word. Finish it, and it becomes a star in that day's constellation.

**[Download the latest APK](https://github.com/Andoryu07/Meridiem/releases/latest)** (Android 8.0 or newer)

| Finishing a task | Today | Adding a task |
| :---: | :---: | :---: |
| <img src="docs/finish.gif" width="250" alt="A finished task folds into a star and flies into the sky"> | <img src="docs/01-today.png" width="250" alt="Today, with tasks colored by the hour they are due"> | <img src="docs/03-editor.png" width="250" alt="The editor reading the date, time, repeat and list from typed text"> |

## What it does

**Shows when, at a glance.** Dawn is coral, midday blue, golden hour amber, dusk magenta, night indigo. Each part of the day also has its own glyph, so color is never the only cue. Overdue tasks are grouped above a line marking the present, and the next task up is drawn larger.

**Makes finishing feel good.** The ring tightens, fills with the color of its hour and throws off sparks while the title is struck through. Then it folds into a star and flies up into the sky. The chime climbs one note with each task you finish that day. Clear the whole day and you get a meteor shower.

**Understands what you type.** `Call the dentist tomorrow 14:30 every month #Work !` sets the date, time, repeat, list and star. Or drag along the sky strip to pick a time.

**Reminds you.** Exact alarms that survive a reboot, with Done, Snooze and Tomorrow on the notification. A morning brief is optional.

**Lives on your home screen.** Three resizable widgets:

- **Today**: the day's tasks, finished with a tap
- **Next up**: the next task on the sky of its hour
- **Sky**: the sun's position, what's ahead and the stars so far

| Today and Next up widgets | Sky widget | Notification |
| :---: | :---: | :---: |
| <img src="docs/18-widget-finished.png" width="250" alt="The Today and Next up widgets, with a task being finished"> | <img src="docs/16-widgets.png" width="250" alt="The Sky widget on a home screen"> | <img src="docs/14-notification.png" width="250" alt="A reminder with Done, Snooze and Tomorrow"> |

Also: repeating tasks, steps, notes, lists, search, a month calendar, a two-week star chart, streaks, undo for everything, light and dark themes, and backup to a JSON file.

| Calendar | Star chart | Dark theme |
| :---: | :---: | :---: |
| <img src="docs/05-calendar.png" width="250" alt="Month calendar with a dot for each task in the color of its hour"> | <img src="docs/08-sky.png" width="250" alt="Two weeks of finished tasks as constellations"> | <img src="docs/11-today-dark.png" width="250" alt="Today in the dark theme"> |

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
