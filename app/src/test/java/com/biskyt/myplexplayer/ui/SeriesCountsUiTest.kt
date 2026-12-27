package com.biskyt.myplexplayer.ui

import android.content.pm.PackageManager
import androidx.compose.runtime.remember
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.test.core.app.ApplicationProvider
import com.biskyt.myplexplayer.testutil.BoardTitles
import com.biskyt.myplexplayer.testutil.FakePlex
import com.biskyt.myplexplayer.testutil.FakeShowFacts
import com.biskyt.myplexplayer.testutil.FakeTmdb
import com.biskyt.myplexplayer.testutil.Navigators
import com.biskyt.myplexplayer.testutil.OnAppBackground
import com.biskyt.myplexplayer.testutil.TestApp
import com.biskyt.myplexplayer.testutil.addSyncedHomePlex
import com.biskyt.myplexplayer.testutil.createUiComposeRule
import com.biskyt.myplexplayer.testutil.waitAdvancingClock
import com.biskyt.myplexplayer.testutil.waitForLabels
import com.biskyt.myplexplayer.testutil.waitForText
import com.biskyt.myplexplayer.ui.theme.MyPlexTheme
import com.biskyt.myplexplayer.ui.theme.autoFindsTv
import com.biskyt.myplexplayer.ui.vod.Counted
import com.biskyt.myplexplayer.ui.vod.counted
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * The series page's counts as labels (MyTVPlayer 1.67.4; the owner, 2026-12-27, in place of "6 series (3 available)"):
 * the whole show's status, seasons and episodes in the left column, the open season's year and episodes over its
 * episode list, and the episodes not watched in each season's button and (the show's) over the poster. Here the counts
 * are the server's, beside Discover's totals (TMDB's for a season's episodes). What is not watched is the server's own
 * word too (PlexSources.seriesState), not this device's play positions.
 *
 * The server has series 1 to 3 of "Coastline" (1, 4 and 1 episodes; two of series 2's are watched). Discover says 6
 * series and 22 episodes, and FakeTmdb says 8 episodes in series 2.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestApp::class, qualifiers = "+w960dp-h540dp-tvdpi")
class SeriesCountsUiTest {
    @get:Rule val compose = createUiComposeRule()

    @get:Rule(order = Navigators.ORDER)
    val navigators = Navigators()

    private val plex = FakePlex()
    private val tmdb = FakeTmdb()
    private val app = ApplicationProvider.getApplicationContext<TestApp>()
    private var source = 0L

    @Before
    fun setUp() = runBlocking {
        plex.shows = listOf(BoardTitles.show())
        plex.episodes = BoardTitles.episodes()
        plex.tmdbIds = mapOf(BoardTitles.SHOW to FakeTmdb.SHOW)
        plex.discoverShows = mapOf(FakePlex.guidId(BoardTitles.SHOW) to FakeShowFacts(true, seasons = 6, episodes = 22))
        BoardTitles.watch(plex)
        source = app.container.addSyncedHomePlex(plex)
    }

    @After
    fun tearDown() {
        plex.close()
        tmdb.close()
    }

    /** The series page, on series 2 (the one to carry on with). */
    private fun open() {
        val navigator = navigators.new(Screen.SeriesDetails(source, BoardTitles.SHOW.toLong()))
        compose.setContent { MyPlexTheme { OnAppBackground { NavHost(remember { navigator }) { ScreenContent(it) } } } }
        compose.waitForText("The Tide Table", stepMs = 50)
    }

    private fun badge() = compose.onAllNodes(hasTestTag("unwatched-badge"), useUnmergedTree = true).fetchSemanticsNodes()
        .map { it.config[SemanticsProperties.ContentDescription].single() }

    /** The count in the button of the season called [name]: what a screen reader says of it, or null with none. */
    private fun inButton(name: String): String? {
        val buttons = compose.onAllNodes(hasText(name), useUnmergedTree = true).fetchSemanticsNodes()
        val row = buttons.firstNotNullOfOrNull { it.parent } ?: return null
        return row.children.firstNotNullOfOrNull { it.config.getOrNull(SemanticsProperties.ContentDescription)?.single() }
    }

    private fun setWatched(episode: Long, watched: Boolean) = runBlocking {
        app.container.vod.setWatched(source, episode, BoardTitles.SHOW.toLong(), watched)
    }

    @Test
    fun `each count says what the server has of the whole show, from Discover, and of the season, from TMDB`() {
        tmdb.use(app.container)
        open()
        compose.waitForLabels("show-counts", listOf("In production", "3 of 6 series", "6 of 22 episodes"))
        // Series 2: the server's year for it, and its 4 of TMDB's 8 episodes.
        compose.waitForLabels("season-counts", listOf("2023", "4 of 8 episodes"))
        assertEquals(listOf("4 unwatched"), badge())
    }

