package com.biskyt.myplexplayer.player

import android.media.MediaFormat
import android.os.Build
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.exoplayer.mediacodec.MediaCodecAdapter
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo
import com.biskyt.myplexplayer.testutil.PlainApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers

/** Before Android 12L (API 32), an audio decoder is asked for all of a track's channels (the owner's Android 11 TV, 2026-11-15). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = PlainApp::class)
class AllAudioChannelsTest {
    /**
     * The format that [allAudioChannels] hands to a decoder of [mime], with Android saying that it is API [level]. The
     * rule reads only that number, so no other Android is started. The number is changed only for the rule's own
     * call: the decoder's details are made first, so that no class of Media3 or Android loads while it is changed.
     */
    private fun configured(mime: String, level: Int): MediaFormat {
        var seen: MediaFormat? = null
        val factory = allAudioChannels { configuration ->
            seen = configuration.mediaFormat
            throw UnsupportedOperationException("not made in a test")
        }
        val info = MediaCodecInfo.newInstance("test.decoder", mime, mime, null, false, true, false, false, false)
        val configuration = MediaCodecAdapter.Configuration.createForAudioDecoding(
            info,
            MediaFormat.createAudioFormat(mime, 48_000, 6),
            Format.Builder().setSampleMimeType(mime).build(),
            null,
            null
        )
        val real = Build.VERSION.SDK_INT
        ReflectionHelpers.setStaticField(Build.VERSION::class.java, "SDK_INT", level)
        try {
            runCatching { factory.createAdapter(configuration) }
        } finally {
            ReflectionHelpers.setStaticField(Build.VERSION::class.java, "SDK_INT", real)
        }
        return checkNotNull(seen)
    }

    @Test
    fun `before Android 12L an audio decoder is asked for all channels`() {
        // Android 9 (the oldest with the AAC key), Android 11 (the owner's TV) and Android 12, the last one before.
        for (level in listOf(28, 30, 31)) {
            val format = configured(MimeTypes.AUDIO_AAC, level)
            assertEquals("API $level", 99, format.getInteger("max-output-channel-count"))
            // Android's own name for the key (MediaFormat.KEY_AAC_MAX_OUTPUT_CHANNEL_COUNT), as the decoders read it.
            assertEquals("API $level", 8, format.getInteger("aac-max-output-channel_count"))
        }
    }

    @Test
    fun `from Android 12L Media3 asks itself`() {
        for (level in listOf(32, 34)) {
            assertFalse("API $level", configured(MimeTypes.AUDIO_AAC, level).containsKey("max-output-channel-count"))
        }
    }

    @Test
    fun `a video decoder is not asked`() {
        assertFalse(configured(MimeTypes.VIDEO_H264, level = 30).containsKey("max-output-channel-count"))
    }
}
