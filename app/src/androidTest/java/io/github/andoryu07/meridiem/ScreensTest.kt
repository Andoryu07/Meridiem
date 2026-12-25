package io.github.andoryu07.meridiem

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import io.github.andoryu07.meridiem.core.Repeat
import io.github.andoryu07.meridiem.data.Backup
import io.github.andoryu07.meridiem.data.ThemeMode
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ScreensTest : AppTest() {
    @Test fun screens() {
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

    @Test fun typeATask() {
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

    @Test fun finishAndUndo() {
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

    @Test fun allClear() {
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
}
