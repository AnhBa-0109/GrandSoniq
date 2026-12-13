package ntu.ntth.grandsoniq.feature.notifications.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.MarkEmailRead
import androidx.compose.material.icons.outlined.MarkEmailUnread
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.common.DateTimeUtils
import ntu.ntth.grandsoniq.core.model.UserNotification
import ntu.ntth.grandsoniq.core.notifications.NotificationTextLocalizer
import ntu.ntth.grandsoniq.core.notifications.PushNavigationRequest
import ntu.ntth.grandsoniq.core.notifications.PushNotificationCategory
import ntu.ntth.grandsoniq.core.ui.ErrorStateView
import ntu.ntth.grandsoniq.core.ui.FeedbackType
import ntu.ntth.grandsoniq.core.ui.GrandSoniqSnackbarHost
import ntu.ntth.grandsoniq.core.ui.SkeletonBox
import ntu.ntth.grandsoniq.core.ui.homeBackdrop
import ntu.ntth.grandsoniq.core.ui.rememberShimmerProgress
import ntu.ntth.grandsoniq.core.ui.showFeedback
import ntu.ntth.grandsoniq.feature.notifications.viewmodel.NotificationFilter
import ntu.ntth.grandsoniq.feature.notifications.viewmodel.NotificationsUiEvent
import ntu.ntth.grandsoniq.feature.notifications.viewmodel.NotificationsUiState
import ntu.ntth.grandsoniq.feature.notifications.viewmodel.NotificationsViewModel
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqPanel
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTheme
import ntu.ntth.grandsoniq.ui.theme.HomeDesign

// ───────────────────────────── Route ─────────────────────────────

@Composable
internal fun NotificationsRoute(
    onBack: () -> Unit,
    onOpenAuth: () -> Unit,
    onNavigateToTarget: (PushNavigationRequest) -> Unit,
    viewModel: NotificationsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is NotificationsUiEvent.ShowMessage -> {
                    snackbarHostState.showFeedback(
                        message = event.message,
                        type = if (event.isError) FeedbackType.ERROR else FeedbackType.SUCCESS
                    )
                }
                is NotificationsUiEvent.NavigateToTarget -> {
                    onNavigateToTarget(event.request)
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .homeBackdrop()
    ) {
        NotificationsScreen(
            state = state,
            onBack = onBack,
            onOpenAuth = onOpenAuth,
            onRetry = viewModel::retry,
            onSelectFilter = viewModel::setFilter,
            onClickNotification = viewModel::onNotificationClicked,
            onLongClickNotification = { viewModel.enterSelectionMode(it.id) },
            onEnterSelectionMode = { viewModel.enterSelectionMode() },
            onExitSelectionMode = viewModel::exitSelectionMode,
            onToggleSelection = viewModel::toggleSelection,
            onToggleSelectAllVisible = viewModel::toggleSelectAllVisible,
            onMarkSelectedRead = { viewModel.markSelectedRead(isRead = true) },
            onMarkSelectedUnread = { viewModel.markSelectedRead(isRead = false) },
            onDeleteSelected = viewModel::deleteSelectedNotifications,
            onMarkAllAsRead = viewModel::markAllAsRead,
            onDeleteNotification = viewModel::deleteNotification,
            onDeleteAllNotifications = viewModel::deleteAllNotifications
        )

        GrandSoniqSnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .safeDrawingPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        )
    }
}

// ───────────────────────────── Screen ─────────────────────────────

