package ntu.ntth.grandsoniq.feature.library.viewmodel

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import ntu.ntth.grandsoniq.feature.library.data.LibraryRepository

@HiltViewModel
class PlaylistInviteViewModel @Inject constructor(private val repository: LibraryRepository) : ViewModel() {
    suspend fun load() = repository.inviteCandidates()
}
