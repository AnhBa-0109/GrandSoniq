package ntu.ntth.grandsoniq.feature.discover.data

import com.google.android.gms.tasks.Tasks
import com.google.firebase.firestore.SnapshotMetadata
import com.google.firebase.auth.FirebaseAuth
import ntu.ntth.grandsoniq.core.auth.AccessControlManager
import ntu.ntth.grandsoniq.core.common.PlaylistSyncCoordinator
import ntu.ntth.grandsoniq.core.network.CloudinaryImageUploader
import ntu.ntth.grandsoniq.core.notifications.UserNotificationRepository
import ntu.ntth.grandsoniq.feature.governance.data.AdminGovernanceService
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.Source
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import ntu.ntth.grandsoniq.core.locale.AppLocaleManager
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.network.CatalogHydrator
import ntu.ntth.grandsoniq.core.network.SongRelationCache
import ntu.ntth.grandsoniq.feature.library.data.resolvePlaylistSongs
import ntu.ntth.grandsoniq.integration.widget.WidgetSyncManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.times
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`

class FirestoreReadRegressionTest {
    @Test
    fun quickAccessRequiresInstalledEnabledWidgetAndExpiredCache() {
        assertFalse(WidgetSyncManager.shouldRefreshQuickAccess(0, true, 0, 500_000))
        assertFalse(WidgetSyncManager.shouldRefreshQuickAccess(1, false, 0, 500_000))
        assertTrue(WidgetSyncManager.shouldRefreshQuickAccess(1, true, 0, 500_000))
        assertFalse(WidgetSyncManager.shouldRefreshQuickAccess(2, true, 200_001, 500_000))
        assertTrue(WidgetSyncManager.shouldRefreshQuickAccess(2, true, 200_000, 500_000))
    }

    @Test
    fun playlistReorderAndRemovalUseNoNetwork() = runTest {
        val a = Song(id = "a")
        val b = Song(id = "b")
        val cache = mapOf("a" to a, "b" to b)
        assertEquals(listOf(b, a), resolvePlaylistSongs(listOf("b", "a"), cache) { error("unexpected fetch") })
        assertTrue(resolvePlaylistSongs(emptyList(), cache) { error("unexpected fetch") }.isEmpty())
    }

    @Test
    fun playlistFetchesOnlyTheNewSong() = runTest {
        val songs = resolvePlaylistSongs(listOf("a", "b"), mapOf("a" to Song(id = "a"))) { missing ->
            assertEquals(listOf("b"), missing)
            listOf(Song(id = "b"))
        }
        assertEquals(listOf("a", "b"), songs.map { it.id })
    }

    @Test
    fun overlappingRequestsSharePublicRelationsUntilExpiry() = runTest {
        var now = 100L
        val cache = SongRelationCache<String>(50, 2) { now }
        val calls = mutableListOf<List<String>>()
        suspend fun load(ids: List<String>) = cache.resolve(ids) { missing ->
            calls.add(missing)
            delay(10)
            missing.associateWith { "artist-$it" }
        }
        val home = async { load(listOf("a", "b")) }
        val search = async { load(listOf("b", "c")) }
        assertEquals("artist-b", home.await()["b"])
        assertEquals("artist-b", search.await()["b"])
        assertEquals(listOf(listOf("a", "b"), listOf("c")), calls)
        now += 50
        load(listOf("a"))
        assertEquals(listOf("a"), calls[2])
    }

    @Test
    fun emptyBannerResultsAreCachedAndExplicitRefreshBypassesCache() = runTest {
        val db = mock(FirebaseFirestore::class.java)
        val col = mock(CollectionReference::class.java)
        val query = mock(Query::class.java)
        val snapshot = mock(QuerySnapshot::class.java)
        `when`(db.collection("home_banners")).thenReturn(col)
        `when`(col.whereEqualTo("is_active", true)).thenReturn(query)
        `when`(query.limit(15L)).thenReturn(query)
        val metadata = mock(SnapshotMetadata::class.java)
        `when`(snapshot.metadata).thenReturn(metadata)
        `when`(snapshot.documents).thenReturn(emptyList())
        val offline = mock(QuerySnapshot::class.java)
        val offlineMetadata = mock(SnapshotMetadata::class.java)
        `when`(offlineMetadata.isFromCache).thenReturn(true)
        `when`(offline.metadata).thenReturn(offlineMetadata)
        `when`(offline.documents).thenReturn(emptyList())
        `when`(query.get(Source.DEFAULT)).thenReturn(Tasks.forResult(offline), Tasks.forResult(snapshot))
        `when`(query.get(Source.SERVER)).thenReturn(Tasks.forResult(snapshot))
        val repository = DiscoverRepository(db, mock(CatalogCacheStore::class.java),
            mock(CatalogHydrator::class.java), mock(AppLocaleManager::class.java))
        repository.loadActiveHomeBanners() // Offline result must not suppress the next network request.
        repository.loadActiveHomeBanners()
        repository.loadActiveHomeBanners()
        repository.loadActiveHomeBanners(forceRefresh = true)
        verify(query, times(2)).get(Source.DEFAULT)
        verify(query, times(1)).get(Source.SERVER)
    }

    @Test
    fun songAssignmentSkipsUnrelatedCollections() = runTest {
        val db = mock(FirebaseFirestore::class.java)
        val snapshot = mock(QuerySnapshot::class.java)
        val metadata = mock(SnapshotMetadata::class.java)
        `when`(snapshot.metadata).thenReturn(metadata)
        `when`(snapshot.documents).thenReturn(emptyList())
        for ((name, limit) in mapOf("artists" to 150L, "songs" to 80L)) {
            val collection = mock(CollectionReference::class.java)
            val query = mock(Query::class.java)
            `when`(db.collection(name)).thenReturn(collection)
            `when`(collection.limit(limit)).thenReturn(query)
            `when`(query.get()).thenReturn(Tasks.forResult(snapshot))
        }
        val service = AdminGovernanceService(
            mock(AccessControlManager::class.java), mock(AppLocaleManager::class.java),
            mock(FirebaseAuth::class.java), db, mock(CloudinaryImageUploader::class.java),
            mock(UserNotificationRepository::class.java),
            mock(PlaylistSyncCoordinator::class.java)
        )
        service.loadGovernanceCatalogOptions(
            includeGenres = false, includeAlbums = false, includePlaylists = false, includeAudio = false
        ).getOrThrow()
        verify(db).collection("artists")
        verify(db).collection("songs")
        org.mockito.Mockito.verifyNoMoreInteractions(db)
    }
}
