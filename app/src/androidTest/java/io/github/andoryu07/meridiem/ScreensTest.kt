package io.github.andoryu07.meridiem

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import io.github.andoryu07.meridiem.core.Repeat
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
        repeat(3) { round ->
            tap(By.desc("Complete Send the project outline"))
            waitFor("task finished, round $round") { task("Send the project outline")!!.done }
            // Undo is only offered for five seconds, so nothing slow may come before it.
            tap(By.text("Undo"))
            waitFor("undo, round $round") { !task("Send the project outline")!!.done }
        }

        tap(By.desc("Complete Send the project outline"))
        waitFor("finished again") { task("Send the project outline")!!.done }
        shot("02-finished")
        assertTrue(runBlocking { app.repo.all() }.isNotEmpty())
    }
}
