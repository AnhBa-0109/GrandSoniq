package ntu.ntth.grandsoniq.feature.discover.data

import android.content.Context
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onStart
import ntu.ntth.grandsoniq.core.auth.AccountSessions
import ntu.ntth.grandsoniq.core.auth.AccountSession
import com.google.firebase.firestore.FirebaseFirestore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.database.dao.RecognitionHistoryDao
import ntu.ntth.grandsoniq.core.database.mapper.toDomain
import ntu.ntth.grandsoniq.core.database.mapper.toEntity
import ntu.ntth.grandsoniq.core.locale.AppLocaleManager
import ntu.ntth.grandsoniq.core.model.Playlist
import ntu.ntth.grandsoniq.core.model.RecognitionRecord
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.network.CatalogHydrator
import ntu.ntth.grandsoniq.core.network.FirestoreSchema.Collections
import ntu.ntth.grandsoniq.core.network.NetworkMonitor
import ntu.ntth.grandsoniq.core.network.toSongSafe
import ntu.ntth.grandsoniq.feature.player.data.PlayerRepository
import ntu.ntth.grandsoniq.integration.widget.RecognizeAppWidget
import ntu.ntth.grandsoniq.integration.widget.WidgetPlaybackCache
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Kết quả thao tác nhận diện bài hát từ micro hoặc lời bài hát.
 */
sealed interface RecognitionOutcome {
    data class Matched(
        val record: RecognitionRecord,
        val song: Song?
    ) : RecognitionOutcome

    data class LowAudio(val message: String) : RecognitionOutcome
    data class NoMatch(val message: String) : RecognitionOutcome
    data class Error(val message: String) : RecognitionOutcome
}

/**
 * Repository điều phối nhận diện bài hát, lưu lịch sử Room, đồng bộ widget và thêm vào playlist.
 */
