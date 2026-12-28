package com.biskyt.myplexplayer.ui

import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import androidx.compose.ui.test.hasText
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.biskyt.myplexplayer.ItemOptionsActivity
import com.biskyt.myplexplayer.MainActivity
import com.biskyt.myplexplayer.data.LauncherSync
import com.biskyt.myplexplayer.data.LauncherTarget
import com.biskyt.myplexplayer.data.db.CAT_MOVIE
import com.biskyt.myplexplayer.data.db.CAT_SERIES
import com.biskyt.myplexplayer.data.db.VOD_MOVIE
import com.biskyt.myplexplayer.data.db.WatchProgressEntity
import com.biskyt.myplexplayer.testutil.FakePlex
import com.biskyt.myplexplayer.testutil.TestApp
import com.biskyt.myplexplayer.testutil.addSyncedHomePlex
import com.biskyt.myplexplayer.testutil.click
import com.biskyt.myplexplayer.testutil.createUiEmptyComposeRule
import com.biskyt.myplexplayer.testutil.plexChannel
import com.biskyt.myplexplayer.testutil.waitAdvancingClock
import com.biskyt.myplexplayer.testutil.waitForText
import com.biskyt.myplexplayer.ui.home.LauncherScreen
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * A launcher (MyTVLauncher) asks for the options of a card on the TV's home screen (Continue watching, recently added or a
 * favourite): the app shows the same options as on Home, over the launcher, and does what is chosen (MyTVPlayer 1.58.0
 * and 1.59.0).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestApp::class, qualifiers = "+w960dp-h540dp-tvdpi")
class ItemOptionsUiTest {
    @get:Rule val compose = createUiEmptyComposeRule()

    private val plex = FakePlex()
    private val app = ApplicationProvider.getApplicationContext<TestApp>()
    private var pid = 0L
    private lateinit var film: WatchProgressEntity

    @Before
    fun setUp() = runBlocking {
        pid = app.container.addSyncedHomePlex(plex)
        // Big Buck Bunny (11) part watched, on Continue watching.
        film =
            WatchProgressEntity(pid, VOD_MOVIE, 11, 600_000, 6_000_000, System.currentTimeMillis(), "Big Buck Bunny", null, pending = true)
        app.container.vod.saveProgress(film)
        // Channel One and the film are favourites. Test Show (21) is only recently added.
        app.container.channels.setFavourite(pid, plexChannel("1"), true)
        app.container.vod.setFavourite(pid, CAT_MOVIE, 11, true)
        // The launcher has the app's cards only with "Show on the TV's home screen" on.
        app.container.settings.update { it.copy(launcherRows = true) }
    }

    /** The options read the film's details from the server: its calls stop before it closes (see TopBarScreensUiTest). */
    @After
    fun tearDown() {
        check(app.stopAppWork()) { "The app's work did not stop before the fake server closes" }
        app.container.http.dispatcher.cancelAll()
        app.container.http.connectionPool.evictAll()
        plex.close()
    }

    /** As the launcher asks: by the action, for the app's package, with the card's key. */
    private fun request(key: String) =
        Intent("${app.packageName}.action.ITEM_OPTIONS").setPackage(app.packageName).putExtra(ItemOptionsActivity.EXTRA_KEY, key)

    private fun options(key: String = LauncherSync.cardKey(film)) = ActivityScenario.launch<ItemOptionsActivity>(request(key))

    /** Closed: finishing (Robolectric does not go on to destroy it). */
    private fun ActivityScenario<ItemOptionsActivity>.waitClosed() = compose.waitAdvancingClock(50) {
        var finishing = false
        onActivity { finishing = it.isFinishing }
        finishing
    }

