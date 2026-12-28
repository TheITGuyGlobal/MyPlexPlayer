package com.biskyt.myplexplayer.ui

import android.view.KeyEvent
import androidx.compose.runtime.remember
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.core.app.ApplicationProvider
import com.biskyt.myplexplayer.testutil.BoardTitles
import com.biskyt.myplexplayer.testutil.FakePlex
import com.biskyt.myplexplayer.testutil.Navigators
import com.biskyt.myplexplayer.testutil.OnAppBackground
import com.biskyt.myplexplayer.testutil.TestApp
import com.biskyt.myplexplayer.testutil.addSyncedHomePlex
import com.biskyt.myplexplayer.testutil.backOnPanel
import com.biskyt.myplexplayer.testutil.click
import com.biskyt.myplexplayer.testutil.createUiComposeRule
import com.biskyt.myplexplayer.testutil.focusedText
import com.biskyt.myplexplayer.testutil.idleFrames
import com.biskyt.myplexplayer.testutil.sendKey
import com.biskyt.myplexplayer.testutil.waitAdvancingClock
import com.biskyt.myplexplayer.testutil.waitForEnabled
import com.biskyt.myplexplayer.testutil.waitForFilmPage
import com.biskyt.myplexplayer.testutil.waitForFocus
import com.biskyt.myplexplayer.testutil.waitForText
import com.biskyt.myplexplayer.ui.common.formatDate
import com.biskyt.myplexplayer.ui.theme.MyPlexTheme
import java.time.LocalDate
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
import org.robolectric.annotation.Config

