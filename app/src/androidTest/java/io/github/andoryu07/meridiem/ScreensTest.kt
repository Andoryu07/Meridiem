package io.github.andoryu07.meridiem

import android.graphics.Bitmap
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
        tap(By.desc("Calendar"))
        find(By.desc("Next month"))
        shot("05-calendar")
        tap(By.desc("Lists"))
        find(By.text("New list"))
        shot("06-lists")
        tap(By.textContains("Personal"))
        find(By.desc("Back"))
        shot("07-list")
        tap(By.desc("Sky"))
        find(By.desc("Settings"))
        shot("08-sky")
        tap(By.desc("Settings"))
        shot("09-settings")
        app.settings.update { it.copy(theme = ThemeMode.DARK) }
        shot("10-settings-dark")
        tap(By.desc("Today"))
        find(By.desc("Complete Send the project outline"))
        shot("11-today-dark")
    }

    @Test fun typeATask() {
        launch()
        tap(By.desc("New task"))
        val field = find(By.clazz("android.widget.EditText"))
        shot("03-editor-empty")
        field.text = "Call the dentist tomorrow 14:30 every month #Work"
        find(By.clazz("android.widget.EditText").textContains("every month"))
        shot("03-editor")
        tap(By.textContains("Add for"))
        waitFor("task saved") { task("Call the dentist") != null }
        val saved = task("Call the dentist")!!
        assertEquals(today.plusDays(1), saved.date)
        assertEquals(14 * 60 + 30, saved.minute)
        assertEquals(2L, saved.listId)
        assertEquals(Repeat.Unit.MONTH, saved.repeatRule?.unit)
        assertEquals("0", saved.reminders)
        tap(By.text("Send the project outline"))
        find(By.text("Save"))
        shot("04-edit")
    }

    @Test fun finishAndUndo() {
        launch()
        tap(By.desc("Complete Send the project outline"))
        waitFor("task finished") { task("Send the project outline")!!.done }
        shot("02-finished")
        tap(By.text("Undo"))
        waitFor("undo") { !task("Send the project outline")!!.done }

        tap(By.desc("Complete Cook dinner with Eva"))
        waitFor("finished again") { task("Cook dinner with Eva")!!.done }
        assertTrue(runBlocking { app.repo.all() }.isNotEmpty())
    }

    @Test fun allClear() {
        val keep = tasks().first { it.title == "Pick up the parcel" }
        runBlocking { app.repo.replaceAll(Backup(app.repo.allLists(), app.repo.all().filter { it.task.done || it.task.id == keep.id })) }
        // Slowed down, so that a slow emulator can't miss the meteors.
        device.executeShellCommand("settings put global animator_duration_scale 5")
        try {
            launch()
            Thread.sleep(3000)
            val calm = margin(instrumentation.uiAutomation.takeScreenshot())
            Thread.sleep(500)
            assertTrue("the margin should be still", calm.contentEquals(margin(instrumentation.uiAutomation.takeScreenshot())))
            tap(By.desc("Complete Pick up the parcel"))
            waitFor("finished", 20_000) { task("Pick up the parcel")!!.done }
            waitFor("meteors", 30_000) {
                val now = instrumentation.uiAutomation.takeScreenshot()
                val strip = margin(now)
                val drawn = strip.indices.count { strip[it] != calm[it] } > 60
                if (drawn) save(now, "12-meteors")
                drawn
            }
        } finally {
            device.executeShellCommand("settings put global animator_duration_scale 1")
        }
        Thread.sleep(14_000)
        shot("13-clear-sky")
    }

    /** The strip left of the list, where only meteors are ever drawn. */
    private fun margin(screen: Bitmap): IntArray {
        val plain = screen.copy(Bitmap.Config.ARGB_8888, false)
        val width = plain.width * 3 / 100
        val top = plain.height * 40 / 100
        val height = plain.height * 38 / 100
        return IntArray(width * height).also { plain.getPixels(it, 0, width, 0, top, width, height) }
    }
}
