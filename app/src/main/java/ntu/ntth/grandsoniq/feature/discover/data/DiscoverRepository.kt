package ntu.ntth.grandsoniq.feature.discover.data

import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.locale.AppLocaleManager
import ntu.ntth.grandsoniq.core.model.Artist
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.network.CatalogHydrator
import ntu.ntth.grandsoniq.core.network.FirestoreSchema.Collections
import ntu.ntth.grandsoniq.core.network.FirestoreSchema.GenreFields
import ntu.ntth.grandsoniq.core.network.FirestoreSchema.LibraryRelationFields
import ntu.ntth.grandsoniq.core.network.FirestoreSchema.PlaylistFields
import ntu.ntth.grandsoniq.core.network.FirestoreSchema.SongArtistFields
import ntu.ntth.grandsoniq.core.network.FirestoreSchema.SongFields
import ntu.ntth.grandsoniq.core.network.FirestoreSchema.WHERE_IN_LIMIT
import ntu.ntth.grandsoniq.core.network.hydrateSongArtists
import ntu.ntth.grandsoniq.core.network.toAlbumSafe
import ntu.ntth.grandsoniq.core.network.toArtistSafe
import ntu.ntth.grandsoniq.core.network.toEpochMillis
import ntu.ntth.grandsoniq.core.network.toSongSafe
import javax.inject.Inject
import javax.inject.Singleton

internal data class UserPersonalizationSnapshot(
    val followingArtistIds: Set<String> = emptySet(),
    val favoriteSongIds: Set<String> = emptySet(),
    val recentSongIds: List<String> = emptyList(),
    val recentPlayCounts: Map<String, Int> = emptyMap(),
    val recentPlayedAtMs: Map<String, Long> = emptyMap(),
    val savedAlbumIds: Set<String> = emptySet(),
    val signalReferenceSongs: List<Song> = emptyList()
)

/**
 * Repository tải dữ liệu Trang chủ và Khám phá kèm chiến lược Stale-While-Revalidate với [CatalogCacheStore].
 */
