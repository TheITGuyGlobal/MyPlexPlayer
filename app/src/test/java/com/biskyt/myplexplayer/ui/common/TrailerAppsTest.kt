package com.biskyt.myplexplayer.ui.common

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.biskyt.myplexplayer.data.TrailerApp
import com.biskyt.myplexplayer.testutil.PlainApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A YouTube trailer plays in the app chosen in Settings, incognito in SmartTube, else as the system plays it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = PlainApp::class)
class TrailerAppsTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val youTube = "https://www.youtube.com/watch?v=abc123"

    /** Each way to a named app, as "package address". */
    private fun ways(url: String, app: TrailerApp) = trailerIntents(url, app).map { "${it.`package`} ${it.dataString}" }

    @Test
    fun `a named app gets the trailer directly, and the system's choice names none`() {
        assertEquals(emptyList<String>(), ways(youTube, TrailerApp.SYSTEM))
        assertEquals(
            listOf("com.google.android.youtube.tv $youTube", "com.amazon.firetv.youtube $youTube", "com.google.android.youtube $youTube"),
            ways(youTube, TrailerApp.YOUTUBE)
        )
        // The version chosen, then the other one, which plays incognito too.
        assertEquals(listOf("org.smarttube.stable $youTube&t=1s", "org.smarttube.beta $youTube&t=1s"), ways(youTube, TrailerApp.SMARTTUBE))
        assertEquals(
            listOf("org.smarttube.beta $youTube&t=1s", "org.smarttube.stable $youTube&t=1s"),
            ways(youTube, TrailerApp.SMARTTUBE_BETA)
        )
    }

    @Test
    fun `SmartTube plays incognito and closes at the end, with Boolean extras, and the YouTube app has no such extras`() {
        for (smartTube in listOf(TrailerApp.SMARTTUBE, TrailerApp.SMARTTUBE_BETA).flatMap { trailerIntents(youTube, it) }) {
            // The value itself, not the text "true": SmartTube reads Booleans.
            assertEquals(true, smartTube.extras!!.get("INCOGNITO_INTENT"))
            assertEquals(true, smartTube.extras!!.get("finish_on_ended"))
            assertEquals(Intent.ACTION_VIEW, smartTube.action)
            assertTrue(smartTube.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
        }
        assertNull(trailerIntents(youTube, TrailerApp.YOUTUBE).first().extras)
    }

    @Test
    fun `a Vimeo trailer never goes to a named app`() {
        val vimeo = "https://vimeo.com/12345"
        for (app in TrailerApp.entries) assertEquals(emptyList<String>(), ways(vimeo, app))
    }

    @Test
    fun `an app that is not installed leaves the trailer to the system, and nothing at all gives the message`() {
        val started = ArrayList<String>()

        /** Starts only [installed] (null: the system's way), as a device with those apps. */
        fun device(vararg installed: String?): (Intent) -> Unit = { intent ->
            if (intent.`package` !in installed) throw ActivityNotFoundException()
            started += intent.`package` ?: "system"
        }
        assertNull(openTrailer(context, youTube, TrailerApp.SMARTTUBE_BETA, device("org.smarttube.beta", null)))
        assertNull(openTrailer(context, youTube, TrailerApp.SMARTTUBE_BETA, device(null)))
        // Only the other SmartTube version: it plays the trailer, incognito too.
        assertNull(openTrailer(context, youTube, TrailerApp.SMARTTUBE, device("org.smarttube.beta", null)))
        // A phone has the YouTube app under its other name.
        assertNull(openTrailer(context, youTube, TrailerApp.YOUTUBE, device("com.google.android.youtube", null)))
        assertEquals(listOf("org.smarttube.beta", "system", "org.smarttube.beta", "com.google.android.youtube"), started)
        // Nothing opens it: the caller shows the QR code.
        assertNotNull(openTrailer(context, youTube, TrailerApp.SMARTTUBE, device()))
        assertFalse(started.size > 4)
    }
}
