package io.github.andoryu07.meridiem

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import io.github.andoryu07.meridiem.widget.NextWidgetReceiver
import io.github.andoryu07.meridiem.widget.SkyWidgetReceiver
import io.github.andoryu07.meridiem.widget.TodayWidgetReceiver
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WidgetTest : AppTest() {
    @Test fun widgets() {
        device.pressHome()
        val manager = AppWidgetManager.getInstance(context)
        assertTrue(manager.isRequestPinAppWidgetSupported)
        launch()
        for (widget in listOf(TodayWidgetReceiver::class.java, NextWidgetReceiver::class.java, SkyWidgetReceiver::class.java)) {
            instrumentation.runOnMainSync { manager.requestPinAppWidget(ComponentName(context, widget), null, null) }
            val add = find(By.text(java.util.regex.Pattern.compile("(?i)add( to home screen| automatically)?")), 15_000)
            if (widget == TodayWidgetReceiver::class.java) {
                Thread.sleep(1500)
                shot("15-widget-pin")
            }
            add.click()
            waitFor("${widget.simpleName} pinned") { manager.getAppWidgetIds(ComponentName(context, widget)).isNotEmpty() }
            Thread.sleep(1500)
        }
        device.pressHome()
        Thread.sleep(4000)
        shot("16-widgets")
        device.swipe(device.displayWidth * 9 / 10, device.displayHeight / 2, device.displayWidth / 10, device.displayHeight / 2, 12)
        shot("17-widgets-page")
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
