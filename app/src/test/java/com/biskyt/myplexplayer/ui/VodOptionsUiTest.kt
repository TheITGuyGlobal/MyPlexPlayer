package com.biskyt.myplexplayer.ui

import androidx.compose.runtime.remember
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher.Companion.keyIsDefined
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.core.app.ApplicationProvider
import com.biskyt.myplexplayer.R
import com.biskyt.myplexplayer.data.db.CAT_MOVIE
import com.biskyt.myplexplayer.data.db.CAT_SERIES
import com.biskyt.myplexplayer.testutil.FakePerson
import com.biskyt.myplexplayer.testutil.FakePlex
import com.biskyt.myplexplayer.testutil.Navigators
import com.biskyt.myplexplayer.testutil.TestApp
import com.biskyt.myplexplayer.testutil.addSyncedHomePlex
import com.biskyt.myplexplayer.testutil.click
import com.biskyt.myplexplayer.testutil.createUiComposeRule
import com.biskyt.myplexplayer.testutil.focusedText
import com.biskyt.myplexplayer.testutil.metadataHeld
import com.biskyt.myplexplayer.testutil.scrollToHomeRow
import com.biskyt.myplexplayer.testutil.settle
import com.biskyt.myplexplayer.testutil.waitAdvancingClock
import com.biskyt.myplexplayer.testutil.waitForEnabled
import com.biskyt.myplexplayer.testutil.waitForFocus
import com.biskyt.myplexplayer.testutil.waitForText
import com.biskyt.myplexplayer.ui.common.Tab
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
 * A card's options are the same on every screen (the owner, 2026-12-30, MyTVPlayer 1.72.0): Home, the grids, Search and
 * the TV guide.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestApp::class, qualifiers = "+w960dp-h540dp-tvdpi")
class VodOptionsUiTest {
    @get:Rule val compose = createUiComposeRule()

    @get:Rule(order = Navigators.ORDER)
    val navigators = Navigators()

    private val plex = FakePlex()
    private val app = ApplicationProvider.getApplicationContext<TestApp>()
    private var source = 0L
    private lateinit var navigator: Navigator

    @Before
    fun setUp() = runBlocking {
        plex.movies = listOf(FakePlex.film("51", "Dune", 2021), FakePlex.film("52", "Heat", 1995))
        plex.shows = listOf(FakePlex.show("77", "Line of Duty"), FakePlex.show("78", "Lupin"))
        plex.episodes = listOf(
            FakePlex.episode("77", "Line of Duty", "771", 1, 1, "Episode 1"),
            FakePlex.episode("78", "Lupin", "781", 1, 1, "Episode 1"),
        )
        plex.programme = { i, n ->
            if (i == 0 && n == 0) {
                FakePlex.Programme("A new case", show = "Line of Duty", season = 1, episode = 1, summary = "Arnott joins.")
            } else {
                FakePlex.Programme("Other $i $n")
            }
        }
        plex.people = listOf(FakePerson(PERSON, "tag", "Rebecca Lane", media = listOf("51", "77")))
        source = app.container.addSyncedHomePlex(plex)
        app.container.vod.setFavourite(source, CAT_MOVIE, 51, true)
        app.container.vod.setFavourite(source, CAT_SERIES, 77, true)
        Unit
    }

    @After
    fun tearDown() = plex.close()

    private fun show(start: Screen) {
        navigator = navigators.new(start)
        compose.setContent { MyPlexTheme { NavHost(remember { navigator }) { ScreenContent(it) } } }
    }

    private fun push(screen: Screen) = compose.runOnUiThread { navigator.push(screen) }

    private fun card(title: String) = hasText(title) and keyIsDefined(SemanticsActions.OnLongClick)

    /** A person's page, with only what the server has of theirs. */
    private val person get() = Screen.Person(source, PERSON, null, "Rebecca Lane", null, null, "Dune", Tab.MOVIES)

    /** Opens the options of [title]'s first card shown (or its [last]), and waits until the server answered them. */
    private fun openOptions(title: String, last: Boolean = false) {
        compose.waitForText(title, stepMs = 50)
        val cards = compose.onAllNodes(card(title))
        val card = if (last) cards.onLast() else cards.onFirst()
        // As with the remote: the card has the focus while OK is held.
        card.performSemanticsAction(SemanticsActions.RequestFocus)
        card.performSemanticsAction(SemanticsActions.OnLongClick)
        val series = title != "Dune" && title != "Heat"
        compose.waitForEnabled(if (series) "About this show" else "Technical info")
        compose.waitForEnabled(if (series) "Delete the series…" else "Delete…")
        if (series) compose.waitForText("◀ Never ▶", stepMs = 50)
    }

    /** The options shown, top to bottom (the tree has the one with focus last): each label, without the help under it. */
    private fun labels() = compose.onAllNodes(hasClickAction() and hasAnyAncestor(isDialog())).fetchSemanticsNodes()
        .sortedBy { it.positionInRoot.y }
        .mapNotNull { it.config.getOrNull(SemanticsProperties.Text)?.first()?.text }

    private fun shown(text: String) = compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()

