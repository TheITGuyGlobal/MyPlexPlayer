package com.biskyt.myplexplayer.player

import android.content.Context
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.Timeline
import androidx.media3.common.TrackGroup
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.exoplayer.RendererCapabilities
import androidx.media3.exoplayer.source.MediaSource.MediaPeriodId
import androidx.media3.exoplayer.source.TrackGroupArray
import androidx.media3.exoplayer.upstream.DefaultBandwidthMeter
import androidx.test.core.app.ApplicationProvider
import com.biskyt.myplexplayer.testutil.PlainApp
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The audio track chosen as a stream starts (the owner, 2026-12-16): the device's language, then the best quality. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = PlainApp::class, qualifiers = "en-rGB")
class DefaultAudioTest {
    private val app: Context = ApplicationProvider.getApplicationContext()
    private val selector = AudioTrackSelector(app).apply { init({}, DefaultBandwidthMeter.getSingletonInstance(app)) }

    private fun audio(language: String, channels: Int, default: Boolean = false) = Format.Builder()
        .setSampleMimeType(MimeTypes.AUDIO_AC3).setLanguage(language).setChannelCount(channels)
        .setSelectionFlags(if (default) C.SELECTION_FLAG_DEFAULT else 0).build()

    /** An audio renderer that plays every track but those with 8 channels. */
    private val renderer = object : RendererCapabilities {
        override fun getName() = "audio"
        override fun getTrackType() = C.TRACK_TYPE_AUDIO
        override fun supportsFormat(format: Format) = RendererCapabilities.create(
            if (format.channelCount == 8) C.FORMAT_UNSUPPORTED_SUBTYPE else C.FORMAT_HANDLED
        )
        override fun supportsMixedMimeTypeAdaptation() = RendererCapabilities.ADAPTIVE_NOT_SUPPORTED
    }

    /** What the selector chooses from [groups]: the tracks it can play, in their group. */
    private fun selection(vararg groups: TrackGroup) =
        selector.selectTracks(arrayOf(renderer), TrackGroupArray(*groups), MediaPeriodId(Any()), Timeline.EMPTY).selections[0]

    /** The track that the selector chooses from [formats], each in a group of its own. */
    private fun chosen(vararg formats: Format): Format? = selection(*formats.map { TrackGroup(it) }.toTypedArray())?.getFormat(0)

    @Test
    fun `the device's language wins over the file's default track, then the best quality the device can play`() {
        val portuguese = audio("pt", 6, default = true)
        val stereo = audio("en", 2, default = true)
        val surround = audio("en-US", 6)
        val unplayable = audio("en", 8)
        assertEquals(surround, chosen(portuguese, stereo, unplayable, surround))
    }

    @Test
    fun `the same sound at other bit rates stays, so that the player can adapt to the network`() {
        fun rate(language: String, bitrate: Int) = audio(language, 6).buildUpon().setAverageBitrate(bitrate).build()
        val group = TrackGroup(rate("en", 640_000), rate("pt", 640_000), rate("en", 384_000))
        val chosen = selection(group)!!
        val formats = (0 until chosen.length()).map(chosen::getFormat).sortedByDescending { it.bitrate }
        assertEquals(listOf(group.getFormat(0), group.getFormat(2)), formats)
    }

    @Test
    fun `with no track in the device's language, Media3's own choice stays`() {
        val spanish = audio("es", 6)
        val portuguese = audio("pt", 2, default = true)
        assertEquals(portuguese, chosen(spanish, portuguese))
    }

    @Test
    fun `the viewer's own choice still wins`() {
        val english = audio("en", 6)
        val spanish = audio("es", 2)
        selector.parameters = selector.parameters.buildUpon()
            .setOverrideForType(TrackSelectionOverride(TrackGroup(spanish), 0)).build()
        assertEquals(spanish, chosen(english, spanish))
    }
}
