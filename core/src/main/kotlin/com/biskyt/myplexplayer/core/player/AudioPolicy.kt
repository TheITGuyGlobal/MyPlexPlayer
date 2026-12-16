package com.biskyt.myplexplayer.core.player

/**
 * An audio track as reported by the player, reduced to what [AudioPolicy] needs. [playable]: the device can play it
 * (decode it or send it on unchanged). [extra]: a commentary or a description of the video, not the main sound.
 * [objectBased]: Dolby Atmos or another sound with objects. An unknown number is -1.
 */
data class AudioTrack(
    val id: Int,
    val language: String?,
    val playable: Boolean = true,
    val channels: Int = -1,
    val sampleRate: Int = -1,
    val bitrate: Int = -1,
    val objectBased: Boolean = false,
    val extra: Boolean = false
)

/**
 * Chooses the audio track of a stream (the owner, 2026-12-16). The app's track selector uses it.
 * 1. The language: the first of [choose]'s device languages that a playable track has. Languages are compared on their
 *    primary subtag, so "en-GB" matches "en-US" and "eng". The track that the file marks as its default does not count.
 * 2. The quality, among the tracks in that language: the main sound before a commentary, then object-based sound
 *    (Dolby Atmos), then more channels, a higher sample rate and a higher bit rate.
 * Null when no playable track is in a device language, or when only a commentary is and a main track has no language:
 * the player's own choice then stays. Unlike the player's own
 * choice, a hardware decoder does not come before quality.
 */
object AudioPolicy {
    private val quality = compareBy<AudioTrack>({ !it.extra }, { it.objectBased }, { it.channels }, { it.sampleRate }, { it.bitrate })

    fun choose(tracks: List<AudioTrack>, languages: List<String>): AudioTrack? {
        val playable = tracks.filter { it.playable }
        val inLanguage = languages.firstNotNullOfOrNull { lang ->
            playable.filter { SubtitlePolicy.sameLanguage(it.language, lang) }.ifEmpty { null }
        }
        val best = inLanguage?.maxWithOrNull(quality) ?: return null
        return if (best.extra && playable.any { !it.extra && it.language.isNullOrBlank() }) null else best
    }
}
