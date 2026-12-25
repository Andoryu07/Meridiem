package io.github.andoryu07.meridiem

import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.Configurator
import androidx.test.uiautomator.StaleObjectException
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import io.github.andoryu07.meridiem.core.Repeat
import io.github.andoryu07.meridiem.data.Backup
import io.github.andoryu07.meridiem.data.Step
import io.github.andoryu07.meridiem.data.Task
import io.github.andoryu07.meridiem.data.TaskItem
import io.github.andoryu07.meridiem.data.TaskList
import io.github.andoryu07.meridiem.data.ThemeMode
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.junit.Before

/** Drives the installed app the way a person would. The test script sets the device clock to 15:10. */
abstract class AppTest {
    protected val instrumentation = InstrumentationRegistry.getInstrumentation()
    protected val device = UiDevice.getInstance(instrumentation)
    protected val context = instrumentation.targetContext
    protected val app get() = context.meridiem
    protected val today = LocalDate.now()
    private var looks = 0

    init {
        // The sky on Today never stops moving. By default every look at the screen waits up to 10 s for it to.
        Configurator.getInstance().waitForIdleTimeout = 500
    }

    protected fun shot(name: String) {
        Thread.sleep(700)
        device.executeShellCommand("screencap -p /data/local/tmp/shots/$name.png")
    }

    /** Keeps a picture that is already in memory. The test script collects it with the others. */
    protected fun save(picture: Bitmap, name: String) {
        val folder = File(context.filesDir, "shots").apply { mkdirs() }
        File(folder, "$name.png").outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 90, it) }
    }

    protected fun find(by: BySelector, ms: Long = 8000): UiObject2 =
        look(by, ms) ?: run {
            shot("fail-${javaClass.simpleName}-${System.currentTimeMillis() % 100_000}")
            val focus = device.executeShellCommand("dumpsys window").lines().filter { "mCurrentFocus" in it || "mDreamingLockscreen" in it || "isKeyguardShowing" in it }
            throw AssertionError("not on screen after $looks looks: $by. Front app: ${device.currentPackageName}. ${focus.joinToString { it.trim() }}")
        }

    /** The test's own copy of the screen can fall behind on a slow emulator, so it's read afresh every second. */
    private fun look(by: BySelector, ms: Long): UiObject2? {
        val end = System.currentTimeMillis() + ms
        looks = 0
        while (System.currentTimeMillis() < end) {
            looks++
            device.wait(Until.findObject(by), 1000)?.let { return it }
            if (Build.VERSION.SDK_INT >= 34) instrumentation.uiAutomation.clearCache()
        }
        return null
    }

    /** Taps something, looking it up again if the screen was replaced under it. */
    protected fun tap(by: BySelector, ms: Long = 8000) {
        repeat(4) {
            try {
                find(by, ms).click()
                return
            } catch (stale: StaleObjectException) {
                Thread.sleep(300)
            }
        }
        find(by, ms).click()
    }

    protected fun tasks() = runBlocking { app.repo.all().map { it.task } }
    protected fun task(title: String) = tasks().firstOrNull { it.title == title }

    protected fun waitFor(what: String, ms: Long = 10_000, check: () -> Boolean) {
        val end = System.currentTimeMillis() + ms
        while (!check()) {
            if (System.currentTimeMillis() > end) throw AssertionError("timed out: $what")
            Thread.sleep(150)
        }
    }

    protected fun launch() {
        device.wakeUp()
        device.executeShellCommand("wm dismiss-keyguard")
        context.startActivity(
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
        )
        find(By.desc("New task"))
    }

    @Before fun seed() = runBlocking<Unit> {
        var id = 0L
        fun open(title: String, day: LocalDate?, minute: Int?, list: Long? = null, starred: Boolean = false, repeat: Repeat? = null, notes: String = "", reminders: String = "", steps: List<Step> = emptyList()): TaskItem {
            id++
            return TaskItem(Task(id, title, notes, list, day?.toEpochDay(), minute, repeat?.encode(), reminders, starred), steps.map { it.copy(taskId = id) })
        }
        fun done(title: String, back: Long, h: Int, m: Int, list: Long? = null): TaskItem {
            id++
            val at = today.minusDays(back).atTime(h, m)
            return TaskItem(Task(id, title, listId = list, day = at.toLocalDate().toEpochDay(), minute = h * 60 + m, done = true, completedAt = at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()))
        }
        val items = mutableListOf(
            open("Reply to the landlord", today, 11 * 60 + 30, 1),
            open("Return library books", today.minusDays(1), 17 * 60, 1),
            open("Send the project outline", today, 16 * 60, 2, starred = true, reminders = "0,10", steps = listOf(Step(title = "Add the budget", done = true), Step(title = "Proofread"), Step(title = "Export"))),
            open("Pick up the parcel", today, 17 * 60 + 30, 1),
            open("Cook dinner with Eva", today, 19 * 60, 1, reminders = "30"),
            open("Read twenty pages", today, 22 * 60 + 15, 1, repeat = Repeat(Repeat.Unit.DAY)),
            open("Water the plants", today, null, 1, repeat = Repeat(Repeat.Unit.WEEK, 1, setOf(today.dayOfWeek))),
            open("Morning run", today.plusDays(1), 6 * 60 + 30, 1),
            open("Dentist", today.plusDays(1), 10 * 60, 1, reminders = "60"),
            open("Quarterly review", today.plusDays(3), 14 * 60, 2),
            open("Concert", today.plusDays(4), 20 * 60, 1),
            open("Renew passport", null, null, 1),
        )
        listOf(9 to 0, 12 to 15, 7 to 10).forEach { (h, m) -> items += done("Earlier $h", 0, h, m) }
        for (back in 1L..13L) for (n in 0 until ((back * 7) % 5 + 1).toInt()) {
            items += done("Past $back-$n", back, 7 + (n * 4 + back.toInt() * 3) % 16, (n * 17 + back.toInt() * 11) % 60)
        }
        app.settings.update { it.copy(theme = ThemeMode.LIGHT, sound = true) }
        app.repo.replaceAll(Backup(listOf(TaskList(1, "Personal", "🏡", 0), TaskList(2, "Work", "💼", 1), TaskList(3, "Groceries", "🛒", 2)), items))
    }
}