@Composable
internal fun NotificationsScreen(
    state: NotificationsUiState,
    onBack: () -> Unit,
    onOpenAuth: () -> Unit,
    onRetry: () -> Unit,
    onSelectFilter: (NotificationFilter) -> Unit,
    onClickNotification: (UserNotification) -> Unit,
    onLongClickNotification: (UserNotification) -> Unit = {},
    onEnterSelectionMode: () -> Unit = {},
    onExitSelectionMode: () -> Unit = {},
    onToggleSelection: (String) -> Unit = {},
    onToggleSelectAllVisible: () -> Unit = {},
    onMarkSelectedRead: () -> Unit = {},
    onMarkSelectedUnread: () -> Unit = {},
    onDeleteSelected: () -> Unit = {},
    onMarkAllAsRead: () -> Unit,
    onDeleteNotification: (String) -> Unit,
    onDeleteAllNotifications: () -> Unit
) {
    var confirmClearAll by remember { mutableStateOf(false) }
    var confirmDeleteSelected by remember { mutableStateOf(false) }

    BackHandler(enabled = state.isSelectionMode) {
        onExitSelectionMode()
    }

    val allVisibleSelected = state.visibleItems.isNotEmpty() &&
        state.visibleItems.all { it.id in state.selectedIds }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
    ) {
        if (state.isSelectionMode) {
            NotificationsSelectionTopBar(
                selectedCount = state.selectedIds.size,
                allVisibleSelected = allVisibleSelected,
                hasVisibleItems = state.visibleItems.isNotEmpty(),
                isMutating = state.isMutating,
                onExitSelectionMode = onExitSelectionMode,
                onToggleSelectAllVisible = onToggleSelectAllVisible
            )
        } else {
            NotificationsTopBar(
                unreadCount = state.unreadCount,
                hasAnyItems = state.allItems.isNotEmpty(),
                isMutating = state.isMutating,
                onBack = onBack,
                onEnterSelectionMode = onEnterSelectionMode,
                onMarkAllAsRead = onMarkAllAsRead,
                onRequestClearAll = { confirmClearAll = true }
            )
        }

        if (!state.isGuest && !state.isLoading && state.allItems.isNotEmpty()) {
            NotificationFilterRow(
                selected = state.filter,
                totalCount = state.allItems.size,
                unreadCount = state.unreadCount,
                isSelectionMode = state.isSelectionMode,
                onSelect = onSelectFilter,
                onEnterSelectionMode = onEnterSelectionMode
            )
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when {
                state.isGuest -> {
                    NotificationsGuestState(
                        onOpenAuth = onOpenAuth,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                state.isLoading -> {
                    NotificationsLoadingSkeleton(modifier = Modifier.fillMaxSize())
                }
                state.errorMessage != null && state.allItems.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        ErrorStateView(
                            message = state.errorMessage,
                            onRetry = onRetry,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                state.visibleItems.isEmpty() -> {
                    NotificationsEmptyState(
                        isUnreadFilter = state.filter == NotificationFilter.UNREAD && state.allItems.isNotEmpty(),
                        onShowAll = { onSelectFilter(NotificationFilter.ALL) },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = HomeDesign.Gutter,
                            end = HomeDesign.Gutter,
                            top = 8.dp,
                            bottom = if (state.isSelectionMode) 110.dp else 32.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (state.errorMessage != null) {
                            item(key = "sync_error_banner") {
                                InlineSyncErrorBanner(
                                    message = state.errorMessage,
                                    onRetry = onRetry
                                )
                            }
                        }

                        items(state.visibleItems, key = { it.id }) { item ->
                            SwipeToDeleteContainer(
                                enabled = !state.isSelectionMode && !state.isMutating,
                                onDelete = { onDeleteNotification(item.id) }
                            ) {
                                NotificationHistoryCard(
                                    item = item,
                                    isSelectionMode = state.isSelectionMode,
                                    isChecked = item.id in state.selectedIds,
                                    enabled = !state.isMutating,
                                    onClick = { onClickNotification(item) },
                                    onLongClick = { onLongClickNotification(item) },
                                    onToggleChecked = { onToggleSelection(item.id) }
                                )
                            }
                        }
                    }
                }
            }

            // Thanh hành động nổi (floating pill) khi chọn nhiều
            this@Column.AnimatedVisibility(
                visible = state.isSelectionMode && state.selectedIds.isNotEmpty(),
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                val selectedItems = state.allItems.filter { it.id in state.selectedIds }
                NotificationsSelectionActionBar(
                    selectedCount = state.selectedIds.size,
                    hasSelectedUnread = selectedItems.any { !it.isRead },
                    hasSelectedRead = selectedItems.any { it.isRead },
                    isMutating = state.isMutating,
                    onMarkSelectedRead = onMarkSelectedRead,
                    onMarkSelectedUnread = onMarkSelectedUnread,
                    onRequestDeleteSelected = { confirmDeleteSelected = true }
                )
            }
        }
    }

    if (confirmClearAll) {
        ConfirmDialog(
            title = stringResource(R.string.notifications_clear_all_title),
            message = stringResource(R.string.notifications_clear_all_message),
            confirmLabel = stringResource(R.string.notifications_clear_all_confirm),
            onDismiss = { confirmClearAll = false },
            onConfirm = {
                confirmClearAll = false
                onDeleteAllNotifications()
            }
        )
    }

    if (confirmDeleteSelected) {
        val count = state.selectedIds.size
        ConfirmDialog(
            title = stringResource(R.string.notifications_delete_selected_title, count),
            message = stringResource(R.string.notifications_delete_selected_message, count),
            confirmLabel = stringResource(R.string.notifications_delete_selected_confirm),
            onDismiss = { confirmDeleteSelected = false },
            onConfirm = {
                confirmDeleteSelected = false
                onDeleteSelected()
            }
        )
    }
}

// ───────────────────────────── Dialog ─────────────────────────────

@Composable
private fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = GrandSoniqPanel,
        tonalElevation = 0.dp,
        titleContentColor = HomeDesign.Text,
        textContentColor = HomeDesign.Muted,
        icon = {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFE5484D).copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = null,
                    tint = Color(0xFFFF6B6B),
                    modifier = Modifier.size(26.dp)
                )
            }
        },
        title = {
            Text(
                text = title,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        },
        text = {
            Text(
                text = message,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFE5484D),
                    contentColor = Color.White
                )
            ) {
                Text(text = confirmLabel, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.common_cancel),
                    color = HomeDesign.Text,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    )
}

