package ntu.ntth.grandsoniq.feature.offline.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import ntu.ntth.grandsoniq.core.audio.AudioQuality
import ntu.ntth.grandsoniq.core.audio.resolveAudioUrl
import ntu.ntth.grandsoniq.core.audio.resolveEffectiveQuality
import ntu.ntth.grandsoniq.core.auth.AccessControlManager
import ntu.ntth.grandsoniq.core.auth.AppPermission
import ntu.ntth.grandsoniq.core.auth.PermissionCheckResult
import ntu.ntth.grandsoniq.core.auth.PermissionDeniedException
import ntu.ntth.grandsoniq.core.database.UserPreferences
import ntu.ntth.grandsoniq.core.database.dao.DownloadedSongDao
import ntu.ntth.grandsoniq.core.database.entity.DownloadedSongEntity
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.network.NetworkMonitor
import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Quản lý hàng đợi tải nhạc offline và ràng buộc tùy chọn chỉ tải qua Wi-Fi.
 */
@Singleton
class DownloadManager @Inject constructor(
    private val downloadedSongDao: DownloadedSongDao,
    private val storageManager: StorageManager,
    private val userPreferences: UserPreferences,
    private val networkMonitor: NetworkMonitor,
    private val accessControlManager: AccessControlManager
) {
    private val _downloadingIds = MutableStateFlow<Set<String>>(emptySet())
    val downloadingIds: StateFlow<Set<String>> = _downloadingIds.asStateFlow()

    suspend fun downloadSong(song: Song): Result<DownloadedSongEntity> = withContext(Dispatchers.IO) {
        val permission = accessControlManager.check(AppPermission.DOWNLOAD_OFFLINE, emitDenialEvent = true)
        if (permission is PermissionCheckResult.Denied) {
            return@withContext Result.failure(PermissionDeniedException(permission))
        }
        if (song.id.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Thiếu mã bài hát"))
        }
        if (song.id in _downloadingIds.value) {
            return@withContext Result.failure(IllegalStateException("Bài hát đang được tải xuống"))
        }

        val net = networkMonitor.currentStatus()
        if (!net.isOnline) {
            return@withContext Result.failure(IllegalStateException("Không có kết nối mạng"))
        }
        val wifiOnly = userPreferences.wifiOnlyDownload.first()
        if (wifiOnly && !net.isWifi) {
            return@withContext Result.failure(
                IllegalStateException("Đang bật chế độ chỉ tải qua Wi-Fi")
            )
        }

        val preferredDownloadQuality = AudioQuality.fromKey(userPreferences.downloadAudioQualityKey.first())
        val qualityPermission = accessControlManager.checkAudioQuality(preferredDownloadQuality, emitDenialEvent = false)
        val requestedQuality = if (qualityPermission.isAllowed) preferredDownloadQuality else AudioQuality.NORMAL
        val quality = song.resolveEffectiveQuality(requestedQuality)
        val audioUrl = song.resolveAudioUrl(quality)
        if (audioUrl.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Bài hát chưa có link audio"))
        }

        _downloadingIds.update { it + song.id }
        try {
            val destAudio = storageManager.audioFileFor(song.id)
            downloadToFileAtomic(audioUrl, destAudio)

            var coverPath = ""
            if (song.coverUrl.isNotBlank()) {
                val destCover = storageManager.coverFileFor(song.id)
                val coverOk = runCatching { downloadToFileAtomic(song.coverUrl, destCover) }.isSuccess
                if (coverOk && destCover.exists()) {
                    coverPath = destCover.absolutePath
                }
            }

            val coverBytes = if (coverPath.isNotBlank()) File(coverPath).length() else 0L
            val entity = DownloadedSongEntity(
                songId = song.id,
                title = song.title,
                artistName = song.artistName,
                localAudioPath = destAudio.absolutePath,
                localCoverPath = coverPath,
                fileSizeBytes = destAudio.length() + coverBytes,
                downloadedAt = System.currentTimeMillis()
            )
            downloadedSongDao.upsert(entity)
            Result.success(entity)
        } catch (t: Throwable) {
            Result.failure(t)
        } finally {
            _downloadingIds.update { it - song.id }
        }
    }

    private fun downloadToFileAtomic(urlString: String, targetFile: File) {
        val tempFile = File(targetFile.parentFile, "${targetFile.name}.tmp")
        val conn = (URI.create(urlString).toURL().openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            instanceFollowRedirects = true
        }
        try {
            if (conn.responseCode !in 200..299) {
                error("HTTP ${conn.responseCode} khi tải file")
            }
            conn.inputStream.use { input ->
                tempFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            if (targetFile.exists()) targetFile.delete()
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }
        } catch (t: Throwable) {
            runCatching { tempFile.delete() }
            throw t
        } finally {
            conn.disconnect()
        }
    }
}
