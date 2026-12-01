package ntu.ntth.grandsoniq.feature.social.viewmodel

import androidx.lifecycle.ViewModel
import ntu.ntth.grandsoniq.feature.social.data.SocialRepository

internal class SocialViewModel : ViewModel() {
    private val repository = SocialRepository()

    val profileAvatar = repository.profileAvatar
    val people = repository.people
    val connections = repository.connections

    fun toggleFollow(personId: String) = repository.toggleFollow(personId)

    fun sendRequest(personId: String) = repository.sendRequest(personId)

    fun replyToRequest(personId: String, accept: Boolean) =
        repository.replyToRequest(personId, accept)
}
