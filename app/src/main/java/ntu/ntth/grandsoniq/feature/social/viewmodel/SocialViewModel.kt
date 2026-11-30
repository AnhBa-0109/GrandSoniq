package ntu.ntth.grandsoniq.feature.social.viewmodel

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.feature.social.data.ChatContent
import ntu.ntth.grandsoniq.feature.social.data.SocialRepository

internal class SocialViewModel : ViewModel() {
    private val repository = SocialRepository()

    val profileAvatar = repository.profileAvatar
    val people = repository.people
    val songs = repository.songs
    val groups = repository.groups
    val messages = repository.messages
    val connections = repository.connections
    private val mutableMutedChats = MutableStateFlow<Set<String>>(emptySet())
    val mutedChats = mutableMutedChats.asStateFlow()

    fun toggleMute(chatId: String) {
        mutableMutedChats.update { chats -> if (chatId in chats) chats - chatId else chats + chatId }
    }

    fun sendText(chatId: String, text: String) {
        val message = text.trim()
        if (message.isNotEmpty()) repository.sendMessage(chatId, ChatContent.Text(message))
    }

    fun shareSong(chatId: String, song: Song) =
        repository.sendMessage(chatId, ChatContent.SharedSong(song))

    fun sendRequest(personId: String) = repository.sendRequest(personId)

    fun replyToRequest(personId: String, accept: Boolean) =
        repository.replyToRequest(personId, accept)
}