    @Test
    fun `the launcher finds the options in a task of their own, out of the recent apps`() {
        val info: ActivityInfo = app.packageManager.resolveActivity(request("x"), PackageManager.MATCH_DEFAULT_ONLY)!!.activityInfo
        assertEquals(ItemOptionsActivity::class.java.name, info.name)
        assertTrue(info.exported)
        assertEquals("", info.taskAffinity.orEmpty())
        assertTrue(info.flags and ActivityInfo.FLAG_EXCLUDE_FROM_RECENTS != 0)
        // Its own task, also when the launcher does not ask for a new one.
        assertEquals(ActivityInfo.LAUNCH_SINGLE_TASK, info.launchMode)
    }

    @Test
    fun `Remove takes the film off Continue watching, and the options close`() {
        options().use {
            compose.waitForText("Remove from Continue watching")
            compose.click("Remove from Continue watching")
            it.waitClosed()
            // Taken off Continue watching, a title keeps its place.
            compose.waitAdvancingClock(50) { runBlocking { app.container.vod.progress(pid, VOD_MOVIE, 11) }?.carryOnAt == null }
            assertNull("nothing opens in the app", app.container.launcherScreen.value)
        }
    }

    @Test
    fun `Resume plays it in the app, as the card does, and the options close`() {
        options().use {
            compose.waitForText("Resume")
            compose.click("Resume")
            it.waitClosed()
        }
        val opened = shadowOf(app).nextStartedActivity
        assertNotNull("the app opens", opened)
        assertEquals(MainActivity::class.java.name, opened.component?.className)
        assertEquals(
            LauncherScreen(pid, Screen.VodPlayer(pid, 11, null, continueSeries = true)),
            app.container.launcherScreen.value
        )
    }

    private fun shown(text: String) = compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun `a favourite channel's card has Home's options, without Move, and Remove from favourites works`() {
        options("$pid:${plexChannel("1")}").use {
            compose.waitForText("Remove from favourites")
            assertFalse("the launcher cannot show a card moving", shown("Move"))
            compose.click("Remove from favourites")
            it.waitClosed()
        }
        compose.waitAdvancingClock(50) { runBlocking { plexChannel("1") !in app.container.channels.favouriteOrder(pid) } }
    }

    @Test
    fun `a favourite film's card has Home's options, without Move`() {
        options(LauncherSync.pageKey(pid, LauncherTarget.MOVIE_PAGE, 11)).use {
            compose.waitForText("Remove from favourites")
            assertFalse(shown("Move"))
            compose.click("Remove from favourites")
            it.waitClosed()
        }
        compose.waitAdvancingClock(50) { runBlocking { app.container.vod.favouriteCard(pid, CAT_MOVIE, 11) } == null }
    }

    @Test
    fun `a recently added series' card has Home's options for it, and Add to favourites works`() {
        options(LauncherSync.pageKey(pid, LauncherTarget.SERIES_PAGE, 21)).use {
            compose.waitForText("Add to favourites")
            compose.click("Add to favourites")
            // As on Home, the options stay open, with the option turned round.
            compose.waitAdvancingClock(50) { runBlocking { app.container.vod.favouriteCard(pid, CAT_SERIES, 21) } != null }
            compose.waitForText("Remove from favourites")
        }
    }

    @Test
    fun `a card of another server than the one shown closes at once`() {
        options("${pid + 1}:${plexChannel("1")}").use { it.waitClosed() }
        assertNull(shadowOf(app).nextStartedActivity)
    }

    @Test
    fun `with the home screen rows off, the options close at once`() {
        runBlocking { app.container.settings.update { it.copy(launcherRows = false) } }
        options().use { it.waitClosed() }
        assertNull(shadowOf(app).nextStartedActivity)
    }

    @Test
    fun `a card that is gone closes at once, with nothing shown`() {
        options("$pid:$VOD_MOVIE:999").use { it.waitClosed() }
        assertNull(shadowOf(app).nextStartedActivity)
        options("not a key").use { it.waitClosed() }
        assertNull(shadowOf(app).nextStartedActivity)
        assertNull(app.container.launcherScreen.value)
    }
}
