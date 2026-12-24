package com.biskyt.myplexplayer.testutil

import android.os.Handler
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.util.UnstableApi
import androidx.media3.decoder.DecoderInputBuffer
import androidx.media3.exoplayer.BaseRenderer
import androidx.media3.exoplayer.RendererCapabilities
import androidx.media3.exoplayer.RenderersFactory

/**
 * Renderers that take a stream's samples and show nothing (see PlaybackEngine.renderersForTests): with them, a test's
 * stream gets ready and plays on, at the speed of the test's clock.
 */
@UnstableApi
val sinkRenderers = RenderersFactory { _: Handler, _, _, _, _ -> arrayOf(Sink(C.TRACK_TYPE_VIDEO), Sink(C.TRACK_TYPE_AUDIO)) }

@UnstableApi
private class Sink(type: Int) : BaseRenderer(type) {
    private val buffer = DecoderInputBuffer(DecoderInputBuffer.BUFFER_REPLACEMENT_MODE_NORMAL)
    private var ended = false

    override fun getName() = "sink"

    override fun supportsFormat(format: Format): Int {
        val kind = if (trackType == C.TRACK_TYPE_VIDEO) "video/" else "audio/"
        val mine = format.sampleMimeType?.startsWith(kind) == true
        return RendererCapabilities.create(if (mine) C.FORMAT_HANDLED else C.FORMAT_UNSUPPORTED_TYPE)
    }

    override fun onPositionReset(positionUs: Long, joining: Boolean) {
        ended = false
    }

    /** Takes the samples up to a little after the position: the stream then counts as played up to there. */
    override fun render(positionUs: Long, elapsedRealtimeUs: Long) {
        while (true) {
            buffer.clear()
            val read = readSource(formatHolder, buffer, 0)
            if (read == C.RESULT_NOTHING_READ) return
            if (read == C.RESULT_BUFFER_READ) {
                if (buffer.isEndOfStream) {
                    ended = true
                    return
                }
                if (buffer.timeUs > positionUs + AHEAD_US) return
            }
        }
    }

    override fun isReady() = true

    override fun isEnded() = ended

    private companion object {
        const val AHEAD_US = 500_000L
    }
}
