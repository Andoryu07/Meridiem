package io.github.andoryu07.meridiem

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.andoryu07.meridiem.data.DayPlan
import io.github.andoryu07.meridiem.data.Prefs
import io.github.andoryu07.meridiem.data.Task
import io.github.andoryu07.meridiem.data.TaskItem
import io.github.andoryu07.meridiem.data.ThemeMode
import io.github.andoryu07.meridiem.data.UndoToken
import io.github.andoryu07.meridiem.ui.Feedback
import io.github.andoryu07.meridiem.ui.MeridiemTheme
import io.github.andoryu07.meridiem.ui.RowActions
import io.github.andoryu07.meridiem.ui.SkyOverlay
import io.github.andoryu07.meridiem.ui.SkyStage
import io.github.andoryu07.meridiem.ui.TodayScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate
import java.time.ZoneId

/** Steps through the finishing sequence frame by frame and keeps each frame as a picture. */
@RunWith(AndroidJUnit4::class)
class FinishAnimationTest {
    @get:Rule val rule = createComposeRule()

    private val now = LocalDate.now().atTime(15, 10)
    private val day = now.toLocalDate().toEpochDay()
    private fun stamp(h: Int, m: Int) = now.withHour(h).withMinute(m).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private fun done(id: Long, title: String, h: Int, m: Int) =
        TaskItem(Task(id, title, day = day, minute = h * 60 + m, done = true, completedAt = stamp(h, m)))

    private var items by mutableStateOf(
        listOf(
            done(1, "Stretch", 7, 0), done(2, "Stand-up", 9, 30), done(3, "Lunch with Eva", 12, 0),
            TaskItem(Task(4, "Send the project outline", day = day, minute = 16 * 60)),
            TaskItem(Task(5, "Pick up the parcel", day = day, minute = 17 * 60 + 30)),
            TaskItem(Task(6, "Cook dinner", day = day, minute = 19 * 60)),
            TaskItem(Task(7, "Read twenty pages", day = day, minute = 22 * 60)),
        ),
    )

    private var clears = false
    private lateinit var stage: SkyStage

    private fun show() {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            MeridiemTheme(ThemeMode.LIGHT) {
                val view = LocalView.current
                val scope = rememberCoroutineScope()
                stage = remember { SkyStage(scope, Feedback(view, scope) { Prefs(sound = false) }, view) }
                val actions = remember {
                    RowActions(
                        stage, true, { null }, {},
                        complete = { item, from ->
                            stage.complete(item.task, 3, from, {
                                val finished = item.task.copy(done = true, completedAt = stamp(15, 10))
                                items = items.map { if (it.task.id == finished.id) it.copy(task = finished) else it }
                                UndoToken(item, finished = finished)
                            }, { clears })
                        },
                        reopen = {}, tomorrow = {},
                    )
                }
                Box(Modifier.fillMaxSize()) {
                    TodayScreen(DayPlan.of(items, now.toLocalDate(), now), now, actions, PaddingValues()) {}
                    SkyOverlay(stage, Modifier.fillMaxSize())
                }
            }
        }
        rule.mainClock.advanceTimeBy(500)
    }

    @Test fun clearingTheDayBringsMeteors() {
        clears = true
        show()
        rule.onNodeWithContentDescription("Complete Send the project outline").performClick()
        var seen = 0
        repeat(80) {
            rule.mainClock.advanceTimeBy(64)
            if (stage.meteors.value > 0f) seen++
        }
        assertTrue("only $seen frames of meteors", seen > 30)
        assertEquals("the meteors never ended", 0f, stage.meteors.value)
    }

    @Test fun finishedTaskBecomesAStar() {
        show()
        val folder = File(InstrumentationRegistry.getInstrumentation().targetContext.filesDir, "frames").apply {
            deleteRecursively()
            mkdirs()
        }
        rule.onNodeWithContentDescription("Complete Send the project outline").performClick()
        var flew = false
        for (frame in 0 until 24) {
            rule.mainClock.advanceTimeBy(64)
            flew = flew || stage.flights.isNotEmpty()
            val shot = rule.onRoot().captureToImage().asAndroidBitmap()
            File(folder, "f%02d.png".format(frame)).outputStream().use { shot.compress(Bitmap.CompressFormat.PNG, 90, it) }
        }
        assertTrue("the star never took off", flew)
        assertTrue("the star never landed", stage.flights.isEmpty())
        assertEquals(4, items.count { it.task.done })
    }
}
