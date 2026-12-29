package ntu.ntth.grandsoniq.feature.library.data

import com.google.android.gms.tasks.Tasks
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.AggregateQuery
import com.google.firebase.firestore.AggregateQuerySnapshot
import com.google.firebase.firestore.AggregateSource
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.Source
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import ntu.ntth.grandsoniq.core.auth.AccessControlManager
import ntu.ntth.grandsoniq.core.common.PlaylistSyncCoordinator
import ntu.ntth.grandsoniq.core.locale.AppLocaleManager
import ntu.ntth.grandsoniq.core.model.PlaylistAccess
import ntu.ntth.grandsoniq.core.model.ProfileVisibility
import ntu.ntth.grandsoniq.core.model.access
import ntu.ntth.grandsoniq.feature.discover.data.CatalogCacheStore
import ntu.ntth.grandsoniq.core.network.CatalogHydrator
import ntu.ntth.grandsoniq.core.notifications.UserNotificationRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.ArgumentMatchers.any
import org.mockito.ArgumentMatchers.anyInt
import org.mockito.ArgumentMatchers.anyList
import org.mockito.ArgumentMatchers.anyLong
import org.mockito.ArgumentMatchers.anyString
import org.mockito.Mockito.mock
import org.mockito.Mockito.mockConstruction
import org.mockito.Mockito.`when`
import org.mockito.stubbing.Answer

class LibraryProfileSharedPlaylistsTest {

    private data class QueryState(
        val filters: Map<String, Any?> = emptyMap(),
        val whereInFields: Set<String> = emptySet()
    )

    private fun mockDoc(id: String, fields: Map<String, Any?>?): DocumentSnapshot {
        val doc = mock(DocumentSnapshot::class.java)
        `when`(doc.id).thenReturn(id)
        `when`(doc.exists()).thenReturn(fields != null)
        `when`(doc.data).thenReturn(fields)
        `when`(doc.get(anyString())).thenAnswer { inv -> fields?.get(inv.getArgument<String>(0)) }
        `when`(doc.getString(anyString())).thenAnswer { inv -> fields?.get(inv.getArgument<String>(0)) as? String }
        `when`(doc.getBoolean(anyString())).thenAnswer { inv -> fields?.get(inv.getArgument<String>(0)) as? Boolean }
        `when`(doc.getLong(anyString())).thenAnswer { inv -> (fields?.get(inv.getArgument<String>(0)) as? Number)?.toLong() }
        return doc
    }

    private fun mockQuerySnapshot(docs: List<DocumentSnapshot>): QuerySnapshot {
        val snap = mock(QuerySnapshot::class.java)
        `when`(snap.documents).thenReturn(docs)
        `when`(snap.isEmpty).thenReturn(docs.isEmpty())
        `when`(snap.size()).thenReturn(docs.size)
        `when`(snap.iterator()).thenAnswer { docs.toMutableList().iterator() }
        return snap
    }

    private fun createQueryMock(
        collectionName: String,
        state: QueryState,
        onQueryGet: (String, QueryState) -> com.google.android.gms.tasks.Task<QuerySnapshot>,
        onDocumentLookup: ((String, String) -> DocumentSnapshot?)? = null
    ): Query {
        val query = mock(Query::class.java)
        `when`(query.whereEqualTo(anyString(), any())).thenAnswer { inv ->
            val field = inv.getArgument<String>(0)
            val value = inv.getArgument<Any?>(1)
            val next = state.copy(filters = state.filters + (field to value))
            createQueryMock(collectionName, next, onQueryGet, onDocumentLookup)
        }
        `when`(query.whereEqualTo(any(FieldPath::class.java), any())).thenAnswer {
            createQueryMock(collectionName, state, onQueryGet, onDocumentLookup)
        }
        `when`(query.whereIn(anyString(), anyList())).thenAnswer { inv ->
            val field = inv.getArgument<String>(0)
            val next = state.copy(whereInFields = state.whereInFields + field)
            createQueryMock(collectionName, next, onQueryGet, onDocumentLookup)
        }
        `when`(query.whereIn(any(FieldPath::class.java), anyList())).thenAnswer {
            createQueryMock(collectionName, state, onQueryGet, onDocumentLookup)
        }
        `when`(query.whereArrayContains(anyString(), any())).thenAnswer {
            createQueryMock(collectionName, state, onQueryGet, onDocumentLookup)
        }
        `when`(query.orderBy(anyString())).thenAnswer { query }
        `when`(query.orderBy(anyString(), any(Query.Direction::class.java))).thenAnswer { query }
        `when`(query.limit(anyLong())).thenAnswer { query }
        `when`(query.count()).thenAnswer {
            val aggregate = mock(AggregateQuery::class.java)
            val snap = mock(AggregateQuerySnapshot::class.java)
            `when`(snap.count).thenReturn(0L)
            `when`(aggregate.get(any(AggregateSource::class.java))).thenReturn(Tasks.forResult(snap))
            aggregate
        }
        `when`(query.get()).thenAnswer { onQueryGet(collectionName, state) }
        `when`(query.get(any(Source::class.java))).thenAnswer { onQueryGet(collectionName, state) }
        return query
    }

