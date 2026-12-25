package io.github.andoryu07.meridiem

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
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

/** Finishes tasks in the real app, with the animation clock in the test's hands so that a slow emulator can't miss anything. */
@RunWith(AndroidJUnit4::class)
class FinishInAppTest : AppTest() {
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

    @Test fun undoPutsTheTaskBack() {
        rule.mainClock.autoAdvance = false
        ActivityScenario.launch(MainActivity::class.java).use {
            step("the task never appeared") { boxes().isNotEmpty() }
            rule.mainClock.advanceTimeBy(1000)
            // Undo while the star is flying, after it has landed, and once more in flight.
            for (wait in listOf(400L, 2000L, 400L)) {
                rule.onNodeWithContentDescription("Complete $OUTLINE").performClick()
                step("undo after $wait ms: never finished", 16, 50) { task(OUTLINE)!!.done }
                step("undo after $wait ms: not offered", 16, 50) { rule.onAllNodesWithText("Undo").fetchSemanticsNodes().isNotEmpty() }
                rule.mainClock.advanceTimeBy(wait)
                rule.onNodeWithText("Undo").performClick()
                step("undo after $wait ms: still finished", 16, 50) { !task(OUTLINE)!!.done }
                step("undo after $wait ms: the row isn't open again", 16, 50) {
                    boxes().singleOrNull()?.config?.get(SemanticsProperties.ToggleableState) == ToggleableState.Off
                }
                rule.mainClock.advanceTimeBy(3000)
            }
        }
    }

    private fun boxes() = rule.onAllNodesWithContentDescription("Complete $OUTLINE").fetchSemanticsNodes()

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
    private fun step(failure: String, frame: Long = 48, pause: Long = 20, check: () -> Boolean) {
        repeat(150) {
            rule.mainClock.advanceTimeBy(frame)
            if (check()) return
            Thread.sleep(pause)
        }
        save(picture(), "fail-finishing")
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
        const val OUTLINE = "Send the project outline"
    }
}
