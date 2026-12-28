package com.biskyt.myplexplayer.testutil

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.KeyEvent as NativeKeyEvent
import androidx.activity.ComponentActivity
import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performKeyPress
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.printToString
import com.biskyt.myplexplayer.appString
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.robolectric.shadows.ShadowLooper

/**
 * How long UI tests wait for something to appear or take focus. A wait ends as soon as its condition holds, so this
 * only matters when a test fails; it's generous because CI runners can be slow and busy.
 */
const val UI_WAIT_MS = 15_000L

/**
 * Waits for [condition], running the main looper's due work before each check and moving its (simulated) clock on by
 * [stepMs]: what appears after posted work (a database change notice) needs the looper to run, and what appears after
 * a delay (a debounce, a timeout) needs that time to pass as well.
 */
fun ComposeTestRule.waitAdvancingClock(stepMs: Long = 0, condition: () -> Boolean) = waitUntil(UI_WAIT_MS) {
    ShadowLooper.idleMainLooper(stepMs, TimeUnit.MILLISECONDS)
    condition()
}

/**
 * Waits for [condition] in real time, running the main looper's due work but no frames. For data that comes in from
 * another thread (a database), while an app's own timeout counts frame time: each check of a compose wait moves the
 * frame clock on, so a slow machine would use that time up.
 */
fun waitWithoutFrames(condition: () -> Boolean) {
    val end = System.currentTimeMillis() + UI_WAIT_MS
    while (!condition()) {
        if (System.currentTimeMillis() > end) throw AssertionError("Condition not met in $UI_WAIT_MS ms. Threads:\n${otherThreads()}")
        ShadowLooper.idleMainLooper(0, TimeUnit.MILLISECONDS)
        Thread.sleep(WAIT_POLL_MS)
    }
}

private const val WAIT_POLL_MS = 10L

/**
 * Waits (in a coroutine, in real time) until [condition] holds. If it does not within [UI_WAIT_MS], it fails with [what]
 * and the other threads (to show what held it up).
 */
suspend fun eventually(what: String, condition: () -> Boolean) {
    withTimeoutOrNull(UI_WAIT_MS) { while (!condition()) delay(WAIT_POLL_MS) }
        ?: throw AssertionError("Not $what in $UI_WAIT_MS ms. Other threads:\n${otherThreads()}")
}

/** Waits for [text] (or text containing it) on screen, as [waitAdvancingClock] does; on a timeout, says what's shown. */
fun ComposeTestRule.waitForText(text: String, stepMs: Long = 0) = try {
    waitAdvancingClock(stepMs) { onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty() }
} catch (e: ComposeTimeoutException) {
    throw AssertionError("'$text' not shown. Screen:\n${screen()}", e)
}

