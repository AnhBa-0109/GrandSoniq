package ntu.ntth.grandsoniq.feature.player.service

import com.google.android.gms.tasks.Tasks
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.runTest
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.audio.SleepTimerManager
import ntu.ntth.grandsoniq.core.audio.resolveAudioUrl
import ntu.ntth.grandsoniq.core.auth.AccessControlManager
import ntu.ntth.grandsoniq.core.common.PlaylistSyncCoordinator
import ntu.ntth.grandsoniq.core.locale.AppLocaleManager
import ntu.ntth.grandsoniq.core.model.AudioUrls
import ntu.ntth.grandsoniq.core.network.CatalogHydrator
import ntu.ntth.grandsoniq.core.network.FirestoreSchema.Collections
import ntu.ntth.grandsoniq.core.network.FirestoreSchema.SongArtistFields
import ntu.ntth.grandsoniq.core.network.FirestoreSchema.SongAudioTierFields
import ntu.ntth.grandsoniq.feature.discover.data.CatalogCacheStore
import ntu.ntth.grandsoniq.feature.player.data.PlayerRepositoryImpl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`

class PlaybackColdStartAndUrlTest {

    @Test
    fun `pending queue keeps track load when prepareNext follows before controller binds`() {
        val queue = PendingControllerQueue<MutableList<String>>()
        val executed = mutableListOf<String>()

        queue.enqueueTrackLoad { it.add("load_s1") }
        queue.enqueuePrepareNext { it.add("prepare_s2") }
        queue.enqueueControl { it.add("play") }

        assertEquals(3, queue.size)
        queue.flushTo(executed)

        assertEquals(0, queue.size)
        assertEquals(listOf("load_s1", "prepare_s2", "play"), executed)
    }

    @Test
    fun `pending queue replaces stale load prepare and controls when a new track load arrives`() {
        val queue = PendingControllerQueue<MutableList<String>>()
        val executed = mutableListOf<String>()

        queue.enqueueTrackLoad { it.add("load_s1") }
        queue.enqueuePrepareNext { it.add("prepare_s2") }
        queue.enqueueControl { it.add("seek_5000") }
        queue.enqueueTrackLoad { it.add("load_s3") }

        assertEquals(1, queue.size)
        queue.flushTo(executed)

        assertEquals(listOf("load_s3"), executed)
    }

    @Test
    fun `dropPreparedNext and clear manage queued actions selectively`() {
        val queue = PendingControllerQueue<MutableList<String>>()
        val executed = mutableListOf<String>()

        queue.enqueueTrackLoad { it.add("load_s1") }
        queue.enqueuePrepareNext { it.add("prepare_s2") }
        queue.enqueueControl { it.add("pause") }
        queue.dropPreparedNext()

        queue.flushTo(executed)
        assertEquals(listOf("load_s1", "pause"), executed)

        executed.clear()
        queue.enqueueTrackLoad { it.add("load_s1") }
        queue.enqueueControl { it.add("play") }
        queue.clear()
        queue.flushTo(executed)

        assertEquals(0, queue.size)
        assertTrue(executed.isEmpty())
    }

    @Test
    fun `warmUpConnection delegates to bridge ensureConnected without changing snapshot`() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val bridge = mock(MediaPlaybackBridge::class.java)
        val controller = PlaybackController(
            mediaBridge = bridge,
            sleepTimerManager = SleepTimerManager(scope),
            scope = scope
        )

        controller.warmUpConnection()

        verify(bridge).ensureConnected()
        assertNull(controller.snapshot.value.currentSong)
        scope.cancel()
    }

    @Test
    fun `getSongById hydrates audioUrls from song_audio_tiers when raw song doc has empty url`() = runTest {
        val songId = "s_no_url"
        val firestore = mock(FirebaseFirestore::class.java)
        val songsCol = mock(CollectionReference::class.java)
        val songArtistsCol = mock(CollectionReference::class.java)
        val songTiersCol = mock(CollectionReference::class.java)
        val songDocRef = mock(DocumentReference::class.java)
        val artistsQuery = mock(Query::class.java)
        val tiersQuery = mock(Query::class.java)

        val rawSongDoc = mockDocument(
            id = songId,
            data = mapOf(
                "id" to songId,
                "title" to "Bật Nhạc Lên",
                "moderation_status" to "approved"
            )
        )
        val emptyArtistsSnapshot = mockQuerySnapshot(emptyList())
        val tiersSnapshot = mockQuerySnapshot(
            listOf(
                mockDocument(
                    id = "${songId}__normal",
                    data = mapOf(
                        "song_id" to songId,
                        "quality_tier" to "normal",
                        "audio_url" to "https://cdn.example/s_128.mp3"
                    )
                ),
                mockDocument(
                    id = "${songId}__high",
                    data = mapOf(
                        "song_id" to songId,
                        "quality_tier" to "high",
                        "audio_url" to "https://cdn.example/s_320.mp3"
                    )
                )
            )
        )

        `when`(firestore.collection(Collections.SONGS)).thenReturn(songsCol)
        `when`(songsCol.document(songId)).thenReturn(songDocRef)
        `when`(songDocRef.get()).thenReturn(Tasks.forResult(rawSongDoc))

        `when`(firestore.collection(Collections.SONG_ARTISTS)).thenReturn(songArtistsCol)
        `when`(songArtistsCol.whereIn(SongArtistFields.SONG_ID, listOf(songId))).thenReturn(artistsQuery)
        `when`(artistsQuery.get()).thenReturn(Tasks.forResult(emptyArtistsSnapshot))

        `when`(firestore.collection(Collections.SONG_AUDIO_TIERS)).thenReturn(songTiersCol)
        `when`(songTiersCol.whereIn(SongAudioTierFields.SONG_ID, listOf(songId))).thenReturn(tiersQuery)
        `when`(tiersQuery.get()).thenReturn(Tasks.forResult(tiersSnapshot))

        val appLocaleManager = mock(AppLocaleManager::class.java).apply {
            `when`(getString(R.string.common_artist)).thenReturn("Nghệ sĩ")
        }
        val catalogHydrator = CatalogHydrator(
            firestore = firestore,
            appLocaleManager = appLocaleManager
        )
        val repository = PlayerRepositoryImpl(
            firestore = firestore,
            auth = mock(FirebaseAuth::class.java),
            accessControlManager = mock(AccessControlManager::class.java),
            catalogHydrator = catalogHydrator,
            catalogCacheStore = mock(CatalogCacheStore::class.java),
            playlistSyncCoordinator = PlaylistSyncCoordinator(),
            appLocaleManager = appLocaleManager
        )

        val result = repository.getSongById(songId)

        assertTrue(result.isSuccess)
        val song = result.getOrThrow()
        assertEquals(
            AudioUrls(
                normal = "https://cdn.example/s_128.mp3",
                high = "https://cdn.example/s_320.mp3",
                lossless = ""
            ),
            song.audioUrls
        )
        assertEquals("https://cdn.example/s_320.mp3", song.audioUrl)
        assertEquals("https://cdn.example/s_320.mp3", song.resolveAudioUrl())
    }

    private fun mockDocument(id: String, data: Map<String, Any?>): DocumentSnapshot =
        mock(DocumentSnapshot::class.java).apply {
            `when`(exists()).thenReturn(true)
            `when`(this.id).thenReturn(id)
            `when`(this.data).thenReturn(data)
        }

    private fun mockQuerySnapshot(docs: List<DocumentSnapshot>): QuerySnapshot =
        mock(QuerySnapshot::class.java).apply {
            `when`(documents).thenReturn(docs)
        }
}
