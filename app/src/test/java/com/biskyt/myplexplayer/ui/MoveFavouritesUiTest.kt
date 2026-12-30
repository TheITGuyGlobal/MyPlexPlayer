package com.biskyt.myplexplayer.ui

import android.content.pm.PackageManager
import androidx.compose.runtime.remember
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import com.biskyt.myplexplayer.R
import com.biskyt.myplexplayer.data.ChannelFilter
import com.biskyt.myplexplayer.data.VodShow
import com.biskyt.myplexplayer.data.VodView
import com.biskyt.myplexplayer.data.db.CAT_LIVE
import com.biskyt.myplexplayer.data.db.CAT_MOVIE
import com.biskyt.myplexplayer.data.plexChannelId
import com.biskyt.myplexplayer.testutil.FakePlex
import com.biskyt.myplexplayer.testutil.Navigators
import com.biskyt.myplexplayer.testutil.TestApp
import com.biskyt.myplexplayer.testutil.addSyncedHomePlex
import com.biskyt.myplexplayer.testutil.createUiComposeRule
import com.biskyt.myplexplayer.testutil.plexChannel
import com.biskyt.myplexplayer.testutil.scrollToHomeRow
import com.biskyt.myplexplayer.testutil.settle
import com.biskyt.myplexplayer.testutil.waitAdvancingClock
import com.biskyt.myplexplayer.testutil.waitForText
import com.biskyt.myplexplayer.ui.common.FavouriteList
import com.biskyt.myplexplayer.ui.common.FavouriteMover
import com.biskyt.myplexplayer.ui.theme.MyPlexTheme
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Moving a favourite: from its options, with the arrows, OK keeping the new order and Back the old one. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestApp::class, qualifiers = "+w960dp-h540dp-tvdpi")
class MoveFavouritesUiTest {
    @get:Rule val compose = createUiComposeRule()

    @get:Rule(order = Navigators.ORDER)
    val navigators = Navigators()

    private val plex = FakePlex()
    private val app = ApplicationProvider.getApplicationContext<TestApp>()
    private var playlistId = 0L

    @Before
    fun setUp() = runBlocking {
        plex.channels = listOf(FakePlex.Channel("1", "One"), FakePlex.Channel("2", "Two"), FakePlex.Channel("3", "Three"))
        playlistId = app.container.addSyncedHomePlex(plex)
        // One, Two, Three; Big Buck Bunny then Sintel.
        listOf(ONE, TWO, THREE).forEach { app.container.channels.setFavourite(playlistId, it, true) }
        listOf(11L, 12L).forEach { app.container.vod.setFavourite(playlistId, CAT_MOVIE, it, true) }
    }

    @After
    fun tearDown() = plex.close()

    private var backDispatcher: androidx.activity.OnBackPressedDispatcher? = null

    private fun show(start: Screen): Navigator {
        val navigator = navigators.new(start)
        compose.setContent {
            backDispatcher = androidx.activity.compose.LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
            MyPlexTheme { NavHost(remember { navigator }) { ScreenContent(it) } }
        }
        return navigator
    }

    /** The remote's Back, as the activity gets it. */
    private fun back() {
        compose.runOnUiThread { backDispatcher!!.onBackPressed() }
        compose.waitForIdle()
    }

    private fun waitFor(text: String) = compose.waitForText(text, stepMs = 50)

    /** Home with its channels' row in view (Live TV comes last, below the films). */
    private fun showHomeChannels(): Navigator {
        val navigator = show(Screen.Home)
        compose.scrollToHomeRow(R.string.home_on_now, loaded = R.string.home_favourite_movies)
        return navigator
    }

    private fun order(type: String) = runBlocking { app.container.favourites.order(playlistId, type) }

    private fun waitForOrder(type: String, expected: List<Long>) = compose.waitAdvancingClock(stepMs = 50) { order(type) == expected }

    /** Holds OK on the card showing [text] and chooses Move. */
    private fun move(text: String) {
        compose.onAllNodes(hasText(text, substring = true) and hasClickAction())[0].performSemanticsAction(SemanticsActions.OnLongClick)
        waitFor("Move")
        compose.onNode(hasText("Move") and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)
        waitFor("Back to cancel")
    }

