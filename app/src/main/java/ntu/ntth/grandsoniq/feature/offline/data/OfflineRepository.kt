package ntu.ntth.grandsoniq.feature.offline.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import ntu.ntth.grandsoniq.core.database.dao.DownloadedSongDao
import ntu.ntth.grandsoniq.core.database.entity.DownloadedSongEntity
import ntu.ntth.grandsoniq.core.database.mapper.toDomain
import ntu.ntth.grandsoniq.core.model.DownloadedSong
import ntu.ntth.grandsoniq.core.model.Song
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Repository quản lý danh sách nhạc offline (`downloaded_songs`) và trạng thái tải.
 */
interface OfflineRepository {
    val downloadingSongIds: StateFlow<Set<String>>
    fun observeDownloadedSongs(): Flow<List<DownloadedSong>>
    fun observeDownloadedSongIds(): Flow<Set<String>>
    fun observeTotalSizeBytes(): Flow<Long>
    suspend fun downloadSong(song: Song): Result<DownloadedSong>
    suspend fun deleteDownloadedSong(songId: String)
    suspend fun clearAllDownloads()
    suspend fun getLocalAudioPathIfDownloaded(songId: String): String?
}

@Singleton
class OfflineRepositoryImpl internal constructor(
    private val downloadedSongDao: DownloadedSongDao,
    private val storageManager: StorageManager,
    override val downloadingSongIds: StateFlow<Set<String>>,
    private val downloadAction: suspend (Song) -> Result<DownloadedSongEntity>
) : OfflineRepository {

    @Inject
    constructor(
        downloadedSongDao: DownloadedSongDao,
        downloadManager: DownloadManager,
        storageManager: StorageManager
    ) : this(
        downloadedSongDao = downloadedSongDao,
        storageManager = storageManager,
        downloadingSongIds = downloadManager.downloadingIds,
        downloadAction = downloadManager::downloadSong
    )

    override fun observeDownloadedSongs(): Flow<List<DownloadedSong>> =
        downloadedSongDao.observeAll().map { list -> list.map { it.toDomain() } }

    override fun observeDownloadedSongIds(): Flow<Set<String>> =
        downloadedSongDao.observeDownloadedSongIds().map { it.toSet() }

    override fun observeTotalSizeBytes(): Flow<Long> =
        downloadedSongDao.observeTotalSizeBytes()

    override suspend fun downloadSong(song: Song): Result<DownloadedSong> =
        downloadAction(song).map { it.toDomain() }

    override suspend fun deleteDownloadedSong(songId: String) {
        withContext(Dispatchers.IO) {
            val existing = downloadedSongDao.getById(songId)
            if (existing != null) {
                storageManager.deleteSongFiles(existing.localAudioPath, existing.localCoverPath)
            }
            downloadedSongDao.deleteById(songId)
        }
    }

    override suspend fun clearAllDownloads() {
        withContext(Dispatchers.IO) {
            storageManager.clearAllOfflineFiles()
            downloadedSongDao.deleteAll()
        }
    }

    override suspend fun getLocalAudioPathIfDownloaded(songId: String): String? =
        withContext(Dispatchers.IO) {
            val existing = downloadedSongDao.getById(songId) ?: return@withContext null
            val file = File(existing.localAudioPath)
            if (file.exists() && file.length() > 0L) existing.localAudioPath else null
        }
}
