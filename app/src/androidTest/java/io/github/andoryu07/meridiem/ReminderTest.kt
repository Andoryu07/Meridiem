package io.github.andoryu07.meridiem

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import io.github.andoryu07.meridiem.data.Task
import java.time.LocalDateTime
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReminderTest : AppTest() {
    @Test fun reminderArrivesAndCompletes() {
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
            find(By.text("Take the bread out")).parent?.swipe(Direction.DOWN, 0.8f)
            find(By.text("Done"))
        }
        done.click()
        waitFor("finished from notification") { task("Take the bread out")!!.done }
        device.pressHome()
    }
}
