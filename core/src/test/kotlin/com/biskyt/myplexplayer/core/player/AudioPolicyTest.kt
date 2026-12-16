package com.biskyt.myplexplayer.core.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AudioPolicyTest {
    private val ukEnglish = listOf("en-GB")

    @Test
    fun `the device language wins over a track that comes first`() {
        val tracks = listOf(AudioTrack(0, "pt"), AudioTrack(1, "es"), AudioTrack(2, "en"))
        assertEquals(2, AudioPolicy.choose(tracks, ukEnglish)?.id)
    }

    @Test
    fun `the country does not count`() {
        val tracks = listOf(AudioTrack(0, "pt-BR"), AudioTrack(1, "en-US"))
        assertEquals(1, AudioPolicy.choose(tracks, ukEnglish)?.id)
        assertEquals(0, AudioPolicy.choose(listOf(AudioTrack(0, "eng")), ukEnglish)?.id)
    }

    @Test
    fun `language comes before quality`() {
        val tracks = listOf(AudioTrack(0, "pt", channels = 6), AudioTrack(1, "en", channels = 2))
        assertEquals(1, AudioPolicy.choose(tracks, ukEnglish)?.id)
    }

    @Test
    fun `the best quality in the language that the device can play`() {
        val stereo = AudioTrack(0, "en", channels = 2, sampleRate = 48_000)
        val surround = AudioTrack(1, "en", channels = 6, sampleRate = 48_000)
        val unplayable = AudioTrack(2, "en", playable = false, channels = 8)
        assertEquals(1, AudioPolicy.choose(listOf(stereo, surround, unplayable), ukEnglish)?.id)
        val atmos = AudioTrack(3, "en", channels = 6, objectBased = true)
        assertEquals(3, AudioPolicy.choose(listOf(stereo, surround, atmos), ukEnglish)?.id)
        val higherRate = AudioTrack(4, "en", channels = 2, bitrate = 640_000)
        val lowerRate = AudioTrack(5, "en", channels = 2, bitrate = 192_000)
        assertEquals(4, AudioPolicy.choose(listOf(lowerRate, higherRate), ukEnglish)?.id)
    }

    @Test
    fun `the main sound comes before a commentary`() {
        val tracks = listOf(AudioTrack(0, "en", channels = 2), AudioTrack(1, "en", channels = 6, extra = true))
        assertEquals(0, AudioPolicy.choose(tracks, ukEnglish)?.id)
        assertEquals(1, AudioPolicy.choose(tracks.drop(1), ukEnglish)?.id)
        // A main track with no language: the commentary in the device's language does not win.
        assertNull(AudioPolicy.choose(listOf(AudioTrack(0, null), AudioTrack(1, "en", extra = true)), ukEnglish))
    }

    @Test
    fun `the next device language when the first has no track`() {
        val tracks = listOf(AudioTrack(0, "es"), AudioTrack(1, "pt"))
        assertEquals(1, AudioPolicy.choose(tracks, listOf("en-GB", "pt-PT", "es-ES"))?.id)
    }

    @Test
    fun `no choice when no playable track is in a device language`() {
        assertNull(AudioPolicy.choose(listOf(AudioTrack(0, "pt"), AudioTrack(1, null)), ukEnglish))
        assertNull(AudioPolicy.choose(listOf(AudioTrack(0, "en", playable = false)), ukEnglish))
    }
}
