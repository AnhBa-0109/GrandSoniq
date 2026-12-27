package ntu.ntth.grandsoniq.feature.offline.data

import kotlinx.coroutines.runBlocking
import ntu.ntth.grandsoniq.core.model.DownloadedSong
import ntu.ntth.grandsoniq.feature.offline.viewmodel.toOfflinePlayableSong
import ntu.ntth.grandsoniq.feature.offline.viewmodel.toOfflinePlayableUri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class StorageManagerTest {

    @Test
    fun `formatSize formats bytes KB MB GB consistently`() {
        assertEquals("0 MB", StorageManager.formatSize(0L))
        assertEquals("0 MB", StorageManager.formatSize(-12L))
        assertEquals("1 KB", StorageManager.formatSize(512L))
        assertEquals("2 KB", StorageManager.formatSize(2_048L))
        assertEquals("0.5 MB", StorageManager.formatSize(512L * 1024L))
        assertEquals("3.0 MB", StorageManager.formatSize(3L * 1024L * 1024L))
        assertEquals("2.0 GB", StorageManager.formatSize(2L * 1024L * 1024L * 1024L))
    }

    @Test
    fun `storage manager sanitizes file names computes bytes and clears files`() = runBlocking {
        val tempRoot = Files.createTempDirectory("grandsoniq-storage-test-").toFile()
        try {
            val manager = StorageManager(tempRoot)
            val audio = manager.audioFileFor("song/1:a?b")
            val cover = manager.coverFileFor("song/1:a?b")

            assertFalse(audio.name.contains("/"))
            assertFalse(audio.name.contains(":"))
            assertEquals("offline_music", audio.parentFile?.name)
            assertEquals("offline_covers", cover.parentFile?.name)

            audio.writeBytes(ByteArray(120))
            cover.writeBytes(ByteArray(30))
            assertEquals(150L, manager.computeUsedBytes())

            manager.deleteSongFiles(audio.absolutePath, cover.absolutePath)
            assertFalse(audio.exists())
            assertFalse(cover.exists())
            assertEquals(0L, manager.computeUsedBytes())

            manager.audioFileFor("s2").writeBytes(ByteArray(40))
            manager.coverFileFor("s2").writeBytes(ByteArray(10))
            assertEquals(50L, manager.computeUsedBytes())

            manager.deleteSongFiles(manager.audioFileFor("s2").path, manager.coverFileFor("s2").path)
            assertEquals(0L, manager.computeUsedBytes())
            assertTrue(manager.totalDeviceBytes() > 0L)
            assertTrue(manager.availableDeviceBytes() >= 0L)
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun `downloaded song maps local path and preserves existing URI schemes`() {
        val sampleFile = File("/tmp/grandsoniq/song_1.mp3")
        val convertedUri = toOfflinePlayableUri(sampleFile.absolutePath)
        assertTrue(convertedUri.startsWith("file:/"))
        assertEquals("", toOfflinePlayableUri("   "))
        assertEquals("content://media/external/audio/10", toOfflinePlayableUri("content://media/external/audio/10"))

        val song = DownloadedSong(
            songId = "s1",
            title = "Offline Song",
            artistName = "Artist",
            localAudioPath = sampleFile.absolutePath,
            localCoverPath = "https://cdn.example/cover.jpg",
            fileSizeBytes = 1024L,
            downloadedAt = 1L
        ).toOfflinePlayableSong()

        assertEquals(convertedUri, song.audioUrl)
        assertEquals(convertedUri, song.audioUrls.normal)
        assertEquals(convertedUri, song.audioUrls.high)
        assertEquals(convertedUri, song.audioUrls.lossless)
        assertEquals("https://cdn.example/cover.jpg", song.coverUrl)
    }
}
