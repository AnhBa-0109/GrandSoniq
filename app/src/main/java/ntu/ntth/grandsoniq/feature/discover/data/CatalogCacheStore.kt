package ntu.ntth.grandsoniq.feature.discover.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ntu.ntth.grandsoniq.core.database.dao.CachedFeedDao
import ntu.ntth.grandsoniq.core.database.entity.CachedFeedEntity
import ntu.ntth.grandsoniq.core.database.mapper.CatalogCacheCodec
import ntu.ntth.grandsoniq.core.model.Album
import ntu.ntth.grandsoniq.core.model.Artist
import ntu.ntth.grandsoniq.core.model.Playlist
import ntu.ntth.grandsoniq.core.model.Song
import javax.inject.Inject
import javax.inject.Singleton

internal data class HomeCatalogSnapshot(
    val songs: List<Song> = emptyList(),
    val albums: List<Album> = emptyList(),
    val artists: List<Artist> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val playlistSongs: List<Song> = emptyList()
) {
    val isEmpty: Boolean
        get() = songs.isEmpty() && albums.isEmpty() && artists.isEmpty() && playlists.isEmpty()
}

internal data class HomeTasteMemory(
    val recentRecommendedIds: Set<String> = emptySet(),
    val skippedSongIds: Set<String> = emptySet()
)

internal data class SearchCatalogSnapshot(
    val songs: List<Song> = emptyList(),
    val artists: List<Artist> = emptyList(),
    val albums: List<Album> = emptyList(),
    val playlists: List<Playlist> = emptyList()
) {
    val isEmpty: Boolean
        get() = songs.isEmpty() && artists.isEmpty() && albums.isEmpty() && playlists.isEmpty()
}

/**
 * Kho lưu cache cục bộ (Room `cached_feed`) cho dữ liệu Trang chủ và Khám phá.
 * Giúp ứng dụng hiển thị nội dung gần nhất thay vì màn hình trống khi mở app lúc mất mạng.
 */
