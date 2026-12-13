package ntu.ntth.grandsoniq.feature.notifications.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.locale.AppLocaleManager
import ntu.ntth.grandsoniq.core.model.UserNotification
import ntu.ntth.grandsoniq.core.network.NetworkErrorMapper
import ntu.ntth.grandsoniq.core.network.NetworkMonitor
import ntu.ntth.grandsoniq.core.notifications.NotificationFeedState
import ntu.ntth.grandsoniq.core.notifications.PushNavigationRequest
import ntu.ntth.grandsoniq.core.notifications.UserNotificationRepository
import javax.inject.Inject

enum class NotificationFilter {
    ALL,
    UNREAD
}

internal data class NotificationsUiState(
    val isGuest: Boolean = false,
    val isLoading: Boolean = true,
    val allItems: List<UserNotification> = emptyList(),
    val visibleItems: List<UserNotification> = emptyList(),
    val unreadCount: Int = 0,
    val filter: NotificationFilter = NotificationFilter.ALL,
    val errorMessage: String? = null,
    val isMutating: Boolean = false
)

internal sealed interface NotificationsUiEvent {
    data class ShowMessage(val message: String, val isError: Boolean = false) : NotificationsUiEvent
    data class NavigateToTarget(val request: PushNavigationRequest) : NotificationsUiEvent
}

@HiltViewModel
internal class NotificationsViewModel @Inject constructor(
    private val repository: UserNotificationRepository,
    private val networkMonitor: NetworkMonitor,
    private val appLocaleManager: AppLocaleManager
) : ViewModel() {

    private val filterState = MutableStateFlow(NotificationFilter.ALL)
    private val mutatingState = MutableStateFlow(false)

    private val _events = MutableSharedFlow<NotificationsUiEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<NotificationsUiEvent> = _events.asSharedFlow()

    val unreadCount: StateFlow<Int> = repository.unreadCount

    val uiState: StateFlow<NotificationsUiState> = combine(
        repository.feedState,
        filterState,
        mutatingState
    ) { feed, filter, isMutating ->
        when (feed) {
            NotificationFeedState.Guest -> NotificationsUiState(
                isGuest = true,
                isLoading = false,
                filter = filter,
                isMutating = false
            )
            NotificationFeedState.Loading -> NotificationsUiState(
                isGuest = false,
                isLoading = true,
                filter = filter,
                isMutating = isMutating
            )
            is NotificationFeedState.Success -> {
                val visible = if (filter == NotificationFilter.UNREAD) {
                    feed.items.filter { !it.isRead }
                } else {
                    feed.items
                }
                NotificationsUiState(
                    isGuest = false,
                    isLoading = false,
                    allItems = feed.items,
                    visibleItems = visible,
                    unreadCount = feed.items.count { !it.isRead },
                    filter = filter,
                    errorMessage = null,
                    isMutating = isMutating
                )
            }
            is NotificationFeedState.Error -> {
                val visible = if (filter == NotificationFilter.UNREAD) {
                    feed.cachedItems.filter { !it.isRead }
                } else {
                    feed.cachedItems
                }
                NotificationsUiState(
                    isGuest = false,
                    isLoading = false,
                    allItems = feed.cachedItems,
                    visibleItems = visible,
                    unreadCount = feed.cachedItems.count { !it.isRead },
                    filter = filter,
                    errorMessage = feed.message,
                    isMutating = isMutating
                )
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = NotificationsUiState(isLoading = true)
    )

    fun setFilter(filter: NotificationFilter) {
        filterState.value = filter
    }

    fun retry() {
        repository.retry()
    }

    fun onNotificationClicked(item: UserNotification) {
        viewModelScope.launch {
            if (!item.isRead) {
                repository.markAsRead(item.id)
            }
            _events.emit(NotificationsUiEvent.NavigateToTarget(item.toPushNavigationRequest()))
        }
    }

    fun markAsReadByDedupKey(dedupKey: String) {
        if (dedupKey.isBlank()) return
        viewModelScope.launch {
            repository.markAsReadByDedupKey(dedupKey)
        }
    }

    fun markAllAsRead() {
        if (mutatingState.value) return
        viewModelScope.launch {
            mutatingState.value = true
            val result = repository.markAllAsRead()
            mutatingState.value = false
            result.onSuccess { count ->
                if (count > 0) {
                    _events.emit(
                        NotificationsUiEvent.ShowMessage(
                            appLocaleManager.getString(R.string.notifications_marked_all_read)
                        )
                    )
                }
            }.onFailure { err ->
                _events.emit(
                    NotificationsUiEvent.ShowMessage(
                        message = NetworkErrorMapper.toFriendlyMessage(
                            throwable = err,
                            isOnline = networkMonitor.currentStatus().isOnline,
                            localeManager = appLocaleManager
                        ),
                        isError = true
                    )
                )
            }
        }
    }

    fun deleteNotification(notificationId: String) {
        if (mutatingState.value) return
        viewModelScope.launch {
            mutatingState.value = true
            val result = repository.deleteNotification(notificationId)
            mutatingState.value = false
            result.onSuccess {
                _events.emit(
                    NotificationsUiEvent.ShowMessage(
                        appLocaleManager.getString(R.string.notifications_deleted_single)
                    )
                )
            }.onFailure { err ->
                _events.emit(
                    NotificationsUiEvent.ShowMessage(
                        message = NetworkErrorMapper.toFriendlyMessage(
                            throwable = err,
                            isOnline = networkMonitor.currentStatus().isOnline,
                            localeManager = appLocaleManager
                        ),
                        isError = true
                    )
                )
            }
        }
    }

    fun deleteAllNotifications() {
        if (mutatingState.value) return
        viewModelScope.launch {
            mutatingState.value = true
            val result = repository.deleteAllNotifications()
            mutatingState.value = false
            result.onSuccess { count ->
                if (count > 0) {
                    _events.emit(
                        NotificationsUiEvent.ShowMessage(
                            appLocaleManager.getString(R.string.notifications_deleted_all)
                        )
                    )
                }
            }.onFailure { err ->
                _events.emit(
                    NotificationsUiEvent.ShowMessage(
                        message = NetworkErrorMapper.toFriendlyMessage(
                            throwable = err,
                            isOnline = networkMonitor.currentStatus().isOnline,
                            localeManager = appLocaleManager
                        ),
                        isError = true
                    )
                )
            }
        }
    }
}