    @Test
    fun `without a TMDB key, the season's count is the server's own`() {
        tmdb.use(app.container, key = null)
        open()
        compose.waitForLabels("show-counts", listOf("Continuing", "3 of 6 series", "6 of 22 episodes"))
        compose.waitForLabels("season-counts", listOf("2023", "4 episodes"))
    }

    @Test
    fun `with no totals, the counts are the server's own`() {
        tmdb.use(app.container, key = null)
        plex.discoverShows = emptyMap()
        open()
        compose.waitForLabels("show-counts", listOf("3 series", "6 episodes"))
        compose.waitForLabels("season-counts", listOf("2023", "4 episodes"))
    }

    @Test
    fun `each season's button and the poster say how many episodes are not watched, as the server has them`() {
        tmdb.use(app.container, key = null)
        open()
        compose.waitAdvancingClock(stepMs = 50) {
            inButton("Series 1") == "1 unwatched" && inButton("Series 2") == "2 unwatched" && inButton("Series 3") == "1 unwatched"
        }
        assertEquals(listOf("4 unwatched"), badge())
        // A mark goes to the server, and the counts follow. All of a season watched: its button has no count.
        setWatched(611, true)
        compose.waitAdvancingClock(stepMs = 50) { inButton("Series 1") == null && badge() == listOf("3 unwatched") }
        assertEquals("2 unwatched", inButton("Series 2"))
        // All of the show watched: nor has the poster.
        listOf(624L, 625L, 631L).forEach { setWatched(it, true) }
        compose.waitAdvancingClock(stepMs = 50) { badge().isEmpty() && inButton("Series 2") == null && inButton("Series 3") == null }
    }

    @Test
    fun `an episode started again after it was watched is still watched, as on the server`() {
        tmdb.use(app.container, key = null)
        // "The Tide Table" is watched, and 10 minutes into another viewing: Plex still counts it as watched.
        plex.viewOffset["622"] = 10 * 60_000L
        runBlocking { app.container.sync.refreshNow(source).getOrThrow() }
        open()
        compose.waitAdvancingClock(stepMs = 50) { inButton("Series 2") == "2 unwatched" }
        assertEquals(listOf("4 unwatched"), badge())
    }

    @Test
    fun `a show with only its specials on the server has no counts beside the totals`() {
        tmdb.use(app.container, key = null)
        plex.episodes = listOf(FakePlex.episode(BoardTitles.SHOW, "Coastline", "601", 0, 1, "Behind the Scenes"))
        runBlocking { app.container.sync.refreshNow(source).getOrThrow() }
        val navigator = navigators.new(Screen.SeriesDetails(source, BoardTitles.SHOW.toLong()))
        compose.setContent { MyPlexTheme { OnAppBackground { NavHost(remember { navigator }) { ScreenContent(it) } } } }
        compose.waitForText("Behind the Scenes", stepMs = 50)
        // Not "6 series" and "22 episodes" alone: that would say that the server has them all.
        compose.waitForLabels("show-counts", listOf("Continuing"))
    }

    @Test
    @Config(qualifiers = "+w390dp-h844dp-xxhdpi")
    fun `a phone has the same labels`() {
        shadowOf(app.packageManager).setSystemFeature(PackageManager.FEATURE_TOUCHSCREEN, true)
        autoFindsTv = { false } // the phone layout (TestApp sets the TV's)
        tmdb.use(app.container)
        open()
        compose.waitForText("In production", stepMs = 50)
        // The show's two counts, the season's, the poster's count (4) and each season button's (1, 2 and 1).
        mapOf(
            "3 of 6 series" to 1,
            "6 of 22 episodes" to 1,
            "4 of 8 episodes" to 1,
            "4 unwatched" to 1,
            "2 unwatched" to 1,
            "1 unwatched" to 2
        ).forEach { (said, times) ->
            try {
                compose.waitAdvancingClock(stepMs = 50) {
                    compose.onAllNodes(hasContentDescription(said), useUnmergedTree = true).fetchSemanticsNodes().size == times
                }
            } catch (e: ComposeTimeoutException) {
                val all = compose.onAllNodes(hasContentDescription("", substring = true), useUnmergedTree = true).fetchSemanticsNodes()
                    .map { it.config[SemanticsProperties.ContentDescription].single() }
                throw AssertionError("\"$said\" is not there $times times: $all", e)
            }
        }
    }

    @Test
    fun `a count is beside the total only when it is lower`() {
        assertEquals(Counted(4, 6), counted(4, 6))
        assertEquals(Counted(6, null), counted(6, 6))
        // More than the total (another way to number the episodes), or no total: the app's own count.
        assertEquals(Counted(8, null), counted(8, 6))
        assertEquals(Counted(8, null), counted(8, null))
        // Not read yet, or nothing counted: the total alone.
        assertEquals(Counted(6, null), counted(null, 6))
        assertEquals(Counted(6, null), counted(0, 6))
        assertNull(counted(null, null))
        assertNull(counted(0, null))
    }
}
