package com.biskyt.myplexplayer.ui

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.core.app.ApplicationProvider
import com.biskyt.myplexplayer.data.db.VOD_EPISODE
import com.biskyt.myplexplayer.data.db.VOD_MOVIE
import com.biskyt.myplexplayer.testutil.FakePlex
import com.biskyt.myplexplayer.testutil.Navigators
import com.biskyt.myplexplayer.testutil.TestApp
import com.biskyt.myplexplayer.testutil.addHomePlex
import com.biskyt.myplexplayer.testutil.createUiComposeRule
import com.biskyt.myplexplayer.testutil.focusedText
import com.biskyt.myplexplayer.testutil.idleFrames
import com.biskyt.myplexplayer.testutil.waitAdvancingClock
import com.biskyt.myplexplayer.testutil.waitForText
import com.biskyt.myplexplayer.ui.theme.MyPlexTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * A poster's options (or an episode's, or a season's) mark a film (or an episode, or a season's episodes) watched, then
 * unwatched, on the server.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestApp::class, qualifiers = "+w960dp-h540dp-tvdpi")
class PlexWatchedUiTest {
    @get:Rule val compose = createUiComposeRule()

    @get:Rule(order = Navigators.ORDER)
    val navigators = Navigators()

    private val plex = FakePlex()
    private val app = ApplicationProvider.getApplicationContext<TestApp>()
    private var source = 0L

    @Before
    fun setUp() = runBlocking {
        source = app.container.addHomePlex(plex)
        app.container.vod.sync(app.container.db.playlists().get(source)!!)
    }

    @After
    fun tearDown() = plex.close()

    /** Holds OK on [title] (a poster, or an episode) and picks [action] from its options (once [alsoShown] is there too). */
    private fun choose(action: String, title: String = "Big Buck Bunny", alsoShown: String? = null) {
        compose.waitForText(title, stepMs = 50)
        compose.onAllNodes(hasText(title) and hasClickAction())[0].performSemanticsAction(SemanticsActions.OnLongClick)
        alsoShown?.let { compose.waitForText(it, stepMs = 50) }
        compose.waitForText(action, stepMs = 50)
        compose.onNode(hasText(action) and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)
    }

    private fun finished(kind: String = VOD_MOVIE, id: Long = 11) = runBlocking {
        app.container.db.vod().progressOf(source, kind, listOf(id)).singleOrNull()?.finished == true
    }

    @Test
    fun `a film is marked watched, then unwatched`() {
        val navigator = navigators.new(Screen.Movies())
        compose.setContent { MyPlexTheme { NavHost(navigator) { ScreenContent(it) } } }
        choose("Mark as watched")
        // Told to the server, then its answer saved here.
        compose.waitAdvancingClock(stepMs = 50) { "11" in plex.watched && finished() }
        choose("Mark as unwatched")
        compose.waitAdvancingClock(stepMs = 50) { "11" !in plex.watched && !finished() }
    }

    @Test
    fun `an episode is marked watched, then unwatched, from its series' page`() {
        val navigator = navigators.new(Screen.SeriesDetails(source, 21))
        compose.setContent { MyPlexTheme { NavHost(navigator) { ScreenContent(it) } } }
        choose("Mark as watched", title = "Pilot")
        compose.waitAdvancingClock(stepMs = 50) { "211" in plex.watched && finished(VOD_EPISODE, 211) }
        choose("Mark as unwatched", title = "Pilot")
        compose.waitAdvancingClock(stepMs = 50) { "211" !in plex.watched && !finished(VOD_EPISODE, 211) }
    }

    @Test
    fun `marking an episode leaves the remote on it`() {
        val navigator = navigators.new(Screen.SeriesDetails(source, 21))
        compose.setContent { MyPlexTheme { NavHost(navigator) { ScreenContent(it) } } }
        // Continue, for the episode to watch next, has the remote as the page opens.
        compose.waitAdvancingClock(stepMs = 50) { "Play S1 E1" in compose.focusedText() }
        // It isn't labelled in the list: the episodes before it are marked watched instead.
        assertTrue(compose.onAllNodes(hasText("Up next")).fetchSemanticsNodes().isEmpty())
        // The remote goes down to the episode in the list.
        compose.onNode(hasText("Pilot") and hasClickAction()).performSemanticsAction(SemanticsActions.RequestFocus)
        compose.waitAdvancingClock(stepMs = 50) { "Pilot" in compose.focusedText() && "Watched" !in compose.focusedText() }

        choose("Mark as watched", title = "Pilot")
        // The episode to watch next moves on; the remote stays on the one marked.
        // Waits for the page itself to have moved on (its progress arrives from the database after the write
        // above is saved), not for the write: a check made before then sees the old page.
        val onPilot = { "Pilot" in compose.focusedText() && "Watched" in compose.focusedText() }
        compose.waitAdvancingClock(stepMs = 50) {
            finished(VOD_EPISODE, 211) && compose.onAllNodes(hasText("Watched")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.idleFrames()
        assertTrue(compose.focusedText(), onPilot())
    }

    @Test
    fun `a part-watched episode can be counted as watched or started again`() {
        plex.viewOffset["211"] = 120_000
        runBlocking { app.container.vod.sync(app.container.db.playlists().get(source)!!) }
        val navigator = navigators.new(Screen.SeriesDetails(source, 21))
        compose.setContent { MyPlexTheme { NavHost(navigator) { ScreenContent(it) } } }
        compose.waitForText("left", stepMs = 50) // "… min left"
        choose("Mark as unwatched", title = "Pilot", alsoShown = "Mark as watched")
        // Unwatched on the server forgets the resume point too.
        compose.waitAdvancingClock(stepMs = 50) { "211" !in plex.viewOffset }
    }

    @Test
    fun `a whole season is marked watched, then unwatched, from its button's options`() {
        // A second season, untouched by the marks; series 1's first episode part-watched.
        plex.episodes = plex.episodes + FakePlex.episode("21", "Test Show", "221", 2, 1, "Return")
        plex.viewOffset["211"] = 120_000
        runBlocking { app.container.vod.sync(app.container.db.playlists().get(source)!!) }
        val navigator = navigators.new(Screen.SeriesDetails(source, 21, season = 1))
        compose.setContent { MyPlexTheme { NavHost(navigator) { ScreenContent(it) } } }

        // One started and none finished: both options.
        choose("Mark season as watched", title = "Series 1", alsoShown = "Mark season as unwatched")
        compose.waitAdvancingClock(stepMs = 50) {
            plex.watched.containsAll(listOf("211", "212")) && finished(VOD_EPISODE, 211) && finished(VOD_EPISODE, 212)
        }
        assertTrue("221" !in plex.watched)

        // Every episode watched: only the option to mark them unwatched.
        compose.onAllNodes(hasText("Series 1") and hasClickAction())[0].performSemanticsAction(SemanticsActions.OnLongClick)
        compose.waitForText("Mark season as unwatched", stepMs = 50)
        assertTrue(compose.onAllNodes(hasText("Mark season as watched")).fetchSemanticsNodes().isEmpty())
        compose.onNode(hasText("Mark season as unwatched") and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)
        compose.waitAdvancingClock(stepMs = 50) {
            plex.watched.none { it.startsWith("21") } && !finished(VOD_EPISODE, 211) && !finished(VOD_EPISODE, 212)
        }
    }
}