/** Waits until an option labelled [text] can be used: TMDB's are greyed out until TMDB answers (see tmdbOption). */
fun ComposeTestRule.waitForEnabled(text: String) = try {
    waitAdvancingClock { onAllNodes(hasText(text) and hasClickAction() and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
} catch (e: ComposeTimeoutException) {
    throw AssertionError("'$text' can't be used. Screen:\n${screen()}", e)
}

/**
 * What's on screen, for a wait that timed out: every window, as a side panel is one of its own, to the last node (a
 * collection prints only its roots by default).
 */
fun ComposeTestRule.screen(): String = onAllNodes(isRoot(), useUnmergedTree = true).printToString(maxDepth = Int.MAX_VALUE)

/** What every other thread is doing (the top of its stack), for a wait that timed out. */
fun otherThreads(): String = Thread.getAllStackTraces().filterKeys { it.isAlive && it != Thread.currentThread() }.entries
    .joinToString("\n") { (t, stack) -> "${t.name} ${t.state}: " + stack.take(8).joinToString(" < ") }

/** The text of what has focus; for the TV guide (one focus stop), what its highlight is on (its description). */
fun ComposeTestRule.focusedText(): String = onAllNodes(isFocused()).fetchSemanticsNodes().joinToString(" | ") { node ->
    node.config.getOrNull(SemanticsProperties.Text)?.joinToString()
        ?: node.config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString().orEmpty()
}

/**
 * Runs what's due on the main thread for a few frames without moving the (simulated) clock on: for work that follows
 * a key press, without letting timed work (a player's stall check or retry) happen.
 */
fun ComposeTestRule.idleFrames() = repeat(10) { waitAdvancingClock { true } }

/** The topmost window's root: where keys go (a side panel is a window of its own). */
fun ComposeTestRule.topRoot() = onAllNodes(isRoot()).let { it[it.fetchSemanticsNodes().lastIndex] }

/** A remote key event ([action] down or up, [repeat] while held) to the topmost window; whether the app kept it. */
@OptIn(ExperimentalTestApi::class)
fun ComposeTestRule.sendKey(code: Int, action: Int, repeat: Int = 0): Boolean =
    topRoot().performKeyPress(KeyEvent(NativeKeyEvent(0, 0, action, code, repeat))).also { idleFrames() }

/** A remote key pressed and let go, to the topmost window. */
fun ComposeTestRule.press(code: Int) {
    sendKey(code, NativeKeyEvent.ACTION_DOWN)
    sendKey(code, NativeKeyEvent.ACTION_UP)
}

/** Lets a second of (simulated) time pass, idling as it goes: for checking that something did *not* happen. */
fun ComposeTestRule.settle() = repeat(10) {
    ShadowLooper.idleMainLooper(100, TimeUnit.MILLISECONDS)
    waitForIdle()
}

/**
 * Scrolls Home to its row titled [title], once the page has the row titled [loaded] (the rows load one by one; a
 * row of channels has no title key of its own, so wait for one that has).
 */
fun ComposeTestRule.scrollToHomeRow(@StringRes title: Int, @StringRes loaded: Int = title) {
    // The page itself: the rows in it scroll too, sideways.
    val page = hasScrollToNodeAction() and SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)
    waitAdvancingClock(stepMs = 50) { onNode(page).fetchSemanticsNode().config[SemanticsProperties.IndexForKey](loaded) >= 0 }
    onNode(page).performScrollToNode(hasText(appString(title)))
}

/** Presses [key] on the screen's root, runs the frames that follow, and returns the text of what has focus then. */
@OptIn(ExperimentalTestApi::class)
fun ComposeTestRule.pressAndRead(key: Key): String {
    onRoot().performKeyInput { pressKey(key) }
    idleFrames()
    return focusedText()
}

/**
 * The screen as drawn now, after the test's frame clock moves on so focus changes are drawn. Drawn here, because
 * captureToImage waits for a frame that the paused main looper never draws.
 */
fun AndroidComposeTestRule<*, out ComponentActivity>.drawScreen(): Bitmap {
    mainClock.advanceTimeBy(DRAW_SETTLE_MS)
    waitAdvancingClock { true }
    val view = activity.window.decorView
    val screen = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
    runOnUiThread { view.draw(Canvas(screen)) }
    return screen
}

/**
 * On [screen] (see drawScreen), [node]'s middle row is [colour] at each of [xs] pixels from its left edge, within
 * [tolerance] steps (of 255) in each channel: a see-through colour's blend can round a step either way.
 */
fun assertColourAcross(screen: Bitmap, node: SemanticsNode, xs: List<Int>, colour: Color, tolerance: Int = 0) {
    val middle = (node.positionInRoot.y + node.size.height / 2).toInt()
    xs.forEach { x ->
        val pixel = Color(screen.getPixel(node.positionInRoot.x.toInt() + x, middle))
        if (tolerance == 0) {
            assertEquals("pixel $x across", colour.toArgb(), pixel.toArgb())
        } else {
            listOf(pixel.red to colour.red, pixel.green to colour.green, pixel.blue to colour.blue).forEach { (got, want) ->
                assertEquals("pixel $x across: $pixel, not $colour", want, got, tolerance / 255f)
            }
        }
    }
}

private const val DRAW_SETTLE_MS = 200L

/** What a screen reader says of each label inside the row tagged [tag], in order (SeriesCounts.kt's rows). */
fun ComposeTestRule.said(tag: String): List<String> {
    val row = onAllNodes(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes().singleOrNull()
        ?: return emptyList()
    return row.children.flatMap(::labelsOf)
}

/** A label's own description, else its text, else those of the nodes inside it. */
private fun labelsOf(node: SemanticsNode): List<String> = node.config.getOrNull(SemanticsProperties.ContentDescription)
    ?: node.config.getOrNull(SemanticsProperties.Text)?.map { it.text }
    ?: node.children.flatMap(::labelsOf)

/** Waits until the row tagged [tag] says [labels]. */
fun ComposeTestRule.waitForLabels(tag: String, labels: List<String>) = try {
    waitAdvancingClock(stepMs = 50) { said(tag) == labels }
} catch (e: ComposeTimeoutException) {
    throw AssertionError("$tag says ${said(tag)}, not $labels", e)
}
