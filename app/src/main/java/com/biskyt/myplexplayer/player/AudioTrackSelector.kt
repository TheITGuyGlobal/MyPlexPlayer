package com.biskyt.myplexplayer.player

import android.content.Context
import android.util.Pair
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import androidx.media3.exoplayer.RendererCapabilities
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.trackselection.ExoTrackSelection
import androidx.media3.exoplayer.trackselection.MappingTrackSelector.MappedTrackInfo
import androidx.media3.exoplayer.trackselection.TrackSelection
import com.biskyt.myplexplayer.core.player.AudioPolicy
import com.biskyt.myplexplayer.core.player.AudioTrack

/**
 * Media3's track selector, with the audio track chosen by [AudioPolicy] (the owner, 2026-12-16): the device's language,
 * then the best quality that the device can play. Media3's own choice puts the track that the file marks as its default
 * before both. It stays when no playable track is in a device language. A track that the viewer chooses still wins:
 * Media3 applies the overrides after this choice.
 */
@OptIn(UnstableApi::class)
class AudioTrackSelector(context: Context) : DefaultTrackSelector(context) {
    override fun selectAudioTrack(
        mappedTrackInfo: MappedTrackInfo,
        rendererFormatSupports: Array<Array<IntArray>>,
        rendererMixedMimeTypeAdaptationSupports: IntArray,
        params: Parameters
    ): Pair<ExoTrackSelection.Definition, Int>? =
        audioChoice(mappedTrackInfo, rendererFormatSupports, Util.getSystemLanguageCodes().asList())
            ?: super.selectAudioTrack(mappedTrackInfo, rendererFormatSupports, rendererMixedMimeTypeAdaptationSupports, params)

    companion object {
        /** Sound with objects (Dolby Atmos and others), as Media3's own track selector names it. */
        private val OBJECT_BASED_AUDIO = setOf(MimeTypes.AUDIO_E_AC3_JOC, MimeTypes.AUDIO_AC4, MimeTypes.AUDIO_IAMF)

        /** The audio track that [AudioPolicy] chooses for [languages], with its renderer; null when it chooses none. */
        private fun audioChoice(
            info: MappedTrackInfo,
            supports: Array<Array<IntArray>>,
            languages: List<String>
        ): Pair<ExoTrackSelection.Definition, Int>? {
            // Each audio track as its renderer, its group and its index in the group.
            val options = (0 until info.rendererCount).filter { info.getRendererType(it) == C.TRACK_TYPE_AUDIO }.flatMap { r ->
                val groups = info.getTrackGroups(r)
                (0 until groups.length).flatMap { g -> (0 until groups[g].length).map { t -> Triple(r, g, t) } }
            }
            val formats = options.map { (r, g, t) -> info.getTrackGroups(r)[g].getFormat(t) }
            val tracks = options.mapIndexed { i, (r, g, t) ->
                audioTrack(i, formats[i], RendererCapabilities.getFormatSupport(supports[r][g][t]) == C.FORMAT_HANDLED)
            }
            val choice = AudioPolicy.choose(tracks, languages) ?: return null
            val (r, g) = options[choice.id]
            // The same sound at other bit rates in its group stays, so that the player can adapt to the network.
            val indices = options.indices.filter { i ->
                options[i].first == r && options[i].second == g && tracks[i].playable && formats[i].sameSound(formats[choice.id])
            }.map { options[it].third }
            return Pair(ExoTrackSelection.Definition(info.getTrackGroups(r)[g], indices.toIntArray(), TrackSelection.TYPE_UNSET), r)
        }

        private fun Format.sameSound(o: Format) = language == o.language &&
            sampleMimeType == o.sampleMimeType &&
            channelCount == o.channelCount &&
            sampleRate == o.sampleRate &&
            roleFlags == o.roleFlags

        private fun audioTrack(id: Int, f: Format, playable: Boolean) = AudioTrack(
            id = id,
            language = f.language,
            playable = playable,
            channels = f.channelCount,
            sampleRate = f.sampleRate,
            bitrate = f.bitrate,
            objectBased = f.sampleMimeType in OBJECT_BASED_AUDIO,
            extra = f.roleFlags and (C.ROLE_FLAG_COMMENTARY or C.ROLE_FLAG_DESCRIBES_VIDEO) != 0
        )
    }
}
