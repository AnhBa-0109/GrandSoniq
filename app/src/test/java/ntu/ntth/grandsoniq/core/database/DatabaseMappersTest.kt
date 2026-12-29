package ntu.ntth.grandsoniq.core.database

import ntu.ntth.grandsoniq.core.database.entity.PlaybackCacheEntity
import ntu.ntth.grandsoniq.core.database.entity.PlayerPreferencesEntity
import ntu.ntth.grandsoniq.core.database.mapper.toDomain
import ntu.ntth.grandsoniq.core.database.mapper.toEntity
import ntu.ntth.grandsoniq.core.database.entity.DownloadedSongEntity
import ntu.ntth.grandsoniq.core.model.LocalDeviceSong
import ntu.ntth.grandsoniq.core.model.PlaybackCache
import ntu.ntth.grandsoniq.core.model.PlayerPreferences
import org.junit.Assert.assertEquals
import org.junit.Test

class DatabaseMappersTest {

    @Test
    fun `DownloadedSong maps cleanly between domain and entity`() {
        val original = DownloadedSongEntity(version = "v1", keyId = "key", audioBytes = 10,
            songId = "song_gio_thi",
            title = "Giờ Thì",
            artistName = "buitruonglinh",
            localAudioPath = "/data/offline/song_gio_thi.mp3",
            localCoverPath = "/data/offline/song_gio_thi.jpg",
            fileSizeBytes = 5_242_880L,
            downloadedAt = 1_700_000_000_000L
        )

        val mapped = original.toDomain("gs-offline://token/song")
        assertEquals("gs-offline://token/song", mapped.localAudioPath)
        assertEquals(original.songId, mapped.songId)
    }

    @Test
    fun `LocalDeviceSong maps cleanly between domain and entity`() {
        val original = LocalDeviceSong(
            localId = "1024",
            title = "Track Máy",
            artistName = "Nghệ sĩ",
            filePath = "content://media/external/audio/media/1024",
            durationMs = 195_000L
        )

        val entity = original.toEntity(scannedAt = 9_000L)
        assertEquals(9_000L, entity.scannedAt)
        assertEquals(original, entity.toDomain())
    }

    @Test
    fun `single-row entities always lock primary key to zero`() {
        val cacheEntity = PlaybackCache(
            lastSongId = "s1",
            lastPositionMs = 45_000L,
            queueJson = "[\"s1\"]"
        ).toEntity(updatedAt = 1_000L)
        val prefsEntity = PlayerPreferences(
            eqPreset = "Bass Boost",
            repeatMode = "all",
            isShuffle = true
        ).toEntity()

        assertEquals(PlaybackCacheEntity.SINGLETON_ROW_ID, cacheEntity.id)
        assertEquals(PlayerPreferencesEntity.SINGLETON_ROW_ID, prefsEntity.id)
        assertEquals("s1", cacheEntity.toDomain().lastSongId)
        assertEquals("Bass Boost", prefsEntity.toDomain().eqPreset)
    }
}
