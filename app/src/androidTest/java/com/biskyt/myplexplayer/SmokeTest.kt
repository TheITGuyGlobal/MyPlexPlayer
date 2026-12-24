package com.biskyt.myplexplayer

import android.os.ParcelFileDescriptor
import android.view.KeyEvent
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.printToString
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.biskyt.myplexplayer.data.db.MovieEntity
import com.biskyt.myplexplayer.testutil.createUiComposeRule
import com.biskyt.myplexplayer.testutil.stopMainThreadEffects
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith

/**
 * The app on a real Android: what the JVM-based tests can't show, such as Android's own regex engine (ICU) and
 * networking. One test, as each needs a fresh install: signing in to Plex and loading a server's films.
 */
@RunWith(AndroidJUnit4::class)
class SmokeTest {
    private val container = InstrumentationRegistry.getInstrumentation().targetContext.container

    /** Whether the code shown has been entered at plex.tv/link. */
    @Volatile private var claimed = false

    /** plex.tv and a Plex server in one, served from the device itself, so the test needs no outside network. */
    private val server = MockWebServer().apply {
        dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest) = answer(request.requestUrl!!.encodedPath, request.method.orEmpty())
        }
        start()
    }
    private val url = server.url("/").toString().trimEnd('/')

    /** Before the app starts, so nothing can reach the real plex.tv first. */
    @get:Rule(order = 0)
    val standIn = object : ExternalResource() {
        override fun before() {
            container.plex.plexTv = url
        }

        // After the compose rule has closed the activity (this rule is outside it): stops the rule's queue consumer.
        override fun after() = stopMainThreadEffects()
    }

    // The composition on the main thread only, as in the app (see ComposeRules.kt). With the plain rule, a coroutine that
    // returned from Dispatchers.IO recomposed the screen on that IO thread. Google TV 16 then failed with "The current
    // thread must have a looper!", and one time with a broken slot table as the activity closed.
    @get:Rule(order = 1)
    val compose = createUiComposeRule<MainActivity>()

    @After
    fun tearDown() = server.shutdown()

    @Test
    fun a_fresh_install_signs_in_to_Plex_and_loads_its_films() {
        click(hasText("Sign in to Plex"))
        waitFor(hasText("ABCD"))
        claimed = true // entered at plex.tv/link
        val film = waitForFilm()
        assertEquals("Smoke Test Film", film.title)
        assertEquals(2020, film.year)
        backInSettingsKeepsFocus()
    }

    /**
     * Back with the remote from a screen that a Settings row opened: that row has focus again (the owner, 2026-11-08,
     * on a real TV; the JVM tests passed).
     */
    private fun backInSettingsKeepsFocus() {
        val playback = hasText("Playback") and hasClickAction()
        click(hasContentDescription("Settings"))
        waitFor(playback)
        compose.onNode(playback).performSemanticsAction(SemanticsActions.RequestFocus)
        waitFor(isFocused() and hasText("Playback", substring = true))
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        waitFor(hasText("Skip back", substring = true)) { "OK on Playback did not open it. ${screen()}" }
        press(KeyEvent.KEYCODE_BACK)
        // The Playback screen gone, Settings shown again.
        compose.waitUntil(WAIT_MS) { compose.onAllNodes(hasText("Skip back", substring = true)).fetchSemanticsNodes().isEmpty() }
        waitFor(playback)
        waitFor(isFocused() and hasText("Playback", substring = true) and hasClickAction(), FOCUS_MS) {
            "Back in Settings, focus is on: ${compose.onAllNodes(isFocused()).fetchSemanticsNodes().map { it.config }}"
        }
    }

    /**
     * Presses [key] on the remote, once the app's window has the device's focus. Android gives a key to the window that
     * has the focus, and refuses a test's key to another app's window: "Injecting to another application requires
     * INJECT_EVENTS permission" (MyTVPlayer's Android TV 7.1 in CI, 2026-12-23, one run in about 90). An item's own focus
     * does not tell: Compose gives it with or without the window's. A failure names the window that has the focus.
     */
    private fun press(key: Int) = try {
        compose.waitUntil(WAIT_MS) { compose.activity.hasWindowFocus() }
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(key)
    } catch (e: ComposeTimeoutException) {
        throw AssertionError("The app's window did not get the focus. ${focusedWindow()}", e)
    } catch (e: SecurityException) {
        throw AssertionError("Another app's window took the key. ${focusedWindow()}", e)
    }

    /** The window that has the device's focus, from Android's own list (a short note if that cannot be read). */
    private fun focusedWindow(): String = runCatching {
        // All of "dumpsys window": the focus lines are in its "windows" part up to Android 9, and in "displays" after.
        val dump = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand("dumpsys window")
        ParcelFileDescriptor.AutoCloseInputStream(dump).bufferedReader()
            .useLines { lines -> lines.filter { "mCurrentFocus" in it || "mFocusedApp" in it }.joinToString { it.trim() } }
            .ifEmpty { "Android's list names no window with the focus." }
    }.getOrElse { "The windows could not be read: $it" }

    /** The server's film once it's stored (films load in the background, after sign-in). */
    private fun waitForFilm(): MovieEntity {
        var found: MovieEntity? = null
        compose.waitUntil(WAIT_MS) {
            found = runBlocking { container.playlists.allIds().firstNotNullOfOrNull { container.db.vod().movie(it, 11) } }
            found != null
        }
        return found!!
    }

    private fun answer(path: String, method: String): MockResponse = when {
        path == "/api/v2/pins" && method == "POST" -> json("""{"id":1,"code":"ABCD","expiresIn":900}""").setResponseCode(201)
        path == "/api/v2/pins/1" -> json(if (claimed) """{"id":1,"code":"ABCD","authToken":"account"}""" else """{"id":1,"code":"ABCD"}""")
        path == "/api/v2/resources" -> json(
            """[{"name":"Smoke Plex","clientIdentifier":"smoke","provides":"server","owned":true,"accessToken":"token",""" +
                """"connections":[{"uri":"$url","local":true,"relay":false}]}]"""
        )
        path == "/identity" -> mediaContainer("""{"machineIdentifier":"smoke"}""")
        path == "/library/sections" -> mediaContainer("""{"Directory":[{"key":"1","type":"movie","title":"Films"}]}""")
        path == "/library/sections/1/all" -> mediaContainer(
            """{"size":1,"totalSize":1,"offset":0,"Metadata":[{"ratingKey":"11","type":"movie","title":"Smoke Test Film",""" +
                """"year":2020,"addedAt":1700000000,"Media":[{"container":"mp4","Part":[{"key":"/library/parts/1/1/file.mp4"}]}]}]}"""
        )
        else -> mediaContainer("{}")
    }

    private fun mediaContainer(body: String) = json("""{"MediaContainer":$body}""")

    private fun json(body: String) = MockResponse().setHeader("Content-Type", "application/json").setBody(body)

    /**
     * What a failed wait saw: the screen's tree, with its words and the item that has focus. If the screen cannot be read
     * (the app crashed), a short note, so the wait's own failure is still reported.
     */
    private fun screen() = runCatching { "On screen: " + compose.onAllNodes(isRoot()).printToString() }
        .getOrElse { "The screen could not be read: $it" }

    private fun waitFor(
        matcher: SemanticsMatcher,
        timeoutMs: Long = WAIT_MS,
        failure: () -> String = {
            "Not shown: $matcher. ${screen()}"
        }
    ) = try {
        compose.waitUntil(timeoutMs) { compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
    } catch (e: ComposeTimeoutException) {
        throw AssertionError(failure(), e)
    }

    private fun click(matcher: SemanticsMatcher) {
        waitFor(matcher and hasClickAction())
        compose.onNode(matcher and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)
    }

    private companion object {
        /** Generous: an emulator on a shared CI runner can be slow (and the code is checked every 2 seconds). */
        const val WAIT_MS = 60_000L

        /** Focus is given back within a few frames: three seconds is plenty, even on a slow emulator. */
        const val FOCUS_MS = 3_000L
    }
}
