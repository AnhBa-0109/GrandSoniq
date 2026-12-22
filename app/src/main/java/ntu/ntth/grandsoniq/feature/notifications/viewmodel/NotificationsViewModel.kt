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
import ntu.ntth.grandsoniq.core.notifications.FollowedArtistReleaseMonitor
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
    val isMutating: Boolean = false,
    val isSelectionMode: Boolean = false,
    val selectedIds: Set<String> = emptySet()
)

internal sealed interface NotificationsUiEvent {
    data class ShowMessage(val message: String, val isError: Boolean = false) : NotificationsUiEvent
    data class NavigateToTarget(val request: PushNavigationRequest) : NotificationsUiEvent
}

@HiltViewModel
internal class NotificationsViewModel @Inject constructor(
    private val repository: UserNotificationRepository,
    private val networkMonitor: NetworkMonitor,
    private val appLocaleManager: AppLocaleManager,
    private val releaseMonitor: FollowedArtistReleaseMonitor
) : ViewModel() {

    init {
        releaseMonitor.refreshIfNeeded()
    }

    private val filterState = MutableStateFlow(NotificationFilter.ALL)
    private val mutatingState = MutableStateFlow(false)
    private val selectionModeState = MutableStateFlow(false)
    private val selectedIdsState = MutableStateFlow<Set<String>>(emptySet())

    private val _events = MutableSharedFlow<NotificationsUiEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<NotificationsUiEvent> = _events.asSharedFlow()

    val unreadCount: StateFlow<Int> = repository.unreadCount

    val uiState: StateFlow<NotificationsUiState> = combine(
        repository.feedState,
        filterState,
        mutatingState,
        selectionModeState,
        selectedIdsState
    ) { feed, filter, isMutating, isSelectionMode, rawSelectedIds ->
        when (feed) {
            NotificationFeedState.Guest -> NotificationsUiState(
                isGuest = true,
                isLoading = false,
                filter = filter
            )
            NotificationFeedState.Loading -> NotificationsUiState(
                isGuest = false,
                isLoading = true,
                filter = filter,
                isMutating = isMutating
            )
            is NotificationFeedState.Success -> {
                val validIds = feed.items.mapTo(HashSet()) { it.id }
                val activeSelected = rawSelectedIds.filterTo(HashSet()) { it in validIds }
                val visible = filterItems(feed.items, filter)
                NotificationsUiState(
                    isGuest = false,
                    isLoading = false,
                    allItems = feed.items,
                    visibleItems = visible,
                    unreadCount = feed.items.count { !it.isRead },
                    filter = filter,
                    errorMessage = null,
                    isMutating = isMutating,
                    isSelectionMode = isSelectionMode && feed.items.isNotEmpty(),
                    selectedIds = if (isSelectionMode) activeSelected else emptySet()
                )
            }
            is NotificationFeedState.Error -> {
                val validIds = feed.cachedItems.mapTo(HashSet()) { it.id }
                val activeSelected = rawSelectedIds.filterTo(HashSet()) { it in validIds }
                val visible = filterItems(feed.cachedItems, filter)
                NotificationsUiState(
                    isGuest = false,
                    isLoading = false,
                    allItems = feed.cachedItems,
                    visibleItems = visible,
                    unreadCount = feed.cachedItems.count { !it.isRead },
                    filter = filter,
                    errorMessage = feed.message,
                    isMutating = isMutating,
                    isSelectionMode = isSelectionMode && feed.cachedItems.isNotEmpty(),
                    selectedIds = if (isSelectionMode) activeSelected else emptySet()
                )
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = NotificationsUiState(isLoading = true)
    )

    private fun filterItems(
        items: List<UserNotification>,
        filter: NotificationFilter
    ): List<UserNotification> = if (filter == NotificationFilter.UNREAD) {
        items.filter { !it.isRead }
    } else {
        items
    }

    fun setFilter(filter: NotificationFilter) {
        filterState.value = filter
    }

    fun retry() {
        repository.retry()
        releaseMonitor.refreshIfNeeded(retry = true)
    }

    fun enterSelectionMode(initialId: String? = null) {
        selectionModeState.value = true
        if (!initialId.isNullOrBlank()) {
            selectedIdsState.value = selectedIdsState.value + initialId
        }
    }

    fun exitSelectionMode() {
        selectionModeState.value = false
        selectedIdsState.value = emptySet()
    }

    fun toggleSelection(notificationId: String) {
        val current = selectedIdsState.value
        selectedIdsState.value = if (notificationId in current) {
            current - notificationId
        } else {
            current + notificationId
        }
    }

    fun toggleSelectAllVisible() {
        val visibleIds = uiState.value.visibleItems.map { it.id }.toSet()
        if (visibleIds.isEmpty()) return
        val current = selectedIdsState.value
        selectedIdsState.value = if (visibleIds.all { it in current }) {
            current - visibleIds
        } else {
            current + visibleIds
        }
    }

    fun onNotificationClicked(item: UserNotification) {
        if (selectionModeState.value) {
            toggleSelection(item.id)
            return
        }
        viewModelScope.launch {
            _events.emit(NotificationsUiEvent.NavigateToTarget(item.toPushNavigationRequest()))
            if (!item.isRead) {
                repository.markAsRead(item.id).onFailure { err ->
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

    fun markAsReadByDedupKey(dedupKey: String) {
        if (dedupKey.isBlank()) return
        viewModelScope.launch {
            repository.markAsReadByDedupKey(dedupKey)
        }
    }

    fun markSelectedRead(isRead: Boolean) {
        val targetIds = uiState.value.selectedIds
        if (mutatingState.value || targetIds.isEmpty()) return
        viewModelScope.launch {
            mutatingState.value = true
            val result = repository.markNotificationsRead(targetIds, isRead = isRead)
            mutatingState.value = false
            result.onSuccess { updatedCount ->
                exitSelectionMode()
                if (updatedCount > 0) {
                    val resId = if (isRead) {
                        R.string.notifications_marked_selected_read
                    } else {
                        R.string.notifications_marked_selected_unread
                    }
                    _events.emit(
                        NotificationsUiEvent.ShowMessage(
                            appLocaleManager.getString(resId, updatedCount)
                        )
                    )
                }
            }.onFailure { err ->
                emitFriendlyError(err)
            }
        }
    }

    fun deleteSelectedNotifications() {
        val targetIds = uiState.value.selectedIds
        if (mutatingState.value || targetIds.isEmpty()) return
        viewModelScope.launch {
            mutatingState.value = true
            val result = repository.deleteNotifications(targetIds)
            mutatingState.value = false
            result.onSuccess { deletedCount ->
                exitSelectionMode()
                if (deletedCount > 0) {
                    _events.emit(
                        NotificationsUiEvent.ShowMessage(
                            appLocaleManager.getString(R.string.notifications_deleted_selected, deletedCount)
                        )
                    )
                }
            }.onFailure { err ->
                emitFriendlyError(err)
            }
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
                emitFriendlyError(err)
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
                emitFriendlyError(err)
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
                exitSelectionMode()
                if (count > 0) {
                    _events.emit(
                        NotificationsUiEvent.ShowMessage(
                            appLocaleManager.getString(R.string.notifications_deleted_all)
                        )
                    )
                }
            }.onFailure { err ->
                emitFriendlyError(err)
            }
        }
    }

    private suspend fun emitFriendlyError(err: Throwable) {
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
