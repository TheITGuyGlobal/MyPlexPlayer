package com.biskyt.myplexplayer.ui.player

import android.graphics.Bitmap
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.round
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.common.text.Cue
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.text.SubtitleParser
import androidx.media3.extractor.text.ssa.SsaParser
import androidx.media3.extractor.text.subrip.SubripParser
import androidx.media3.extractor.text.tx3g.Tx3gParser
import androidx.media3.extractor.text.webvtt.WebvttParser
import androidx.media3.ui.SubtitleView
import com.biskyt.myplexplayer.testutil.TestApp
import com.biskyt.myplexplayer.testutil.createUiComposeRule
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@androidx.annotation.OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestApp::class)
class SubtitlesTest {
    @get:Rule val compose = createUiComposeRule()

    /** A player whose subtitle track is showing [text], as a stream's would. */
    private class SubtitledPlayer(var text: String) : SimpleBasePlayer(Looper.getMainLooper()) {
        override fun getState(): State = State.Builder()
            .setAvailableCommands(Player.Commands.Builder().addAll(Player.COMMAND_GET_TEXT).build())
            .setCurrentCues(CueGroup(listOf(Cue.Builder().setText(text).build()), 0))
            .build()

        override fun handleSetPlayWhenReady(playWhenReady: Boolean): ListenableFuture<*> = Futures.immediateVoidFuture()

        fun show(next: String) {
            text = next
            invalidateState()
        }
    }

    /** The text of the cues the subtitle view was given. */
    private fun shown(root: View): List<String> {
        fun find(v: View): SubtitleView? =
            v as? SubtitleView ?: (v as? ViewGroup)?.let { g -> (0 until g.childCount).firstNotNullOfOrNull { find(g.getChildAt(it)) } }
        val view = checkNotNull(find(root)) { "No subtitle view" }
        val field = SubtitleView::class.java.getDeclaredField("cues").apply { isAccessible = true }
        @Suppress("UNCHECKED_CAST")
        return (field.get(view) as List<Cue>).map { it.text.toString() }
    }

    @Test
    fun `the player's subtitles go to the subtitle view, and follow it`() {
        val player = SubtitledPlayer("¿Dónde está la biblioteca?")
        lateinit var root: View
        compose.setContent {
            root = LocalView.current
            Subtitles(player)
        }
        compose.waitForIdle()
        assertEquals(listOf("¿Dónde está la biblioteca?"), shown(root))
        compose.runOnUiThread { player.show("Está aquí.") }
        compose.waitForIdle()
        assertEquals(listOf("Está aquí."), shown(root))
    }

    @Test
    fun `text at the bottom can go under the picture, in every format, but not text at the top or pictures`() {
        fun cues(parser: SubtitleParser, file: ByteArray): List<Cue> {
            var found = emptyList<Cue>()
            parser.parse(file, SubtitleParser.OutputOptions.allCues()) { if (it.cues.isNotEmpty()) found = it.cues }
            return found.also { assertEquals("Hello", it.single().text.toString()) }
        }

        fun srt(text: String) = cues(SubripParser(), "1\n00:00:01,000 --> 00:00:02,000\n$text\n\n".toByteArray())

        fun vtt(place: String) = cues(WebvttParser(), "WEBVTT\n\n00:01.000 --> 00:02.000$place\nHello\n".toByteArray())

        fun ssa(alignment: Int) = cues(
            SsaParser(),
            (
                "[Script Info]\nPlayResX: 640\nPlayResY: 360\n\n[V4+ Styles]\nFormat: Name, Alignment\nStyle: Default,$alignment\n\n" +
                    "[Events]\nFormat: Start, End, Style, Text\nDialogue: 0:00:01.00,0:00:02.00,Default,Hello\n"
                ).toByteArray()
        )
        assertTrue(canGoBelow(srt("Hello")))
        assertFalse(canGoBelow(srt("{\\an8}Hello")))
        assertTrue(canGoBelow(vtt("")))
        assertFalse(canGoBelow(vtt(" line:0")))
        assertTrue(canGoBelow(ssa(alignment = 2)))
        assertFalse(canGoBelow(ssa(alignment = 8)))
        // The text in MP4 files: its length, then the text.
        assertTrue(canGoBelow(cues(Tx3gParser(emptyList()), byteArrayOf(0, 5) + "Hello".toByteArray())))
        val picture = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
        assertFalse(canGoBelow(listOf(Cue.Builder().setBitmap(picture).build())))
    }

    @Test
    fun `at the top, a wide film's black space is all under it, with room there for its subtitles`() {
        var top by mutableStateOf(false)
        val film = Size(2400f, 1000f)
        val tall = Size(1000f, 1000f)
        compose.setContent {
            // A screen of 1000 by 500: the film is 417 high, and the tall picture 500 wide.
            with(LocalDensity.current) {
                Box(Modifier.requiredSize(1000.toDp(), 500.toDp()).testTag("screen")) {
                    @Composable
                    fun part(tag: String, video: Size, below: Boolean = false) =
                        Box(Modifier.picture(PictureMode.FIT, video, onScreen = below, below = below, top = { top }).testTag(tag))
                    part("film", film)
                    part("subtitles", film, below = true)
                    part("tall", tall)
                }
            }
        }
        val screen = compose.onNodeWithTag("screen").fetchSemanticsNode().positionInRoot

        fun area(tag: String) = compose.onNodeWithTag(tag).fetchSemanticsNode().let {
            IntRect((it.positionInRoot - screen).round(), it.size)
        }
        assertEquals(IntRect(0, 41, 1000, 458), area("film"))
        assertEquals(area("film"), area("subtitles"))
        assertEquals(IntRect(250, 0, 750, 500), area("tall"))
        compose.runOnUiThread { top = true }
        compose.waitForIdle()
        assertEquals(IntRect(0, 0, 1000, 417), area("film"))
        // Two lines would need 113 pixels: the 83 that there are.
        assertEquals(IntRect(0, 0, 1000, 500), area("subtitles"))
        assertEquals(IntRect(250, 0, 750, 500), area("tall"))
    }
}