    private fun focused(text: String) =
        compose.onAllNodes(hasClickAction() and isFocused() and hasAnyDescendant(hasText(text, substring = true)))
            .fetchSemanticsNodes().isNotEmpty() ||
            compose.onAllNodes(hasText(text, substring = true) and isFocused()).fetchSemanticsNodes().isNotEmpty()

    @OptIn(ExperimentalTestApi::class)
    private fun press(key: Key) {
        compose.onAllNodes(isRoot())[0].performKeyInput { pressKey(key) }
        compose.waitForIdle()
    }

    @Test
    fun `on Home, a favourite channel moves along its row and stays there with OK`() {
        showHomeChannels()
        waitFor("Three")
        move("One")
        press(Key.DirectionRight)
        waitForOrder(CAT_LIVE, listOf(TWO, ONE, THREE))
        press(Key.DirectionRight)
        waitForOrder(CAT_LIVE, listOf(TWO, THREE, ONE))
        press(Key.DirectionCenter)
        compose.waitAdvancingClock(stepMs = 50) {
            compose.onAllNodes(hasText("Back to cancel", substring = true)).fetchSemanticsNodes().isEmpty()
        }
        // Focus stays on the channel just placed.
        compose.waitAdvancingClock(stepMs = 50) { focused("One") }
        // Moving is over: the arrows move focus again, not the channel.
        press(Key.DirectionLeft)
        compose.waitAdvancingClock(stepMs = 50) { true }
        waitForOrder(CAT_LIVE, listOf(TWO, THREE, ONE))
    }

    /**
     * The owner, 2026-12-28: on a long row, the tile being moved could go off the screen. And 2026-12-30: it went to the
     * screen's edge, so the next place did not show. It must be where the focus is when it moves along the row.
     */
    @Test
    fun `on Home, a favourite moved along a long row scrolls it as the focus does, both ways`() {
        // As on a TV, whose lists keep the card with focus about a third of the way along.
        shadowOf(app.packageManager).setSystemFeature(PackageManager.FEATURE_LEANBACK, true)
        val more = (11..21).map { "$it" }
        plex.channels += more.map { FakePlex.Channel(it, "Extra $it") }
        runBlocking {
            app.container.playlists.syncChannels(playlistId)
            more.forEach { app.container.channels.setFavourite(playlistId, plexChannel(it), true) }
        }
        showHomeChannels()
        waitFor("Three")
        val steps = List(13) { Key.DirectionRight } + List(13) { Key.DirectionLeft }
        compose.onAllNodes(hasText("One", substring = true) and hasClickAction())[0].requestFocus()
        val focusAt = steps.map { key ->
            press(key)
            compose.settle()
            compose.onNode(hasClickAction() and isFocused()).fetchSemanticsNode().positionInRoot.x
        }
        move("One")
        val screen = compose.onAllNodes(isRoot())[0].fetchSemanticsNode().size.width
        steps.forEachIndexed { i, key ->
            press(key)
            compose.settle()
            val tile = compose.onAllNodes(hasText("One", substring = true) and hasClickAction())[0].fetchSemanticsNode()
            val x = tile.positionInRoot.x
            assertEquals("step ${i + 1}", focusAt[i], x, 1.5f)
            // The next place shows, up to the last of the 12 that the row has.
            if (i < 10) assertTrue("step ${i + 1}: $x of $screen", x + tile.size.width * 2 <= screen)
            assertTrue("step ${i + 1} has focus", focused("One"))
        }
        assertEquals(
            listOf(ONE, TWO, THREE) + more.map(::plexChannel),
            app.container.movedOrders.of(FavouriteList(playlistId, CAT_LIVE))?.ids ?: order(CAT_LIVE)
        )
    }

    @Test
    fun `on Home, Back puts the row back as it was`() {
        showHomeChannels()
        waitFor("Three")
        move("Three")
        press(Key.DirectionLeft)
        waitForOrder(CAT_LIVE, listOf(ONE, THREE, TWO))
        back()
        waitForOrder(CAT_LIVE, listOf(ONE, TWO, THREE))
    }

    @Test
    fun `in Live TV's Favourites, a channel moves up and down`() {
        show(Screen.Live(ChannelFilter.Favourites))
        waitFor("Three")
        move("One")
        press(Key.DirectionDown)
        waitForOrder(CAT_LIVE, listOf(TWO, ONE, THREE))
        press(Key.DirectionCenter)
        waitForOrder(CAT_LIVE, listOf(TWO, ONE, THREE))
    }

