package com.biskyt.myplexplayer.ui.player

import android.os.Looper
import android.os.SystemClock
import androidx.media3.common.Player
import androidx.test.core.app.ApplicationProvider
import com.biskyt.myplexplayer.data.db.VOD_MOVIE
import com.biskyt.myplexplayer.player.PlaybackEngine
import com.biskyt.myplexplayer.testutil.FakePlex
import com.biskyt.myplexplayer.testutil.FileReply
import com.biskyt.myplexplayer.testutil.TestApp
import com.biskyt.myplexplayer.testutil.addHomePlex
import com.biskyt.myplexplayer.testutil.createUiComposeRule
import com.biskyt.myplexplayer.testutil.sinkRenderers
import com.biskyt.myplexplayer.ui.Screen
import java.time.Duration
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertNull
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * A film that really plays in a JVM test: FakePlex serves a file made in memory (fakeTs), and renderers that only take
 * its samples play it (sinkRenderers, PlaybackEngine.renderersForTests, from MyTVPlayer 1.67.1). Robolectric's own
 * decoders also play this file (it has only MPEG audio): the sink renderers keep the test apart from them, as
 * MyTVPlayer's tests do.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestApp::class)
class FilmPlaysTest {
    // The app's main dispatcher for tests, as the other tests of view models have it.
    @get:Rule val compose = createUiComposeRule()
    private val plex = FakePlex().apply { files = FileReply.Playable }
    private val app = ApplicationProvider.getApplicationContext<TestApp>()
    private var source = 0L
    private var vm: VodPlayerViewModel? = null

    @Before
    fun setUp() = runBlocking {
        PlaybackEngine.renderersForTests = sinkRenderers
        source = app.container.addHomePlex(plex)
        app.container.vod.sync(app.container.db.playlists().get(source)!!)
    }

    @After
    fun tearDown() {
        vm?.engine?.release()
        PlaybackEngine.renderersForTests = null
        plex.close()
    }

    /** Runs the app and the player on until [done], for 30 s of real time at the most. */
    private fun until(what: String, done: () -> Boolean) {
        val end = System.currentTimeMillis() + 30_000
        while (!done()) {
            if (System.currentTimeMillis() > end) {
                fail("$what: state ${vm?.engine?.player?.playbackState}, error ${vm?.error}, reports ${plex.reports}")
            }
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(20))
            Thread.sleep(5)
        }
    }

    @Test
    fun `a film plays on, and the server is told that it plays`() {
        val vm = VodPlayerViewModel(app.container, app, Screen.VodPlayer(source, 11)).also { vm = it }
        until("the film did not play on") {
            vm.engine?.player?.let { it.playbackState == Player.STATE_READY && it.currentPosition > 2_000 } == true
        }
        until("the server was not told") { plex.reports.any { it[0] == "11" && it[1] == "playing" } }
    }

    @Test
    fun `a film deleted while its player waits closes the player, and its progress is not saved again`() {
        val vm = VodPlayerViewModel(app.container, app, Screen.VodPlayer(source, 11)).also { vm = it }
        until("the film did not play") { vm.engine?.player?.playbackState == Player.STATE_READY }
        fun saved() = runBlocking { app.container.vod.progress(source, VOD_MOVIE, 11) }
        // Near its end, so that the pause counts as watching it.
        vm.engine!!.player.run {
            seekTo(duration - 1_000)
            pause()
        }
        until("the pause was not saved") { saved() != null }
        val deleting = app.container.appScope.async { app.container.vod.deleteMovie(source, 11) }
        until("the player did not close") { vm.exit && deleting.isCompleted }
        val waited = SystemClock.uptimeMillis() + 1_000
        until("time did not go on") { SystemClock.uptimeMillis() > waited }
        assertNull(saved())
    }
}
