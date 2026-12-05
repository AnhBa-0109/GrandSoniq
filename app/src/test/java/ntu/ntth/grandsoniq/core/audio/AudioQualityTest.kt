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
        val threeTierSong = Song(
            id = "s3_full",
            audioUrl = "https://cdn/320.mp3",
            audioUrls = AudioUrls(
                normal = "https://cdn/128.mp3",
                high = "https://cdn/320.mp3",
                lossless = "https://cdn/flac.flac"
            )
        )
        assertEquals(
            listOf(AudioQuality.NORMAL, AudioQuality.HIGH, AudioQuality.LOSSLESS),
            threeTierSong.availableAudioQualities()
        )

        val twoTierSong = Song(
            id = "s3",
            audioUrl = "",
            audioUrls = AudioUrls(
                normal = "https://cdn/128.mp3",
                high = "https://cdn/320.mp3",
                lossless = ""
            )
        )
        assertEquals(listOf(AudioQuality.NORMAL, AudioQuality.HIGH), twoTierSong.availableAudioQualities())

        val singleNormalOnly = Song(
            id = "s3_normal_only",
            audioUrl = "https://cdn/stale-legacy.mp3",
            audioUrls = AudioUrls(normal = "https://cdn/128.mp3", high = "", lossless = "")
        )
        assertEquals(listOf(AudioQuality.NORMAL), singleNormalOnly.availableAudioQualities())

        val singleLosslessOnly = Song(
            id = "s3_lossless_only",
            audioUrl = "",
            audioUrls = AudioUrls(normal = "", high = "", lossless = "https://cdn/only.flac")
        )
        assertEquals(listOf(AudioQuality.LOSSLESS), singleLosslessOnly.availableAudioQualities())

        val legacyFlac = Song(
            id = "s3_legacy_flac",
            audioUrl = "https://cdn/master.flac?download=1",
            audioUrls = AudioUrls()
        )
        assertEquals(listOf(AudioQuality.LOSSLESS), legacyFlac.availableAudioQualities())

        val legacyMp3 = Song(
            id = "s3_legacy_mp3",
            audioUrl = "https://cdn/classic.mp3",
            audioUrls = AudioUrls()
        )
        assertEquals(listOf(AudioQuality.HIGH), legacyMp3.availableAudioQualities())
    }

    @Test
    fun `resolveEffectiveQuality downgrades to highest compatible tier and handles single-tier tracks`() {
        val twoTier = Song(
            id = "s_eff_2",
            audioUrls = AudioUrls(normal = "https://cdn/128.mp3", high = "https://cdn/320.mp3")
        )
        assertEquals(AudioQuality.HIGH, twoTier.resolveEffectiveQuality(AudioQuality.LOSSLESS, dataSaverEnabled = false))
        assertEquals(AudioQuality.NORMAL, twoTier.resolveEffectiveQuality(AudioQuality.LOSSLESS, dataSaverEnabled = true))

        val normalOnly = Song(
            id = "s_eff_1n",
            audioUrls = AudioUrls(normal = "https://cdn/128.mp3")
        )
        assertEquals(AudioQuality.NORMAL, normalOnly.resolveEffectiveQuality(AudioQuality.LOSSLESS))
        assertEquals(AudioQuality.NORMAL, normalOnly.resolveEffectiveQuality(AudioQuality.HIGH))

        val highAndLosslessOnly = Song(
            id = "s_eff_hl",
            audioUrls = AudioUrls(high = "https://cdn/320.mp3", lossless = "https://cdn/master.flac")
        )
        assertEquals(AudioQuality.HIGH, highAndLosslessOnly.resolveEffectiveQuality(AudioQuality.NORMAL, dataSaverEnabled = true))
        assertEquals(AudioQuality.LOSSLESS, highAndLosslessOnly.resolveEffectiveQuality(AudioQuality.LOSSLESS))

        val losslessOnly = Song(
            id = "s_eff_1l",
            audioUrls = AudioUrls(lossless = "https://cdn/only.flac")
        )
        assertEquals(AudioQuality.LOSSLESS, losslessOnly.resolveEffectiveQuality(AudioQuality.HIGH))
    }

    @Test
    fun `resolveAudioUrl ignores stale legacy audioUrl when scoped audioUrls exist`() {
        val normalOnlyWithLegacy = Song(
            id = "s_scoped_precedence",
            audioUrl = "https://cdn/stale-legacy-320.mp3",
            audioUrls = AudioUrls(normal = "https://cdn/only-128.mp3")
        )
        assertEquals("https://cdn/only-128.mp3", normalOnlyWithLegacy.resolveAudioUrl(AudioQuality.LOSSLESS))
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