@Singleton
class RecognitionRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val firestore: FirebaseFirestore,
    private val catalogHydrator: CatalogHydrator,
    private val catalogCacheStore: CatalogCacheStore,
    val sessions: AccountSessions,
    private val historyDao: RecognitionHistoryDao,
    private val playerRepository: PlayerRepository,
    private val widgetPlaybackCache: WidgetPlaybackCache,
    private val recognizer: AudioSongRecognizer,
    private val networkMonitor: NetworkMonitor,
    private val appLocaleManager: AppLocaleManager
) {
    val liveAmplitude: StateFlow<Float> = recognizer.amplitude

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun observeHistory(limit: Int = 50): Flow<List<RecognitionRecord>> =
        sessions.changes.flatMapLatest { session ->
            val uid = session.uid ?: return@flatMapLatest flowOf(emptyList())
            historyDao.observeRecent(uid, limit).map { rows ->
                if (sessions.active(session)) rows.map { it.toDomain() } else emptyList()
            }.onStart { emit(emptyList()) }
        }

    fun cancelCapture() = recognizer.cancel()

    fun stopListeningEarly() = recognizer.requestStopEarly()

    suspend fun recognizeFromMicrophone(durationMs: Long = 5_000L): RecognitionOutcome {
        val session = sessions.changes.value
        sessions.requireUid(session)
        if (recognizer.configuredAuddToken().isBlank()) {
            return RecognitionOutcome.Error(appLocaleManager.getString(R.string.music_unavailable))
        }
        if (!networkMonitor.currentStatus().isOnline) {
            return RecognitionOutcome.Error(appLocaleManager.getString(R.string.error_network_offline))
        }
        val clipResult = recognizer.captureMicrophoneClip(durationMs)
        val clip = clipResult.getOrElse { error ->
            return RecognitionOutcome.Error(
                error.message ?: appLocaleManager.getString(R.string.rec_mic_record_err)
            )
        }
        if (!clip.isAudible) {
            return RecognitionOutcome.LowAudio(appLocaleManager.getString(R.string.rec_low_audio))
        }

        val auddMatch = try {
            recognizer.recognizeWithAuddIfConfigured(clip)
        } catch (cancel: kotlinx.coroutines.CancellationException) {
            throw cancel
        } catch (_: Exception) {
            return RecognitionOutcome.Error(appLocaleManager.getString(R.string.music_unavailable))
        }
        if (auddMatch != null) {
            val catalog = loadCatalogPool()
            val catalogSong = RecognitionMatcher.matchAuddToCatalog(auddMatch, catalog)
            val fallbackArtist = appLocaleManager.getString(R.string.common_artist)
            val record = persistMatch(session,
                RecognitionRecord(
                    songId = catalogSong?.id.orEmpty(),
                    title = catalogSong?.title ?: auddMatch.title,
                    artistName = catalogSong?.artistName ?: auddMatch.artist.ifBlank { fallbackArtist },
                    coverUrl = catalogSong?.coverUrl?.ifBlank { auddMatch.coverUrl } ?: auddMatch.coverUrl,
                    audioUrl = catalogSong?.audioUrl?.ifBlank { auddMatch.previewUrl } ?: auddMatch.previewUrl,
                    matchSource = if (catalogSong != null) "audd_catalog" else "audd",
                    confidence = 0.96f
                )
            )
            return RecognitionOutcome.Matched(
                record = record,
                song = catalogSong ?: buildFallbackPlayableSong(record)
            )
        }

        return RecognitionOutcome.NoMatch(appLocaleManager.getString(R.string.rec_no_match_mic))
    }

    suspend fun resolveSong(record: RecognitionRecord): Song? {
        if (record.songId.isNotBlank()) {
            val cachedMatch = loadCatalogPool().firstOrNull { it.id == record.songId }
            if (cachedMatch != null) return cachedMatch
            val remote = playerRepository.getSongById(record.songId).getOrNull()
            if (remote != null) return remote
        }
        return buildFallbackPlayableSong(record)
    }

    suspend fun loadEditablePlaylists(): Result<List<Playlist>> =
        playerRepository.loadEditablePlaylists()

    suspend fun addRecordToPlaylist(record: RecognitionRecord, playlistId: String): Result<Boolean> {
        val resolved = resolveSong(record)
        val songId = resolved?.id?.takeIf { it.isNotBlank() && !it.startsWith("recognized_") }
            ?: return Result.failure(
                IllegalStateException(appLocaleManager.getString(R.string.rec_not_in_catalog))
            )
        return playerRepository.addSongToPlaylist(playlistId = playlistId, songId = songId)
    }

    suspend fun deleteHistoryItem(id: Long) = withContext(Dispatchers.IO) {
        historyDao.deleteById(sessions.requireUid(sessions.changes.value), id)
    }

    suspend fun clearHistory() = withContext(Dispatchers.IO) {
        historyDao.clearAll(sessions.requireUid(sessions.changes.value))
    }

    private suspend fun persistMatch(session: AccountSession, record: RecognitionRecord): RecognitionRecord =
        withContext(Dispatchers.IO) {
            val insertedId = historyDao.insert(record.toEntity().copy(userId = sessions.requireUid(session)))
            sessions.requireUid(session)
            val saved = record.copy(id = insertedId)
            widgetPlaybackCache.saveLastRecognition(
                owner = sessions.requireUid(session),
                title = saved.title,
                artistName = saved.artistName,
                coverUrl = saved.coverUrl,
                songId = saved.songId,
                recognizedAt = saved.recognizedAt
            )
            RecognizeAppWidget.updateAllWidgets(context)
            saved
        }

    @Volatile private var recentPool: Pair<Long, List<Song>>? = null

    private suspend fun loadCatalogPool(): List<Song> = withContext(Dispatchers.IO) {
        val homeSongs = runCatching {
            catalogCacheStore.readSongs(CatalogCacheStore.KEY_HOME_SONGS)
        }.getOrDefault(emptyList())
        val chartSongs = runCatching {
            catalogCacheStore.readSongs(CatalogCacheStore.KEY_DISCOVER_CHART)
        }.getOrDefault(emptyList())
        val releaseSongs = runCatching {
            catalogCacheStore.readSongs(CatalogCacheStore.KEY_DISCOVER_RELEASES)
        }.getOrDefault(emptyList())

        val localPool = (homeSongs + chartSongs + releaseSongs)
            .filter { it.id.isNotBlank() && it.title.isNotBlank() }
            .distinctBy { it.id }
        val isHomeFresh = runCatching {
            catalogCacheStore.isFresh(CatalogCacheStore.KEY_HOME_SONGS, RECOGNITION_POOL_TTL_MS)
        }.getOrDefault(false)

        val now = android.os.SystemClock.elapsedRealtime()
        val reusable = recentPool?.takeIf { now - it.first in 0 until 300_000L }?.second
        val remoteSongs = if (reusable != null) reusable else if (localPool.size >= 15 && isHomeFresh) {
            emptyList()
        } else if (networkMonitor.currentStatus().isOnline) {
            runCatching {
                val raw = firestore.collection(Collections.SONGS)
                    .whereEqualTo("moderation_status", "approved")
                    .limit(40)
                    .get()
                    .await()
                    .documents
                    .mapNotNull { it.toSongSafe() }
                catalogHydrator.hydrateSongs(raw, includeUnapproved = false).also {
                    recentPool = now to it
                }
            }.getOrDefault(emptyList())
        } else {
            emptyList()
        }

        (remoteSongs + localPool)
            .filter { it.id.isNotBlank() && it.title.isNotBlank() }
            .distinctBy { it.id }
    }

    private companion object {
        const val RECOGNITION_POOL_TTL_MS = 30L * 60_000L
    }

    private fun buildFallbackPlayableSong(record: RecognitionRecord): Song? {
        if (record.audioUrl.isBlank()) return null
        return Song(
            id = record.songId.ifBlank { "recognized_${record.title.hashCode()}" },
            title = record.title,
            artistName = record.artistName,
            coverUrl = record.coverUrl,
            audioUrl = record.audioUrl
        )
    }
}
