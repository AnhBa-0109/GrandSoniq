package ntu.ntth.grandsoniq.feature.social.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import ntu.ntth.grandsoniq.core.model.ProfilePrivacy
import ntu.ntth.grandsoniq.core.model.ProfileVisibility
import ntu.ntth.grandsoniq.feature.library.data.LibraryRepository
import ntu.ntth.grandsoniq.feature.library.data.ProfileOverviewData
import ntu.ntth.grandsoniq.feature.settings.data.SettingsRepository
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.feature.social.data.LocalizedSocialException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ntu.ntth.grandsoniq.feature.social.data.BlendSession
import ntu.ntth.grandsoniq.feature.social.data.FriendConnections
import ntu.ntth.grandsoniq.feature.social.data.FriendProfile
import ntu.ntth.grandsoniq.feature.social.data.LiveJamRoom
import ntu.ntth.grandsoniq.feature.social.data.SocialCollabRepository
import ntu.ntth.grandsoniq.feature.social.data.MusicDnaRepository
import ntu.ntth.grandsoniq.feature.social.data.WeeklyMusicDna
import ntu.ntth.grandsoniq.feature.social.data.SocialRepository

internal data class ViewedFriendProfile(
    val uid: String,
    val privacy: ProfilePrivacy? = null,
    val overview: ProfileOverviewData? = null,
    val failed: Boolean = false
)

internal data class ViewedFollowList(
    val ownerUid: String,
    val ownerName: String,
    val followers: Boolean,
    val hidden: Boolean,
    val names: List<String>? = null,
    val failed: Boolean = false
)

@HiltViewModel
internal class SocialViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val libraryRepository: LibraryRepository
) : ViewModel() {
    private val repository = SocialRepository()
    private val collabRepository = SocialCollabRepository()
    private val dnaRepository = MusicDnaRepository()

    private val _viewedProfile = MutableStateFlow<ViewedFriendProfile?>(null)
    val viewedProfile = _viewedProfile.asStateFlow()
    private val _viewedFollowList = MutableStateFlow<ViewedFollowList?>(null)
    val viewedFollowList = _viewedFollowList.asStateFlow()
    private var profileJob: Job? = null
    private var followJob: Job? = null

    fun loadViewedProfile(uid: String) {
        profileJob?.cancel()
        closeViewedFollowList()
        _viewedProfile.value = ViewedFriendProfile(uid)
        profileJob = viewModelScope.launch {
            try {
                val privacy = settingsRepository.loadPrivacy(uid)
                val visibility = ProfileVisibility.from(privacy, isOwner = false)
                val overview = if (visibility.playlists || visibility.recent) {
                    libraryRepository.loadProfileOverview(visibility, ownerUid = uid)
                } else null
                _viewedProfile.value = ViewedFriendProfile(uid, privacy, overview)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                _viewedProfile.value = ViewedFriendProfile(uid, failed = true)
            }
        }
    }

    fun closeViewedProfile() {
        profileJob?.cancel()
        _viewedProfile.value = null
        closeViewedFollowList()
    }

    fun openViewedFollowList(uid: String, name: String, followers: Boolean) {
        val privacy = _viewedProfile.value?.takeIf { it.uid == uid }?.privacy ?: return
        followJob?.cancel()
        val hidden = !ProfileVisibility.from(privacy, isOwner = false).followLists
        val request = ViewedFollowList(uid, name, followers, hidden)
        _viewedFollowList.value = request
        if (hidden) return
        followJob = viewModelScope.launch {
            try {
                val latest = settingsRepository.loadPrivacy(uid)
                if (!latest.showFollowLists) {
                    _viewedFollowList.value = request.copy(hidden = true)
                    return@launch
                }
                _viewedFollowList.value = request.copy(names = libraryRepository.loadProfileFollowNames(uid, followers))
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                _viewedFollowList.value = request.copy(failed = true)
            }
        }
    }

    fun closeViewedFollowList() {
        followJob?.cancel()
        _viewedFollowList.value = null
    }

    private val _weeklyDna = MutableStateFlow(WeeklyMusicDna(weekKey = ""))
    val weeklyDna: StateFlow<WeeklyMusicDna> = _weeklyDna.asStateFlow()

    init {
        refreshWeeklyDna()
    }

    val profileAvatar = repository.profileAvatar

    val people: StateFlow<List<FriendProfile>> = repository.people
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val connections: StateFlow<FriendConnections> = repository.connections
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FriendConnections())

    val isPrivateListening: StateFlow<Boolean> = repository.observeMyPrivateListening()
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

    // --- STATE CHO LIVE JAM ---
    private val _activeLiveJamRoom = MutableStateFlow<LiveJamRoom?>(null)
    val activeLiveJamRoom: StateFlow<LiveJamRoom?> = _activeLiveJamRoom.asStateFlow()
    private var liveJamObserveJob: Job? = null

    fun refreshWeeklyDna() {
        viewModelScope.launch {
            dnaRepository.getWeeklyMusicDna()
                .onSuccess { _weeklyDna.value = it }
        }
    }
    fun toggleFollow(personId: String) {
        viewModelScope.launch {
            repository.toggleFollow(personId)
                .onFailure { android.util.Log.e("SocialViewModel", "Toggle follow failed", it) }
        }
    }

    fun sendReaction(personId: String, emoji: String) {
        viewModelScope.launch { repository.sendOneTapReaction(personId, emoji) }
    }

    fun togglePrivateListening(enabled: Boolean) {
        viewModelScope.launch { repository.setPrivateListening(enabled) }
    }

    fun listenTogether(person: FriendProfile) {
        viewModelScope.launch { _listenTogetherEvents.emit(person) }
    }

    // --- HÀM MỞ & ĐÓNG BLEND ---
    fun openBlendWith(friend: FriendProfile, context: Context? = null) {
        _blendTargetFriend.value = friend
        _blendSession.value = null
        _blendError.value = null
        viewModelScope.launch {
            collabRepository.getOrCreateDailyBlend(friend)
                .onSuccess { _blendSession.value = it }
                .onFailure { error ->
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
    }

    // --- HÀM TẠO, QUẢN LÝ & ĐÓNG LIVE JAM ---
    fun startLiveJamWith(friend: FriendProfile) {
        viewModelScope.launch {
            collabRepository.createLiveJamRoom(
                initialTrackId = friend.currentSongId.orEmpty(),
                initialTrackTitle = friend.currentSongTitle.orEmpty(),
                initialTrackArtist = friend.currentSongArtist.orEmpty()
            ).onSuccess { room ->
                observeRoom(room.roomId)
            }
        }
    }

    private fun observeRoom(roomId: String) {
        liveJamObserveJob?.cancel()
        liveJamObserveJob = viewModelScope.launch {
            collabRepository.observeLiveJamRoom(roomId).collect { room ->
                _activeLiveJamRoom.value = room
            }
        }
    }

    fun sendLiveJamEmoji(emoji: String) {
        val roomId = _activeLiveJamRoom.value?.roomId ?: return
        viewModelScope.launch { collabRepository.sendLiveJamReaction(roomId, emoji) }
    }

    fun leaveLiveJam() {
        liveJamObserveJob?.cancel()
        _activeLiveJamRoom.value = null
    }
}
