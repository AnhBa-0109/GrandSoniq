package ntu.ntth.grandsoniq.feature.social.viewmodel

import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.collectLatest
import ntu.ntth.grandsoniq.feature.social.data.LiveJamTrack
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.update
import ntu.ntth.grandsoniq.core.model.Artist
import ntu.ntth.grandsoniq.core.model.User
import ntu.ntth.grandsoniq.core.model.ProfilePrivacy
import ntu.ntth.grandsoniq.core.model.ProfileVisibility
import ntu.ntth.grandsoniq.feature.library.data.LibraryRepository
import ntu.ntth.grandsoniq.feature.library.data.ProfileOverviewData
import ntu.ntth.grandsoniq.feature.settings.data.SettingsRepository
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.feature.social.data.LocalizedSocialException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ntu.ntth.grandsoniq.core.auth.AccessControlManager
import ntu.ntth.grandsoniq.core.auth.AppPermission
import ntu.ntth.grandsoniq.core.auth.PermissionCheckResult
import ntu.ntth.grandsoniq.core.locale.AppLocaleManager
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.notifications.UserNotificationRepository
import ntu.ntth.grandsoniq.feature.social.data.BlendSession
import ntu.ntth.grandsoniq.feature.social.data.FriendConnections
import ntu.ntth.grandsoniq.feature.social.data.FriendProfile
import ntu.ntth.grandsoniq.feature.social.data.LiveJamRoom
import ntu.ntth.grandsoniq.feature.social.data.LiveJamRoomCode
import ntu.ntth.grandsoniq.feature.social.data.LiveJamSessionStore
import ntu.ntth.grandsoniq.feature.social.data.SocialCollabRepository
import ntu.ntth.grandsoniq.feature.social.data.MusicDnaRepository
import ntu.ntth.grandsoniq.feature.social.data.WeeklyMusicDna
import ntu.ntth.grandsoniq.feature.social.data.SocialRepository

internal data class ViewedFriendProfile(
    val uid: String,
    val privacy: ProfilePrivacy? = null,
    val overview: ProfileOverviewData? = null,
    val failed: Boolean = false,
    val person: FriendProfile? = null
)

internal data class ViewedFollowList(val ownerName: String, val followers: Boolean)

internal data class FollowListsUiState(
    val ownerUid: String = "",
    val viewerUid: String = "",
    val followers: List<User> = emptyList(),
    val following: List<User> = emptyList(),
    val viewerFollowing: Set<String> = emptySet(),
    val pending: Map<String, Boolean> = emptyMap(),
    val loading: Boolean = true,
    val failed: Boolean = false,
    val hidden: Boolean = false,
    val followingArtists: List<Artist> = emptyList()
) {
    fun isFollowing(uid: String): Boolean = pending[uid] ?: (uid in viewerFollowing)

    val followingCount: Int
        get() = followingArtists.size + if (ownerUid != viewerUid) following.size else {
            viewerFollowing.size + pending.count { (uid, desired) -> desired && uid !in viewerFollowing } -
                pending.count { (uid, desired) -> !desired && uid in viewerFollowing }
        }
}

internal interface SocialPrivacyLookup {
    fun observeVisibility(uid: String): Flow<ProfilePrivacy> = flow { emit(loadPrivacy(uid)) }
    suspend fun loadPrivacy(uid: String): ProfilePrivacy
}

internal interface SocialLibraryLookup {
    fun currentUid(): String
    suspend fun loadProfileOverview(visibility: ProfileVisibility, ownerUid: String): ProfileOverviewData
    suspend fun loadProfileFollowUsers(ownerUid: String, followers: Boolean): List<User>
    suspend fun loadProfileFollowArtists(ownerUid: String): List<Artist>
    suspend fun loadProfileFollowIds(uid: String, followers: Boolean): List<String>
}

