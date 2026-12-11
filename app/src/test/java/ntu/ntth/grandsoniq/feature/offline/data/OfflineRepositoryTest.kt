package ntu.ntth.grandsoniq.feature.offline.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import ntu.ntth.grandsoniq.core.database.FakeDownloadedSongDao
import ntu.ntth.grandsoniq.core.database.entity.DownloadedSongEntity
import ntu.ntth.grandsoniq.core.model.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class OfflineRepositoryTest {

    @Test
    fun `deleteDownloadedSong removes both disk files and DAO record`() = runBlocking {
        val tempRoot = Files.createTempDirectory("grandsoniq-offline-test-").toFile()
        try {
            val dao = FakeDownloadedSongDao()
            val storage = StorageManager(tempRoot)
            val downloadingIds = MutableStateFlow<Set<String>>(emptySet())
            val repo = OfflineRepositoryImpl(
                downloadedSongDao = dao,
                storageManager = storage,
                downloadingSongIds = downloadingIds,
                downloadAction = { song ->
                    val audio = storage.audioFileFor(song.id).apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }
                    val cover = storage.coverFileFor(song.id).apply { writeBytes(byteArrayOf(5, 6)) }
                    val entity = DownloadedSongEntity(
                        songId = song.id,
                        title = song.title,
                        artistName = song.artistName,
                        localAudioPath = audio.absolutePath,
                        localCoverPath = cover.absolutePath,
                        fileSizeBytes = audio.length() + cover.length(),
                        downloadedAt = 1_000L
                    )
                    dao.upsert(entity)
                    Result.success(entity)
                }
            )

            val song = Song(id = "song_test", title = "Bài Test", artistName = "Ca sĩ")
            val downloaded = repo.downloadSong(song).getOrThrow()

            assertEquals(6L, repo.observeTotalSizeBytes().first())
            assertEquals(setOf("song_test"), repo.observeDownloadedSongIds().first())
            assertEquals(downloaded.localAudioPath, repo.getLocalAudioPathIfDownloaded("song_test"))
            assertTrue(storage.audioFileFor("song_test").exists())
            assertTrue(storage.coverFileFor("song_test").exists())

            repo.deleteDownloadedSong("song_test")

            assertEquals(0L, repo.observeTotalSizeBytes().first())
            assertNull(repo.getLocalAudioPathIfDownloaded("song_test"))
            assertFalse(storage.audioFileFor("song_test").exists())
            assertFalse(storage.coverFileFor("song_test").exists())
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun `clearAllDownloads wipes all files and rows`() = runBlocking {
        val tempRoot = Files.createTempDirectory("grandsoniq-offline-clear-").toFile()
        try {
            val dao = FakeDownloadedSongDao()
            val storage = StorageManager(tempRoot)
            val audio = storage.audioFileFor("s1").apply { writeBytes(byteArrayOf(9, 8, 7)) }
            dao.upsert(DownloadedSongEntity("s1", "S1", "A1", audio.absolutePath, "", 3L, 10L))

            val repo = OfflineRepositoryImpl(
                downloadedSongDao = dao,
                storageManager = storage,
                downloadingSongIds = MutableStateFlow(emptySet()),
                downloadAction = { error("unused") }
            )

            assertEquals(3L, storage.computeUsedBytes())
            repo.clearAllDownloads()

            assertEquals(0L, storage.computeUsedBytes())
            assertEquals(emptyList<DownloadedSongEntity>(), dao.getAll())
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun `toggleDownloads downloads missing batch items and removes when all downloaded`() = runBlocking {
        val tempRoot = Files.createTempDirectory("grandsoniq-offline-batch-").toFile()
        try {
            val dao = FakeDownloadedSongDao()
            val storage = StorageManager(tempRoot)
            val repo = OfflineRepositoryImpl(
                downloadedSongDao = dao,
                storageManager = storage,
                downloadingSongIds = MutableStateFlow(emptySet()),
                downloadAction = { song ->
                    val audio = storage.audioFileFor(song.id).apply { writeBytes(byteArrayOf(1, 2, 3)) }
                    val entity = DownloadedSongEntity(
                        songId = song.id,
                        title = song.title,
                        artistName = song.artistName,
                        localAudioPath = audio.absolutePath,
                        localCoverPath = "",
                        fileSizeBytes = audio.length(),
                        downloadedAt = 2_000L
                    )
                    dao.upsert(entity)
                    Result.success(entity)
                }
            )
            val songs = listOf(Song(id = "s1", title = "One"), Song(id = "s2", title = "Two"))

            val downloaded = repo.toggleDownloads(songs)
            assertEquals(BatchDownloadOutcome.Completed(downloadedCount = 2, failedCount = 0), downloaded)
            assertEquals(setOf("s1", "s2"), repo.observeDownloadedSongIds().first())

            val removed = repo.toggleDownloads(songs)
            assertEquals(BatchDownloadOutcome.Removed, removed)
            assertEquals(emptySet<String>(), repo.observeDownloadedSongIds().first())
        } finally {
            tempRoot.deleteRecursively()
        }
    }
}
