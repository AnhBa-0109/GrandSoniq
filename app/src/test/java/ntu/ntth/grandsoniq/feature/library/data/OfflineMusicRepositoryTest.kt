package ntu.ntth.grandsoniq.feature.library.data

import kotlinx.coroutines.runBlocking
import ntu.ntth.grandsoniq.core.model.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class OfflineMusicRepositoryTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test
    fun freeDownloadsRequirePremiumBeforeNetworkAccess() = runBlocking {
        val directory = File(temporary.root, "offline")
        val repository = OfflineMusicRepository(directory, { false }) {
            error("Free users must not reach the network check")
        }

        assertEquals(DownloadResult.PremiumRequired, repository.toggle(listOf(Song(id = "song"))))
        assertFalse(directory.exists())
        assertEquals(emptySet<String>(), repository.downloadedSongIds.value)
    }

    @Test
    fun premiumWithNoWifiDoesNotCreateADownload() = runBlocking {
        val directory = File(temporary.root, "offline")
        val repository = OfflineMusicRepository(directory, { true }, { false })

        assertEquals(DownloadResult.WifiRequired, repository.toggle(listOf(Song(id = "song"))))
        assertFalse(directory.exists())
    }

    @Test
    fun invalidAudioDoesNotCreateAPlayableFile() = runBlocking {
        val repository = OfflineMusicRepository(temporary.root, { true }, { true })
        val song = Song(id = "song", audioUrl = "https://")

        assertEquals(DownloadResult.Failed, repository.toggle(listOf(song)))
        assertNull(repository.localPlaybackUrl(song.id))
        assertEquals(emptySet<String>(), repository.downloadedSongIds.value)
    }

    @Test
    fun completedFilesAreRestoredAndResolvedIndependentlyOfPremiumGate() = runBlocking {
        var premium = true
        val saved = File(temporary.root, "album%2Fsong.audio").apply { writeBytes(byteArrayOf(1)) }
        File(temporary.root, "unfinished.audio.part").writeBytes(byteArrayOf(2))
        val repository = OfflineMusicRepository(temporary.root, { premium }, { false })

        repository.refresh()
        assertEquals(setOf("album/song"), repository.downloadedSongIds.value)
        assertNotNull(repository.localPlaybackUrl("album/song"))

        premium = false
        assertNotNull(repository.localPlaybackUrl("album/song"))
        assertEquals(DownloadResult.Removed, repository.toggle(listOf(Song(id = "album/song"))))
        assertFalse(saved.exists())
        assertEquals(emptySet<String>(), repository.downloadedSongIds.value)
    }
}