@Singleton
class CatalogCacheStore @Inject constructor(
    private val cachedFeedDao: CachedFeedDao
) {
    suspend fun readTimestamp(sectionKey: String): Long? = withContext(Dispatchers.IO) {
        cachedFeedDao.getByKey(sectionKey)?.updatedAt
    }

    suspend fun isFresh(
        sectionKey: String,
        maxAgeMs: Long,
        now: Long = System.currentTimeMillis()
    ): Boolean = withContext(Dispatchers.IO) {
        val updatedAt = cachedFeedDao.getByKey(sectionKey)?.updatedAt ?: return@withContext false
        if (updatedAt <= 0L) return@withContext false
        (now - updatedAt) <= maxAgeMs
    }

    internal suspend fun readHomeSnapshot(): HomeCatalogSnapshot? = withContext(Dispatchers.IO) {
        val songs = readSongs(KEY_HOME_SONGS)
        val albums = readList(KEY_HOME_ALBUMS, CatalogCacheCodec::decodeAlbums)
        val artists = readList(KEY_HOME_ARTISTS, CatalogCacheCodec::decodeArtists)
        val playlists = readList(KEY_HOME_PLAYLISTS, CatalogCacheCodec::decodePlaylists)
        val playlistSongs = readSongs(KEY_HOME_PLAYLIST_SONGS)
        val snapshot = HomeCatalogSnapshot(
            songs = songs,
            albums = albums,
            artists = artists,
            playlists = playlists,
            playlistSongs = playlistSongs
        )
        snapshot.takeUnless { it.isEmpty }
    }

    internal suspend fun saveHomeSnapshot(
        snapshot: HomeCatalogSnapshot,
        now: Long = System.currentTimeMillis()
    ) = withContext(Dispatchers.IO) {
        saveSongs(KEY_HOME_SONGS, snapshot.songs, now)
        upsertPayload(KEY_HOME_ALBUMS, CatalogCacheCodec.encodeAlbums(snapshot.albums), now)
        upsertPayload(KEY_HOME_ARTISTS, CatalogCacheCodec.encodeArtists(snapshot.artists), now)
        upsertPayload(KEY_HOME_PLAYLISTS, CatalogCacheCodec.encodePlaylists(snapshot.playlists), now)
        saveSongs(KEY_HOME_PLAYLIST_SONGS, snapshot.playlistSongs, now)
    }

    internal suspend fun readHomeTasteMemory(uid: String): HomeTasteMemory = withContext(Dispatchers.IO) {
        val cleanUid = uid.trim()
        if (cleanUid.isBlank()) return@withContext HomeTasteMemory()
        val payload = cachedFeedDao.getByKey(homeTasteMemoryKey(cleanUid))?.payloadJson ?: return@withContext HomeTasteMemory()
        val (rec, skipped) = runCatching { CatalogCacheCodec.decodeHomeTasteMemory(payload) }
            .getOrDefault(emptySet<String>() to emptySet())
        HomeTasteMemory(recentRecommendedIds = rec, skippedSongIds = skipped)
    }

    internal suspend fun saveHomeTasteMemory(
        uid: String,
        memory: HomeTasteMemory,
        now: Long = System.currentTimeMillis()
    ) = withContext(Dispatchers.IO) {
        val cleanUid = uid.trim()
        if (cleanUid.isBlank()) return@withContext
        val boundedRec = memory.recentRecommendedIds.filter { it.isNotBlank() }.take(30).toSet()
        val boundedSkipped = memory.skippedSongIds.filter { it.isNotBlank() }.take(40).toSet()
        upsertPayload(
            homeTasteMemoryKey(cleanUid),
            CatalogCacheCodec.encodeHomeTasteMemory(boundedRec, boundedSkipped),
            now
        )
    }

    internal suspend fun readHomeSnapshotIfFresh(
        maxAgeMs: Long,
        now: Long = System.currentTimeMillis()
    ): HomeCatalogSnapshot? {
        if (!isFresh(KEY_HOME_SONGS, maxAgeMs, now)) return null
        return readHomeSnapshot()
    }

    internal suspend fun readSearchSnapshotIfFresh(
        maxAgeMs: Long,
        now: Long = System.currentTimeMillis()
    ): SearchCatalogSnapshot? = withContext(Dispatchers.IO) {
        if (!isFresh(KEY_SEARCH_SONGS, maxAgeMs, now)) return@withContext null
        val snapshot = SearchCatalogSnapshot(
            songs = readSongs(KEY_SEARCH_SONGS),
            artists = readList(KEY_SEARCH_ARTISTS, CatalogCacheCodec::decodeArtists),
            albums = readList(KEY_SEARCH_ALBUMS, CatalogCacheCodec::decodeAlbums),
            playlists = readList(KEY_SEARCH_PLAYLISTS, CatalogCacheCodec::decodePlaylists)
        )
        snapshot.takeUnless { it.isEmpty }
    }

    internal suspend fun saveSearchSnapshot(
        snapshot: SearchCatalogSnapshot,
        now: Long = System.currentTimeMillis()
    ) = withContext(Dispatchers.IO) {
        saveSongs(KEY_SEARCH_SONGS, snapshot.songs, now)
        upsertPayload(KEY_SEARCH_ARTISTS, CatalogCacheCodec.encodeArtists(snapshot.artists), now)
        upsertPayload(KEY_SEARCH_ALBUMS, CatalogCacheCodec.encodeAlbums(snapshot.albums), now)
        upsertPayload(KEY_SEARCH_PLAYLISTS, CatalogCacheCodec.encodePlaylists(snapshot.playlists), now)
    }

    suspend fun readSongs(sectionKey: String): List<Song> = withContext(Dispatchers.IO) {
        readList(sectionKey, CatalogCacheCodec::decodeSongs)
    }

    suspend fun readSongsWithTimestamp(sectionKey: String): Pair<List<Song>, Long>? = withContext(Dispatchers.IO) {
        val entity = cachedFeedDao.getByKey(sectionKey) ?: return@withContext null
        val songs = runCatching { CatalogCacheCodec.decodeSongs(entity.payloadJson) }.getOrDefault(emptyList())
        if (songs.isEmpty()) null else songs to entity.updatedAt
    }

    suspend fun readSongsIfFresh(
        sectionKey: String,
        maxAgeMs: Long,
        now: Long = System.currentTimeMillis()
    ): List<Song>? {
        val (songs, updatedAt) = readSongsWithTimestamp(sectionKey) ?: return null
        if (updatedAt <= 0L) return null
        return if ((now - updatedAt) <= maxAgeMs) songs else null
    }

    suspend fun saveSongs(
        sectionKey: String,
        songs: List<Song>,
        updatedAt: Long = System.currentTimeMillis()
    ) = withContext(Dispatchers.IO) {
        upsertPayload(sectionKey, CatalogCacheCodec.encodeSongs(songs), updatedAt)
    }

    suspend fun readGenres(): List<Pair<String, String>> = withContext(Dispatchers.IO) {
        readList(KEY_DISCOVER_GENRES, CatalogCacheCodec::decodeGenres)
    }

    suspend fun saveGenres(
        genres: List<Pair<String, String>>,
        updatedAt: Long = System.currentTimeMillis()
    ) = withContext(Dispatchers.IO) {
        upsertPayload(KEY_DISCOVER_GENRES, CatalogCacheCodec.encodeGenres(genres), updatedAt)
    }

    suspend fun readGenreShowcase(): List<Triple<String, String, String>> = withContext(Dispatchers.IO) {
        readList(KEY_DISCOVER_GENRES_SHOWCASE, CatalogCacheCodec::decodeGenreShowcase)
    }

    suspend fun saveGenreShowcase(
        genres: List<Triple<String, String, String>>,
        updatedAt: Long = System.currentTimeMillis()
    ) = withContext(Dispatchers.IO) {
        upsertPayload(KEY_DISCOVER_GENRES_SHOWCASE, CatalogCacheCodec.encodeGenreShowcase(genres), updatedAt)
    }

    suspend fun removePlaylistFromCache(playlistId: String) = withContext(Dispatchers.IO) {
        val cleanId = playlistId.trim()
        if (cleanId.isBlank()) return@withContext
        listOf(KEY_HOME_PLAYLISTS, KEY_SEARCH_PLAYLISTS).forEach { key ->
            val existing = readList(key, CatalogCacheCodec::decodePlaylists)
            if (existing.any { it.id == cleanId }) {
                val filtered = existing.filterNot { it.id == cleanId }
                upsertPayload(key, CatalogCacheCodec.encodePlaylists(filtered), System.currentTimeMillis())
            }
        }
    }

    private suspend fun <T> readList(
        key: String,
        decode: (String) -> List<T>
    ): List<T> {
        val entity = cachedFeedDao.getByKey(key) ?: return emptyList()
        return runCatching { decode(entity.payloadJson) }.getOrDefault(emptyList())
    }

    private suspend fun upsertPayload(key: String, payloadJson: String, updatedAt: Long) {
        cachedFeedDao.upsert(
            CachedFeedEntity(
                sectionKey = key,
                payloadJson = payloadJson,
                updatedAt = updatedAt
            )
        )
    }

    companion object {
        const val KEY_HOME_SONGS = "home_songs_v2"
        const val KEY_HOME_ALBUMS = "home_albums_v2"
        const val KEY_HOME_ARTISTS = "home_artists_v2"
        const val KEY_HOME_PLAYLISTS = "home_playlists"
        const val KEY_HOME_PLAYLIST_SONGS = "home_playlist_songs_v1"
        // Invalidate snapshots from the previous 12-hour schedule on first launch.
        const val KEY_DISCOVER_CHART = "discover_week_v3"
        const val KEY_DISCOVER_RELEASES = "discover_recent_posts_v4"
        const val KEY_DISCOVER_GENRES = "discover_genres"
        const val KEY_DISCOVER_GENRES_SHOWCASE = "discover_genres_showcase"
        const val KEY_APPROVED_CATALOG_SONGS = "approved_catalog_songs_v2"
        const val KEY_SEARCH_SONGS = "search_catalog_songs_v2"
        const val KEY_SEARCH_ARTISTS = "search_catalog_artists_v2"
        const val KEY_SEARCH_ALBUMS = "search_catalog_albums_v2"
        const val KEY_SEARCH_PLAYLISTS = "search_catalog_playlists"
        const val KEY_AI_CATALOG_SONGS = "ai_catalog_songs_v2"

        fun genreSongsKey(genreId: String): String = "discover_genre_songs_v2_${genreId.trim()}"
        fun homeTasteMemoryKey(uid: String): String = "home_taste_memory_v1_${uid.trim()}"
    }
}
