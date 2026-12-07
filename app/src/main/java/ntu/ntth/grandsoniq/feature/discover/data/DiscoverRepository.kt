package ntu.ntth.grandsoniq.feature.discover.data

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.network.toAlbumSafe
import ntu.ntth.grandsoniq.core.network.toArtistSafe
import ntu.ntth.grandsoniq.core.network.toPlaylistSafe
import ntu.ntth.grandsoniq.core.network.toSongSafe
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Repository tải dữ liệu Trang chủ và Khám phá kèm chiến lược Stale-While-Revalidate với [CatalogCacheStore].
 */
@Singleton
internal class DiscoverRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val cacheStore: CatalogCacheStore
) {
    suspend fun loadCachedHome(): HomeCatalogSnapshot? =
        cacheStore.readHomeSnapshot()?.let { snapshot ->
            snapshot.copy(
                playlists = snapshot.playlists.filter { it.isCuratedForHome }
            ).takeUnless { it.isEmpty }
        }

    suspend fun refreshHome(): Result<HomeCatalogSnapshot> = coroutineScope {
        val songsDeferred = async {
            runCatching {
                firestore.collection("songs").limit(50).get(Source.SERVER).await()
                    .mapNotNull { it.toSongSafe() }
                    .sortedByDescending { it.createdAt }
            }
        }
        val albumsDeferred = async {
            runCatching {
                firestore.collection("albums").limit(24).get(Source.SERVER).await()
                    .mapNotNull { it.toAlbumSafe() }
            }
        }
        val artistsDeferred = async {
            runCatching {
                firestore.collection("artists").limit(24).get(Source.SERVER).await()
                    .mapNotNull { it.toArtistSafe() }
            }
        }
        val playlistsDeferred = async {
            runCatching {
                firestore.collection("playlists")
                    .whereEqualTo("isPublic", true)
                    .limit(50)
                    .get(Source.SERVER)
                    .await()
                    .mapNotNull { it.toPlaylistSafe() }
                    .filter { it.isCuratedForHome }
            }
        }

        val songsRes = songsDeferred.await()
        val albumsRes = albumsDeferred.await()
        val artistsRes = artistsDeferred.await()
        val playlistsRes = playlistsDeferred.await()

        val allFailed = songsRes.isFailure && albumsRes.isFailure && artistsRes.isFailure && playlistsRes.isFailure
        if (allFailed) {
            return@coroutineScope Result.failure(
                songsRes.exceptionOrNull()
                    ?: albumsRes.exceptionOrNull()
                    ?: IllegalStateException("Không thể tải dữ liệu Trang chủ")
            )
        }

        val cachedFallback = cacheStore.readHomeSnapshot()
        val snapshot = HomeCatalogSnapshot(
            songs = songsRes.getOrElse { cachedFallback?.songs.orEmpty() },
            albums = albumsRes.getOrElse { cachedFallback?.albums.orEmpty() },
            artists = artistsRes.getOrElse { cachedFallback?.artists.orEmpty() },
            playlists = playlistsRes.getOrElse {
                cachedFallback?.playlists?.filter { it.isCuratedForHome }.orEmpty()
            }
        )
        runCatching { cacheStore.saveHomeSnapshot(snapshot) }
        Result.success(snapshot)
    }

    suspend fun readCachedChart(): List<Song> =
        cacheStore.readSongs(CatalogCacheStore.KEY_DISCOVER_CHART)

    suspend fun refreshChart(): Result<List<Song>> = fetchAndCache(
        save = { cacheStore.saveSongs(CatalogCacheStore.KEY_DISCOVER_CHART, it) }
    ) {
        firestore.collection("songs")
            .orderBy("playCount", Query.Direction.DESCENDING)
            .limit(24)
            .get(Source.SERVER)
            .await()
            .mapNotNull { it.toSongSafe() }
    }

    suspend fun readCachedReleases(): List<Song> =
        cacheStore.readSongs(CatalogCacheStore.KEY_DISCOVER_RELEASES)

    suspend fun refreshReleases(): Result<List<Song>> = fetchAndCache(
        save = { cacheStore.saveSongs(CatalogCacheStore.KEY_DISCOVER_RELEASES, it) }
    ) {
        firestore.collection("songs")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(2)
            .get(Source.SERVER)
            .await()
            .mapNotNull { it.toSongSafe() }
    }

    suspend fun readCachedGenres(): List<Pair<String, String>> = cacheStore.readGenres()

    suspend fun refreshGenres(): Result<List<Pair<String, String>>> = fetchAndCache(
        save = { cacheStore.saveGenres(it) }
    ) {
        firestore.collection("genres")
            .get(Source.SERVER)
            .await()
            .mapNotNull { doc ->
                val name = (doc.data["name"] as? String)?.trim().orEmpty()
                if (name.isBlank()) null else doc.id to name
            }
    }

    suspend fun readCachedGenreSongs(genreId: String): List<Song> =
        cacheStore.readSongs(CatalogCacheStore.genreSongsKey(genreId))
            .sortedWith(compareByDescending<Song> { it.playCount }.thenByDescending { it.createdAt })
            .take(50)

    suspend fun refreshGenreSongs(genreId: String): Result<List<Song>> = fetchAndCache(
        save = { cacheStore.saveSongs(CatalogCacheStore.genreSongsKey(genreId), it) }
    ) {
        firestore.collection("songs")
            .whereEqualTo("genreId", genreId)
            .limit(50)
            .get(Source.SERVER)
            .await()
            .mapNotNull { it.toSongSafe() }
            .sortedWith(compareByDescending<Song> { it.playCount }.thenByDescending { it.createdAt })
            .take(50)
    }

    suspend fun loadTopGenreSongs(genreId: String, genreName: String): Result<List<Song>> = runCatching {
        val cleanId = genreId.trim().lowercase()
        val cleanName = genreName.trim()
        val cacheKey = cleanId.ifBlank { cleanName.lowercase() }

        val byId = if (cleanId.isNotBlank()) {
            firestore.collection("songs")
                .whereEqualTo("genreId", cleanId)
                .limit(50)
                .get(Source.SERVER)
                .await()
                .mapNotNull { it.toSongSafe() }
        } else {
            emptyList()
        }

        val rawSongs = if (byId.isNotEmpty() || cleanName.isBlank()) {
            byId
        } else {
            firestore.collection("songs")
                .whereEqualTo("genre", cleanName)
                .limit(50)
                .get(Source.SERVER)
                .await()
                .mapNotNull { it.toSongSafe() }
        }

        val sorted = rawSongs
            .distinctBy { it.id }
            .sortedWith(compareByDescending<Song> { it.playCount }.thenByDescending { it.createdAt })
            .take(50)

        if (cacheKey.isNotBlank() && sorted.isNotEmpty()) {
            runCatching { cacheStore.saveSongs(CatalogCacheStore.genreSongsKey(cacheKey), sorted) }
        }
        sorted
    }.recoverCatching { err ->
        val cleanId = genreId.trim().lowercase()
        val cacheKey = cleanId.ifBlank { genreName.trim().lowercase() }
        val cached = if (cacheKey.isNotBlank()) readCachedGenreSongs(cacheKey) else emptyList()
        if (cached.isNotEmpty()) cached else throw err
    }

    private suspend fun <T> fetchAndCache(
        save: suspend (T) -> Unit,
        fetch: suspend () -> T
    ): Result<T> = runCatching {
        val data = fetch()
        runCatching { save(data) }
        data
    }
}
