package ntu.ntth.grandsoniq.feature.settings.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import ntu.ntth.grandsoniq.core.database.dao.PlaybackCacheDao
import ntu.ntth.grandsoniq.core.database.dao.PlayerPreferencesDao
import ntu.ntth.grandsoniq.core.database.entity.PlaybackCacheEntity
import ntu.ntth.grandsoniq.core.database.entity.PlayerPreferencesEntity
import ntu.ntth.grandsoniq.core.database.mapper.toDomain
import ntu.ntth.grandsoniq.core.database.mapper.toEntity
import ntu.ntth.grandsoniq.core.model.PlayerPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakePlayerPreferencesDao : PlayerPreferencesDao {
    private val row = MutableStateFlow<PlayerPreferencesEntity?>(null)

    override fun observePreferences(): Flow<PlayerPreferencesEntity?> = row

    override suspend fun getPreferences(): PlayerPreferencesEntity? = row.value

    override suspend fun savePreferences(prefs: PlayerPreferencesEntity) {
        row.value = prefs
    }

    override suspend fun updatePlaybackModes(repeatMode: String, isShuffle: Boolean) {
        val current = row.value ?: return
        row.value = current.copy(repeatMode = repeatMode, isShuffle = isShuffle)
    }
}

private class FakePlaybackCacheDao : PlaybackCacheDao {
    private val row = MutableStateFlow<PlaybackCacheEntity?>(null)

    override fun observeCache(uid: String): Flow<PlaybackCacheEntity?> = row

    override suspend fun getCache(uid: String): PlaybackCacheEntity? = row.value

    override suspend fun saveCache(cache: PlaybackCacheEntity) {
        row.value = cache
    }

    override suspend fun updatePosition(uid: String, positionMs: Long, updatedAt: Long) {
        val current = row.value ?: return
        row.value = current.copy(lastPositionMs = positionMs, updatedAt = updatedAt)
    }

    override suspend fun clear(uid: String) {
        row.value = null
    }
}

class SettingsDaoContractTest {

    @Test
    fun `player preferences persist eq preset crossfade and playback modes`() = runBlocking {
        val dao = FakePlayerPreferencesDao()
        assertNull(dao.observePreferences().first())

        val initial = PlayerPreferences(
            eqPreset = "Bass Boost",
            crossfadeSeconds = 6,
            repeatMode = "all",
            isShuffle = true
        )
        dao.savePreferences(initial.toEntity())

        val loaded = dao.observePreferences().first()?.toDomain()
        assertEquals("Bass Boost", loaded?.eqPreset)
        assertEquals(6, loaded?.crossfadeSeconds)
        assertEquals("all", loaded?.repeatMode)
        assertTrue(loaded?.isShuffle == true)

        dao.updatePlaybackModes(repeatMode = "one", isShuffle = false)
        val updated = dao.getPreferences()?.toDomain()
        assertEquals("one", updated?.repeatMode)
        assertFalse(updated?.isShuffle ?: true)
    }

    @Test
    fun `playback cache dao tracks cache presence updates position and clears`() = runBlocking {
        val dao = FakePlaybackCacheDao()
        assertNull(dao.observeCache("A").first())

        dao.saveCache(
            PlaybackCacheEntity(
                userId = "A",
                lastSongId = "song_99",
                lastPositionMs = 15_000L,
                queueJson = "[\"song_99\"]",
                updatedAt = 500L
            )
        )
        assertEquals("song_99", dao.observeCache("A").first()?.lastSongId)

        dao.updatePosition("A", positionMs = 42_000L, updatedAt = 900L)
        assertEquals(42_000L, dao.getCache("A")?.lastPositionMs)

        dao.clear("A")
        assertNull(dao.observeCache("A").first())
    }
}
