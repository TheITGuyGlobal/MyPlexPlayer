package com.biskyt.myplexplayer.testutil

import android.os.SystemClock
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import com.biskyt.myplexplayer.MyPlexApp
import com.biskyt.myplexplayer.launcher.LauncherRows
import com.biskyt.myplexplayer.launcher.LauncherWriter
import com.biskyt.myplexplayer.launcher.Published
import com.biskyt.myplexplayer.ui.theme.autoFindsTv
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.job
import org.robolectric.shadows.ShadowLooper

/** The real app wiring, minus the background scheduler (WorkManager isn't set up under Robolectric). */
class TestApp : MyPlexApp() {
    override fun onCreate() {
        lookUpNioClasses() // before any image is loaded
        // The TV's screens, as Robolectric reports a touch screen: a test of the phone's sets it otherwise.
        autoFindsTv = { true }
        super.onCreate()
        // An update's requests do not wait for the first seconds of playback: see AppContainer.updatesWait.
        container.updatesWait = {}
    }

    override fun scheduleDailyRefresh() = Unit

    /**
     * The JVM has no TV provider: the app's own launcher sync writes nowhere, so that a test that turns the setting on
     * (see LauncherSyncTest, with a writer of its own) leaves nothing running into the next test.
     */
    override fun launcherWriter(): LauncherWriter = object : LauncherWriter {
        override fun isOn() = false

        override fun publish(rows: LauncherRows): Published {
            launcherWrites += rows
            return Published(emptySet(), emptySet())
        }

        override fun clear() = Unit
    }

    /** What the app's own launcher sync wrote (to nowhere): for a test of when it writes. */
    val launcherWrites = CopyOnWriteArrayList<LauncherRows>()

    // A process-wide handler: each test's app would wrap the last one's (tests that need it install it themselves).
    override fun installCrashLog() = Unit

    /**
     * Robolectric calls this after each test. Each test gets a new app, but the database and coroutine threads are
     * shared by the whole run: a test's syncs and queries left running would hold them up in the next test (seen as a
     * Room query that never answers, now and then, on busy runners).
     */
    @OptIn(DelicateCoilApi::class)
    override fun onTerminate() {
        try {
            stopMainThreadEffects()
            runMainLooperDown()
            // A Room query still running (the Live TV flow reads the database all along) would otherwise meet the
            // closed database, and fail the next test in this JVM.
            stopAppWork()
            // Again, for what stopping posted (before the database it may still use is closed).
            runMainLooperDown()
            container.db.close()
        } finally {
            // The image loader is process-wide, with its picture cache: the next test's app makes its own. A cached picture
            // is kept by its server's address, and a later fake server can get the port of an earlier one: a picture that
            // must not load can then come from the cache (reproduced for PhoneDetailFrameUiTest). Last, as work that
            // still runs above can ask for the loader, which makes a new one.
            SingletonImageLoader.reset()
            try {
                resetSettings(this)
            } finally {
                super.onTerminate()
            }
        }
    }

    /**
     * Stops the app's own work (syncs, flows) and waits for it, as long as is fair. Its calls first, so that no work
     * waits on one. A test that closes its fake server before this app ends calls it first: a sync started in the app's
     * scope (not a ViewModel's) can otherwise start a call while the server closes. True if the work stopped in time.
     * A second call waits again only for work that did not stop at the first. The main thread's own work runs while this
     * waits: work of the app's scope on Dispatchers.Main ends only there.
     */
    fun stopAppWork(): Boolean {
        container.http.dispatcher.cancelAll()
        val work = container.appScope.coroutineContext.job
        work.cancel()
        val end = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(APP_WORK_STOP_MS)
        while (!work.isCompleted && System.nanoTime() < end) {
            ShadowLooper.shadowMainLooper().idle()
            Thread.sleep(WORK_CHECK_MS)
        }
        // Said, so that a failure in the next test (the database closed under the work) has its cause in the log.
        if (!work.isCompleted) System.err.println("TestApp: the app's work did not stop in $APP_WORK_STOP_MS ms")
        return work.isCompleted
    }

    /**
     * Runs what's posted to the main thread, frame by frame, until nothing is due within a frame. Robolectric then
     * empties the main looper and resets the Choreographer, dropping whatever is left. Compose's main-thread dispatcher
     * (AndroidUiDispatcher.Main) is a lazy that lives as long as the test process: once its posted run is dropped it
     * never posts again, and every later test's paged lists (collectAsLazyPagingItems runs there) stay empty.
     */
    private fun runMainLooperDown() {
        val looper = ShadowLooper.shadowMainLooper()
        fun dueSoon(): Boolean {
            val next = looper.nextScheduledTaskTime.toMillis()
            return !looper.isIdle || (next != 0L && next <= SystemClock.uptimeMillis() + FRAME_MS)
        }
        var frames = 0
        while (dueSoon()) {
            check(++frames <= MAX_FRAMES) { "The main thread still had work due after $MAX_FRAMES frames" }
            looper.idleFor(FRAME_MS, TimeUnit.MILLISECONDS)
        }
    }

    private companion object {
        /** Between two looks at whether the app's work has stopped. */
        const val WORK_CHECK_MS = 5L

        /** A display frame, a little over 16ms. */
        const val FRAME_MS = 17L
        const val MAX_FRAMES = 100
    }
}

/** How long a test's end waits for the app's own work to stop (see TestApp.onTerminate). */
private const val APP_WORK_STOP_MS = 5_000L
