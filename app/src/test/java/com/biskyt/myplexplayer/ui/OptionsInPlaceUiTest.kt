package com.biskyt.myplexplayer.ui

import androidx.compose.runtime.remember
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isNotEnabled
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.core.app.ApplicationProvider
import com.biskyt.myplexplayer.data.db.VOD_EPISODE
import com.biskyt.myplexplayer.data.db.WatchProgressEntity
import com.biskyt.myplexplayer.testutil.BoardTitles
import com.biskyt.myplexplayer.testutil.FakePlex
import com.biskyt.myplexplayer.testutil.Navigators
import com.biskyt.myplexplayer.testutil.OnAppBackground
import com.biskyt.myplexplayer.testutil.TestApp
import com.biskyt.myplexplayer.testutil.addSyncedHomePlex
import com.biskyt.myplexplayer.testutil.createUiComposeRule
import com.biskyt.myplexplayer.testutil.idleFrames
import com.biskyt.myplexplayer.testutil.metadataHeld
import com.biskyt.myplexplayer.testutil.waitAdvancingClock
import com.biskyt.myplexplayer.testutil.waitForEnabled
import com.biskyt.myplexplayer.testutil.waitForText
import com.biskyt.myplexplayer.ui.theme.MyPlexTheme
import java.util.concurrent.CountDownLatch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The options of a Continue watching card do not move once they show (the owner, 2026-12-10): what the server answers
 * later is greyed out in its place until it comes.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestApp::class, qualifiers = "+w960dp-h540dp-tvdpi")
class OptionsInPlaceUiTest {
    @get:Rule val compose = createUiComposeRule()

    @get:Rule(order = Navigators.ORDER)
    val navigators = Navigators()

    private val plex = FakePlex()
    private val app = ApplicationProvider.getApplicationContext<TestApp>()
    private var source = 0L

    @Before
    fun setUp() = runBlocking {
        plex.movies = listOf(BoardTitles.film())
        plex.shows = listOf(BoardTitles.show())
        plex.episodes = BoardTitles.episodes()
        BoardTitles.watch(plex)
        plex.continueWatching = listOf(BoardTitles.FILM)
        source = app.container.addSyncedHomePlex(plex)
    }

    @After
    fun tearDown() = plex.close()

    private companion object {
        const val MIN = 60_000L
        const val LINKS = "Links"
    }

    private fun showHome() {
        val navigator = navigators.new(Screen.Home)
        compose.setContent { MyPlexTheme { OnAppBackground { NavHost(remember { navigator }) { ScreenContent(it) } } } }
    }

    /** Holds OK on the first card showing [title] (Continue watching, at the top). */
    private fun options(title: String) {
        // The rows come in one by one, and another row can show the same title first.
        compose.waitForText("Continue watching", stepMs = 50)
        val card = compose.onAllNodes(hasText(title, substring = true) and hasClickAction()).onFirst()
        card.performSemanticsAction(SemanticsActions.RequestFocus)
        card.performSemanticsAction(SemanticsActions.OnLongClick)
    }

    /**
     * The options panel's rows, top to bottom, each with where it starts (the panel is the last window). A row of links
     * is one option, but its label is not a button: it is taken by its label, as [LINKS], with no place.
     */
    private fun rows(): List<Pair<String, Float>> {
        fun walk(n: SemanticsNode): List<Pair<String, Float>> {
            val label = n.config.getOrNull(SemanticsProperties.Text)?.firstOrNull()?.text
            val option = label != null && (n.config.contains(SemanticsActions.OnClick) || label == LINKS)
            // Where it is, also below the panel's fold (its bounds are cut there). The links' row is checked by the
            // row under it: its label sits in the middle of the row, which a greyed-out option fills.
            val own = if (option) listOf(label to if (label == LINKS) 0f else n.positionInRoot.y) else emptyList()
            return own + n.children.flatMap(::walk)
        }
        return walk(compose.onAllNodes(isRoot()).fetchSemanticsNodes().last())
    }

    /**
     * Opens [title]'s options while the server holds its details, and checks that every option keeps its place once
     * the server answers: [cameIn] is greyed out until then.
     */
    private fun assertInPlace(title: String, firstOption: String, cameIn: String) {
        showHome()
        compose.waitForText(title, stepMs = 50)
        plex.metadataHeld = CountDownLatch(1)
        options(title)
        compose.waitForText(firstOption, stepMs = 50)
        val before = rows()
        compose.onNode(hasText(cameIn) and hasClickAction()).assert(isNotEnabled())
        plex.metadataHeld?.countDown()
        compose.waitForEnabled(cameIn)
        // The links that came in are drawn in the frames after.
        compose.idleFrames()
        assertEquals(before, rows())
    }

    @Test
    fun `a film's card options keep their places while the server answers`() {
        assertInPlace("The Long Harbour", "Remove from Continue watching", "Cast and crew")
    }

    @Test
    fun `the links take the focus from their greyed-out row when they come`() {
        showHome()
        compose.waitForText("The Long Harbour", stepMs = 50)
        plex.metadataHeld = CountDownLatch(1)
        options("The Long Harbour")
        compose.waitForText(LINKS, stepMs = 50)
        compose.onNode(hasText(LINKS) and hasClickAction()).performSemanticsAction(SemanticsActions.RequestFocus)
        compose.waitAdvancingClock { compose.onAllNodes(isFocused()).fetchSemanticsNodes().isNotEmpty() }
        plex.metadataHeld?.countDown()
        compose.waitForEnabled("Cast and crew")
        compose.idleFrames()
        // A link in the panel has the focus: it was not lost (to the card behind) with the greyed-out row.
        fun focusedInPanel(n: SemanticsNode): Boolean =
            n.config.getOrNull(SemanticsProperties.Focused) == true || n.children.any(::focusedInPanel)
        compose.waitAdvancingClock { focusedInPanel(compose.onAllNodes(isRoot()).fetchSemanticsNodes().last()) }
    }

    @Test
    fun `an episode's card options keep their places while the server lists the episodes`() {
        runBlocking {
            plex.continueWatching = emptyList()
            val now = System.currentTimeMillis()
            // Series 2's episode 3, part watched.
            app.container.db.vod().saveProgress(
                WatchProgressEntity(
                    source, VOD_EPISODE, 623, positionMs = 20 * MIN, durationMs = 57 * MIN, updatedAt = now,
                    title = "Coastline", imageUrl = null, seriesId = BoardTitles.SHOW.toLong(), season = 2, episode = 3
                )
            )
        }
        assertInPlace("Coastline", "Remove from Continue watching", "Episode description")
    }
}