/**
 * The film page's Plex parts (board "PlexFilm"): its More… panel and the panels it opens (Technical
 * info, Cast and crew), its cast row and its picture and sound labels; and an episode's More… on the series page.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestApp::class, qualifiers = "+w960dp-h540dp-tvdpi")
class DetailPanelsUiTest {
    @get:Rule val compose = createUiComposeRule()

    @get:Rule(order = Navigators.ORDER)
    val navigators = Navigators()

    private val plex = FakePlex()
    private val app = ApplicationProvider.getApplicationContext<TestApp>()
    private var source = 0L

    @Before
    fun setUp() = runBlocking {
        plex.movies = listOf(BoardTitles.film(), FakePlex.film("12", "Sintel", 2010))
        plex.shows = listOf(BoardTitles.show())
        plex.episodes = BoardTitles.episodes()
        BoardTitles.watch(plex)
        source = app.container.addSyncedHomePlex(plex)
    }

    @After
    fun tearDown() = plex.close()

    private fun show(screen: Screen) {
        val navigator = navigators.new(screen)
        compose.setContent { MyPlexTheme { OnAppBackground { NavHost(remember { navigator }) { ScreenContent(it) } } } }
    }

    /** The board's film page, once its details are in and Resume has the remote. */
    private fun filmPage() {
        show(Screen.MovieDetails(source, BoardTitles.FILM.toLong()))
        compose.waitForFilmPage()
    }

    private fun shown(text: String, substring: Boolean = false) =
        compose.onAllNodes(hasText(text, substring = substring)).fetchSemanticsNodes().isNotEmpty()

    private fun top(text: String) = compose.onNode(hasText(text) and hasClickAction()).getBoundsInRoot().top.value

    /** The open panel's list (its window is the last), scrolled to [text]: a row out of sight is not composed. */
    private fun scrollPanelTo(text: String) = compose.waitAdvancingClock(stepMs = 50) {
        runCatching { compose.onAllNodes(hasScrollToNodeAction()).onLast().performScrollToNode(hasText(text)) }.isSuccess
    }

    private val more =
        listOf("Mark as watched", "Add to favourites", "Cast and crew", "Technical info", "Links", "Delete…")

    /** More…'s options are all there, in the board's order (the panel is open). */
    private fun moreListed() {
        compose.waitForEnabled("Delete…")
        val tops = more.map { label -> compose.onNode(hasText(label)).getBoundsInRoot().top.value }
        assertEquals("in the board's order: $tops", tops.sorted(), tops)
        assertTrue("with the help line under Technical info", shown("File, video, audio and subtitles"))
        compose.waitAdvancingClock(stepMs = 50) { "Mark as watched" in compose.focusedText() }
    }

    @Test
    fun `More… holds the film's options, and the page no favourite button or hint`() {
        filmPage()
        // Both are in More… now.
        assertTrue(!shown("Favourite", substring = true) && !shown("hold OK", substring = true))
        compose.click("More…")
        moreListed()
    }

    @Test
    fun `holding OK on a button opens the same More… panel`() {
        filmPage()
        compose.onNode(hasText("Resume · 38 min left") and hasClickAction()).performSemanticsAction(SemanticsActions.OnLongClick)
        moreListed()
    }

    @Test
    fun `the remote's Menu button opens the same More… panel`() {
        filmPage()
        compose.sendKey(KeyEvent.KEYCODE_MENU, KeyEvent.ACTION_DOWN)
        compose.sendKey(KeyEvent.KEYCODE_MENU, KeyEvent.ACTION_UP)
        moreListed()
    }

    @Test
    fun `after Delete then Keep it, Delete… has the remote again`() {
        // MyTVPlayer 1.13.2 gave first focus once a visit, so the list that came back had none (1.13.3 fixed it). Since
        // 1.21.2, the option used has it (the owner, 2026-11-26).
        filmPage()
        compose.click("More…")
        moreListed()
        compose.click("Delete…")
        compose.waitForText("Keep it", stepMs = 50)
        compose.click("Keep it")
        compose.waitAdvancingClock(stepMs = 50) { "Delete…" in compose.focusedText() }
    }

    @Test
    fun `More…'s favourite and watched change the film`() {
        filmPage()
        compose.click("More…")
        compose.waitForText("Add to favourites", stepMs = 50)
        compose.click("Add to favourites")
        compose.waitForText("Remove from favourites", stepMs = 50)
        compose.click("Mark as watched")
        compose.waitAdvancingClock(stepMs = 50) { BoardTitles.FILM in plex.watched }
    }

    @Test
    fun `the film page shows the release date and the original title, and More… has no About`() {
        filmPage()
        // The server's date in place of the year (MyTVPlayer 1.35.4, the owner, 2026-11-24).
        val released = formatDate(LocalDate.of(2021, 3, 12))
        assertTrue(released, shown(released, substring = true))
        assertTrue(shown("Original title: El puerto largo"))
        compose.click("More…")
        compose.waitForText("Technical info", stepMs = 50)
        assertFalse(shown("About this film"))
    }

    @Test
    fun `a film with no original title or date shows neither`() {
        show(Screen.MovieDetails(source, 12))
        compose.waitForText("Sintel", stepMs = 50)
        assertFalse(shown("Original title", substring = true))
    }

    @Test
    fun `Technical info lists the file, the picture, each soundtrack and each subtitle track`() {
        filmPage()
        compose.click("More…")
        compose.waitForText("Technical info", stepMs = 50)
        compose.click("Technical info")
        compose.waitForText("HEVC Main 10", stepMs = 50)
        listOf(
            "22.1 Mbit/s",
            // As the player's Playback info writes them; the sound by its label's names.
            "3840×2160 · 23.976 fps",
            "Dolby Vision 8.1, HDR10",
            "TrueHD Atmos 7.1 · 4.2 Mbit/s",
            "Dolby Digital 5.1 · 640 kbit/s",
            "SRT · forced",
            "PGS",
            "French"
        ).forEach { assertTrue(it, shown(it)) }
        assertTrue("the container and the size, each on its own line", shown("MKV") && shown("18.60 GB"))
        listOf("FILE", "VIDEO", "AUDIO", "SUBTITLES").forEach { assertTrue(it, shown(it)) }
    }

    @Test
    fun `About and Technical info read the details when the page has none, with Retry`() {
        plex.libraryUp = false
        show(Screen.MovieDetails(source, BoardTitles.FILM.toLong()))
        compose.waitForText("More…", stepMs = 50)
        compose.click("More…")
        compose.waitForText("Technical info", stepMs = 50)
        compose.click("Technical info")
        compose.waitForText("Try again", stepMs = 50)
        plex.libraryUp = true
        compose.click("Try again")
        compose.waitForText("HEVC Main 10", stepMs = 50)
    }

    @Test
    fun `the cast row shows each one's name and part, and More…'s Cast and crew lists them all`() {
        filmPage()
        listOf("Tom Hale", "Elias", "Ines Moreau", "Marta").forEach { assertTrue(it, shown(it)) }
        // OK on one opens their page (PersonPageUiTest); Cast and crew is in More….
        compose.click("More…")
        compose.click("Cast and crew")
        // Who directed and wrote it, after the cast.
        scrollPanelTo("Paul Okafor")
        compose.waitForText("Paul Okafor", stepMs = 50)
        assertTrue(shown("Writer"))
        // Back goes back to More…, on Cast and crew (the owner, 2026-11-26).
        compose.backOnPanel()
        compose.waitForFocus("Cast and crew")
        compose.waitForText("Technical info", stepMs = 50)
    }

    @Test
    fun `the picture and sound labels are between the people and the buttons`() {
        filmPage()
        compose.idleFrames()
        val people = compose.onNode(hasText("Directed by Ana Ruiz · Written by Ana Ruiz, Paul Okafor")).getBoundsInRoot()
        val labels = listOf("4K", "Dolby Vision", "Dolby Atmos 7.1").map { compose.onNode(hasText(it)).getBoundsInRoot() }
        val resume = compose.onNode(hasText("Resume · 38 min left") and hasClickAction()).getBoundsInRoot()
        labels.forEach {
            assertTrue("labels under the people line", it.top > people.bottom)
            assertTrue("labels above the buttons", it.bottom < resume.top)
        }
        assertEquals("one line", labels[0].top.value, labels[2].top.value, 0.5f)
    }

    @Test
    fun `an episode's More… opens its options, with About this show`() {
        show(Screen.SeriesDetails(source, BoardTitles.SHOW.toLong()))
        compose.waitForText("Continue S2 E4 · 21 min left", stepMs = 50)
        compose.onNode(hasText("The Lighthouse Keeper") and hasClickAction()).performSemanticsAction(SemanticsActions.RequestFocus)
        compose.waitForText("More…", stepMs = 50)
        // The open episode's picture and sound labels.
        listOf("1080p", "HDR10", "Dolby Digital+ 5.1").forEach {
            assertEquals(it, 1, compose.onAllNodes(hasText(it)).fetchSemanticsNodes().size)
        }
        compose.click("More…")
        compose.waitForText("THIS EPISODE", stepMs = 50)
        compose.waitForText("THE SHOW", stepMs = 50)
        assertTrue("This episode first", top("Resume from 33:00") < top("About this show"))
        listOf("Restart", "Episode description", "Mark as watched", "Cast and crew", "Add to favourites").forEach {
            assertTrue(it, shown(it))
        }
        compose.click("About this show")
        compose.waitForText("Added", stepMs = 50)
        // Back goes back to the episode's options, on About this show (the owner, 2026-11-26).
        compose.backOnPanel()
        compose.waitForFocus("About this show")
        compose.waitForText("THIS EPISODE", stepMs = 50)
    }
}
