package ntu.ntth.grandsoniq.core.audio

import ntu.ntth.grandsoniq.core.model.AudioUrls
import ntu.ntth.grandsoniq.core.model.Song
import org.junit.Assert.assertEquals
import org.junit.Test

class AudioQualityTest {

    @Test
    fun `fromKey resolves known qualities and falls back to HIGH`() {
        assertEquals(AudioQuality.NORMAL, AudioQuality.fromKey("normal"))
        assertEquals(AudioQuality.HIGH, AudioQuality.fromKey("HIGH"))
        assertEquals(AudioQuality.LOSSLESS, AudioQuality.fromKey(" Lossless "))
        assertEquals(AudioQuality.HIGH, AudioQuality.fromKey("unknown"))
        assertEquals(AudioQuality.HIGH, AudioQuality.fromKey(null))
    }

    @Test
    fun `resolveAudioUrl chooses preferred quality and falls back when empty`() {
        val fullSong = Song(
            id = "s1",
            audioUrl = "https://cdn/legacy.mp3",
            audioUrls = AudioUrls(
                normal = "https://cdn/128.mp3",
                high = "https://cdn/320.mp3",
                lossless = "https://cdn/flac.flac"
            )
        )
        assertEquals("https://cdn/128.mp3", fullSong.resolveAudioUrl(AudioQuality.NORMAL))
        assertEquals("https://cdn/320.mp3", fullSong.resolveAudioUrl(AudioQuality.HIGH))
        assertEquals("https://cdn/flac.flac", fullSong.resolveAudioUrl(AudioQuality.LOSSLESS))

        val partialSong = Song(
            id = "s2",
            audioUrl = "https://cdn/default.mp3",
            audioUrls = AudioUrls(normal = "", high = "", lossless = "")
        )
        assertEquals("https://cdn/default.mp3", partialSong.resolveAudioUrl(AudioQuality.LOSSLESS))
    }

    @Test
    fun `availableAudioQualities detects populated tiers`() {
        val song = Song(
            id = "s3",
            audioUrl = "",
            audioUrls = AudioUrls(
                normal = "https://cdn/128.mp3",
                high = "https://cdn/320.mp3",
                lossless = ""
            )
        )
        assertEquals(listOf(AudioQuality.NORMAL, AudioQuality.HIGH), song.availableAudioQualities())
    }

    @Test
    fun `effectiveStreamQuality caps high and lossless to NORMAL when data saver enabled`() {
        assertEquals(AudioQuality.NORMAL, AudioQuality.effectiveStreamQuality(AudioQuality.NORMAL, dataSaverEnabled = true))
        assertEquals(AudioQuality.NORMAL, AudioQuality.effectiveStreamQuality(AudioQuality.HIGH, dataSaverEnabled = true))
        assertEquals(AudioQuality.NORMAL, AudioQuality.effectiveStreamQuality(AudioQuality.LOSSLESS, dataSaverEnabled = true))

        assertEquals(AudioQuality.HIGH, AudioQuality.effectiveStreamQuality(AudioQuality.HIGH, dataSaverEnabled = false))
        assertEquals(AudioQuality.LOSSLESS, AudioQuality.effectiveStreamQuality(AudioQuality.LOSSLESS, dataSaverEnabled = false))
    }
}
