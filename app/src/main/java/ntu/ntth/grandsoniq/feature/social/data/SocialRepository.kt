package ntu.ntth.grandsoniq.feature.social.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import ntu.ntth.grandsoniq.core.model.Song

internal data class FriendProfile(
    val id: String,
    val name: String,
    val avatar: String,
    val mutualFriends: Int = 0
)

internal data class FriendConnections(
    val friends: Set<String>,
    val incoming: Set<String>,
    val sent: Set<String> = emptySet()
)

internal data class ChatGroup(val id: String, val name: String, val memberIds: List<String>)

internal sealed interface ChatContent {
    data class Text(val value: String) : ChatContent
    data class SharedSong(val song: Song) : ChatContent
}

internal data class ChatMessage(
    val id: Long,
    val senderId: String?,
    val content: ChatContent,
    val sentAtMillis: Long = System.currentTimeMillis()
)

// shortcut: demo contacts, requests and chat history live in memory until account-backed social data is available.
internal class SocialRepository {
    val profileAvatar = "social/member-avatar.png"
    private val suggestedAvatar = "social/suggested-avatar.png"

    val people = listOf(
        FriendProfile("hai-nam", "Hải Nam", suggestedAvatar),
        FriendProfile("thu-ha", "Thu Hà", profileAvatar),
        FriendProfile("gia-huy", "Gia Huy", profileAvatar),
        FriendProfile("phuong-linh", "Phương Linh", profileAvatar),
        FriendProfile("nguyen-van-a", "Nguyễn Văn A", suggestedAvatar, mutualFriends = 1),
        FriendProfile("pham-van-b", "Phạm Văn B", suggestedAvatar, mutualFriends = 4),
        FriendProfile("huynh-duc-nghia", "Huỳnh Đức Nghĩa", suggestedAvatar, mutualFriends = 2),
        FriendProfile("mai-anh", "Mai Anh", suggestedAvatar),
        FriendProfile("bao-nam", "Bảo Nam", suggestedAvatar)
    )

    val songs = listOf(
        Song(id = "after-rain", title = "Sau cơn mưa", artistName = "An Nhiên"),
        Song(id = "summer", title = "Chạm mùa hè", artistName = "Vệt Nắng"),
        Song(id = "light-day", title = "Một ngày nhẹ tênh", artistName = "Mây Xanh"),
        Song(id = "road-home", title = "Đường về nhà", artistName = "An Nhiên")
    )

    val groups = listOf(
        ChatGroup("weekend", "Chill cuối tuần", listOf("thu-ha", "gia-huy")),
        ChatGroup("indie", "Indie cùng nhau", listOf("phuong-linh", "gia-huy"))
    )

    private val mutableMessages = MutableStateFlow(
        mapOf(
            "thu-ha" to listOf(
                ChatMessage(1, "thu-ha", ChatContent.Text("Bạn nghe bài này chưa?")),
                ChatMessage(2, "thu-ha", ChatContent.SharedSong(songs[0]))
            ),
            "gia-huy" to listOf(ChatMessage(3, "gia-huy", ChatContent.Text("Cuối tuần nghe gì?"))),
            "phuong-linh" to listOf(ChatMessage(4, "phuong-linh", ChatContent.Text("Mình vừa cập nhật playlist."))),
            "weekend" to listOf(
                ChatMessage(5, "thu-ha", ChatContent.Text("Mọi người có bài nào hay thì gửi vào đây nhé.")),
                ChatMessage(6, "gia-huy", ChatContent.SharedSong(songs[1]))
            ),
            "indie" to listOf(ChatMessage(7, "phuong-linh", ChatContent.Text("Chào mọi người!"))),
            "hai-nam" to listOf(
                ChatMessage(8, "hai-nam", ChatContent.Text("Có bài nào nghe lúc đi về không?")),
                ChatMessage(9, null, ChatContent.Text("Thử bài này nè")),
                ChatMessage(10, null, ChatContent.SharedSong(songs[3])),
                ChatMessage(11, "hai-nam", ChatContent.Text("Mình lưu lại rồi, cảm ơn nha!"))
            )
        )
    )
    val messages = mutableMessages.asStateFlow()

    fun sendMessage(chatId: String, content: ChatContent) {
        if (chatId !in connections.value.friends && groups.none { it.id == chatId }) return
        mutableMessages.update { conversations ->
            val nextId = (conversations.values.maxOfOrNull { it.lastOrNull()?.id ?: 0L } ?: 0L) + 1
            val history = conversations[chatId].orEmpty() + ChatMessage(nextId, null, content)
            conversations + (chatId to history)
        }
    }

    private val mutableConnections = MutableStateFlow(
        FriendConnections(
            friends = setOf("hai-nam", "thu-ha", "gia-huy", "phuong-linh"),
            incoming = setOf("mai-anh", "bao-nam")
        )
    )
    val connections = mutableConnections.asStateFlow()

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