@Singleton
internal class DiscoverRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val cacheStore: CatalogCacheStore,
    private val catalogHydrator: CatalogHydrator,
    private val appLocaleManager: AppLocaleManager
) {
    suspend fun loadCachedHome(): HomeCatalogSnapshot? =
        cacheStore.readHomeSnapshot()?.let { snapshot ->
            val playableSongs = snapshot.songs.filterPlayableOrEmpty()
            snapshot.copy(
                songs = playableSongs,
                playlists = snapshot.playlists.filter { it.isCuratedForHome }
            ).takeUnless { it.isEmpty || playableSongs.isEmpty() }
        }

    suspend fun refreshHome(): Result<HomeCatalogSnapshot> = coroutineScope {
        val songsDeferred = async {
            runCatching {
                val recentRawDeferred = async {
                    runCatching {
                        firestore.collection(Collections.SONGS)
                            .orderBy(SongFields.CREATED_AT, Query.Direction.DESCENDING)
                            .limit(50)
                            .get(Source.SERVER)
                            .await()
                            .mapNotNull { it.toSongSafe() }
                    }.getOrElse {
                        firestore.collection(Collections.SONGS)
                            .limit(60)
                            .get(Source.SERVER)
                            .await()
                            .mapNotNull { it.toSongSafe() }
                    }
                }
                val popularRawDeferred = async {
                    runCatching {
                        firestore.collection(Collections.SONGS)
                            .orderBy(SongFields.PLAY_COUNT, Query.Direction.DESCENDING)
                            .limit(40)
                            .get(Source.SERVER)
                            .await()
                            .mapNotNull { it.toSongSafe() }
                    }.getOrDefault(emptyList())
                }
                val combinedRaw = (recentRawDeferred.await() + popularRawDeferred.await())
                    .filter { it.id.isNotBlank() }
                    .distinctBy { it.id }
                catalogHydrator.hydrateSongs(combinedRaw, includeUnapproved = false)
                    .sortedByDescending { it.createdAt }
                    .take(80)
            }
        }
        val albumsDeferred = async {
            runCatching {
                val raw = firestore.collection(Collections.ALBUMS)
                    .limit(24)
                    .get(Source.SERVER)
                    .await()
                    .mapNotNull { it.toAlbumSafe() }
                catalogHydrator.hydrateAlbums(raw, includeUnapproved = false)
            }
        }
        val artistsDeferred = async {
            runCatching {
                firestore.collection(Collections.ARTISTS)
                    .limit(24)
                    .get(Source.SERVER)
                    .await()
                    .mapNotNull { it.toArtistSafe() }
            }
        }
        val playlistsDeferred = async {
            runCatching {
                val docs = firestore.collection(Collections.PLAYLISTS)
                    .whereEqualTo(PlaylistFields.IS_PUBLIC, true)
                    .limit(50)
                    .get(Source.SERVER)
                    .await()
                    .documents
                catalogHydrator.hydratePlaylistsForHome(docs)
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
                    ?: IllegalStateException(appLocaleManager.getString(R.string.home_load_failed))
            )
        }

        val cachedFallback = cacheStore.readHomeSnapshot()
        val snapshot = HomeCatalogSnapshot(
            songs = songsRes.getOrElse { cachedFallback?.songs?.filterPlayableOrEmpty().orEmpty() },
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
        cacheStore.readSongs(CatalogCacheStore.KEY_DISCOVER_CHART).filterPlayableOrEmpty()

    suspend fun refreshChart(): Result<List<Song>> = fetchAndCache(
        save = { cacheStore.saveSongs(CatalogCacheStore.KEY_DISCOVER_CHART, it) }
    ) {
        val raw = firestore.collection(Collections.SONGS)
            .orderBy(SongFields.PLAY_COUNT, Query.Direction.DESCENDING)
            .limit(35)
            .get(Source.SERVER)
            .await()
            .mapNotNull { it.toSongSafe() }
        catalogHydrator.hydrateSongs(raw, includeUnapproved = false).take(24)
    }

    suspend fun readCachedReleases(): List<Song> =
        cacheStore.readSongs(CatalogCacheStore.KEY_DISCOVER_RELEASES).filterPlayableOrEmpty()

    suspend fun refreshReleases(): Result<List<Song>> = fetchAndCache(
        save = { cacheStore.saveSongs(CatalogCacheStore.KEY_DISCOVER_RELEASES, it) }
    ) {
        val raw = firestore.collection(Collections.SONGS)
            .orderBy(SongFields.CREATED_AT, Query.Direction.DESCENDING)
            .limit(16)
            .get(Source.SERVER)
            .await()
            .mapNotNull { it.toSongSafe() }
        catalogHydrator.hydrateSongs(raw, includeUnapproved = false).take(2)
    }

    suspend fun readCachedGenres(): List<Pair<String, String>> = cacheStore.readGenres()

    suspend fun refreshGenres(): Result<List<Pair<String, String>>> = fetchAndCache(
        save = { cacheStore.saveGenres(it) }
    ) {
        firestore.collection(Collections.GENRES)
            .get(Source.SERVER)
            .await()
            .mapNotNull { doc ->
                val name = (doc.data[GenreFields.NAME] as? String)?.trim().orEmpty()
                if (name.isBlank()) null else doc.id to name
            }
    }

    suspend fun loadUserPersonalizationSignals(uid: String): UserPersonalizationSnapshot = coroutineScope {
        val cleanUid = uid.trim()
        if (cleanUid.isBlank()) return@coroutineScope UserPersonalizationSnapshot()

        val followingDef = async {
            runCatching {
                firestore.collection(Collections.USER_FOLLOWING_ARTISTS)
                    .whereEqualTo(LibraryRelationFields.USER_ID, cleanUid)
                    .get()
                    .await()
                    .documents
                    .mapNotNull { it.getString(LibraryRelationFields.ARTIST_ID)?.trim()?.takeIf(String::isNotBlank) }
                    .toSet()
            }.getOrDefault(emptySet())
        }
        val favDef = async {
            runCatching {
                firestore.collection(Collections.USER_FAVORITE_SONGS)
                    .whereEqualTo(LibraryRelationFields.USER_ID, cleanUid)
                    .get()
                    .await()
                    .documents
                    .mapNotNull { it.getString(LibraryRelationFields.SONG_ID)?.trim()?.takeIf(String::isNotBlank) }
                    .toSet()
            }.getOrDefault(emptySet())
        }
        val recentDef = async {
            runCatching {
                firestore.collection(Collections.USER_RECENT_PLAYS)
                    .whereEqualTo(LibraryRelationFields.USER_ID, cleanUid)
                    .get()
                    .await()
                    .documents
                    .mapNotNull { doc ->
                        val songId = doc.getString(LibraryRelationFields.SONG_ID)?.trim()
                            ?.takeIf(String::isNotBlank) ?: return@mapNotNull null
                        val playedAtMs = doc.get(LibraryRelationFields.PLAYED_AT).toEpochMillis()
                        val count = (doc.get(LibraryRelationFields.PLAY_COUNT_BY_USER) as? Number)
                            ?.toInt()
                            ?.coerceAtLeast(1)
                            ?: ((doc.get("playCount") as? Number)?.toInt()?.coerceAtLeast(1) ?: 1)
                        Triple(songId, playedAtMs, count)
                    }
                    .sortedByDescending { it.second }
            }.getOrDefault(emptyList())
        }
        val savedAlbDef = async {
            runCatching {
                firestore.collection(Collections.USER_SAVED_ALBUMS)
                    .whereEqualTo(LibraryRelationFields.USER_ID, cleanUid)
                    .get()
                    .await()
                    .documents
                    .mapNotNull { it.getString(LibraryRelationFields.ALBUM_ID)?.trim()?.takeIf(String::isNotBlank) }
                    .toSet()
            }.getOrDefault(emptySet())
        }

        val followingIds = followingDef.await()
        val favoriteIds = favDef.await()
        val recentEntries = recentDef.await()
        val savedAlbIds = savedAlbDef.await()

        val recentIds = recentEntries.map { it.first }.distinct()
        val recentPlayCounts = buildMap<String, Int> {
            recentEntries.forEach { (songId, _, count) ->
                put(songId, maxOf(get(songId) ?: 0, count))
            }
        }
        val recentPlayedAtMs = buildMap<String, Long> {
            recentEntries.forEach { (songId, playedAtMs, _) ->
                if (playedAtMs > 0L) {
                    put(songId, maxOf(get(songId) ?: 0L, playedAtMs))
                }
            }
        }

        val referenceSongIds = (recentIds.take(18) + favoriteIds.take(10)).distinct().take(25)
        val referenceSongs = if (referenceSongIds.isNotEmpty()) {
            runCatching { catalogHydrator.fetchApprovedSongsByIds(referenceSongIds) }
                .getOrDefault(emptyList())
        } else {
            emptyList()
        }

        UserPersonalizationSnapshot(
            followingArtistIds = followingIds,
            favoriteSongIds = favoriteIds,
            recentSongIds = recentIds,
            recentPlayCounts = recentPlayCounts,
            recentPlayedAtMs = recentPlayedAtMs,
            savedAlbumIds = savedAlbIds,
            signalReferenceSongs = referenceSongs
        )
    }

    /**
     * Truy vấn bổ sung các bài hát `approved` theo thể loại và nghệ sĩ ưa thích để mở rộng
     * pool gợi ý (tìm thêm bài hát mới cùng thể loại/nghệ sĩ ngoài batch Home mặc định).
     */
    suspend fun fetchPersonalizedCandidateSongs(
        genreIds: List<String>,
        artistIds: List<String>,
        excludeSongIds: Set<String> = emptySet(),
        limit: Int = 36
    ): List<Song> = coroutineScope {
        val cleanGenreIds = genreIds.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(3)
        val cleanArtistIds = artistIds.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(5)
        if (cleanGenreIds.isEmpty() && cleanArtistIds.isEmpty()) return@coroutineScope emptyList()

        val genreSongsDeferred = async {
            if (cleanGenreIds.isEmpty()) {
                emptyList()
            } else {
                val raw = cleanGenreIds.map { genreId ->
                    async {
                        runCatching {
                            firestore.collection(Collections.SONGS)
                                .whereEqualTo(SongFields.GENRE_ID, genreId)
                                .limit(20)
                                .get()
                                .await()
                                .mapNotNull { it.toSongSafe() }
                        }.getOrDefault(emptyList())
                    }
                }.let { deferreds ->
                    deferreds.flatMap { it.await() }
                }
                catalogHydrator.hydrateSongs(raw, includeUnapproved = false)
            }
        }

        val artistSongsDeferred = async {
            if (cleanArtistIds.isEmpty()) {
                emptyList()
            } else {
                val linkedSongIds = cleanArtistIds.chunked(WHERE_IN_LIMIT).flatMap { chunk ->
                    runCatching {
                        firestore.collection(Collections.SONG_ARTISTS)
                            .whereIn(SongArtistFields.ARTIST_ID, chunk)
                            .limit(45)
                            .get()
                            .await()
                            .documents
                            .mapNotNull { it.getString(SongArtistFields.SONG_ID)?.trim()?.takeIf(String::isNotBlank) }
                    }.getOrDefault(emptyList())
                }.distinct()

                val prioritizedIds = (linkedSongIds.filterNot { it in excludeSongIds } +
                    linkedSongIds.filter { it in excludeSongIds })
                    .distinct()
                    .take(24)

                if (prioritizedIds.isEmpty()) {
                    emptyList()
                } else {
                    catalogHydrator.fetchApprovedSongsByIds(prioritizedIds)
                }
            }
        }

        (genreSongsDeferred.await() + artistSongsDeferred.await())
            .filterPlayableOrEmpty()
            .filter { it.isPubliclyApproved }
            .distinctBy { it.id }
            .take(limit)
    }

    suspend fun readCachedGenreShowcase(): List<Triple<String, String, String>> =
        cacheStore.readGenreShowcase().ifEmpty {
            val cachedGenres = cacheStore.readGenres()
            if (cachedGenres.isEmpty()) {
                emptyList()
            } else {
                val cachedHome = cacheStore.readHomeSnapshot()
                val songs = (cachedHome?.songs.orEmpty() +
                    cacheStore.readSongs(CatalogCacheStore.KEY_DISCOVER_CHART) +
                    cacheStore.readSongs(CatalogCacheStore.KEY_DISCOVER_RELEASES))
                    .distinctBy { it.id }
                val artistsById = cachedHome?.artists.orEmpty().associateBy { it.id }
                cachedGenres.map { (id, name) ->
                    Triple(
                        id,
                        name,
                        resolveRepresentativeGenreImage(
                            genreId = id,
                            genreName = name,
                            docCoverUrl = "",
                            songs = songs,
                            artistsById = artistsById
                        )
                    )
                }
            }
        }

    suspend fun refreshGenreShowcase(): Result<List<Triple<String, String, String>>> = coroutineScope {
        fetchAndCache(
            save = { list ->
                cacheStore.saveGenreShowcase(list)
                cacheStore.saveGenres(list.map { it.first to it.second })
            }
        ) {
            val genresDeferred = async {
                firestore.collection(Collections.GENRES).get(Source.SERVER).await().documents
            }
            val cachedHome = cacheStore.readHomeSnapshot()
            val songsDeferred = async {
                runCatching {
                    val raw = firestore.collection(Collections.SONGS)
                        .orderBy(SongFields.PLAY_COUNT, Query.Direction.DESCENDING)
                        .limit(80)
                        .get(Source.SERVER)
                        .await()
                        .mapNotNull { it.toSongSafe() }
                    catalogHydrator.hydrateSongs(raw, includeUnapproved = false)
                }.getOrDefault(emptyList())
            }
            val artistsDeferred = async {
                runCatching {
                    firestore.collection(Collections.ARTISTS)
                        .limit(60)
                        .get(Source.SERVER)
                        .await()
                        .mapNotNull { it.toArtistSafe() }
                }.getOrDefault(emptyList())
            }

            val genreDocs = genresDeferred.await()
            val allSongs = (songsDeferred.await() + cachedHome?.songs.orEmpty()).distinctBy { it.id }
            val artistsById = (artistsDeferred.await() + cachedHome?.artists.orEmpty())
                .distinctBy { it.id }
                .associateBy { it.id }
                .toMutableMap()

            val rawGenres = if (genreDocs.isNotEmpty()) {
                genreDocs.mapNotNull { doc ->
                    val name = (doc.data?.get(GenreFields.NAME) as? String)?.trim().orEmpty()
                    if (name.isBlank()) null else Triple(
                        doc.id,
                        name,
                        (doc.data?.get("coverUrl") as? String)?.trim()
                            ?: (doc.data?.get("imageUrl") as? String)?.trim().orEmpty()
                    )
                }
            } else {
                allSongs
                    .filter { it.genre.isNotBlank() }
                    .distinctBy { it.genre.trim().lowercase() }
                    .map { song ->
                        val gName = song.genre.trim()
                        val gId = song.genreID.ifBlank { gName.lowercase() }
                        Triple(gId, gName, "")
                    }
            }

            rawGenres.map { (genreId, genreName, docCoverUrl) ->
                val resolved = resolveRepresentativeGenreImage(
                    genreId = genreId,
                    genreName = genreName,
                    docCoverUrl = docCoverUrl,
                    songs = allSongs,
                    artistsById = artistsById
                )
                if (resolved.isNotBlank()) {
                    Triple(genreId, genreName, resolved)
                } else {
                    val remoteGenreSongs = runCatching {
                        loadTopGenreSongs(genreId = genreId, genreName = genreName).getOrDefault(emptyList())
                    }.getOrDefault(emptyList())
                    val missingArtistIds = remoteGenreSongs
                        .flatMap { it.resolvedArtistIds() }
                        .filter { it.isNotBlank() && it !in artistsById }
                        .distinct()
                        .take(10)
                    if (missingArtistIds.isNotEmpty()) {
                        runCatching {
                            firestore.collection(Collections.ARTISTS)
                                .whereIn(FieldPath.documentId(), missingArtistIds)
                                .get(Source.SERVER)
                                .await()
                                .documents
                                .mapNotNull { it.toArtistSafe() }
                                .forEach { artist -> artistsById[artist.id] = artist }
                        }
                    }
                    val finalUrl = resolveRepresentativeGenreImage(
                        genreId = genreId,
                        genreName = genreName,
                        docCoverUrl = docCoverUrl,
                        songs = remoteGenreSongs,
                        artistsById = artistsById
                    )
                    Triple(genreId, genreName, finalUrl)
                }
            }
        }
    }

    private fun resolveRepresentativeGenreImage(
        genreId: String,
        genreName: String,
        docCoverUrl: String,
        songs: List<Song>,
        artistsById: Map<String, ntu.ntth.grandsoniq.core.model.Artist>
    ): String {
        val cleanId = genreId.trim().lowercase()
        val cleanName = genreName.trim().lowercase()
        val nameTokens = cleanName
            .split("/", ",", "&", "-")
            .map { it.trim() }
            .filter { it.length >= 2 }

        val matchingSongs = songs
            .filter { song ->
                val sId = song.genreID.trim().lowercase()
                val sName = song.genre.trim().lowercase()
                (cleanId.isNotBlank() && sId == cleanId) ||
                    (cleanName.isNotBlank() && sName == cleanName) ||
                    (sName.isNotBlank() && nameTokens.any { token -> sName.contains(token) || cleanName.contains(sName) })
            }
            .sortedWith(
                compareByDescending<Song> { it.playCount }
                    .thenByDescending { it.coverUrl.isNotBlank() }
                    .thenByDescending { it.createdAt }
            )

        // Bảng 09. artists 3NF không còn follower_count; ưu tiên nghệ sĩ xuất hiện trong bài hát nhiều lượt nghe & có tích xanh.
        val artistFrequency = matchingSongs
            .flatMap { it.resolvedArtistIds() }
            .groupingBy { it }
            .eachCount()

        val representativeArtistImage = matchingSongs
            .asSequence()
            .flatMap { it.resolvedArtistIds().asSequence() }
            .distinct()
            .mapNotNull { artistId -> artistsById[artistId] }
            .sortedWith(
                compareByDescending<Artist> { it.isVerified }
                    .thenByDescending { artistFrequency[it.id] ?: 0 }
                    .thenByDescending { it.followerCount }
            )
            .map { it.avatarUrl.trim().ifBlank { it.coverUrl.trim() } }
            .firstOrNull { it.isNotBlank() }

        val representativeSongCover = matchingSongs
            .firstOrNull { it.coverUrl.isNotBlank() }
            ?.coverUrl
            ?.trim()

        return representativeArtistImage?.takeIf { it.isNotBlank() }
            ?: representativeSongCover?.takeIf { it.isNotBlank() }
            ?: docCoverUrl.trim()
    }

    suspend fun readCachedGenreSongs(genreId: String): List<Song> =
        cacheStore.readSongs(CatalogCacheStore.genreSongsKey(genreId))
            .filterPlayableOrEmpty()
            .sortedWith(compareByDescending<Song> { it.playCount }.thenByDescending { it.createdAt })
            .take(50)

    suspend fun refreshGenreSongs(genreId: String): Result<List<Song>> {
        val cleanId = genreId.trim().lowercase()
        return fetchAndCache(
            save = { cacheStore.saveSongs(CatalogCacheStore.genreSongsKey(cleanId), it) }
        ) {
            val raw = firestore.collection(Collections.SONGS)
                .whereEqualTo(SongFields.GENRE_ID, cleanId)
                .limit(50)
                .get(Source.SERVER)
                .await()
                .mapNotNull { it.toSongSafe() }
            catalogHydrator.hydrateSongs(raw, includeUnapproved = false)
                .sortedWith(compareByDescending<Song> { it.playCount }.thenByDescending { it.createdAt })
                .take(50)
        }
    }

    suspend fun loadTopGenreSongs(genreId: String, genreName: String): Result<List<Song>> = runCatching {
        val cleanId = genreId.trim().lowercase()
        val cleanName = genreName.trim()
        val cacheKey = cleanId.ifBlank { cleanName.lowercase() }

        val rawSongs = if (cleanId.isNotBlank()) {
            firestore.collection(Collections.SONGS)
                .whereEqualTo(SongFields.GENRE_ID, cleanId)
                .limit(50)
                .get(Source.SERVER)
                .await()
                .mapNotNull { it.toSongSafe() }
        } else {
            emptyList()
        }

        val hydrated = catalogHydrator.hydrateSongs(rawSongs, includeUnapproved = false)
            .distinctBy { it.id }
            .sortedWith(compareByDescending<Song> { it.playCount }.thenByDescending { it.createdAt })
            .take(50)

        if (cacheKey.isNotBlank() && hydrated.isNotEmpty()) {
            runCatching { cacheStore.saveSongs(CatalogCacheStore.genreSongsKey(cacheKey), hydrated) }
        }
        hydrated
    }.recoverCatching { err ->
        val cleanId = genreId.trim().lowercase()
        val cacheKey = cleanId.ifBlank { genreName.trim().lowercase() }
        val cached = if (cacheKey.isNotBlank()) readCachedGenreSongs(cacheKey) else emptyList()
        if (cached.isNotEmpty()) cached else throw err
    }

    suspend fun resolveSongsByIds(songIds: List<String>): List<Song> {
        val cleanIds = songIds.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (cleanIds.isEmpty()) return emptyList()
        val cachedSongs = runCatching {
            (cacheStore.readSongs(CatalogCacheStore.KEY_HOME_SONGS) +
                cacheStore.readSongs(CatalogCacheStore.KEY_DISCOVER_CHART) +
                cacheStore.readSongs(CatalogCacheStore.KEY_DISCOVER_RELEASES))
                .associateBy { it.id }
        }.getOrDefault(emptyMap())
        val missingIds = cleanIds.filterNot { it in cachedSongs || it.startsWith("local_") }
        val remoteSongs = if (missingIds.isNotEmpty()) {
            runCatching { catalogHydrator.fetchApprovedSongsByIds(missingIds) }
                .getOrDefault(emptyList())
                .associateBy { it.id }
        } else {
            emptyMap()
        }
        val combined = cachedSongs + remoteSongs
        return cleanIds.mapNotNull { combined[it] }
    }

    private fun List<Song>.filterPlayableOrEmpty(): List<Song> = filter {
        it.audioUrl.isNotBlank() ||
            it.audioUrls.normal.isNotBlank() ||
            it.audioUrls.high.isNotBlank() ||
            it.audioUrls.lossless.isNotBlank()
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
