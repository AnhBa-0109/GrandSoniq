package ntu.ntth.grandsoniq.feature.discover.data

import com.google.android.gms.tasks.Tasks
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import ntu.ntth.grandsoniq.core.auth.AccessControlManager
import ntu.ntth.grandsoniq.core.auth.PermissionChecker
import ntu.ntth.grandsoniq.core.common.PlaylistSyncCoordinator
import ntu.ntth.grandsoniq.core.database.dao.ListeningEventDao
import ntu.ntth.grandsoniq.core.database.entity.ListeningEventEntity
import ntu.ntth.grandsoniq.core.locale.AppLocaleManager
import ntu.ntth.grandsoniq.core.model.User
import ntu.ntth.grandsoniq.core.network.CatalogHydrator
import ntu.ntth.grandsoniq.core.network.FirestoreSchema.Collections
import ntu.ntth.grandsoniq.core.network.FirestoreSchema.LibraryRelationFields
import ntu.ntth.grandsoniq.feature.auth.data.AuthRepository
import ntu.ntth.grandsoniq.feature.player.data.PlayerRepositoryImpl
import org.junit.Assert.assertEquals
import org.junit.Test
import org.mockito.ArgumentMatchers.anyLong
import org.mockito.ArgumentMatchers.anyString
import org.mockito.Mockito.mock
import org.mockito.Mockito.times
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoInteractions
import org.mockito.Mockito.`when`

class FirestoreQuotaOptimizationTest {

    @Test
    fun `DiscoverRepository loadUserPersonalizationSignals caches repeated calls within TTL and applies limits`() {
        runBlocking {
            val firestore = mock(FirebaseFirestore::class.java)
            val emptySnap = mock(QuerySnapshot::class.java).apply {
                `when`(documents).thenReturn(emptyList())
            }

            fun stubRelationCollection(name: String, limitValue: Long): CollectionReference {
                val col = mock(CollectionReference::class.java)
                val query = mock(Query::class.java)
                val limitedQuery = mock(Query::class.java)
                `when`(firestore.collection(name)).thenReturn(col)
                `when`(col.whereEqualTo(LibraryRelationFields.USER_ID, "uid_1")).thenReturn(query)
                `when`(query.limit(limitValue)).thenReturn(limitedQuery)
                `when`(limitedQuery.get()).thenReturn(Tasks.forResult(emptySnap))
                return col
            }

            val followingCol = stubRelationCollection(Collections.USER_FOLLOWING_ARTISTS, 150L)
            val favoriteCol = stubRelationCollection(Collections.USER_FAVORITE_SONGS, 150L)
            val recentCol = stubRelationCollection(Collections.USER_RECENT_PLAYS, 50L)
            val savedAlbumCol = stubRelationCollection(Collections.USER_SAVED_ALBUMS, 150L)

            val repo = DiscoverRepository(
                firestore = firestore,
                cacheStore = mock(CatalogCacheStore::class.java),
                catalogHydrator = mock(CatalogHydrator::class.java),
                appLocaleManager = mock(AppLocaleManager::class.java)
            )

            repeat(5) {
                repo.loadUserPersonalizationSignals("uid_1")
            }

            verify(followingCol, times(1)).whereEqualTo(LibraryRelationFields.USER_ID, "uid_1")
            verify(favoriteCol, times(1)).whereEqualTo(LibraryRelationFields.USER_ID, "uid_1")
            verify(recentCol, times(1)).whereEqualTo(LibraryRelationFields.USER_ID, "uid_1")
            verify(savedAlbumCol, times(1)).whereEqualTo(LibraryRelationFields.USER_ID, "uid_1")
        }
    }

    @Test
    fun `MusicDnaRepository observeWeeklyMusicDna coalesces sub-30s Room duration ticks`() {
        runBlocking {
        val dao = mock(ListeningEventDao::class.java)
        val auth = mock(FirebaseAuth::class.java)
        val authRepo = mock(AuthRepository::class.java)
        val hydrator = mock(CatalogHydrator::class.java)
        val firestore = mock(FirebaseFirestore::class.java)

        val user = User(uid = "uid_1", displayName = "Giang")
        val baseEvent = ListeningEventEntity(
            id = 1L,
            userId = "uid_1",
            songId = "local_1",
            songTitle = "Local Track",
            artistId = "",
            artistIdsCsv = "",
            artistName = "Artist",
            albumId = "",
            genre = "Pop",
            coverUrl = "",
            durationMs = 180_000L,
            listenedMs = 0L,
            playedAt = System.currentTimeMillis()
        )
        val daoFlow = flowOf(
            listOf(baseEvent.copy(listenedMs = 3_000L)),
            listOf(baseEvent.copy(listenedMs = 6_000L)),
            listOf(baseEvent.copy(listenedMs = 12_000L)),
            listOf(baseEvent.copy(listenedMs = 24_000L)),
            listOf(baseEvent.copy(listenedMs = 35_000L))
        )

        `when`(authRepo.observeCurrentUser()).thenReturn(MutableStateFlow(user))
        `when`(dao.observeSince(anyString(), anyLong())).thenReturn(daoFlow)

        val repo = MusicDnaRepository(
            listeningEventDao = dao,
            auth = auth,
            firestore = firestore,
            authRepository = authRepo,
            catalogHydrator = hydrator
        )

        val emitted = repo.observeWeeklyMusicDna(nowMs = System.currentTimeMillis())
            .take(2)
            .toList()

        // 4 tick trong bucket [0..29s] gộp thành 1 lần phát, tick 35s vượt ngưỡng 30s phát lần 2.
        assertEquals(2, emitted.size)
        assertEquals(3_000L, emitted[0].totalListenedMs)
        assertEquals(35_000L, emitted[1].totalListenedMs)
        }
    }

    @Test
    fun `PlayerRepository incrementPlayCount skips Firestore writes for Guest and locked accounts`() {
        runBlocking {
            val firestore = mock(FirebaseFirestore::class.java)
            val auth = mock(FirebaseAuth::class.java)
            val accessControlManager = mock(AccessControlManager::class.java)
            val guestRepo = PlayerRepositoryImpl(
                firestore = firestore,
                auth = auth,
                accessControlManager = accessControlManager,
                catalogHydrator = mock(CatalogHydrator::class.java),
                catalogCacheStore = mock(CatalogCacheStore::class.java),
                playlistSyncCoordinator = PlaylistSyncCoordinator(),
                appLocaleManager = mock(AppLocaleManager::class.java)
            )

            // Guest: auth.currentUser == null -> không gọi Firestore
            `when`(auth.currentUser).thenReturn(null)
            guestRepo.incrementPlayCount("song_1")
            verifyNoInteractions(firestore)

            // Locked account: auth.currentUser != null nhưng LOCKED -> không gọi Firestore
            val firebaseUser = mock(FirebaseUser::class.java).apply {
                `when`(uid).thenReturn("uid_locked")
            }
            `when`(auth.currentUser).thenReturn(firebaseUser)
            `when`(accessControlManager.currentAccessSummary(anyLong())).thenReturn(
                PermissionChecker.summarize(User(uid = "uid_locked", accountStatus = "locked"))
            )
            guestRepo.incrementPlayCount("song_1")
            verifyNoInteractions(firestore)
        }
    }
}