// ───────────────────────────── Top bars ─────────────────────────────

@Composable
private fun RoundIconButton(
    icon: ImageVector,
    contentDescription: String?,
    tint: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(HomeDesign.Surface)
            .border(1.dp, HomeDesign.Outline, CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) tint else tint.copy(alpha = 0.4f),
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun NotificationsTopBar(
    unreadCount: Int,
    hasAnyItems: Boolean,
    isMutating: Boolean,
    onBack: () -> Unit,
    onEnterSelectionMode: () -> Unit,
    onMarkAllAsRead: () -> Unit,
    onRequestClearAll: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = HomeDesign.Gutter, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        RoundIconButton(
            icon = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = stringResource(R.string.common_back),
            tint = HomeDesign.Text,
            onClick = onBack
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = stringResource(R.string.notifications_title),
                color = HomeDesign.Text,
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (unreadCount > 0) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(HomeDesign.Lime.copy(alpha = 0.14f))
                        .padding(horizontal = 9.dp, vertical = 3.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(HomeDesign.Lime)
                    )
                    Text(
                        text = stringResource(R.string.notifications_unread_badge_count, unreadCount),
                        color = HomeDesign.Lime,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        if (unreadCount > 0) {
            RoundIconButton(
                icon = Icons.Outlined.DoneAll,
                contentDescription = stringResource(R.string.notifications_mark_all_read),
                tint = HomeDesign.Lime,
                enabled = !isMutating,
                onClick = onMarkAllAsRead
            )
        }
        if (hasAnyItems) {
            RoundIconButton(
                icon = Icons.Outlined.Checklist,
                contentDescription = stringResource(R.string.notifications_select_mode),
                tint = HomeDesign.Text,
                enabled = !isMutating,
                onClick = onEnterSelectionMode
            )
            RoundIconButton(
                icon = Icons.Outlined.DeleteSweep,
                contentDescription = stringResource(R.string.notifications_clear_all),
                tint = HomeDesign.Muted,
                enabled = !isMutating,
                onClick = onRequestClearAll
            )
        }
    }
}

@Composable
private fun NotificationsSelectionTopBar(
    selectedCount: Int,
    allVisibleSelected: Boolean,
    hasVisibleItems: Boolean,
    isMutating: Boolean,
    onExitSelectionMode: () -> Unit,
    onToggleSelectAllVisible: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = HomeDesign.Gutter, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        RoundIconButton(
            icon = Icons.Outlined.Close,
            contentDescription = stringResource(R.string.notifications_exit_selection),
            tint = HomeDesign.Text,
            enabled = !isMutating,
            onClick = onExitSelectionMode
        )
        Text(
            text = stringResource(R.string.notifications_selected_count, selectedCount),
            color = HomeDesign.Text,
            fontSize = 20.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (hasVisibleItems) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(HomeDesign.Lime.copy(alpha = 0.14f))
                    .border(1.dp, HomeDesign.Lime.copy(alpha = 0.4f), RoundedCornerShape(50))
                    .clickable(enabled = !isMutating, role = Role.Button, onClick = onToggleSelectAllVisible)
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Text(
                    text = stringResource(
                        if (allVisibleSelected) R.string.notifications_deselect_all
                        else R.string.notifications_select_all
                    ),
                    color = HomeDesign.Lime,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
    }
}

// ───────────────────────────── Selection action bar ─────────────────────────────

@Composable
private fun NotificationsSelectionActionBar(
    selectedCount: Int,
    hasSelectedUnread: Boolean,
    hasSelectedRead: Boolean,
    isMutating: Boolean,
    onMarkSelectedRead: () -> Unit,
    onMarkSelectedUnread: () -> Unit,
    onRequestDeleteSelected: () -> Unit
) {
    Surface(
        color = Color(0xFF1C2420),
        shape = RoundedCornerShape(28.dp),
        tonalElevation = 8.dp,
        shadowElevation = 16.dp,
        modifier = Modifier
            .padding(horizontal = 20.dp, vertical = 14.dp)
            .fillMaxWidth()
            .border(1.dp, HomeDesign.Outline, RoundedCornerShape(28.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SelectionActionChip(
                icon = Icons.Outlined.MarkEmailRead,
                label = stringResource(R.string.notifications_action_mark_read),
                tint = HomeDesign.Lime,
                enabled = !isMutating && hasSelectedUnread,
                onClick = onMarkSelectedRead
            )
            SelectionActionChip(
                icon = Icons.Outlined.MarkEmailUnread,
                label = stringResource(R.string.notifications_action_mark_unread),
                tint = HomeDesign.Text,
                enabled = !isMutating && hasSelectedRead,
                onClick = onMarkSelectedUnread
            )
            SelectionActionChip(
                icon = Icons.Outlined.DeleteOutline,
                label = stringResource(R.string.notifications_action_delete_count, selectedCount),
                tint = HomeDesign.Coral,
                enabled = !isMutating && selectedCount > 0,
                onClick = onRequestDeleteSelected
            )
        }
    }
}

@Composable
private fun SelectionActionChip(
    icon: ImageVector,
    label: String,
    tint: Color,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val effectiveTint = if (enabled) tint else HomeDesign.Muted.copy(alpha = 0.45f)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = effectiveTint,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = label,
            color = effectiveTint,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

// ───────────────────────────── Filters ─────────────────────────────

@Composable
private fun NotificationFilterRow(
    selected: NotificationFilter,
    totalCount: Int,
    unreadCount: Int,
    isSelectionMode: Boolean,
    onSelect: (NotificationFilter) -> Unit,
    onEnterSelectionMode: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = HomeDesign.Gutter, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChipPill(
                label = stringResource(R.string.notifications_filter_all, totalCount),
                selected = selected == NotificationFilter.ALL,
                onClick = { onSelect(NotificationFilter.ALL) }
            )
            FilterChipPill(
                label = stringResource(R.string.notifications_filter_unread, unreadCount),
                selected = selected == NotificationFilter.UNREAD,
                onClick = { onSelect(NotificationFilter.UNREAD) }
            )
        }
        if (!isSelectionMode) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable(role = Role.Button, onClick = onEnterSelectionMode)
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Text(
                    text = stringResource(R.string.notifications_select_chip),
                    color = HomeDesign.Lime,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun FilterChipPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val bgColor by animateColorAsState(
        if (selected) HomeDesign.Lime else HomeDesign.Surface,
        label = "chipBg"
    )
    val fgColor by animateColorAsState(
        if (selected) HomeDesign.OnLime else HomeDesign.Text,
        label = "chipFg"
    )
    val borderColor by animateColorAsState(
        if (selected) HomeDesign.Lime else HomeDesign.Outline,
        label = "chipBorder"
    )
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(50))
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            color = fgColor,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

// ───────────────────────────── Notification card ─────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeToDeleteContainer(
    enabled: Boolean,
    onDelete: () -> Unit,
    content: @Composable () -> Unit
) {
    val currentOnDelete by rememberUpdatedState(onDelete)
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                currentOnDelete()
                true
            } else {
                false
            }
        }
    )

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = enabled,
        gesturesEnabled = enabled,
        backgroundContent = {
            if (dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(20.dp))
                        .background(HomeDesign.Coral.copy(alpha = 0.22f))
                        .padding(end = 24.dp),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = stringResource(R.string.notifications_delete_item),
                        tint = HomeDesign.Coral,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        },
        content = { content() }
    )
}

