package ntu.ntth.grandsoniq.feature.notifications.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTheme
import ntu.ntth.grandsoniq.ui.theme.HomeDesign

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

@Composable
internal fun NotificationsScreen(
    state: NotificationsUiState,
    onBack: () -> Unit,
    onOpenAuth: () -> Unit,
    onRetry: () -> Unit,
    onSelectFilter: (NotificationFilter) -> Unit,
    onClickNotification: (UserNotification) -> Unit,
    onMarkAllAsRead: () -> Unit,
    onDeleteNotification: (String) -> Unit,
    onDeleteAllNotifications: () -> Unit
) {
    var confirmClearAll by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
    ) {
        NotificationsTopBar(
            unreadCount = state.unreadCount,
            hasAnyItems = state.allItems.isNotEmpty(),
            isMutating = state.isMutating,
            onBack = onBack,
            onMarkAllAsRead = onMarkAllAsRead,
            onRequestClearAll = { confirmClearAll = true }
        )

        if (!state.isGuest && !state.isLoading && state.allItems.isNotEmpty()) {
            NotificationFilterRow(
                selected = state.filter,
                totalCount = state.allItems.size,
                unreadCount = state.unreadCount,
                onSelect = onSelectFilter
            )
        }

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
                        bottom = 32.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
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
                        NotificationHistoryCard(
                            item = item,
                            enabled = !state.isMutating,
                            onClick = { onClickNotification(item) },
                            onDelete = { onDeleteNotification(item.id) }
                        )
                    }
                }
            }
        }
    }

    if (confirmClearAll) {
        AlertDialog(
            onDismissRequest = { confirmClearAll = false },
            containerColor = HomeDesign.Surface,
            titleContentColor = HomeDesign.Text,
            textContentColor = HomeDesign.Muted,
            title = {
                Text(
                    text = stringResource(R.string.notifications_clear_all_title),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(stringResource(R.string.notifications_clear_all_message))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmClearAll = false
                        onDeleteAllNotifications()
                    }
                ) {
                    Text(
                        text = stringResource(R.string.notifications_clear_all_confirm),
                        color = HomeDesign.Coral,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearAll = false }) {
                    Text(
                        text = stringResource(R.string.common_cancel),
                        color = HomeDesign.Text
                    )
                }
            }
        )
    }
}

@Composable
private fun NotificationsTopBar(
    unreadCount: Int,
    hasAnyItems: Boolean,
    isMutating: Boolean,
    onBack: () -> Unit,
    onMarkAllAsRead: () -> Unit,
    onRequestClearAll: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.common_back),
                tint = HomeDesign.Text
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.notifications_title),
                    color = HomeDesign.Text,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (unreadCount > 0) {
                    Surface(
                        color = HomeDesign.Lime,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = stringResource(R.string.notifications_unread_badge_count, unreadCount),
                            color = HomeDesign.OnLime,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
        if (unreadCount > 0) {
            IconButton(
                onClick = onMarkAllAsRead,
                enabled = !isMutating
            ) {
                Icon(
                    imageVector = Icons.Outlined.DoneAll,
                    contentDescription = stringResource(R.string.notifications_mark_all_read),
                    tint = HomeDesign.Lime
                )
            }
        }
        if (hasAnyItems) {
            IconButton(
                onClick = onRequestClearAll,
                enabled = !isMutating
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteSweep,
                    contentDescription = stringResource(R.string.notifications_clear_all),
                    tint = HomeDesign.Muted
                )
            }
        }
    }
}

@Composable
private fun NotificationFilterRow(
    selected: NotificationFilter,
    totalCount: Int,
    unreadCount: Int,
    onSelect: (NotificationFilter) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = HomeDesign.Gutter, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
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
}

