package ntu.ntth.grandsoniq.feature.discover.data

import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.Tasks
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import ntu.ntth.grandsoniq.core.model.Album
import ntu.ntth.grandsoniq.core.model.Artist
import ntu.ntth.grandsoniq.core.model.Playlist
import ntu.ntth.grandsoniq.core.model.Publisher
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.network.CatalogHydrator
import ntu.ntth.grandsoniq.core.network.NetworkMonitor
import ntu.ntth.grandsoniq.core.network.toAlbumSafe
import ntu.ntth.grandsoniq.core.network.toArtistSafe
import ntu.ntth.grandsoniq.core.network.toPlaylistSafe
import ntu.ntth.grandsoniq.core.network.toPublisherSafe
import ntu.ntth.grandsoniq.core.network.toSongSafe
import java.text.Normalizer
import java.util.regex.Pattern
import javax.inject.Inject
import javax.inject.Singleton

internal data class SearchCatalogPool(
    val songs: List<Song> = emptyList(),
    val artists: List<Artist> = emptyList(),
    val albums: List<Album> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val publishers: List<Publisher> = emptyList()
)

@Singleton
internal class SearchRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val networkMonitor: NetworkMonitor,
    private val catalogCacheStore: CatalogCacheStore,
    private val catalogHydrator: CatalogHydrator
) {
    private val poolMutex = Mutex()
    @Volatile
    private var memoryPool: SearchCatalogPool? = null
    @Volatile
    private var memoryPoolUpdatedMs: Long = 0L

    /**
     * Nạp danh mục phục vụ tìm kiếm theo cơ chế Cache-First (RAM -> Room TTL 15 phút -> Firestore).
     * Giúp thao tác gõ phím tìm kiếm không bắn truy vấn `Source.SERVER` liên tục lên Firestore.
     */
    suspend fun loadSearchCatalog(forceRefresh: Boolean = false): SearchCatalogPool =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val cachedInRam = memoryPool
            if (!forceRefresh && cachedInRam != null && (now - memoryPoolUpdatedMs) <= SEARCH_POOL_TTL_MS) {
                return@withContext cachedInRam
            }

            poolMutex.withLock {
                val currentNow = System.currentTimeMillis()
                val recheckedRam = memoryPool
                if (!forceRefresh && recheckedRam != null && (currentNow - memoryPoolUpdatedMs) <= SEARCH_POOL_TTL_MS) {
                    return@withLock recheckedRam
                }

                if (!forceRefresh) {
                    val roomSearch = catalogCacheStore.readSearchSnapshotIfFresh(SEARCH_POOL_TTL_MS, currentNow)
                    if (roomSearch != null) {
                        val publishers = runCatching {
                            firestore.collection("publishers").limit(50L).get().await().documents
                                .mapNotNull { it.toPublisherSafe() }
                                .filter { it.isActive }
                        }.getOrDefault(emptyList())
                        val pool = SearchCatalogPool(
                            songs = roomSearch.songs,
                            artists = roomSearch.artists,
                            albums = roomSearch.albums,
                            playlists = roomSearch.playlists,
                            publishers = publishers
                        )
                        memoryPool = pool
                        memoryPoolUpdatedMs = currentNow
                        return@withLock pool
                    }
                }

                val isOnline = networkMonitor.currentStatus().isOnline
                if (!isOnline) {
                    val fallbackRoom = catalogCacheStore.readSearchSnapshotIfFresh(Long.MAX_VALUE, currentNow)
                        ?: catalogCacheStore.readHomeSnapshot()?.let { home ->
                            SearchCatalogSnapshot(
                                songs = home.songs,
                                artists = home.artists,
                                albums = home.albums,
                                playlists = home.playlists
                            )
                        }
                    if (fallbackRoom != null) {
                        val offlinePool = SearchCatalogPool(
                            songs = fallbackRoom.songs,
                            artists = fallbackRoom.artists,
                            albums = fallbackRoom.albums,
                            playlists = fallbackRoom.playlists
                        )
                        memoryPool = offlinePool
                        return@withLock offlinePool
                    }
                }

                val preferredSource = when {
                    !isOnline -> Source.CACHE
                    forceRefresh -> Source.SERVER
                    else -> Source.DEFAULT
                }

                val snapshots = try {
                    searchWithSource(preferredSource).await()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (err: Exception) {
                    val staleRoom = catalogCacheStore.readSearchSnapshotIfFresh(Long.MAX_VALUE, currentNow)
                        ?: catalogCacheStore.readHomeSnapshot()?.let { home ->
                            SearchCatalogSnapshot(
                                songs = home.songs,
                                artists = home.artists,
                                albums = home.albums,
                                playlists = home.playlists
                            )
                        }
                    if (staleRoom != null) {
                        return@withLock SearchCatalogPool(
                            songs = staleRoom.songs,
                            artists = staleRoom.artists,
                            albums = staleRoom.albums,
                            playlists = staleRoom.playlists
                        )
                    }
                    throw err
                }

                val rawSongs = snapshots.getOrNull(0)?.documents
                    ?.mapNotNull { it.toSongSafe() }
                    ?.filter { it.isPubliclyApproved }
                    .orEmpty()
                val hydratedSongs = runCatching {
                    catalogHydrator.hydrateSongs(rawSongs, includeUnapproved = false)
                }.getOrElse { err ->
                    if (err is CancellationException) throw err
                    rawSongs
                }
                val artists = snapshots.getOrNull(1)?.documents?.mapNotNull { it.toArtistSafe() }.orEmpty()
                val albums = snapshots.getOrNull(2)?.documents
                    ?.mapNotNull { it.toAlbumSafe() }
                    ?.filter { it.isPubliclyApproved }
                    .orEmpty()
                val playlists = snapshots.getOrNull(3)?.documents
                    ?.mapNotNull { it.toPlaylistSafe() }
                    .orEmpty()
                val publishers = snapshots.getOrNull(4)?.documents
                    ?.mapNotNull { it.toPublisherSafe() }
                    ?.filter { it.isActive }
                    .orEmpty()

                val pool = SearchCatalogPool(
                    songs = hydratedSongs,
                    artists = artists,
                    albums = albums,
                    playlists = playlists,
                    publishers = publishers
                )
                memoryPool = pool
                memoryPoolUpdatedMs = System.currentTimeMillis()
                runCatching {
                    catalogCacheStore.saveSearchSnapshot(
                        SearchCatalogSnapshot(
                            songs = hydratedSongs,
                            artists = artists,
                            albums = albums,
                            playlists = playlists
                        ),
                        memoryPoolUpdatedMs
                    )
                }
                pool
            }
        }

    fun removePlaylistFromMemory(playlistId: String) {
        val current = memoryPool ?: return
        memoryPool = current.copy(playlists = current.playlists.filterNot { it.id == playlistId })
    }

    fun search(rawQuery: String): Task<List<QuerySnapshot>> {
        val preferredSource = if (networkMonitor.currentStatus().isOnline) {
            Source.DEFAULT
        } else {
            Source.CACHE
        }
        return searchWithSource(preferredSource)
    }

    private fun searchWithSource(preferredSource: Source): Task<List<QuerySnapshot>> {
        val songsTask = queryCollectionWithFallback("songs", 100L, preferredSource)
        val artistsTask = queryCollectionWithFallback("artists", 50L, preferredSource)
        val albumsTask = queryCollectionWithFallback("albums", 50L, preferredSource)
        val playlistsTask = queryCollectionWithFallback("playlists", 50L, preferredSource)
        val publishersTask = queryCollectionWithFallback("publishers", 50L, preferredSource)

        return Tasks.whenAllSuccess(songsTask, artistsTask, albumsTask, playlistsTask, publishersTask)
    }

    private fun queryCollectionWithFallback(
        collection: String,
        limit: Long,
        preferredSource: Source
    ): Task<QuerySnapshot> {
        val query = firestore.collection(collection).limit(limit)
        if (preferredSource == Source.CACHE) {
            return query.get(Source.CACHE)
        }
        if (preferredSource == Source.DEFAULT) {
            return query.get(Source.DEFAULT)
        }
        return query.get(Source.SERVER).continueWithTask { task ->
            if (task.isSuccessful) {
                task
            } else {
                query.get(Source.CACHE)
            }
        }
    }

    fun normalizeKeyword(input: String): String {
        val temp = Normalizer.normalize(input.trim().lowercase(), Normalizer.Form.NFD)
        val pattern = Pattern.compile("\\p{InCombiningDiacriticalMarks}+")
        return pattern.matcher(temp).replaceAll("").replace("đ", "d")
    }

    companion object {
        private const val SEARCH_POOL_TTL_MS = 15L * 60_000L
    }
}
