package com.biskyt.myplexplayer.ui

import android.content.pm.PackageManager
import androidx.compose.runtime.remember
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.core.app.ApplicationProvider
import com.biskyt.myplexplayer.data.ChannelFilter
import com.biskyt.myplexplayer.data.plexChannelId
import com.biskyt.myplexplayer.testutil.FakePlex
import com.biskyt.myplexplayer.testutil.Navigators
import com.biskyt.myplexplayer.testutil.TestApp
import com.biskyt.myplexplayer.testutil.addSyncedHomePlex
import com.biskyt.myplexplayer.testutil.createUiComposeRule
import com.biskyt.myplexplayer.testutil.waitAdvancingClock
import com.biskyt.myplexplayer.testutil.waitForText
import com.biskyt.myplexplayer.ui.theme.MyPlexTheme
import com.biskyt.myplexplayer.ui.theme.autoFindsTv
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * A long channel name takes two lines (then is cut off): in the TV guide, the channel list and Home's cards. On Search's
 * cards it takes three, and scrolls with focus if it is longer still (MyTVPlayer 1.66.2, the owner, 2026-12-23).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestApp::class, qualifiers = "+w960dp-h540dp-tvdpi")
class ChannelNameLinesUiTest {
    @get:Rule val compose = createUiComposeRule()

    @get:Rule(order = Navigators.ORDER)
    val navigators = Navigators()

    private val plex = FakePlex()
    private val app = ApplicationProvider.getApplicationContext<TestApp>()

    @Before
    fun setUp() = runBlocking {
        // Northbridge: a short name that Search finds with the long one.
        plex.channels = listOf(FakePlex.Channel("1", LONG), FakePlex.Channel("2", "Two"), FakePlex.Channel("3", "Northbridge"))
        // Channels alone, so Home's row of them is in view.
        plex.movies = emptyList()
        plex.shows = emptyList()
        plex.episodes = emptyList()
        val source = app.container.addSyncedHomePlex(plex)
        // Beside a short name (Two), for the cards' heights.
        listOf("ch-1", "ch-2").forEach { app.container.channels.setFavourite(source, plexChannelId(it), true) }
    }

    @After
    fun tearDown() = plex.close()

    private fun show(screen: Screen) {
        val navigator = navigators.new(screen)
        compose.setContent { MyPlexTheme { NavHost(remember { navigator }) { ScreenContent(it) } } }
        compose.waitForText(LONG, stepMs = 50)
    }

    // Not the search box, which has the searched text too.
    private fun cardHeight(name: String) =
        compose.onAllNodes(hasText(name) and hasClickAction() and !hasSetTextAction()).fetchSemanticsNodes()
            .single().boundsInRoot.height

    /** The name's own text (not, say, the guide's line above the grid that also names the channel): [lines], no more. */
    private fun assertFullLines(lines: Int = 2) {
        val name = nameLayout()
        assertEquals(lines, name.lineCount)
        assertTrue("cut off after $lines lines", name.hasVisualOverflow)
    }

    private fun nameLayout(): TextLayoutResult {
        // Unmerged: a card's texts are merged into it for accessibility, each keeping its own layout here.
        val layouts = compose.onAllNodes(hasText(LONG, substring = true), useUnmergedTree = true).fetchSemanticsNodes().flatMap { node ->
            val result = mutableListOf<TextLayoutResult>()
            node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(result)
            result
        }
        // The narrowest: in the guide the line above the grid shows the name too, across the screen.
        return checkNotNull(layouts.filter { it.layoutInput.text.text == LONG }.minByOrNull { it.size.width }) {
            "No text of its own: ${layouts.map { it.layoutInput.text.text to it.lineCount }}"
        }
    }

    @Test
    fun `in the TV guide`() {
        show(Screen.Live(ChannelFilter.All, guide = true))
        assertFullLines()
    }

    @Test
    fun `in the channel list`() {
        show(Screen.Live(ChannelFilter.All))
        assertFullLines()
    }

    @Test
    fun `on Home's cards, which keep one height`() {
        show(Screen.Home)
        compose.waitForText("Two", stepMs = 50)
        assertFullLines()
        assertEquals(cardHeight(LONG), cardHeight("Two"), 0.5f)
    }

    @Test
    fun `on Search's cards, three lines, and a longer name scrolls with focus`() {
        show(Screen.Search("Northbridge"))
        compose.waitForText("Northbridge", stepMs = 50)
        assertFullLines(lines = 3)
        val height = cardHeight(LONG)
        assertEquals("one height, whatever the name", height, cardHeight("Northbridge"), 0.5f)

        compose.onNode(hasText(LONG) and hasClickAction()).performSemanticsAction(SemanticsActions.RequestFocus)
        compose.waitAdvancingClock(stepMs = 50) { nameLayout().lineCount == 1 }
        assertFalse("the whole name is there to scroll", nameLayout().isLineEllipsized(0))
        assertEquals(height, cardHeight(LONG), 0.5f)
    }

    @Test
    @Config(qualifiers = "+w390dp-h844dp-xxhdpi")
    fun `on a phone's Search, the whole name`() {
        shadowOf(app.packageManager).setSystemFeature(PackageManager.FEATURE_TOUCHSCREEN, true)
        autoFindsTv = { false } // the phone layout (TestApp sets the TV's)
        show(Screen.Search("Northbridge"))
        assertFalse(nameLayout().hasVisualOverflow)
    }

    private companion object {
        // Longer than two lines anywhere, the channel list's wide column too (whatever the test's fonts measure), so every
        // place shows two lines of it.
        const val LONG = "US: Northbridge News 4 (WNBN) Detroit HD East Coast Feed with Local Weather and Traffic" +
            ", Sport and Late Films (backup stream)"
    }
}