@Composable
private fun FilterChipPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val bgColor = if (selected) HomeDesign.Lime else HomeDesign.Surface
    val fgColor = if (selected) HomeDesign.OnLime else HomeDesign.Text
    val borderColor = if (selected) HomeDesign.Lime else HomeDesign.Outline
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(50))
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp)
    ) {
        Text(
            text = label,
            color = fgColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun NotificationHistoryCard(
    item: UserNotification,
    enabled: Boolean,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val isUnread = !item.isRead
    val cardBg = if (isUnread) Color(0xFF1D261F) else HomeDesign.Surface.copy(alpha = 0.65f)
    val cardBorder = if (isUnread) HomeDesign.Lime.copy(alpha = 0.42f) else HomeDesign.Outline
    val timeLabel = remember(item.createdAtMs, context) {
        DateTimeUtils.formatRelativeTime(context, item.createdAtMs)
    }
    val categoryVisual = remember(item.category) { resolveCategoryVisual(item.category) }
    val actionHint = resolveActionHint(item)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(cardBg)
            .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .alpha(if (isUnread) 1f else 0.80f)
            .padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 6.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(categoryVisual.tint.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = categoryVisual.icon,
                contentDescription = null,
                tint = categoryVisual.tint,
                modifier = Modifier.size(21.dp)
            )
            if (isUnread) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(HomeDesign.Lime)
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = stringResource(categoryVisual.labelRes),
                    color = categoryVisual.tint,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                if (timeLabel.isNotBlank()) {
                    Text(
                        text = "• $timeLabel",
                        color = HomeDesign.Muted,
                        fontSize = 11.sp,
                        maxLines = 1
                    )
                }
            }

            Text(
                text = item.title,
                color = HomeDesign.Text,
                fontSize = 14.sp,
                lineHeight = 19.sp,
                fontWeight = if (isUnread) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (item.body.isNotBlank()) {
                Text(
                    text = item.body,
                    color = if (isUnread) HomeDesign.Text.copy(alpha = 0.86f) else HomeDesign.Muted,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (actionHint != null) {
                Text(
                    text = actionHint,
                    color = HomeDesign.Lime,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }

        IconButton(
            onClick = onDelete,
            enabled = enabled,
            modifier = Modifier.size(32.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = stringResource(R.string.notifications_delete_item),
                tint = HomeDesign.Muted,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun InlineSyncErrorBanner(
    message: String,
    onRetry: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(HomeDesign.Coral.copy(alpha = 0.14f))
            .border(1.dp, HomeDesign.Coral.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = message,
            color = HomeDesign.Text,
            fontSize = 12.sp,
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
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(HomeDesign.Surface),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Notifications,
                contentDescription = null,
                tint = HomeDesign.Lime,
                modifier = Modifier.size(30.dp)
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.notifications_guest_title),
            color = HomeDesign.Text,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.notifications_guest_subtitle),
            color = HomeDesign.Muted,
            fontSize = 13.sp,
            lineHeight = 19.sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = onOpenAuth,
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.buttonColors(
                containerColor = HomeDesign.Lime,
                contentColor = HomeDesign.OnLime
            )
        ) {
            Text(
                text = stringResource(R.string.notifications_sign_in),
                fontWeight = FontWeight.Bold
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
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(HomeDesign.Surface),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.NotificationsOff,
                contentDescription = null,
                tint = HomeDesign.Muted,
                modifier = Modifier.size(28.dp)
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(
                if (isUnreadFilter) R.string.notifications_empty_unread_title
                else R.string.notifications_empty_title
            ),
            color = HomeDesign.Text,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(
                if (isUnreadFilter) R.string.notifications_empty_unread_subtitle
                else R.string.notifications_empty_subtitle
            ),
            color = HomeDesign.Muted,
            fontSize = 13.sp,
            lineHeight = 19.sp,
            textAlign = TextAlign.Center
        )
        if (isUnreadFilter) {
            Spacer(Modifier.height(14.dp))
            TextButton(onClick = onShowAll) {
                Text(
                    text = stringResource(R.string.notifications_view_all),
                    color = HomeDesign.Lime,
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
        modifier = modifier.padding(horizontal = HomeDesign.Gutter, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        repeat(5) {
            SkeletonBox(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp),
                shape = RoundedCornerShape(16.dp),
                shimmerProgress = shimmer
            )
        }
    }
}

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
        )
    )
    GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
        Box(modifier = Modifier.fillMaxSize().homeBackdrop()) {
            NotificationsScreen(
                state = NotificationsUiState(
                    isLoading = false,
                    allItems = sampleItems,
                    visibleItems = sampleItems,
                    unreadCount = 1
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
