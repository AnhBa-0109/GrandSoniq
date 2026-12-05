package ntu.ntth.grandsoniq.core.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

class AudioDspAndOutputTest {

    @Test
    fun `equalizer selectPreset setBandLevel resetToFlat and JSON restore work consistently`() {
        val eq = EqualizerController()
        assertFalse(eq.state.value.enabled)
        assertEquals(EqualizerController.PRESET_FLAT, eq.state.value.presetName)

        eq.selectPreset(EqualizerController.PRESET_ROCK)
        assertTrue(eq.state.value.enabled)
        assertEquals(EqualizerController.PRESET_ROCK, eq.state.value.presetName)
        assertEquals(listOf(550, 250, -150, 350, 600), eq.state.value.bands.map { it.levelMb })

        eq.setBandLevel(bandIndex = 0, levelMb = 9_999)
        assertEquals(EqualizerController.PRESET_CUSTOM, eq.state.value.presetName)
        assertEquals(EqualizerController.DEFAULT_MAX_MB, eq.state.value.bands[0].levelMb)

        val encoded = eq.encodeCurrentBandsJson()
        val restored = EqualizerController()
        restored.restorePreferences(enabled = true, presetName = EqualizerController.PRESET_CUSTOM, bandsJson = encoded)
        assertTrue(restored.state.value.enabled)
        assertEquals(EqualizerController.PRESET_CUSTOM, restored.state.value.presetName)
        assertEquals(eq.state.value.bands.map { it.levelMb }, restored.state.value.bands.map { it.levelMb })

        restored.resetToFlat()
        assertEquals(EqualizerController.PRESET_FLAT, restored.state.value.presetName)
        assertEquals(listOf(0, 0, 0, 0, 0), restored.state.value.bands.map { it.levelMb })
    }

    @Test
    fun `crossfade curve follows equal power law and trigger respects track length`() {
        val start = CrossfadeCurve.gainsAt(0f)
        assertEquals(1f, start.outgoingVolume, 0.001f)
        assertEquals(0f, start.incomingVolume, 0.001f)

        val mid = CrossfadeCurve.gainsAt(0.5f)
        val combinedPower = mid.outgoingVolume.toDouble().pow(2.0) + mid.incomingVolume.toDouble().pow(2.0)
        assertEquals(1.0, combinedPower, 0.01)

        val end = CrossfadeCurve.gainsAt(1f)
        assertEquals(0f, end.outgoingVolume, 0.001f)
        assertEquals(1f, end.incomingVolume, 0.001f)

        assertNull(CrossfadeCurve.triggerPositionMs(durationMs = 200_000L, crossfadeSeconds = 0))
        assertNull(CrossfadeCurve.triggerPositionMs(durationMs = 5_000L, crossfadeSeconds = 6))
        assertEquals(194_000L, CrossfadeCurve.triggerPositionMs(durationMs = 200_000L, crossfadeSeconds = 6))
    }

    @Test
    fun `gapless preload activates only when gapless enabled and crossfade is zero`() {
        val ctrl = CrossfadeController()
        assertTrue(ctrl.shouldUseGaplessPreload())

        ctrl.updateSettings(crossfadeSeconds = 4, gaplessEnabled = true)
        assertFalse(ctrl.shouldUseGaplessPreload())

        ctrl.updateSettings(crossfadeSeconds = 0, gaplessEnabled = false)
        assertFalse(ctrl.shouldUseGaplessPreload())

        ctrl.updateSettings(crossfadeSeconds = 0, gaplessEnabled = true)
        assertTrue(ctrl.shouldUseGaplessPreload())
    }

    @Test
    fun `replayGain parses dB and clamps attenuation and peak safe boost`() {
        assertEquals(-5.2f, ReplayGainCalculator.parseGainDb(" -5,2 dB ")!!, 0.01f)
        assertEquals(0.95f, ReplayGainCalculator.parsePeak("0.95")!!, 0.001f)

        val loudTrack = ReplayGainCalculator.computeAdjustment(trackGainDb = -6f, enabled = true)
        assertEquals(0.501f, loudTrack.volumeScale, 0.01f)
        assertEquals(0, loudTrack.loudnessBoostMb)

        val quietHighPeak = ReplayGainCalculator.computeAdjustment(
            trackGainDb = 8f,
            trackPeak = 0.8f, // max safe headroom ~1.93 dB
            enabled = true
        )
        assertEquals(1f, quietHighPeak.volumeScale, 0.001f)
        assertTrue(quietHighPeak.loudnessBoostMb in 180..200)

        val disabled = ReplayGainCalculator.computeAdjustment(trackGainDb = -9f, enabled = false)
        assertEquals(1f, disabled.volumeScale, 0.001f)
        assertEquals(0, disabled.loudnessBoostMb)
    }

    @Test
    fun `audioOutputManager prioritizes bluetooth over wired and builtin speaker`() {
        val btAndWired = AudioOutputManager.selectPreferredOutput(
            listOf(
                OutputDeviceCandidate(OutputCategory.PHONE_BUILTIN, "Speaker"),
                OutputDeviceCandidate(OutputCategory.WIRED_OR_USB, "USB DAC"),
                OutputDeviceCandidate(OutputCategory.BLUETOOTH, "Sony WH-1000XM5")
            )
        )
        assertEquals("Sony WH-1000XM5", btAndWired.label)
        assertTrue(btAndWired.isExternal)
        assertTrue(btAndWired.isBluetooth)

        val wiredOnly = AudioOutputManager.selectPreferredOutput(
            listOf(
                OutputDeviceCandidate(OutputCategory.PHONE_BUILTIN, "Speaker"),
                OutputDeviceCandidate(OutputCategory.WIRED_OR_USB, "")
            )
        )
        assertEquals("Tai nghe có dây", wiredOnly.label)
        assertTrue(wiredOnly.isExternal)
        assertFalse(wiredOnly.isBluetooth)

        val speakerOnly = AudioOutputManager.selectPreferredOutput(
            listOf(OutputDeviceCandidate(OutputCategory.PHONE_BUILTIN, ""))
        )
        assertEquals(AudioOutputDeviceInfo.DEFAULT_PHONE_LABEL, speakerOnly.label)
        assertFalse(speakerOnly.isExternal)
    }
}