@Composable
private fun SelectionIndicator(checked: Boolean, enabled: Boolean) {
    val bg by animateColorAsState(
        if (checked) HomeDesign.Lime else Color.Transparent,
        label = "selBg"
    )
    val border by animateColorAsState(
        if (checked) HomeDesign.Lime else HomeDesign.Muted.copy(alpha = if (enabled) 0.8f else 0.4f),
        label = "selBorder"
    )
    Box(
        modifier = Modifier
            .size(24.dp)
            .clip(CircleShape)
            .background(bg)
            .border(2.dp, border, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (checked) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = HomeDesign.OnLime,
                modifier = Modifier.size(15.dp)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NotificationHistoryCard(
    item: UserNotification,
    isSelectionMode: Boolean,
    isChecked: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleChecked: () -> Unit
) {
    val context = LocalContext.current
    val isUnread = !item.isRead
    val shape = RoundedCornerShape(20.dp)

    val cardBrush: Brush = when {
        isSelectionMode && isChecked -> Brush.horizontalGradient(
            listOf(Color(0xFF283D2C), Color(0xFF1B2A1F))
        )
        isUnread -> Brush.horizontalGradient(
            listOf(Color(0xFF212E25), Color(0xFF171F1A))
        )
        else -> SolidColor(HomeDesign.Surface)
    }
    val cardBorder = when {
        isSelectionMode && isChecked -> HomeDesign.Lime
        isUnread -> HomeDesign.Lime.copy(alpha = 0.35f)
        else -> HomeDesign.Outline
    }
    val timeLabel = remember(item.createdAtMs, context) {
        DateTimeUtils.formatRelativeTime(context, item.createdAtMs)
    }
    val localizedText = remember(item.category, item.title, item.body, context) {
        NotificationTextLocalizer.localize(context, item)
    }
    val categoryVisual = remember(item.category) { resolveCategoryVisual(item.category) }
    val actionHint = resolveActionHint(item)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(cardBrush)
            .border(1.dp, cardBorder, shape)
            .combinedClickable(
                enabled = enabled,
                onClick = if (isSelectionMode) onToggleChecked else onClick,
                onLongClick = onLongClick
            )
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.Top
    ) {
        AnimatedVisibility(
            visible = isSelectionMode,
            enter = fadeIn() + expandHorizontally(),
            exit = fadeOut() + shrinkHorizontally()
        ) {
            Box(modifier = Modifier.padding(end = 12.dp, top = 12.dp)) {
                SelectionIndicator(checked = isChecked, enabled = enabled)
            }
        }

        // Ô icon "bìa album" mini
        Box(
            modifier = Modifier
                .size(50.dp)
                .clip(RoundedCornerShape(15.dp))
                .background(
                    Brush.linearGradient(
                        listOf(
                            categoryVisual.tint.copy(alpha = 0.34f),
                            categoryVisual.tint.copy(alpha = 0.08f)
                        )
                    )
                )
                .border(1.dp, categoryVisual.tint.copy(alpha = 0.25f), RoundedCornerShape(15.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = categoryVisual.icon,
                contentDescription = null,
                tint = categoryVisual.tint,
                modifier = Modifier.size(24.dp)
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = stringResource(categoryVisual.labelRes),
                    color = categoryVisual.tint,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                if (timeLabel.isNotBlank()) {
                    Text(
                        text = timeLabel,
                        color = HomeDesign.Muted,
                        fontSize = 11.sp,
                        maxLines = 1,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
                if (!isUnread) {
                    Icon(
                        imageVector = Icons.Outlined.DoneAll,
                        contentDescription = stringResource(R.string.notifications_status_read),
                        tint = HomeDesign.Muted,
                        modifier = Modifier.size(14.dp)
                    )
                }
                if (isUnread) {
                    Spacer(Modifier.weight(1f))
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(HomeDesign.Lime)
                    )
                }
            }

            Text(
                text = localizedText.title,
                color = HomeDesign.Text,
                fontSize = 15.sp,
                lineHeight = 20.sp,
                fontWeight = if (isUnread) FontWeight.ExtraBold else FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (localizedText.body.isNotBlank()) {
                Text(
                    text = localizedText.body,
                    color = if (isUnread) HomeDesign.Text.copy(alpha = 0.82f) else HomeDesign.Muted,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (actionHint != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(HomeDesign.Lime.copy(alpha = 0.12f))
                        .padding(start = 10.dp, end = 8.dp, top = 5.dp, bottom = 5.dp)
                ) {
                    Text(
                        text = actionHint,
                        color = HomeDesign.Lime,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = HomeDesign.Lime,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }
    }
}

// ───────────────────────────── States ─────────────────────────────

@Composable
private fun InlineSyncErrorBanner(
    message: String,
    onRetry: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(HomeDesign.Coral.copy(alpha = 0.14f))
            .border(1.dp, HomeDesign.Coral.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
            .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = message,
            color = HomeDesign.Text,
            fontSize = 12.sp,
            lineHeight = 17.sp,
            modifier = Modifier.weight(1f)
        )
        TextButton(onClick = onRetry) {
            Text(
                text = stringResource(R.string.common_retry),
                color = HomeDesign.Lime,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/** Vòng tròn icon có quầng sáng (glow) dùng chung cho Guest / Empty. */
@Composable
private fun GlowIconBadge(
    icon: ImageVector,
    tint: Color
) {
    Box(
        modifier = Modifier
            .size(132.dp)
            .background(
                Brush.radialGradient(
                    colors = listOf(tint.copy(alpha = 0.22f), Color.Transparent)
                ),
                CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(80.dp)
                .clip(CircleShape)
                .background(HomeDesign.Surface)
                .border(1.dp, tint.copy(alpha = 0.35f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(36.dp)
            )
        }
    }
}

@Composable
private fun NotificationsGuestState(
    onOpenAuth: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        GlowIconBadge(icon = Icons.Outlined.Notifications, tint = HomeDesign.Lime)
        Spacer(Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.notifications_guest_title),
            color = HomeDesign.Text,
            fontSize = 20.sp,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.notifications_guest_subtitle),
            color = HomeDesign.Muted,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = onOpenAuth,
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.buttonColors(
                containerColor = HomeDesign.Lime,
                contentColor = HomeDesign.OnLime
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
        ) {
            Text(
                text = stringResource(R.string.notifications_sign_in),
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}

@Composable
private fun NotificationsEmptyState(
    isUnreadFilter: Boolean,
    onShowAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        GlowIconBadge(icon = Icons.Outlined.NotificationsOff, tint = HomeDesign.Muted)
        Spacer(Modifier.height(12.dp))
        Text(
            text = stringResource(
                if (isUnreadFilter) R.string.notifications_empty_unread_title
                else R.string.notifications_empty_title
            ),
            color = HomeDesign.Text,
            fontSize = 19.sp,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(
                if (isUnreadFilter) R.string.notifications_empty_unread_subtitle
                else R.string.notifications_empty_subtitle
            ),
            color = HomeDesign.Muted,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            textAlign = TextAlign.Center
        )
        if (isUnreadFilter) {
            Spacer(Modifier.height(18.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(HomeDesign.Lime.copy(alpha = 0.14f))
                    .border(1.dp, HomeDesign.Lime.copy(alpha = 0.4f), RoundedCornerShape(50))
                    .clickable(role = Role.Button, onClick = onShowAll)
                    .padding(horizontal = 20.dp, vertical = 10.dp)
            ) {
                Text(
                    text = stringResource(R.string.notifications_view_all),
                    color = HomeDesign.Lime,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun NotificationsLoadingSkeleton(modifier: Modifier = Modifier) {
    val shimmer = rememberShimmerProgress()
    Column(
        modifier = modifier.padding(horizontal = HomeDesign.Gutter, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        repeat(5) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(HomeDesign.Surface)
                    .border(1.dp, HomeDesign.Outline, RoundedCornerShape(20.dp))
                    .padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SkeletonBox(
                    modifier = Modifier.size(50.dp),
                    shape = RoundedCornerShape(15.dp),
                    shimmerProgress = shimmer
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SkeletonBox(
                        modifier = Modifier
                            .fillMaxWidth(0.35f)
                            .height(11.dp),
                        shape = RoundedCornerShape(50),
                        shimmerProgress = shimmer
                    )
                    SkeletonBox(
                        modifier = Modifier
                            .fillMaxWidth(0.9f)
                            .height(15.dp),
                        shape = RoundedCornerShape(50),
                        shimmerProgress = shimmer
                    )
                    SkeletonBox(
                        modifier = Modifier
                            .fillMaxWidth(0.65f)
                            .height(12.dp),
                        shape = RoundedCornerShape(50),
                        shimmerProgress = shimmer
                    )
                }
            }
        }
    }
}

// ───────────────────────────── Helpers ─────────────────────────────

private data class NotificationCategoryVisual(
    val icon: ImageVector,
    val tint: Color,
    val labelRes: Int
)

private fun resolveCategoryVisual(category: PushNotificationCategory): NotificationCategoryVisual =
    when (category) {
        PushNotificationCategory.NEW_SONG -> NotificationCategoryVisual(
            icon = Icons.Rounded.MusicNote,
            tint = HomeDesign.Lime,
            labelRes = R.string.notifications_type_new_song
        )
        PushNotificationCategory.NEW_ALBUM -> NotificationCategoryVisual(
            icon = Icons.Rounded.Album,
            tint = HomeDesign.Lime,
            labelRes = R.string.notifications_type_new_album
        )
        PushNotificationCategory.PREMIUM -> NotificationCategoryVisual(
            icon = Icons.Rounded.AutoAwesome,
            tint = HomeDesign.Violet,
            labelRes = R.string.notifications_type_premium
        )
        PushNotificationCategory.SECURITY -> NotificationCategoryVisual(
            icon = Icons.Rounded.Security,
            tint = HomeDesign.Coral,
            labelRes = R.string.notifications_type_security
        )
        PushNotificationCategory.ACCOUNT -> NotificationCategoryVisual(
            icon = Icons.Rounded.Person,
            tint = Color(0xFF7FD4FF),
            labelRes = R.string.notifications_type_account
        )
        PushNotificationCategory.SYSTEM -> NotificationCategoryVisual(
            icon = Icons.Outlined.Campaign,
            tint = HomeDesign.Muted,
            labelRes = R.string.notifications_type_system
        )
    }

@Composable
private fun resolveActionHint(item: UserNotification): String? = when {
    item.songId.isNotBlank() -> stringResource(R.string.notifications_action_play_song)
    item.albumId.isNotBlank() -> stringResource(R.string.notifications_action_open_album)
    item.artistId.isNotBlank() -> stringResource(R.string.notifications_action_open_artist)
    item.playlistId.isNotBlank() -> stringResource(R.string.notifications_action_open_playlist)
    item.category == PushNotificationCategory.PREMIUM -> stringResource(R.string.notifications_action_open_premium)
    item.category == PushNotificationCategory.ACCOUNT ||
        item.category == PushNotificationCategory.SECURITY -> stringResource(R.string.notifications_action_open_account)
    else -> null
}

// ───────────────────────────── Preview ─────────────────────────────

@Preview(showBackground = true, backgroundColor = 0xFF111514)
@Composable
private fun NotificationsScreenPreview() {
    val sampleItems = listOf(
        UserNotification(
            id = "u1__new_song_1",
            category = PushNotificationCategory.NEW_SONG,
            title = "Sơn Tùng M-TP vừa phát hành bài hát mới",
            body = "Nghe ngay \"Đừng Làm Trái Tim Anh Đau\" trên GrandSoniq.",
            songId = "s1",
            isRead = false,
            createdAtMs = System.currentTimeMillis() - 5 * 60_000L
        ),
        UserNotification(
            id = "u1__premium_1",
            category = PushNotificationCategory.PREMIUM,
            title = "GrandSoniq Premium đã được kích hoạt",
            body = "Tận hưởng nghe nhạc Lossless và đồng bộ đa thiết bị.",
            isRead = true,
            createdAtMs = System.currentTimeMillis() - 3 * 3_600_000L
        ),
        UserNotification(
            id = "u1__security_1",
            category = PushNotificationCategory.SECURITY,
            title = "Đăng nhập từ thiết bị mới",
            body = "Nếu không phải bạn, hãy đổi mật khẩu ngay.",
            isRead = false,
            createdAtMs = System.currentTimeMillis() - 26 * 3_600_000L
        )
    )
    GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
        Box(modifier = Modifier.fillMaxSize().homeBackdrop()) {
            NotificationsScreen(
                state = NotificationsUiState(
                    isLoading = false,
                    allItems = sampleItems,
                    visibleItems = sampleItems,
                    unreadCount = 2,
                    isSelectionMode = false,
                    selectedIds = emptySet()
                ),
                onBack = {},
                onOpenAuth = {},
                onRetry = {},
                onSelectFilter = {},
                onClickNotification = {},
                onMarkAllAsRead = {},
                onDeleteNotification = {},
                onDeleteAllNotifications = {}
            )
        }
    }
}