    private fun createCollectionMock(
        collectionName: String,
        fetchedPlaylistDocIds: MutableList<String>,
        onQueryGet: (String, QueryState) -> com.google.android.gms.tasks.Task<QuerySnapshot>,
        docsById: Map<String, DocumentSnapshot>
    ): CollectionReference {
        val collection = mock(CollectionReference::class.java)
        val baseQuery = createQueryMock(collectionName, QueryState(), onQueryGet)
        `when`(collection.whereEqualTo(anyString(), any())).thenAnswer { inv ->
            baseQuery.whereEqualTo(inv.getArgument<String>(0), inv.getArgument<Any?>(1))
        }
        `when`(collection.whereEqualTo(any(FieldPath::class.java), any())).thenAnswer { inv ->
            baseQuery.whereEqualTo(inv.getArgument<FieldPath>(0), inv.getArgument<Any?>(1))
        }
        `when`(collection.whereIn(anyString(), anyList())).thenAnswer { inv ->
            baseQuery.whereIn(inv.getArgument<String>(0), inv.getArgument<List<*>>(1))
        }
        `when`(collection.whereIn(any(FieldPath::class.java), anyList())).thenAnswer { inv ->
            baseQuery.whereIn(inv.getArgument<FieldPath>(0), inv.getArgument<List<*>>(1))
        }
        `when`(collection.whereArrayContains(anyString(), any())).thenAnswer { inv ->
            baseQuery.whereArrayContains(inv.getArgument<String>(0), inv.getArgument<Any>(1))
        }
        `when`(collection.orderBy(anyString())).thenReturn(baseQuery)
        `when`(collection.orderBy(anyString(), any(Query.Direction::class.java))).thenReturn(baseQuery)
        `when`(collection.limit(anyLong())).thenReturn(baseQuery)
        `when`(collection.count()).thenAnswer { baseQuery.count() }
        `when`(collection.get()).thenAnswer { onQueryGet(collectionName, QueryState()) }
        `when`(collection.get(any(Source::class.java))).thenAnswer { onQueryGet(collectionName, QueryState()) }
        `when`(collection.document(anyString())).thenAnswer { inv ->
            val docId = inv.getArgument<String>(0)
            val ref = mock(DocumentReference::class.java)
            val doc = docsById[docId] ?: mockDoc(docId, null)
            `when`(ref.id).thenReturn(docId)
            `when`(ref.get()).thenAnswer {
                if (collectionName == "playlists") {
                    fetchedPlaylistDocIds += docId
                }
                Tasks.forResult(doc)
            }
            `when`(ref.get(any(Source::class.java))).thenAnswer {
                if (collectionName == "playlists") {
                    fetchedPlaylistDocIds += docId
                }
                Tasks.forResult(doc)
            }
            ref
        }
        return collection
    }