    @Test
    fun `outside Favourites, channels can't be moved`() {
        show(Screen.Live(ChannelFilter.All))
        waitFor("Three")
        compose.onAllNodes(hasText("Three", substring = true) and hasClickAction())[0]
            .performSemanticsAction(SemanticsActions.OnLongClick)
        waitFor("Hide channel")
        assertTrue(compose.onAllNodes(hasText("Move", substring = true)).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun `in Movies' Favourites, a poster moves along the grid`() {
        show(Screen.Movies(VodView(show = VodShow.FAVOURITES)))
        waitFor("Sintel")
        move("Sintel")
        press(Key.DirectionLeft)
        waitForOrder(CAT_MOVIE, listOf(12L, 11L))
        press(Key.DirectionCenter)
        waitForOrder(CAT_MOVIE, listOf(12L, 11L))
    }

    @Test
    fun `in Movies' Favourites, taking one off closes its options and focus moves on`() {
        show(Screen.Movies(VodView(show = VodShow.FAVOURITES)))
        waitFor("Sintel")
        compose.onAllNodes(hasText("Sintel", substring = true) and hasClickAction())[0]
            .performSemanticsAction(SemanticsActions.OnLongClick)
        waitFor("Remove from favourites")
        compose.onNode(hasText("Remove from favourites")).performSemanticsAction(SemanticsActions.OnClick)
        compose.waitAdvancingClock(stepMs = 50) { compose.onAllNodes(hasText("Sintel")).fetchSemanticsNodes().isEmpty() }
        compose.waitAdvancingClock(stepMs = 50) { focused("Big Buck Bunny") }
    }

    private companion object {
        val ONE = plexChannelId("ch-1")
        val TWO = plexChannelId("ch-2")
        val THREE = plexChannelId("ch-3")
    }

    /** Where the card with [text] is across the screen. */
    private fun left(text: String) = compose.onAllNodes(hasText(text) and hasClickAction())[0].fetchSemanticsNode().boundsInRoot.left

    /**
     * Runs [block] while a write holds the database, as a write of an update that takes long. MyTVPlayer's owner,
     * 2026-12-24: while the playlist updated, a favourite on Home did not move, and OK did not keep it in a new place.
     * The move waited for its own writes, which wait for the update's.
     */
    private fun whileDatabaseIsHeld(block: () -> Unit) {
        val inside = CompletableDeferred<Unit>()
        val letGo = CompletableDeferred<Unit>()
        val update = CoroutineScope(Dispatchers.IO).launch {
            app.container.db.withTransaction {
                app.container.db.playlists().setLastSync(playlistId, System.currentTimeMillis())
                inside.complete(Unit)
                letGo.await()
            }
        }
        try {
            runBlocking { inside.await() }
            block()
        } finally {
            letGo.complete(Unit)
            runBlocking { update.join() }
        }
    }

    @Test
    fun `on Home, a favourite channel moves at once while an update holds the database, and is stored after it`() {
        showHomeChannels()
        waitFor("Three")
        whileDatabaseIsHeld {
            move("One")
            assertTrue(left("One") < left("Two"))
            press(Key.DirectionRight)
            compose.waitAdvancingClock(stepMs = 50) { left("Two") < left("One") && left("One") < left("Three") }
            press(Key.DirectionRight)
            compose.waitAdvancingClock(stepMs = 50) { left("Three") < left("One") }
            // OK keeps it there: nothing is stored yet, and it stays where it was put.
            press(Key.DirectionCenter)
            compose.waitAdvancingClock(stepMs = 50) {
                compose.onAllNodes(hasText("Back to cancel", substring = true)).fetchSemanticsNodes().isEmpty()
            }
            assertEquals(listOf(ONE, TWO, THREE), order(CAT_LIVE))
            assertTrue(left("Three") < left("One"))
        }
        // The update's write ended: the new order is stored (and sent to Plex), and the row stays as it is.
        waitForOrder(CAT_LIVE, listOf(TWO, THREE, ONE))
        compose.waitAdvancingClock(stepMs = 50) { plex.favouriteChannels == listOf("ch-2", "ch-3", "ch-1") }
        assertTrue(left("Two") < left("Three") && left("Three") < left("One"))
    }

    @Test
    fun `a move kept while the database is held is stored also when Home closes before the write`() {
        val navigator = showHomeChannels()
        waitFor("Three")
        whileDatabaseIsHeld {
            move("One")
            press(Key.DirectionRight)
            compose.waitAdvancingClock(stepMs = 50) { left("Two") < left("One") }
            press(Key.DirectionCenter)
            // Another tab: Home and its view model go, with the write still to come.
            compose.runOnUiThread { navigator.reset(Screen.Settings) }
            compose.waitAdvancingClock(stepMs = 50) { navigator.current.screen == Screen.Settings }
        }
        waitForOrder(CAT_LIVE, listOf(TWO, ONE, THREE))
    }

    @Test
    fun `a move that is not stored yet counts for a screen that opens after it`() {
        show(Screen.Settings)
        val c = app.container

        // Two screens' movers, as Home has one and Live TV another (or Home again, after another tab).
        fun mover() = FavouriteMover(CoroutineScope(Dispatchers.Main.immediate), c.favourites, c.movedOrders) { playlistId }
        val first = mover()
        val second = mover()
        whileDatabaseIsHeld {
            compose.runOnUiThread { first.start(CAT_LIVE, ONE) }
            compose.waitAdvancingClock(stepMs = 50) { first.moving != null }
            compose.runOnUiThread {
                first.step(1)
                first.save()
            }
            // The other screen shows the order as moved, and its own move counts from it.
            assertEquals(listOf(TWO, ONE, THREE), second.arrangement(CAT_LIVE)?.ids)
            compose.runOnUiThread { second.start(CAT_LIVE, THREE) }
            compose.waitAdvancingClock(stepMs = 50) { second.moving != null }
            compose.runOnUiThread {
                second.step(-1)
                second.save()
            }
            assertEquals(listOf(TWO, THREE, ONE), first.arrangement(CAT_LIVE)?.ids)
            assertEquals(listOf(ONE, TWO, THREE), order(CAT_LIVE))
        }
        waitForOrder(CAT_LIVE, listOf(TWO, THREE, ONE))
        compose.waitAdvancingClock(stepMs = 50) { plex.favouriteChannels == listOf("ch-2", "ch-3", "ch-1") }
    }

    @Test
    fun `on Home, a channel move that Plex does not take goes back, on the row and in the database`() {
        showHomeChannels()
        waitFor("Three")
        plex.favouritesFail = true
        move("One")
        press(Key.DirectionRight)
        compose.waitAdvancingClock(stepMs = 50) { left("Two") < left("One") }
        press(Key.DirectionCenter)
        // The move's own write, then Plex's refusal puts the first order back after it.
        waitForOrder(CAT_LIVE, listOf(ONE, TWO, THREE))
        compose.waitAdvancingClock(stepMs = 50) { left("One") < left("Two") }
        assertEquals(listOf(ONE, TWO, THREE), order(CAT_LIVE))
        assertEquals(listOf("ch-1", "ch-2", "ch-3"), plex.favouriteChannels)
    }

    @Test
    fun `Plex's refusal of a move does not undo a later move`() {
        show(Screen.Settings)
        val c = app.container
        val mover = FavouriteMover(CoroutineScope(Dispatchers.Main.immediate), c.favourites, c.movedOrders) { playlistId }
        val list = FavouriteList(playlistId, CAT_LIVE)
        compose.runOnUiThread { mover.start(CAT_LIVE, ONE) }
        compose.waitAdvancingClock(stepMs = 50) { mover.moving != null }
        compose.runOnUiThread {
            mover.step(1)
            mover.save()
            // A second move, made before Plex answered the first.
            c.movedOrders.store(list, listOf(TWO, THREE, ONE))
            // Plex's refusal of the first move ([TWO, ONE, THREE]) now changes nothing.
            c.movedOrders.putBack(list, listOf(TWO, ONE, THREE), listOf(ONE, TWO, THREE))
        }
        waitForOrder(CAT_LIVE, listOf(TWO, THREE, ONE))
        assertEquals(listOf(TWO, THREE, ONE), c.movedOrders.of(list)?.ids ?: order(CAT_LIVE))
    }
}
