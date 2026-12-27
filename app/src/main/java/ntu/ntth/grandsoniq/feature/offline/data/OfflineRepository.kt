package ntu.ntth.grandsoniq.feature.offline.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.onStart
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.auth.PermissionDenialReason
import ntu.ntth.grandsoniq.core.auth.PermissionDeniedException
import ntu.ntth.grandsoniq.core.locale.AppLocaleManager
import ntu.ntth.grandsoniq.core.database.mapper.toDomain
import ntu.ntth.grandsoniq.core.model.DownloadedSong
import ntu.ntth.grandsoniq.core.model.Song
import javax.inject.Inject
import javax.inject.Singleton

sealed interface BatchDownloadOutcome {
    data object Removed : BatchDownloadOutcome
    data class PremiumRequired(val message: String) : BatchDownloadOutcome
    data class Denied(val message: String) : BatchDownloadOutcome
    data class Completed(
        val downloadedCount: Int,
        val failedCount: Int,
        val lastError: String? = null
    ) : BatchDownloadOutcome

    fun feedbackMessage(localeManager: AppLocaleManager): String? = when (this) {
        Removed -> localeManager.getString(R.string.download_removed_msg)
        is PremiumRequired -> null
        is Denied -> message
        is Completed -> when {
            downloadedCount > 0 && failedCount == 0 ->
                if (downloadedCount == 1) localeManager.getString(R.string.download_saved_one_msg)
                else localeManager.getString(R.string.download_saved_many_msg, downloadedCount)
            downloadedCount > 0 && failedCount > 0 ->
                localeManager.getString(R.string.download_partial_msg, downloadedCount, failedCount)
            downloadedCount == 0 && failedCount == 0 ->
                lastError ?: localeManager.getString(R.string.download_no_valid_songs)
            else -> lastError ?: localeManager.getString(R.string.download_failed_msg)
        }
    }

    fun feedbackMessage(): String? = when (this) {
        Removed -> "Đã xóa bản tải xuống"
        is PremiumRequired -> null
        is Denied -> message
        is Completed -> when {
            downloadedCount > 0 && failedCount == 0 ->
                if (downloadedCount == 1) "Đã lưu nghe ngoại tuyến"
                else "Đã tải $downloadedCount bài hát để nghe ngoại tuyến"
            downloadedCount > 0 && failedCount > 0 ->
                "Đã tải $downloadedCount bài hát ($failedCount bài lỗi)"
            else -> lastError ?: "Không thể tải nhạc"
        }
    }
}

/**
 * Repository quản lý danh sách nhạc offline (`downloaded_songs`) và trạng thái tải.
 */
interface OfflineRepository {
    val downloadingSongIds: StateFlow<Set<String>>
    fun observeDownloadedSongs(): Flow<List<DownloadedSong>>
    suspend fun currentDownloads(): List<DownloadedSong> = observeDownloadedSongs().first()
    fun observeDownloadedSongIds(): Flow<Set<String>>
    fun observeTotalSizeBytes(): Flow<Long>
    suspend fun downloadSong(song: Song): Result<DownloadedSong>
    suspend fun deleteDownloadedSong(songId: String): Long
    suspend fun clearAllDownloads(): Long
    suspend fun getLocalAudioPathIfDownloaded(songId: String): String?

    fun batchGuard(): () -> Unit = {}

    suspend fun toggleDownloads(songs: List<Song>): BatchDownloadOutcome {
        val checkSession = batchGuard()
        val uniqueSongs = songs.filter { it.id.isNotBlank() }.distinctBy { it.id }
        if (uniqueSongs.isEmpty()) return BatchDownloadOutcome.Completed(0, 0, null)

        val missing = uniqueSongs.filter { getLocalAudioPathIfDownloaded(it.id) == null }
        if (missing.isEmpty()) {
            uniqueSongs.forEach { checkSession(); deleteDownloadedSong(it.id) }
            return BatchDownloadOutcome.Removed
        }

        var downloadedCount = 0
        var failedCount = 0
        var lastError: String? = null
        for (song in missing) {
            checkSession()
            val res = downloadSong(song)
            if (res.isSuccess) {
                downloadedCount++
            } else {
                val err = res.exceptionOrNull()
                if (err is PermissionDeniedException) {
                    val reason = err.denial.reason
                    if (reason == PermissionDenialReason.PREMIUM_REQUIRED ||
                        reason == PermissionDenialReason.PREMIUM_EXPIRED
                    ) {
                        return BatchDownloadOutcome.PremiumRequired(err.denial.message)
                    }
                    return BatchDownloadOutcome.Denied(err.denial.message)
                }
                failedCount++
                lastError = err?.localizedMessage ?: err?.message
            }
        }
        return BatchDownloadOutcome.Completed(downloadedCount, failedCount, lastError)
    }
}

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@Singleton
class OfflineRepositoryImpl @Inject constructor(
    private val store: OfflineStore,
    private val manager: DownloadManager
) : OfflineRepository {
    private val sessions = store.sessions
    override val downloadingSongIds = manager.downloadingIds

    override fun batchGuard(): () -> Unit {
        val session = sessions.changes.value
        return { sessions.requireUid(session) }
    }

    override fun observeDownloadedSongs(): Flow<List<DownloadedSong>> =
        sessions.changes.flatMapLatest { session ->
            downloads(session).onStart { emit(emptyList()) }
        }

    override suspend fun currentDownloads() = downloads(sessions.changes.value).first()

    private fun downloads(session: ntu.ntth.grandsoniq.core.auth.AccountSession): Flow<List<DownloadedSong>> {
        val uid = session.uid ?: return flowOf(emptyList())
        return store.dao.observeAll(uid).map { rows ->
            val keys = rows.map { it.keyId }.distinct().associateWith {
                runCatching { store.keys.available(it) }.getOrDefault(false)
            }
            if (!sessions.active(session)) emptyList()
            else rows.filter { store.playable(it) && keys[it.keyId] == true }
                .map { it.toDomain(store.uri(session, it.songId)) }
        }.flowOn(Dispatchers.IO)
    }

    override fun observeDownloadedSongIds(): Flow<Set<String>> =
        observeDownloadedSongs().map { songs -> songs.mapTo(mutableSetOf()) { it.songId } }

    override fun observeTotalSizeBytes(): Flow<Long> =
        observeDownloadedSongs().map { songs -> songs.sumOf { it.fileSizeBytes } }

    override suspend fun downloadSong(song: Song): Result<DownloadedSong> {
        val session = sessions.changes.value
        val result = manager.downloadSong(song, session)
        sessions.requireUid(session)
        return result.map { it.toDomain(store.uri(session, it.songId)) }
    }

    override suspend fun deleteDownloadedSong(songId: String) =
        store.remove(sessions.changes.value, songId)

    override suspend fun clearAllDownloads(): Long {
        val session = sessions.changes.value
        return store.dao.ids(sessions.requireUid(session)).sumOf { store.remove(session, it) }
    }

    override suspend fun getLocalAudioPathIfDownloaded(songId: String): String? {
        val session = sessions.changes.value
        val row = store.dao.owned(session.uid ?: return null, songId) ?: return null
        return if (sessions.active(session) && store.playable(row)) store.uri(session, songId) else null
    }
}