    private fun buildRepository(
        friendsQueryOverride: (() -> com.google.android.gms.tasks.Task<QuerySnapshot>)? = null
    ): Triple<LibraryRepository, MutableList<String>, MutableList<QueryState>> {
        val ownerUid = "owner_a"
        val viewerUid = "viewer_b"

        val firestore = mock(FirebaseFirestore::class.java)
        val auth = mock(FirebaseAuth::class.java)
        val currentUser = mock(FirebaseUser::class.java)
        `when`(currentUser.uid).thenReturn(viewerUid)
        `when`(auth.currentUser).thenReturn(currentUser)

        val accessControlManager = mock(AccessControlManager::class.java)
        `when`(accessControlManager.currentUser).thenReturn(MutableStateFlow(null))
        val catalogCacheStore = mock(CatalogCacheStore::class.java)
        val catalogHydrator = mock(CatalogHydrator::class.java)
        val playlistSyncCoordinator = mock(PlaylistSyncCoordinator::class.java)
        `when`(playlistSyncCoordinator.isDeleted(anyString())).thenAnswer { inv ->
            inv.getArgument<String>(0) == "pl_deleted"
        }
        val appLocaleManager = mock(AppLocaleManager::class.java)
        `when`(appLocaleManager.getString(anyInt())).thenReturn("User")
        val notificationRepo = mock(UserNotificationRepository::class.java)

        val userDoc = mockDoc(
            ownerUid,
            mapOf("uid" to ownerUid, "display_name" to "Owner A", "role" to "user")
        )
        val publicDoc = mockDoc(
            "pl_public",
            mapOf(
                "name" to "Public Hits",
                "owner_id" to ownerUid,
                "owner_name" to "Owner A",
                "is_public" to true,
                "friends_only" to false,
                "access_version" to 1L,
                "created_at" to 300L
            )
        )
        val friendsDoc = mockDoc(
            "pl_friends",
            mapOf(
                "name" to "Friends Chill",
                "owner_id" to ownerUid,
                "owner_name" to "Owner A",
                "is_public" to false,
                "friends_only" to true,
                "access_version" to 1L,
                "created_at" to 250L
            )
        )
        val limitedListenerDoc = mockDoc(
            "pl_limited_listener",
            mapOf(
                "name" to "Limited Listener",
                "owner_id" to ownerUid,
                "owner_name" to "Owner A",
                "is_public" to false,
                "friends_only" to false,
                "access_version" to 1L,
                "created_at" to 200L
            )
        )
        val limitedEditorDoc = mockDoc(
            "pl_limited_editor",
            mapOf(
                "name" to "Limited Editor",
                "owner_id" to ownerUid,
                "owner_name" to "Owner A",
                "is_public" to false,
                "friends_only" to false,
                "access_version" to 1L,
                "created_at" to 150L
            )
        )
        val otherOwnerLimitedDoc = mockDoc(
            "pl_other_owner",
            mapOf(
                "name" to "Other Owner Limited",
                "owner_id" to "owner_c",
                "owner_name" to "Owner C",
                "is_public" to false,
                "friends_only" to false,
                "access_version" to 1L,
                "created_at" to 100L
            )
        )

        val memberListenerDoc = mockDoc(
            "pl_limited_listener~$viewerUid",
            mapOf(
                "playlist_id" to "pl_limited_listener",
                "user_id" to viewerUid,
                "member_role" to "listener"
            )
        )
        val memberEditorDoc = mockDoc(
            "pl_limited_editor~$viewerUid",
            mapOf(
                "playlist_id" to "pl_limited_editor",
                "user_id" to viewerUid,
                "member_role" to "editor"
            )
        )
        val memberOtherOwnerDoc = mockDoc(
            "pl_other_owner~$viewerUid",
            mapOf(
                "playlist_id" to "pl_other_owner",
                "user_id" to viewerUid,
                "member_role" to "listener"
            )
        )
        val memberDeletedDoc = mockDoc(
            "pl_deleted~$viewerUid",
            mapOf(
                "playlist_id" to "pl_deleted",
                "user_id" to viewerUid,
                "member_role" to "listener"
            )
        )

        val selfUserDoc = mockDoc(
            viewerUid,
            mapOf("uid" to viewerUid, "display_name" to "Viewer B", "role" to "user")
        )
        val selfPublicDoc = mockDoc(
            "my_public",
            mapOf(
                "name" to "My Public",
                "owner_id" to viewerUid,
                "owner_name" to "Viewer B",
                "is_public" to true,
                "friends_only" to false,
                "access_version" to 1L,
                "created_at" to 400L
            )
        )
        val selfFriendsDoc = mockDoc(
            "my_friends",
            mapOf(
                "name" to "My Friends",
                "owner_id" to viewerUid,
                "owner_name" to "Viewer B",
                "is_public" to false,
                "friends_only" to true,
                "access_version" to 1L,
                "created_at" to 350L
            )
        )
        val selfLimitedDoc = mockDoc(
            "my_limited",
            mapOf(
                "name" to "My Limited",
                "owner_id" to viewerUid,
                "owner_name" to "Viewer B",
                "is_public" to false,
                "friends_only" to false,
                "access_version" to 1L,
                "created_at" to 300L
            )
        )
        val selfPrivateDoc = mockDoc(
            "my_private",
            mapOf(
                "name" to "My Private",
                "owner_id" to viewerUid,
                "owner_name" to "Viewer B",
                "is_public" to false,
                "friends_only" to false,
                "access_version" to 1L,
                "created_at" to 250L
            )
        )
        val selfLegacyDoc = mockDoc(
            "my_legacy",
            mapOf(
                "name" to "My Legacy Friends",
                "ownerId" to viewerUid,
                "owner_name" to "Viewer B",
                "is_public" to false,
                "friends_only" to true,
                "created_at" to 200L
            )
        )
        val selfDeletedDoc = mockDoc(
            "pl_deleted",
            mapOf(
                "name" to "Deleted Local",
                "owner_id" to viewerUid,
                "is_public" to true,
                "friends_only" to false,
                "created_at" to 100L
            )
        )
        val selfLimitedGrantDoc = mockDoc(
            "my_limited~friend_x",
            mapOf(
                "playlist_id" to "my_limited",
                "user_id" to "friend_x",
                "member_role" to "listener"
            )
        )

        val fetchedPlaylistDocIds = mutableListOf<String>()
        val playlistMembersQueries = mutableListOf<QueryState>()

        val onQueryGet: (String, QueryState) -> com.google.android.gms.tasks.Task<QuerySnapshot> = { col, state ->
            when (col) {
                "playlists" -> {
                    val isPublic = state.filters["is_public"]
                    val friendsOnly = state.filters["friends_only"]
                    val ownerFilter = state.filters["owner_id"]
                    val legacyOwnerFilter = state.filters["ownerId"]
                    when {
                        ownerFilter == ownerUid && isPublic == true ->
                            Tasks.forResult(mockQuerySnapshot(listOf(publicDoc)))
                        ownerFilter == ownerUid && friendsOnly == true && isPublic == false ->
                            friendsQueryOverride?.invoke() ?: Tasks.forResult(mockQuerySnapshot(listOf(friendsDoc)))
                        ownerFilter == viewerUid && isPublic == null ->
                            Tasks.forResult(
                                mockQuerySnapshot(
                                    listOf(
                                        selfPublicDoc,
                                        selfFriendsDoc,
                                        selfLimitedDoc,
                                        selfPrivateDoc,
                                        selfDeletedDoc
                                    )
                                )
                            )
                        legacyOwnerFilter == viewerUid && isPublic == null ->
                            Tasks.forResult(mockQuerySnapshot(listOf(selfLegacyDoc)))
                        else -> Tasks.forResult(mockQuerySnapshot(emptyList()))
                    }
                }
                "playlist_members" -> {
                    playlistMembersQueries += state
                    when {
                        state.filters["user_id"] == viewerUid && state.whereInFields.isEmpty() ->
                            Tasks.forResult(
                                mockQuerySnapshot(
                                    listOf(memberListenerDoc, memberEditorDoc, memberOtherOwnerDoc, memberDeletedDoc)
                                )
                            )
                        "playlist_id" in state.whereInFields && state.filters.isEmpty() ->
                            Tasks.forResult(mockQuerySnapshot(listOf(selfLimitedGrantDoc)))
                        else -> Tasks.forResult(mockQuerySnapshot(emptyList()))
                    }
                }
                else -> Tasks.forResult(mockQuerySnapshot(emptyList()))
            }
        }

        val collections = mapOf(
            "users" to createCollectionMock(
                "users",
                fetchedPlaylistDocIds,
                onQueryGet,
                mapOf(ownerUid to userDoc, viewerUid to selfUserDoc)
            ),
            "playlists" to createCollectionMock(
                "playlists",
                fetchedPlaylistDocIds,
                onQueryGet,
                mapOf(
                    "pl_limited_listener" to limitedListenerDoc,
                    "pl_limited_editor" to limitedEditorDoc,
                    "pl_other_owner" to otherOwnerLimitedDoc
                )
            ),
            "playlist_members" to createCollectionMock(
                "playlist_members",
                fetchedPlaylistDocIds,
                onQueryGet,
                emptyMap()
            )
        )

        val defaultCollectionAnswer = Answer<CollectionReference> { inv ->
            val name = inv.getArgument<String>(0)
            collections[name] ?: createCollectionMock(name, fetchedPlaylistDocIds, onQueryGet, emptyMap())
        }
        `when`(firestore.collection(anyString())).thenAnswer(defaultCollectionAnswer)

        val repository = LibraryRepository(
            firestore = firestore,
            auth = auth,
            accessControlManager = accessControlManager,
            catalogCacheStore = catalogCacheStore,
            catalogHydrator = catalogHydrator,
            playlistSyncCoordinator = playlistSyncCoordinator,
            appLocaleManager = appLocaleManager,
            userNotificationRepository = notificationRepo
        )
        return Triple(repository, fetchedPlaylistDocIds, playlistMembersQueries)
    }