@HiltViewModel
internal class SocialViewModel private constructor(
    private val privacyLookup: SocialPrivacyLookup,
    private val libraryLookup: SocialLibraryLookup,
    private val repository: SocialRepository,
    privateListeningFlow: Flow<Boolean>,
    private val onUpdatePrivateListening: suspend (Boolean) -> Unit,
    private val collabRepository: SocialCollabRepository = SocialCollabRepository(),
    private val appLocaleManager: AppLocaleManager? = null,
    private val accessControlManager: AccessControlManager? = null,
    private val liveJamStore: LiveJamSessionStore = LiveJamSessionStore()
) : ViewModel() {

    @Inject
    constructor(
        settingsRepository: SettingsRepository,
        libraryRepository: LibraryRepository,
        socialRepository: SocialRepository,
        userNotificationRepository: UserNotificationRepository,
        appLocaleManager: AppLocaleManager,
        accessControlManager: AccessControlManager,
        liveJamStore: LiveJamSessionStore
    ) : this(
        privacyLookup = object : SocialPrivacyLookup {
            override suspend fun loadPrivacy(uid: String): ProfilePrivacy =
                settingsRepository.loadPrivacy(uid)
            override fun observeVisibility(uid: String) = settingsRepository.observeProfileVisibility(uid)
        },
        libraryLookup = object : SocialLibraryLookup {
            override fun currentUid(): String = libraryRepository.currentUid()
            override suspend fun loadProfileOverview(
                visibility: ProfileVisibility,
                ownerUid: String
            ): ProfileOverviewData = libraryRepository.loadProfileOverview(visibility, ownerUid = ownerUid)
            override suspend fun loadProfileFollowUsers(
                ownerUid: String,
                followers: Boolean
            ): List<User> = libraryRepository.loadProfileFollowUsers(ownerUid, followers = followers)
            override suspend fun loadProfileFollowArtists(ownerUid: String): List<Artist> =
                libraryRepository.loadProfileFollowArtists(ownerUid)
            override suspend fun loadProfileFollowIds(
                uid: String,
                followers: Boolean
            ): List<String> = libraryRepository.loadProfileFollowIds(uid, followers = followers)
        },
        repository = socialRepository,
        privateListeningFlow = settingsRepository.privateListeningEnabled,
        onUpdatePrivateListening = { enabled -> settingsRepository.setPrivateListening(enabled) },
        collabRepository = SocialCollabRepository(
            userNotificationRepository = userNotificationRepository,
            appLocaleManager = appLocaleManager
        ),
        appLocaleManager = appLocaleManager,
        accessControlManager = accessControlManager,
        liveJamStore = liveJamStore
    )

    internal constructor() : this(
        privacyLookup = object : SocialPrivacyLookup {
            override suspend fun loadPrivacy(uid: String): ProfilePrivacy = ProfilePrivacy()
        },
        libraryLookup = object : SocialLibraryLookup {
            override fun currentUid(): String = ""
            override suspend fun loadProfileOverview(
                visibility: ProfileVisibility,
                ownerUid: String
            ): ProfileOverviewData = ProfileOverviewData(
                user = User(uid = ownerUid),
                myPlaylists = emptyList(),
                recentSongs = emptyList(),
                recentArtists = emptyList()
            )
            override suspend fun loadProfileFollowUsers(
                ownerUid: String,
                followers: Boolean
            ): List<User> = emptyList()
            override suspend fun loadProfileFollowArtists(ownerUid: String): List<Artist> = emptyList()
            override suspend fun loadProfileFollowIds(
                uid: String,
                followers: Boolean
            ): List<String> = emptyList()
        },
        repository = SocialRepository(),
        privateListeningFlow = MutableStateFlow(false),
        onUpdatePrivateListening = {},
        collabRepository = SocialCollabRepository(),
        appLocaleManager = null
    )
    private val dnaRepository = MusicDnaRepository()

    private val _viewedProfile = MutableStateFlow<ViewedFriendProfile?>(null)
    val viewedProfile = _viewedProfile.asStateFlow()
    private val _viewedFollowList = MutableStateFlow<ViewedFollowList?>(null)
    val viewedFollowList = _viewedFollowList.asStateFlow()
    private var profileJob: Job? = null
    private var followJob: Job? = null
    private val followWrites = mutableSetOf<String>()

    fun loadViewedProfile(uid: String) {
        profileJob?.cancel()
        closeViewedFollowList()
        _viewedProfile.value = ViewedFriendProfile(uid)
        profileJob = viewModelScope.launch {
            val person = try {
                repository.loadPerson(uid)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                null
            }
            _viewedProfile.value = ViewedFriendProfile(uid, person = person)
            try {
                privacyLookup.observeVisibility(uid).distinctUntilChanged().collectLatest { privacy ->
                    val visibility = ProfileVisibility.from(privacy, isOwner = false)
                    // Clear the old sections before fetching the ones that remain visible.
                    _viewedProfile.value = ViewedFriendProfile(uid, privacy, person = person)
                    if (!privacy.showFollowLists) {
                        closeViewedFollowList()
                        if (_followLists.value.ownerUid == uid && libraryLookup.currentUid() != uid) {
                            followJob?.cancel()
                            _followLists.value = FollowListsUiState()
                        }
                    }
                    val overview = if (visibility.playlists || visibility.recent) {
                        libraryLookup.loadProfileOverview(visibility, ownerUid = uid)
                    } else null
                    currentCoroutineContext().ensureActive()
                    _viewedProfile.value = ViewedFriendProfile(uid, privacy, overview, person = person)
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                _viewedProfile.value = ViewedFriendProfile(uid, failed = true, person = person)
            }
        }
    }

    fun closeViewedProfile() {
        profileJob?.cancel()
        _viewedProfile.value = null
        closeViewedFollowList()
    }

    fun showHiddenFollowList(name: String, followers: Boolean) {
        _viewedFollowList.value = ViewedFollowList(name, followers)
    }

    fun closeViewedFollowList() {
        _viewedFollowList.value = null
    }

    private val _followLists = MutableStateFlow(FollowListsUiState())
    val followLists = _followLists.asStateFlow()
    private val _followFailed = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val followFailed = _followFailed.asSharedFlow()

    fun loadFollowLists(ownerUid: String, retry: Boolean = false) {
        val viewerUid = libraryLookup.currentUid()
        val current = _followLists.value
        if (!retry && current.ownerUid == ownerUid && current.viewerUid == viewerUid) return
        followJob?.cancel()
        _followLists.value = FollowListsUiState(ownerUid, viewerUid)
        followJob = viewModelScope.launch {
            try {
                check(viewerUid.isNotBlank())
                if (ownerUid != viewerUid && !privacyLookup.loadPrivacy(ownerUid).showFollowLists) {
                    _followLists.update { it.copy(loading = false, hidden = true) }
                    return@launch
                }
                coroutineScope {
                    val followers = async { libraryLookup.loadProfileFollowUsers(ownerUid, followers = true) }
                    val following = async { libraryLookup.loadProfileFollowUsers(ownerUid, followers = false) }
                    val followingArtists = async { libraryLookup.loadProfileFollowArtists(ownerUid) }
                    val viewerFollowing = if (ownerUid != viewerUid) async {
                        libraryLookup.loadProfileFollowIds(viewerUid, followers = false)
                    } else null
                    val peopleFollowing = following.await()
                    val peopleFollowers = followers.await()
                    val artistsFollowing = followingArtists.await()
                    val followedIds = (viewerFollowing?.await() ?: peopleFollowing.map(User::uid)).toSet()
                    _followLists.update {
                        it.copy(
                            followers = peopleFollowers,
                            following = peopleFollowing,
                            followingArtists = artistsFollowing,
                            viewerFollowing = followedIds,
                            loading = false
                        )
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                _followLists.update { it.copy(loading = false, failed = true) }
            }
        }
    }

    fun toggleFollowFromList(user: User) {
        val state = _followLists.value
        val uid = user.uid
        if (uid == state.viewerUid || uid in state.pending || state.viewerUid != libraryLookup.currentUid()) return
        if (!followWrites.add(uid)) return
        val desired = !state.isFollowing(uid)
        _followLists.update { it.copy(pending = it.pending + (uid to desired)) }
        viewModelScope.launch {
            val result = try {
                repository.setFollowing(uid, desired)
            } finally {
                followWrites.remove(uid)
            }
            currentCoroutineContext().ensureActive()
            _followLists.update { current ->
                if (current.ownerUid != state.ownerUid || current.viewerUid != state.viewerUid) current
                else if (result.isFailure) current.copy(pending = current.pending - uid)
                else current.copy(
                    pending = current.pending - uid,
                    viewerFollowing = if (desired) current.viewerFollowing + uid else current.viewerFollowing - uid,
                    following = if (desired && current.ownerUid == current.viewerUid && current.following.none { it.uid == uid }) {
                        current.following + user
                    } else current.following
                )
            }
            if (result.isFailure) _followFailed.tryEmit(Unit)
        }
    }

    private val _weeklyDna = MutableStateFlow(WeeklyMusicDna(weekKey = ""))
    val weeklyDna: StateFlow<WeeklyMusicDna> by lazy {
        refreshWeeklyDna()
        _weeklyDna.asStateFlow()
    }

    val profileAvatar = repository.profileAvatar

    val people: StateFlow<List<FriendProfile>> = repository.people
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val connections: StateFlow<FriendConnections> = repository.connections
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FriendConnections())

    val isPrivateListening: StateFlow<Boolean> = privateListeningFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    private val _listenTogetherEvents = MutableSharedFlow<FriendProfile>()
    val listenTogetherEvents = _listenTogetherEvents.asSharedFlow()

    // --- STATE CHO BLEND ---
    private val _blendTargetFriend = MutableStateFlow<FriendProfile?>(null)
    val blendTargetFriend: StateFlow<FriendProfile?> = _blendTargetFriend.asStateFlow()

    private val _blendSession = MutableStateFlow<BlendSession?>(null)
    val blendSession: StateFlow<BlendSession?> = _blendSession.asStateFlow()

    private val _blendError = MutableStateFlow<String?>(null)
    val blendError: StateFlow<String?> = _blendError.asStateFlow()

    // Số bài đã nghe của mình (chỉ lấy khi tạo Blend thất bại, để hiện trạng thái dữ liệu)
    private val _blendMyListenedCount = MutableStateFlow<Int?>(null)
    val blendMyListenedCount: StateFlow<Int?> = _blendMyListenedCount.asStateFlow()

    // --- STATE CHO LIVE JAM ---
    // Phòng nằm trong store cấp ứng dụng nên không mất khi rời màn Bạn bè
    val activeLiveJamRoom: StateFlow<LiveJamRoom?> = liveJamStore.room
    var minimizedLiveJamId: String?
        get() = liveJamStore.minimizedRoomId
        set(value) { liveJamStore.minimizedRoomId = value }
    val liveJamResyncTick: Int get() = liveJamStore.resyncTick
    val isLiveJamLocallyPaused: Boolean get() = liveJamStore.localPaused
    val isLiveJamListeningSolo: Boolean get() = liveJamStore.listeningSolo
    val isLiveJamResyncing: Boolean get() = liveJamStore.resyncing
    val liveJamPendingInviteCount: Int get() = liveJamStore.pendingInviteIds.size
    var liveJamHostDisconnected: Boolean
        get() = liveJamStore.hostDisconnected
        set(value) { liveJamStore.hostDisconnected = value }

    fun setLiveJamLocalPaused(paused: Boolean) {
        if (paused) {
            liveJamStore.resyncing = false
            liveJamStore.localPaused = true
        } else resyncLiveJam()
    }

    fun listenToLiveJamSolo() {
        liveJamStore.resyncing = false
        liveJamStore.localPaused = false
        liveJamStore.listeningSolo = true
    }

    fun finishLiveJamResync(success: Boolean) = liveJamStore.finishGuestResync(success)

    fun resyncLiveJam() {
        val room = activeLiveJamRoom.value ?: return
        if (room.hostId == myUid || liveJamStore.resyncing) return
        if (room.isHostDisconnected()) {
            _messages.tryEmit("Chủ phòng đang mất kết nối")
            return
        }
        if (!room.isPlaying || room.trackId.isBlank()) {
            _messages.tryEmit("Chủ phòng đang tạm dừng")
            return
        }
        liveJamStore.requestGuestResync()
    }

    fun showLiveJamNotice(message: String) { _messages.tryEmit(message) }

    fun expireLiveJam(roomId: String) {
        val room = activeLiveJamRoom.value ?: return
        if (room.roomId != roomId || !room.isHostDisconnected()) return
        liveJamStore.forget()
        showLiveJamNotice("Phòng Live Jam đã đóng vì chủ phòng mất kết nối.")
    }

    /** Hành động đang chờ người dùng xác nhận rời phòng hiện tại. */
    private val _pendingRoomSwitch = MutableStateFlow<(() -> Unit)?>(null)
    val pendingRoomSwitch: StateFlow<(() -> Unit)?> = _pendingRoomSwitch.asStateFlow()
    private var lastReactionAtMs = 0L

    fun confirmRoomSwitch() {
        val action = _pendingRoomSwitch.value ?: return
        _pendingRoomSwitch.value = null
        action()
    }

    fun cancelRoomSwitch() { _pendingRoomSwitch.value = null }

    private fun guardRoomSwitch(targetId: String?, action: () -> Unit) {
        val current = liveJamStore.roomId
        if (current == null || current == targetId) action() else _pendingRoomSwitch.value = action
    }

    init {
        liveJamStore.restore(collabRepository.myUid, collabRepository)
    }

    // Thông báo ngắn (toast) cho thao tác Live Jam
    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages = _messages.asSharedFlow()

    fun refreshWeeklyDna() {
        viewModelScope.launch {
            dnaRepository.getWeeklyMusicDna()
                .onSuccess { _weeklyDna.value = it }
        }
    }
    fun toggleFollow(personId: String) {
        if (!followWrites.add(personId)) return
        val desired = personId !in connections.value.following
        viewModelScope.launch {
            try {
                repository.setFollowing(personId, desired)
                    .onSuccess {
                        val viewed = _viewedProfile.value
                        if (viewed?.uid == personId) {
                            try {
                                val person = repository.loadPerson(personId)
                                if (_viewedProfile.value == viewed) {
                                    _viewedProfile.value = viewed.copy(person = person)
                                }
                            } catch (error: CancellationException) {
                                throw error
                            } catch (_: Exception) {
                                // Keep the current profile if its counters cannot be refreshed.
                            }
                        }
                    }
                    .onFailure {
                        _messages.tryEmit("Không thể cập nhật theo dõi: ${it.message ?: "lỗi không xác định"}")
                    }
            } finally {
                followWrites.remove(personId)
            }
        }
    }

    val incomingReactions = repository.observeIncomingReactions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Đáp lại: không gắn tên bài vì người kia có thể không đang nghe. */
    fun replyReaction(personId: String, emoji: String) {
        viewModelScope.launch {
            repository.sendOneTapReaction(personId, emoji)
                .onSuccess { _messages.tryEmit("Đã đáp lại $emoji") }
                .onFailure { _messages.tryEmit("Không gửi được cảm xúc") }
        }
    }

    fun refreshPeople() {
        viewModelScope.launch { repository.refreshPeople(force = true) }
    }

    fun sendReaction(personId: String, emoji: String) {
        val song = people.value.firstOrNull { it.id == personId }?.currentSongTitle.orEmpty()
        viewModelScope.launch {
            repository.sendOneTapReaction(personId, emoji, song)
                .onSuccess { _messages.tryEmit("Đã gửi $emoji") }
                .onFailure { _messages.tryEmit("Không gửi được cảm xúc") }
        }
    }

    fun togglePrivateListening(enabled: Boolean) {
        viewModelScope.launch {
            try {
                onUpdatePrivateListening(enabled)
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                android.util.Log.w("SocialViewModel", "Private listening sync failed", error)
                _messages.tryEmit("Chưa đồng bộ được chế độ nghe riêng tư. Vui lòng thử lại.")
            }
        }
    }

    fun listenTogether(person: FriendProfile) {
        viewModelScope.launch { _listenTogetherEvents.emit(person) }
    }

    private fun artistCollabRestrictionMessage(permission: AppPermission): String? {
        val manager = accessControlManager ?: return null
        if (!manager.currentAccessSummary().isArtistRestrictedFromFriendsAndLiveJam) return null
        val denied = manager.check(permission) as? PermissionCheckResult.Denied
        return denied?.message ?: appLocaleManager?.getString(R.string.denial_msg_artist_no_friends_livejam)
        ?: "Tài khoản Nghệ sĩ không sử dụng mục Bạn bè và phòng Live Jam."
    }

    private fun checkCollabPermission(permission: AppPermission): String? {
        val manager = accessControlManager ?: return null
        val denied = manager.check(permission, emitDenialEvent = true) as? PermissionCheckResult.Denied
            ?: return null
        return appLocaleManager?.let { denied.localizedWith(it).message } ?: denied.message
    }

    // --- HÀM MỞ & ĐÓNG BLEND ---
    private val blendCache = mutableMapOf<String, BlendSession>()
    private var blendJob: Job? = null
    val blendSongCache = mutableMapOf<List<String>, List<Song>>()

    private val inviteRepository by lazy { ntu.ntth.grandsoniq.feature.social.data.BlendInviteRepository() }
    val blendInvites by lazy {
        inviteRepository.observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    }

    private fun inviteAction(success: String?, action: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            action()
                .onSuccess { success?.let { _messages.tryEmit(it) } }
                .onFailure {
                    android.util.Log.e("SocialViewModel", "Blend invite failed", it)
                    _messages.tryEmit("Không thực hiện được, vui lòng thử lại")
                }
        }
    }

    fun inviteBlend(personId: String) = inviteAction("Đã gửi lời mời Blend") { inviteRepository.send("blend", personId) }

    fun invitePlaylist(personId: String, name: String, description: String, songIds: List<String>) =
        inviteAction("Đã gửi lời mời, chờ phản hồi") {
            inviteRepository.send("playlist", personId, name, description, songIds)
        }

    fun respondInvite(id: String, accept: Boolean) = inviteAction(null) { inviteRepository.respond(id, accept) }

    fun createAcceptedPlaylist(invite: ntu.ntth.grandsoniq.feature.social.data.BlendInvite) =
        inviteAction("Đã tạo playlist \"${invite.name}\"") { inviteRepository.createAcceptedPlaylist(invite) }

    fun openBlendWith(friend: FriendProfile, context: Context? = null) {
        artistCollabRestrictionMessage(AppPermission.USE_BLEND)?.let { blocked ->
            _messages.tryEmit(blocked)
            return
        }
        checkCollabPermission(AppPermission.USE_BLEND)?.let { blocked ->
            _messages.tryEmit(blocked)
            return
        }
        _blendTargetFriend.value = friend
        val today = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
        val cached = blendCache[friend.id]?.takeIf { it.dateKey == today }
        _blendSession.value = cached
        _blendError.value = null
        _blendMyListenedCount.value = null
        blendJob?.cancel()
        if (cached != null) return
        blendJob = viewModelScope.launch {
            collabRepository.getOrCreateDailyBlend(friend)
                .onSuccess {
                    blendCache[friend.id] = it
                    _blendSession.value = it
                }
                .onFailure { error ->
                    collabRepository.getMyListenedTrackCount()
                        .onSuccess { _blendMyListenedCount.value = it }
                    _blendError.value = when {
                        context != null && error is LocalizedSocialException ->
                            context.getString(error.messageRes, *error.formatArgs.toTypedArray())
                        else -> error.message
                            ?: context?.getString(R.string.social_err_blend_failed)
                            ?: "Không thể tạo Blend lúc này"
                    }
                }
        }
    }

    fun closeBlend() {
        _blendTargetFriend.value = null
        _blendSession.value = null
        _blendError.value = null
        _blendMyListenedCount.value = null
    }

    // --- HÀM TẠO, QUẢN LÝ & ĐÓNG LIVE JAM ---
    val myUid: String? get() = collabRepository.myUid

    /** Tạo phòng mới: có thể kèm danh sách bài hát mở màn và lời mời bạn bè. */
    private var createLiveJamJob: kotlinx.coroutines.Job? = null

    fun createLiveJam(
        title: String = "",
        discoverable: Boolean = !isPrivateListening.value,
        initialTrackId: String = "",
        initialTrackTitle: String = "",
        initialTrackArtist: String = "",
        initialIsPlaying: Boolean = true,
        initialPositionMs: Long = 0L,
        initialQueueSongs: List<Song> = emptyList(),
        invitedFriendIds: List<String> = emptyList(),
        onCreated: () -> Unit = {}
    ) {
        if (createLiveJamJob?.isActive == true) return
        artistCollabRestrictionMessage(AppPermission.CREATE_LIVE_JAM)?.let { blocked ->
            _messages.tryEmit(blocked)
            return
        }
        checkCollabPermission(AppPermission.CREATE_LIVE_JAM)?.let { blocked ->
            _messages.tryEmit(blocked)
            return
        }
        guardRoomSwitch(null) {
            createLiveJamJob = viewModelScope.launch {
                collabRepository.createLiveJamRoom(
                    initialTrackId = initialTrackId,
                    initialTrackTitle = initialTrackTitle,
                    initialTrackArtist = initialTrackArtist,
                    title = title,
                    discoverable = discoverable,
                    initialIsPlaying = initialIsPlaying,
                    initialPositionMs = initialPositionMs,
                    initialQueue = initialQueueSongs.map { LiveJamTrack(it.id, it.title, it.artistName, it.duration) }
                )
                    .onSuccess { room ->
                        onCreated()
                        observeRoom(room.roomId)
                        val invitees = invitedFriendIds
                            .distinct()
                            .filter { it.isNotBlank() && it != myUid }
                            .take(5)
                        val failed = invitees.filter { targetUid ->
                            collabRepository.inviteFriendToLiveJam(roomId = room.roomId, targetUid = targetUid)
                                .onSuccess { liveJamStore.recordSentInvite(room.roomId, targetUid) }
                                .isFailure
                        }
                        if (invitees.isNotEmpty()) {
                            val sent = invitees.size - failed.size
                            _messages.tryEmit(if (failed.isEmpty()) {
                                "Đã gửi $sent lời mời Live Jam."
                            } else {
                                "Đã gửi $sent lời mời. ${failed.size} lời mời bị lỗi. Mở mục mời bạn trong phòng để thử lại."
                            })
                        }
                    }
                    .onFailure {
                        android.util.Log.e("SocialViewModel", "Create live jam failed", it)
                        _messages.tryEmit("Không thể tạo phòng: ${it.message ?: "lỗi không xác định"}")
                    }
            }
        }
    }

    fun startLiveJamWith(friend: FriendProfile) {
        artistCollabRestrictionMessage(AppPermission.CREATE_LIVE_JAM)?.let { blocked ->
            _messages.tryEmit(blocked)
            return
        }
        checkCollabPermission(AppPermission.CREATE_LIVE_JAM)?.let { blocked ->
            _messages.tryEmit(blocked)
            return
        }
        guardRoomSwitch(null) {
            viewModelScope.launch {
                collabRepository.createLiveJamRoom(
                    initialTrackId = friend.currentSongId.orEmpty(),
                    initialTrackTitle = friend.currentSongTitle.orEmpty(),
                    initialTrackArtist = friend.currentSongArtist.orEmpty(),
                    title = "Nghe cùng ${friend.name}".take(40),
                    discoverable = !isPrivateListening.value
                ).onSuccess { room ->
                    observeRoom(room.roomId)
                }.onFailure {
                    _messages.tryEmit("Không thể tạo phòng Live Jam lúc này")
                }
            }
        }
    }

    /** Vào một phòng bất kỳ còn chỗ trống. */
    fun joinRandomLiveJam(context: Context) {
        artistCollabRestrictionMessage(AppPermission.JOIN_LIVE_JAM)?.let { blocked ->
            _messages.tryEmit(blocked)
            return
        }
        checkCollabPermission(AppPermission.JOIN_LIVE_JAM)?.let { blocked ->
            _messages.tryEmit(blocked)
            return
        }
        guardRoomSwitch(null) {
            viewModelScope.launch {
                val roomId = collabRepository.findRandomOpenLiveJamRoomId().getOrElse {
                    _messages.tryEmit(errorText(it, context))
                    return@launch
                }
                if (roomId == null) {
                    _messages.tryEmit("Hiện chưa có phòng nào còn chỗ trống")
                    return@launch
                }
                joinAndObserve(roomId, context)
            }
        }
    }

    /** Tìm một phòng đang mở để xem trước, chưa tham gia. */
    suspend fun findOpenLiveJam(): LiveJamRoom? = findOpenLiveJamResult().getOrNull()

    suspend fun findOpenLiveJamResult(): Result<LiveJamRoom?> {
        if (accessControlManager?.currentAccessSummary()?.isArtistRestrictedFromFriendsAndLiveJam == true) {
            return Result.failure(
                IllegalStateException(
                    artistCollabRestrictionMessage(AppPermission.JOIN_LIVE_JAM)
                        ?: "Tài khoản Nghệ sĩ không sử dụng phòng Live Jam."
                )
            )
        }
        val roomIdResult = collabRepository.findRandomOpenLiveJamRoomId()
        if (roomIdResult.isFailure) {
            return Result.failure(roomIdResult.exceptionOrNull() ?: IllegalStateException("Không thể tìm phòng"))
        }
        val roomId = roomIdResult.getOrNull() ?: return Result.success(null)
        return runCatching {
            collabRepository.observeLiveJamRoom(roomId, requireServerSnapshot = true).first()
        }
    }

    fun toggleLiveJamPlayPause(
        fallbackSong: Song?,
        currentPositionMs: Long
    ) {
        val room = activeLiveJamRoom.value ?: return
        if (room.hostId != myUid) return
        val nextTrackId = room.trackId.ifBlank { fallbackSong?.id.orEmpty() }
        if (nextTrackId.isBlank()) {
            _messages.tryEmit("Hãy chọn một bài hát trước khi phát trong phòng")
            return
        }
        val nextPos = if (room.trackId.isBlank()) currentPositionMs else room.positionMs
        viewModelScope.launch {
            collabRepository.syncLiveJamPlayback(
                roomId = room.roomId,
                trackId = nextTrackId,
                isPlaying = false,
                positionMs = nextPos,
                requestPlay = true
            ).onFailure {
                _messages.tryEmit("Không thể cập nhật trạng thái phát trong phòng")
            }
        }
    }

    suspend fun loadSongSearchIndex(): Result<List<Pair<String, String>>> =
        collabRepository.loadSongSearchIndex()

    suspend fun loadSuggestedJamSongs(): Result<List<Song>> = collabRepository.loadSuggestedJamSongs()

    private fun queueAction(action: suspend (String) -> Result<Unit>) {
        val roomId = activeLiveJamRoom.value?.roomId ?: return
        viewModelScope.launch {
            action(roomId).onFailure {
                android.util.Log.e("SocialViewModel", "Live jam queue failed", it)
                _messages.tryEmit("Không thể cập nhật hàng chờ")
            }
        }
    }

    fun addToLiveJamQueue(song: Song) = queueAction {
        collabRepository.addToLiveJamQueue(it, LiveJamTrack(song.id, song.title, song.artistName, song.duration))
    }

    fun voteLiveJamTrack(trackId: String) = queueAction { collabRepository.voteLiveJamTrack(it, trackId) }

    fun moveLiveJamTrack(trackId: String, delta: Int) {
        val room = activeLiveJamRoom.value ?: return
        if (room.hostId != myUid && !room.allowReorder) {
            _messages.tryEmit("Chủ phòng chưa cấp quyền đổi thứ tự.")
            return
        }
        queueAction { collabRepository.moveLiveJamTrack(it, trackId, delta) }
    }

    fun removeLiveJamTrack(trackId: String) = queueAction { collabRepository.removeLiveJamTrack(it, trackId) }

    fun playNextInLiveJam(fromTrackId: String, pickId: String? = null) =
        queueAction { collabRepository.playNextLiveJamTrack(it, fromTrackId, pickId) }

    fun reportLiveJamPlaybackError() {
        _messages.tryEmit("Không thể phát bài Live Jam. Hãy nhấn Phát để thử lại.")
    }

    fun advanceLiveJamOnEnd(room: LiveJamRoom) {
        viewModelScope.launch {
            collabRepository.playNextLiveJamTrack(room.roomId, room.trackId, null).onFailure {
                _messages.tryEmit("Không thể chuyển bài Live Jam. Hãy nhấn Bài kế để thử lại.")
                publishLiveJamPlayback(room, false, room.expectedPositionMs())
            }
        }
    }

    fun publishLiveJamPlayback(room: LiveJamRoom, playing: Boolean, positionMs: Long) {
        viewModelScope.launch {
            collabRepository.syncLiveJamPlayback(
                room.roomId, room.trackId, playing, positionMs,
                expectedRoom = room
            ).onFailure { _messages.tryEmit("Không thể đồng bộ phát nhạc trong phòng.") }
        }
    }

    fun setLiveJamPermission(field: String, value: Boolean) {
        if (activeLiveJamRoom.value?.hostId != myUid) return
        queueAction { collabRepository.setLiveJamPermission(it, field, value) }
    }

    fun closeLiveJam() {
        val roomId = liveJamStore.roomId ?: return
        val uid = myUid ?: return
        liveJamStore.scope.launch {
            liveJamStore.closeRoom(roomId, uid, collabRepository)
                .onSuccess {
                    if (liveJamStore.roomId == roomId) liveJamStore.forget()
                    _messages.tryEmit("Đã đóng phòng Live Jam")
                }
                .onFailure {
                    android.util.Log.w("SocialViewModel", "Live Jam close or cleanup failed", it)
                    _messages.tryEmit("Không thể hoàn tất dọn phòng Live Jam. Hãy mở lại app để thử lại.")
                }
        }
    }

    /** Vào phòng bằng mã phòng hoặc liên kết mời (grandsoniq://livejam/<mã>). */
    fun joinLiveJamByCode(rawCode: String, context: Context) {
        artistCollabRestrictionMessage(AppPermission.JOIN_LIVE_JAM)?.let { blocked ->
            _messages.tryEmit(blocked)
            return
        }
        checkCollabPermission(AppPermission.JOIN_LIVE_JAM)?.let { blocked ->
            _messages.tryEmit(blocked)
            return
        }
        val roomId = LiveJamRoomCode.normalize(rawCode)
        if (roomId.isBlank()) {
            _messages.tryEmit("Vui lòng nhập mã phòng")
            return
        }
        guardRoomSwitch(roomId) {
            viewModelScope.launch { joinAndObserve(roomId, context) }
        }
    }

    private suspend fun joinAndObserve(roomId: String, context: Context) {
        collabRepository.joinLiveJamRoom(roomId)
            .onSuccess { observeRoom(roomId) }
            .onFailure { _messages.tryEmit(errorText(it, context)) }
    }

    private fun errorText(error: Throwable, context: Context): String {
        val localized = error as? LocalizedSocialException ?: error.cause as? LocalizedSocialException
        return when {
            localized != null -> context.getString(localized.messageRes, *localized.formatArgs.toTypedArray())
            else -> error.cause?.message?.takeIf { error.message.isNullOrBlank() }
                ?: error.message
                ?: "Không thể thực hiện lúc này"
        }
    }

    private fun observeRoom(roomId: String) {
        val uid = collabRepository.myUid ?: return
        // Mỗi người chỉ ở một phòng: rời phòng cũ khi sang phòng mới
        liveJamStore.roomId?.takeIf { it != roomId }?.let { previous ->
            liveJamStore.scope.launch { collabRepository.leaveLiveJamRoom(previous) }
        }
        liveJamStore.attach(roomId, uid, collabRepository)
    }

    fun sendLiveJamEmoji(emoji: String) {
        val roomId = activeLiveJamRoom.value?.roomId ?: return
        val now = System.currentTimeMillis()
        if (now - lastReactionAtMs < 1_000L) return
        lastReactionAtMs = now
        viewModelScope.launch { collabRepository.sendLiveJamReaction(roomId, emoji) }
    }

    fun inviteFriendToLiveJam(personId: String, personName: String = "", context: Context? = null) {
        val roomId = activeLiveJamRoom.value?.roomId ?: return
        viewModelScope.launch {
            collabRepository.inviteFriendToLiveJam(roomId = roomId, targetUid = personId)
                .onSuccess {
                    liveJamStore.recordSentInvite(roomId, personId)
                    val label = personName.ifBlank { personId }
                    val msg = appLocaleManager?.getString(R.string.social_msg_live_jam_invited, label)
                        ?: context?.getString(R.string.social_msg_live_jam_invited, label)
                        ?: "Đã gửi lời mời Live Jam cho $label"
                    _messages.tryEmit(msg)
                }
                .onFailure { err ->
                    val fallback = context?.let { errorText(err, it) }
                        ?: err.message
                        ?: "Không thể gửi lời mời"
                    _messages.tryEmit(fallback)
                }
        }
    }

    fun kickLiveJamMember(memberUid: String, context: Context? = null) {
        val roomId = activeLiveJamRoom.value?.roomId ?: return
        viewModelScope.launch {
            collabRepository.kickLiveJamMember(roomId, memberUid)
                .onFailure { err ->
                    val fallback = context?.let { errorText(err, it) } ?: err.message ?: "Không thể xóa thành viên"
                    _messages.tryEmit(fallback)
                }
        }
    }

    fun leaveLiveJam(newHostId: String? = null) {
        val roomId = liveJamStore.roomId
        liveJamStore.forget()
        if (roomId != null) {
            liveJamStore.scope.launch { collabRepository.leaveLiveJamRoom(roomId, newHostId) }
        }
    }
}
