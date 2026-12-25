package io.github.andoryu07.meridiem

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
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
import io.github.andoryu07.meridiem.widget.NextWidgetReceiver
import io.github.andoryu07.meridiem.widget.SkyWidgetReceiver
import io.github.andoryu07.meridiem.widget.TodayWidgetReceiver
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.FixMethodOrder
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** Uses the installed app the way a person would. The device clock is set to 15:10 by the test script. */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class TourTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(instrumentation)
    private val context = instrumentation.targetContext
    private val app get() = context.meridiem
    private val today = LocalDate.now()

    private fun shot(name: String) {
        Thread.sleep(700)
        device.executeShellCommand("screencap -p /data/local/tmp/shots/$name.png")
    }

    private fun find(by: BySelector, ms: Long = 8000): UiObject2 =
        device.wait(Until.findObject(by), ms) ?: throw AssertionError("not on screen: $by")

    private fun tasks() = runBlocking { app.repo.all().map { it.task } }
    private fun task(title: String) = tasks().firstOrNull { it.title == title }

    private fun waitFor(what: String, ms: Long = 10_000, check: () -> Boolean) {
        val end = System.currentTimeMillis() + ms
        while (!check()) {
            if (System.currentTimeMillis() > end) throw AssertionError("timed out: $what")
            Thread.sleep(150)
        }
    }

    private fun launch() {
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

    @Test fun a_screens() {
        launch()
        shot("01-today")
        find(By.desc("Calendar")).click()
        shot("05-calendar")
        find(By.desc("Lists")).click()
        shot("06-lists")
        find(By.textContains("Personal")).click()
        shot("07-list")
        find(By.desc("Sky")).click()
        shot("08-sky")
        find(By.desc("Settings")).click()
        shot("09-settings")
        app.settings.update { it.copy(theme = ThemeMode.DARK) }
        shot("10-settings-dark")
        find(By.desc("Today")).click()
        shot("11-today-dark")
    }

    @Test fun b_typeATask() {
        launch()
        find(By.desc("New task")).click()
        val field = find(By.clazz("android.widget.EditText"))
        shot("03-editor-empty")
        field.text = "Call the dentist tomorrow 14:30 every month #Work"
        shot("03-editor")
        find(By.textContains("Add for")).click()
        waitFor("task saved") { task("Call the dentist") != null }
        val saved = task("Call the dentist")!!
        assertEquals(today.plusDays(1), saved.date)
        assertEquals(14 * 60 + 30, saved.minute)
        assertEquals(2L, saved.listId)
        assertEquals(Repeat.Unit.MONTH, saved.repeatRule?.unit)
        assertEquals("0", saved.reminders)
        find(By.text("Send the project outline")).click()
        find(By.text("Save"))
        shot("04-edit")
    }

    @Test fun c_finishAndUndo() {
        launch()
        find(By.desc("Complete Send the project outline")).click()
        waitFor("task finished") { task("Send the project outline")!!.done }
        shot("02-finished")
        find(By.text("Undo")).click()
        waitFor("undo") { !task("Send the project outline")!!.done }

        find(By.desc("Complete Cook dinner with Eva")).click()
        waitFor("finished again") { task("Cook dinner with Eva")!!.done }
        assertTrue(runBlocking { app.repo.all() }.isNotEmpty())
    }

    @Test fun d_allClear() {
        val keep = tasks().first { it.title == "Pick up the parcel" }
        runBlocking { app.repo.replaceAll(Backup(app.repo.allLists(), app.repo.all().filter { it.task.done || it.task.id == keep.id })) }
        launch()
        find(By.desc("Complete Pick up the parcel")).click()
        Thread.sleep(2300)
        device.executeShellCommand("screencap -p /data/local/tmp/shots/12-meteors.png")
        waitFor("finished") { task("Pick up the parcel")!!.done }
        Thread.sleep(3000)
        shot("13-clear-sky")
    }

    @Test fun e_reminderArrivesAndCompletes() {
        val soon = LocalDateTime.now().plusMinutes(if (LocalDateTime.now().second > 45) 2 else 1)
        runBlocking {
            app.repo.save(
                Task(title = "Take the bread out", notes = "Top shelf, use the gloves", day = soon.toLocalDate().toEpochDay(), minute = soon.hour * 60 + soon.minute, reminders = "0"),
                emptyList(),
            )
        }
        device.pressHome()
        Thread.sleep(500)
        device.openNotification()
        find(By.text("Take the bread out"), 135_000)
        shot("14-notification")
        val done = device.findObject(By.text("Done")) ?: run {
            find(By.text("Take the bread out")).parent?.swipe(androidx.test.uiautomator.Direction.DOWN, 0.8f)
            find(By.text("Done"))
        }
        done.click()
        waitFor("finished from notification") { task("Take the bread out")!!.done }
        device.pressHome()
    }

    @Test fun f_widgets() {
        device.pressHome()
        val manager = AppWidgetManager.getInstance(context)
        assertTrue(manager.isRequestPinAppWidgetSupported)
        launch()
        for (widget in listOf(TodayWidgetReceiver::class.java, NextWidgetReceiver::class.java, SkyWidgetReceiver::class.java)) {
            instrumentation.runOnMainSync { manager.requestPinAppWidget(ComponentName(context, widget), null, null) }
            val add = find(By.text(java.util.regex.Pattern.compile("(?i)add( to home screen| automatically)?")), 15_000)
            if (widget == TodayWidgetReceiver::class.java) shot("15-widget-pin")
            add.click()
            waitFor("${widget.simpleName} pinned") { manager.getAppWidgetIds(ComponentName(context, widget)).isNotEmpty() }
            Thread.sleep(1500)
        }
        device.pressHome()
        Thread.sleep(4000)
        shot("16-widgets-a")
        device.swipe(device.displayWidth * 9 / 10, device.displayHeight / 2, device.displayWidth / 10, device.displayHeight / 2, 12)
        shot("17-widgets-b")
        var button: UiObject2? = null
        for (attempt in 0 until 3) {
            button = device.wait(Until.findObject(By.desc("Complete Return library books")), 3000)
            if (button != null) break
            device.swipe(device.displayWidth / 10, device.displayHeight / 2, device.displayWidth * 9 / 10, device.displayHeight / 2, 12)
        }
        assertNotNull("Today widget shows no tasks", button)
        button!!.click()
        waitFor("finished from widget", 20_000) { task("Return library books")!!.done }
        shot("18-widget-finished")
    }
}