    @Test
    fun loadProfileOverviewLoadsPublicFriendsAndLimitedPlaylistsWithoutCompositeQuery() = runTest {
        val (repository, fetchedPlaylistDocIds, playlistMembersQueries) = buildRepository()

        val overview = repository.loadProfileOverview(
            visibility = ProfileVisibility(
                playlists = true,
                recentArtists = false,
                recentSongs = false,
                followLists = false
            ),
            ownerUid = "owner_a"
        )

        val playlistsById = overview.myPlaylists.associateBy { it.id }
        assertEquals(
            setOf("pl_public", "pl_friends", "pl_limited_listener", "pl_limited_editor"),
            playlistsById.keys
        )
        assertEquals(PlaylistAccess.PUBLIC, playlistsById.getValue("pl_public").access)
        assertEquals(PlaylistAccess.FRIENDS, playlistsById.getValue("pl_friends").access)
        assertEquals(PlaylistAccess.LIMITED, playlistsById.getValue("pl_limited_listener").access)
        assertEquals("listener", playlistsById.getValue("pl_limited_listener").memberRoles["viewer_b"])
        assertEquals(PlaylistAccess.LIMITED, playlistsById.getValue("pl_limited_editor").access)
        assertEquals("editor", playlistsById.getValue("pl_limited_editor").memberRoles["viewer_b"])

        assertFalse("Deleted playlist should not be fetched", "pl_deleted" in fetchedPlaylistDocIds)
        assertFalse(
            "playlist_members must never combine whereIn(playlist_id) and whereEqualTo(user_id)",
            playlistMembersQueries.any {
                "playlist_id" in it.whereInFields && "user_id" in it.filters
            }
        )
        assertTrue(
            "playlist_members must resolve viewer grants via single-field user_id query",
            playlistMembersQueries.any { it.filters["user_id"] == "viewer_b" && it.whereInFields.isEmpty() }
        )
    }

