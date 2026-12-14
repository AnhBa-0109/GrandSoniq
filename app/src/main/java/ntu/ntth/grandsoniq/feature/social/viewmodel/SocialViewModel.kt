package ntu.ntth.grandsoniq.feature.social.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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

internal class SocialViewModel : ViewModel() {
    private val repository = SocialRepository()
    private val collabRepository = SocialCollabRepository()
    private val dnaRepository = MusicDnaRepository()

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

    // Số bài đã nghe của mình (chỉ lấy khi tạo Blend thất bại, để hiện trạng thái dữ liệu)
    private val _blendMyListenedCount = MutableStateFlow<Int?>(null)
    val blendMyListenedCount: StateFlow<Int?> = _blendMyListenedCount.asStateFlow()

    // --- STATE CHO LIVE JAM ---
    private val _activeLiveJamRoom = MutableStateFlow<LiveJamRoom?>(null)
    val activeLiveJamRoom: StateFlow<LiveJamRoom?> = _activeLiveJamRoom.asStateFlow()
    private var liveJamObserveJob: Job? = null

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
        viewModelScope.launch {
            repository.toggleFollow(personId)
                .onFailure {
                    android.util.Log.e("SocialViewModel", "Toggle follow failed", it)
                    _messages.tryEmit("Không thể cập nhật theo dõi: ${it.message ?: "lỗi không xác định"}")
                }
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
        _blendMyListenedCount.value = null
        viewModelScope.launch {
            collabRepository.getOrCreateDailyBlend(friend)
                .onSuccess { _blendSession.value = it }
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

    /** Tạo phòng mới: người tạo vào phòng một mình, sau đó chia sẻ mã phòng cho bạn bè. */
    fun createLiveJam() {
        viewModelScope.launch {
            collabRepository.createLiveJamRoom()
                .onSuccess { room -> observeRoom(room.roomId) }
                .onFailure {
                    android.util.Log.e("SocialViewModel", "Create live jam failed", it)
                    _messages.tryEmit("Không thể tạo phòng: ${it.message ?: "lỗi không xác định"}")
                }
        }
    }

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

    /** Vào một phòng bất kỳ còn chỗ trống. */
    fun joinRandomLiveJam(context: Context) {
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

    /** Vào phòng bằng mã phòng hoặc liên kết mời (grandsoniq://livejam/<mã>). */
    fun joinLiveJamByCode(rawCode: String, context: Context) {
        val roomId = rawCode.trim().substringAfterLast('/').trim()
        if (roomId.isBlank()) {
            _messages.tryEmit("Vui lòng nhập mã phòng")
            return
        }
        viewModelScope.launch { joinAndObserve(roomId, context) }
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
        val roomId = _activeLiveJamRoom.value?.roomId
        liveJamObserveJob?.cancel()
        _activeLiveJamRoom.value = null
        if (roomId != null) {
            viewModelScope.launch { collabRepository.leaveLiveJamRoom(roomId) }
        }
    }
}
