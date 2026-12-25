package io.github.andoryu07.meridiem

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.andoryu07.meridiem.data.Backup
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Finishes the last task of the day in the real app, with the animation clock in the test's hands. */
@RunWith(AndroidJUnit4::class)
class ClearDayTest : AppTest() {
    @get:Rule val rule = createEmptyComposeRule()

    @Test fun lastTaskBringsMeteors() {
        rule.mainClock.autoAdvance = false
        repeat(3) { round ->
            seed()
            runBlocking {
                app.repo.replaceAll(Backup(app.repo.allLists(), app.repo.all().filter { it.task.done || it.task.title == LAST }))
            }
            ActivityScenario.launch(MainActivity::class.java).use { finishLast(round) }
        }
    }

    private fun finishLast(round: Int) {
        step("round $round: the task never appeared") {
            rule.onAllNodesWithContentDescription("Complete $LAST").fetchSemanticsNodes().isNotEmpty()
        }
        rule.mainClock.advanceTimeBy(1000)
        val calm = margin(picture())
        rule.onNodeWithContentDescription("Complete $LAST").performClick()
        step("round $round: the task was never finished") { task(LAST)!!.done }
        step("round $round: no meteors") {
            val now = picture()
            val strip = margin(now)
            (strip.indices.count { strip[it] != calm[it] } > 60).also { if (it) save(now, "12-meteors") }
        }
        rule.mainClock.advanceTimeBy(4000)
        val after = picture()
        save(after, "13-clear-sky")
        assertTrue("round $round: the meteors never ended", calm.contentEquals(margin(after)))
    }

    /** Moves the clock on frame by frame until [check] holds. The pause lets the database answer. */
    private fun step(failure: String, check: () -> Boolean) {
        repeat(150) {
            rule.mainClock.advanceTimeBy(48)
            if (check()) return
            Thread.sleep(20)
        }
        save(picture(), "fail-clear-day")
        throw AssertionError(failure)
    }

    private fun picture(): Bitmap = rule.onRoot().captureToImage().asAndroidBitmap()

    /** The strip left of the list, where only meteors are ever drawn. */
    private fun margin(screen: Bitmap): IntArray {
        val plain = screen.copy(Bitmap.Config.ARGB_8888, false)
        val width = plain.width * 3 / 100
        val top = plain.height * 40 / 100
        val height = plain.height * 38 / 100
        return IntArray(width * height).also { plain.getPixels(it, 0, width, 0, top, width, height) }
    }

    private companion object {
        const val LAST = "Pick up the parcel"
    }
}