    private fun assertSameOptions(type: String, title: String) {
        show(Screen.Settings)
        push(Screen.Search(title.lowercase())) // not the text of the search box
        openOptions(title)
        val search = labels()
        assertEquals("Mark as watched", search[1])
        assertEquals("Remove from favourites", search[2])
        push(if (type == CAT_MOVIE) Screen.Movies() else Screen.Series())
        openOptions(title)
        assertEquals(search, labels())
        push(person)
        openOptions(title)
        assertEquals(search, labels())
        // Home's recently added row, then its row of favourites, which has an order of its own.
        push(Screen.Home)
        openOptions(title)
        assertEquals(search, labels())
        compose.runOnUiThread { navigator.pop() }
        push(Screen.Home)
        compose.scrollToHomeRow(if (type == CAT_MOVIE) R.string.home_favourite_movies else R.string.home_favourite_series)
        openOptions(title, last = true)
        assertEquals(search, labels() - "Move")
        assertEquals("Move", labels()[3])
    }

    @Test
    fun `a film has the same options in Search, in Movies, on a person's page and on Home`() = assertSameOptions(CAT_MOVIE, "Dune")

    @Test
    fun `a series has the same options in Search, in TV Shows, on a person's page and on Home`() =
        assertSameOptions(CAT_SERIES, "Line of Duty")

    @Test
    fun `back from a screen that an option opened, the focus is on the card, without its options`() {
        show(Screen.Settings)
        for (screen in listOf(Screen.Search("dun"), Screen.Movies())) {
            push(screen)
            openOptions("Dune")
            compose.click("Open movie")
            compose.waitAdvancingClock { navigator.current.screen is Screen.MovieDetails }
            compose.waitForText("Play", stepMs = 50)
            compose.runOnUiThread { navigator.pop() }
            compose.waitAdvancingClock(stepMs = 50) { "Dune" in compose.focusedText() }
            assertEquals(emptyList<String>(), labels())
        }
    }

    @Test
    fun `a film deleted from Search leaves the results, and the next one has the focus`() {
        plex.movies = listOf("Dune", "Dunkirk", "Dunston").mapIndexed { i, t -> FakePlex.film("5${i + 1}", t, 2021) }
        runBlocking { app.container.vod.sync(app.container.db.playlists().get(source)!!) }
        show(Screen.Search("dun"))
        openOptions("Dune")
        compose.click("Delete…")
        compose.waitForText("Keep it", stepMs = 50)
        compose.click("Delete")
        compose.waitAdvancingClock(stepMs = 50) { plex.deleted == listOf("51") && !shown("Dune") }
        compose.waitForFocus("Dunkirk")
    }

    @Test
    fun `a film deleted on a person's page leaves it, and its own page under it closes`() {
        show(Screen.Settings)
        push(Screen.MovieDetails(source, 51))
        compose.waitForText("More…", stepMs = 50)
        push(person)
        openOptions("Dune")
        compose.click("Delete…")
        compose.waitForText("Keep it", stepMs = 50)
        compose.click("Delete")
        compose.waitAdvancingClock(stepMs = 50) { plex.deleted == listOf("51") && !shown("Dune") }
        compose.waitForFocus("Line of Duty")
        compose.runOnUiThread { navigator.pop() }
        compose.waitAdvancingClock(stepMs = 50) { navigator.current.screen == Screen.Settings }
    }

    @Test
    fun `a series marked as watched in Search loses its count of unwatched episodes`() {
        val badge = hasContentDescription("1 episode", substring = true)
        fun counted() = compose.onAllNodes(badge, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        show(Screen.Search("lup"))
        compose.waitAdvancingClock(stepMs = 50) { counted() }
        openOptions("Lupin")
        compose.click("Mark as watched")
        compose.waitAdvancingClock(stepMs = 50) { !counted() && shown("Lupin") }
    }

    @Test
    fun `the focus stays where the user moved it while the server marks a film`() {
        // The recently added series are on top: a focus that jumped is on one of them, not on Dune.
        show(Screen.Home)
        openOptions("Heat")
        plex.metadataHeld = CountDownLatch(1)
        compose.click("Mark as watched")
        compose.waitAdvancingClock(stepMs = 50) { labels().isEmpty() }
        val dune = compose.onAllNodes(card("Dune")).onFirst()
        dune.performSemanticsAction(SemanticsActions.RequestFocus)
        compose.waitForFocus("Dune")
        plex.metadataHeld?.countDown()
        compose.waitAdvancingClock(stepMs = 50) { "52" in plex.watched && !shown("Heat") }
        compose.settle()
        assertEquals(true, "Dune" in compose.focusedText())
    }

    @Test
    fun `a film marked as watched leaves Home's recently added row, and Home keeps a focus`() {
        show(Screen.Home)
        openOptions("Heat")
        compose.click("Mark as watched")
        compose.waitAdvancingClock(stepMs = 50) { "52" in plex.watched && !shown("Heat") }
        compose.waitAdvancingClock(stepMs = 50) { compose.focusedText().isNotEmpty() }
    }

    @Test
    fun `a programme found has the TV guide's options, with what the guide says and Find`() {
        show(Screen.Search("Line of Duty"))
        compose.waitForText("On TV", stepMs = 50)
        val page = hasScrollToNodeAction() and keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)
        val programme = card("Line of Duty") and hasText("A new case", substring = true)
        compose.onNode(page).performScrollToNode(programme)
        compose.onNode(programme).performSemanticsAction(SemanticsActions.OnLongClick)
        compose.waitForText("Arnott joins.", stepMs = 50)
        compose.waitForEnabled("Record")
        assertEquals(
            listOf("Watch", "Record", "Record series", "Find series", "Add to favourites", "Show TV guide for this channel"),
            labels()
        )
        compose.click("Find series")
        compose.waitAdvancingClock(stepMs = 50) { navigator.current.screen is Screen.SeriesDetails }
        assertEquals(Screen.SeriesDetails(source, 77, season = 1, episode = 1), navigator.current.screen)
    }

    private companion object {
        const val PERSON = 900L
    }
}
