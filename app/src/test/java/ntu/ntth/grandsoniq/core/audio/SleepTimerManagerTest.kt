package ntu.ntth.grandsoniq.core.audio

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SleepTimerManagerTest {

    @Test
    fun `startEndOfSong activates stopAfterCurrentSong and emits onSongEnded`() = runBlocking {
        val manager = SleepTimerManager(this)

        manager.selectPreset(SleepTimerPreset.END_OF_SONG)
        assertTrue(manager.state.value.isActive)
        assertTrue(manager.state.value.stopAfterCurrentSong)
        assertNull(manager.state.value.remainingMs)

        val elapsedDeferred = async(Dispatchers.Unconfined) {
            withTimeout(1_000L) {
                manager.timerElapsed.first()
            }
        }

        manager.onSongEnded()
        elapsedDeferred.await()

        assertFalse(manager.state.value.isActive)
        assertFalse(manager.state.value.stopAfterCurrentSong)
        assertEquals(SleepTimerPreset.OFF, manager.state.value.preset)
    }

    @Test
    fun `startDuration counts down and emits timerElapsed when finished`() = runBlocking {
        val manager = SleepTimerManager(this)

        val elapsedDeferred = async(Dispatchers.Unconfined) {
            withTimeout(2_000L) {
                manager.timerElapsed.first()
            }
        }

        manager.startDuration(durationMs = 120L, preset = SleepTimerPreset.FIFTEEN_MINUTES)
        assertTrue(manager.state.value.isActive)
        assertEquals(120L, manager.state.value.remainingMs)

        elapsedDeferred.await()
        assertFalse(manager.state.value.isActive)
        assertNull(manager.state.value.remainingMs)
    }

    @Test
    fun `cancel resets active timer immediately`() = runBlocking {
        val manager = SleepTimerManager(this)

        manager.selectPreset(SleepTimerPreset.THIRTY_MINUTES)
        assertTrue(manager.state.value.isActive)
        assertEquals(30 * 60_000L, manager.state.value.remainingMs)

        manager.selectPreset(SleepTimerPreset.OFF)
        assertFalse(manager.state.value.isActive)
        assertEquals(SleepTimerPreset.OFF, manager.state.value.preset)
        assertNull(manager.state.value.remainingMs)
    }
}
