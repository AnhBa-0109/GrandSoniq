package ntu.ntth.grandsoniq.feature.social.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

internal data class FriendProfile(
    val id: String,
    val name: String,
    val avatarUrl: String,
    val mutualFriends: Int = 0,
    val username: String = id,
    val lastListenedMinutesAgo: Int? = null,
    val followerCount: Int = 0,
    val followingCount: Int = 0,
    val publicPlaylists: List<FriendPlaylist> = emptyList()
)

internal data class FriendPlaylist(val title: String, val songCount: Int, val coverUrl: String)

internal data class FriendConnections(
    val friends: Set<String>,
    val incoming: Set<String>,
    val sent: Set<String> = emptySet(),
    val following: Set<String> = emptySet()
)

// shortcut: demo profiles, follows and friend requests live in memory until account-backed social data is available.
internal class SocialRepository {
    val profileAvatar = "file:///android_asset/social/member-avatar.png"
    private val suggestedAvatar = "file:///android_asset/social/suggested-avatar.png"

    private val playlistCover = "file:///android_asset/social/chat-cover.png"

    val people = listOf(
        FriendProfile("thu-ha", "Thu Hà", profileAvatar, lastListenedMinutesAgo = 20),
        FriendProfile("gia-huy", "Gia Huy", profileAvatar, lastListenedMinutesAgo = 120),
        FriendProfile("phuong-linh", "Phương Linh", profileAvatar),
        FriendProfile(
            "minh-anh",
            "Minh Anh",
            profileAvatar,
            username = "minhanh",
            followerCount = 10_300,
            followingCount = 1326,
            publicPlaylists = listOf(
                FriendPlaylist("List nhạc Chill", 12, playlistCover),
                FriendPlaylist("List nhạc yêu đời", 5, playlistCover),
                FriendPlaylist("Những ngày chậm", 15, playlistCover)
            )
        ),
        FriendProfile("nguyen-van-a", "Nguyễn Văn A", suggestedAvatar, mutualFriends = 1),
        FriendProfile("pham-van-b", "Phạm Văn B", suggestedAvatar, mutualFriends = 4),
        FriendProfile("huynh-duc-nghia", "Huỳnh Đức Nghĩa", suggestedAvatar, mutualFriends = 2),
        FriendProfile("mai-anh", "Mai Anh", suggestedAvatar),
        FriendProfile("bao-nam", "Bảo Nam", suggestedAvatar)
    )

    private val mutableConnections = MutableStateFlow(
        FriendConnections(
            friends = setOf("thu-ha", "gia-huy", "phuong-linh", "minh-anh"),
            incoming = setOf("mai-anh", "bao-nam")
        )
    )
    val connections = mutableConnections.asStateFlow()

    fun toggleFollow(personId: String) {
        if (people.none { it.id == personId }) return
        mutableConnections.update { state ->
            val following = if (personId in state.following) state.following - personId else state.following + personId
            state.copy(following = following)
        }
    }

    fun sendRequest(personId: String) {
        if (people.none { it.id == personId }) return
        mutableConnections.update { state ->
            if (personId in state.friends || personId in state.incoming) state
            else state.copy(sent = state.sent + personId)
        }
    }

    fun replyToRequest(personId: String, accept: Boolean) {
        mutableConnections.update { state ->
            if (personId !in state.incoming) return@update state
            state.copy(
                friends = if (accept) state.friends + personId else state.friends,
                incoming = state.incoming - personId
            )
        }
    }
}
