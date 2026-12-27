package ntu.ntth.grandsoniq.feature.offline.data

import kotlinx.coroutines.flow.*
import kotlinx.coroutines.runBlocking
import ntu.ntth.grandsoniq.core.model.DownloadedSong
import ntu.ntth.grandsoniq.core.model.Song
import org.junit.Assert.*
import org.junit.Test

class OfflineRepositoryTest {
    private class Batch : OfflineRepository {
        val saved = mutableSetOf<String>()
        var session = 1
        var switchAfterFirst = false
        override val downloadingSongIds = MutableStateFlow(emptySet<String>())
        override fun observeDownloadedSongs() = flowOf(emptyList<DownloadedSong>())
        override fun observeDownloadedSongIds() = flowOf(saved.toSet())
        override fun observeTotalSizeBytes() = flowOf(0L)
        override suspend fun getLocalAudioPathIfDownloaded(songId: String) = songId.takeIf { it in saved }
        override fun batchGuard(): () -> Unit {
            val before = session
            return { check(before == session) }
        }
        override suspend fun downloadSong(song: Song): Result<DownloadedSong> {
            saved.add(song.id)
            if (switchAfterFirst) session++
            return Result.success(DownloadedSong(songId = song.id))
        }
        override suspend fun deleteDownloadedSong(songId: String) = if (saved.remove(songId)) 1L else 0L
        override suspend fun clearAllDownloads() = saved.size.toLong().also { saved.clear() }
    }

    private val songs = listOf(Song(id = "X"), Song(id = "Y"), Song(id = "X"))

    @Test fun toggleOnlyDownloadsMissingAndRemovesWhenComplete() = runBlocking {
        val repo = Batch()
        repo.saved.add("X")
        assertEquals(BatchDownloadOutcome.Completed(1, 0, null), repo.toggleDownloads(songs))
        assertEquals(BatchDownloadOutcome.Removed, repo.toggleDownloads(songs))
        assertTrue(repo.saved.isEmpty())
    }

    @Test fun accountSwitchStopsBatch() = runBlocking {
        val repo = Batch()
        repo.switchAfterFirst = true
        assertTrue(runCatching { repo.toggleDownloads(songs) }.isFailure)
        assertEquals(setOf("X"), repo.saved)
    }
}