    @Test
    fun loadProfileOverviewFallsBackGracefullyWhenFriendsQueryIsDeniedOrQuotaExhausted() = runTest {
        mockConstruction(android.util.SparseArray::class.java).use {
            listOf(
                FirebaseFirestoreException.Code.PERMISSION_DENIED,
                FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED
            ).forEach { code ->
                val firestoreError = mock(FirebaseFirestoreException::class.java)
                `when`(firestoreError.code).thenReturn(code)
                val (repository, _, _) = buildRepository(
                    friendsQueryOverride = { Tasks.forException(firestoreError) }
                )

                val overview = repository.loadProfileOverview(
                    visibility = ProfileVisibility(
                        playlists = true,
                        recentArtists = false,
                        recentSongs = false,
                        followLists = false
                    ),
                    ownerUid = "owner_a"
                )

                assertEquals(
                    setOf("pl_public", "pl_limited_listener", "pl_limited_editor"),
                    overview.myPlaylists.map { it.id }.toSet()
                )
            }
        }
    }

    @Test
    fun loadProfileOverviewForSelfIncludesOwnedPublicFriendsLimitedAndPrivatePlaylists() = runTest {
        val (repository, _, _) = buildRepository()

        val overview = repository.loadProfileOverview(
            visibility = ProfileVisibility(
                playlists = true,
                recentArtists = false,
                recentSongs = false,
                followLists = true
            ),
            ownerUid = null
        )

        val byId = overview.myPlaylists.associateBy { it.id }
        assertEquals(
            setOf("my_public", "my_friends", "my_limited", "my_private", "my_legacy"),
            byId.keys
        )
        assertEquals(PlaylistAccess.PUBLIC, byId.getValue("my_public").access)
        assertEquals(PlaylistAccess.FRIENDS, byId.getValue("my_friends").access)
        assertEquals(PlaylistAccess.LIMITED, byId.getValue("my_limited").access)
        assertEquals("listener", byId.getValue("my_limited").memberRoles["friend_x"])
        assertEquals(PlaylistAccess.PRIVATE, byId.getValue("my_private").access)
        assertEquals(PlaylistAccess.FRIENDS, byId.getValue("my_legacy").access)

        val hiddenOverview = repository.loadProfileOverview(
            visibility = ProfileVisibility(
                playlists = false,
                recentArtists = false,
                recentSongs = false,
                followLists = true
            ),
            ownerUid = null
        )
        assertTrue(hiddenOverview.myPlaylists.isEmpty())
    }
}
