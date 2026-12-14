package ntu.ntth.grandsoniq.core.ui

import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.common.DateTimeUtils
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.ui.icons.GrandSoniqIcons
import ntu.ntth.grandsoniq.feature.player.service.QueueAddResult
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqDivider
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqElevated
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqOnAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqPanel
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextMuted
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextPrimary
import kotlin.math.abs
import kotlin.math.roundToInt

@Stable
internal class SongLongPressFeedbackState(
    val scale: Float,
    val isHighlighted: Boolean,
    val trigger: () -> Unit
)

/**
 * Tạo hiệu ứng phản hồi trực quan + rung nhẹ (HapticFeedback) khi người dùng nhấn giữ
 * để thêm nhanh bài hát vào hàng đợi.
 */
@Composable
internal fun rememberSongLongPressFeedback(
    onLongPressAdd: (() -> Unit)?
): SongLongPressFeedbackState? {
    if (onLongPressAdd == null) return null
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val scaleAnim = remember { Animatable(1f) }
    var highlightToken by remember { mutableIntStateOf(0) }
    var isHighlighted by remember { mutableStateOf(false) }
    val currentOnLongPress by rememberUpdatedState(onLongPressAdd)

    LaunchedEffect(highlightToken) {
        if (highlightToken > 0) {
            isHighlighted = true
            delay(550L)
            isHighlighted = false
        }
    }

    return remember(scaleAnim, isHighlighted) {
        SongLongPressFeedbackState(
            scale = scaleAnim.value,
            isHighlighted = isHighlighted,
            trigger = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                highlightToken++
                scope.launch {
                    scaleAnim.animateTo(0.965f, tween(80, easing = FastOutLinearInEasing))
                    scaleAnim.animateTo(1f, spring(stiffness = Spring.StiffnessMediumLow))
                }
                currentOnLongPress()
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun Modifier.songRowInteractive(
    onClick: () -> Unit,
    feedback: SongLongPressFeedbackState?,
    shape: Shape = RoundedCornerShape(10.dp),
    enabled: Boolean = true
): Modifier {
    val highlightAlpha = if (feedback?.isHighlighted == true) 1f else 0f
    val borderColor by animateColorAsState(
        targetValue = GrandSoniqAccent.copy(alpha = 0.7f * highlightAlpha),
        animationSpec = tween(220),
        label = "song_long_press_border"
    )
    val bgTint by animateColorAsState(
        targetValue = GrandSoniqAccent.copy(alpha = 0.12f * highlightAlpha),
        animationSpec = tween(220),
        label = "song_long_press_tint"
    )
    val baseModifier = this
        .graphicsLayer {
            val s = feedback?.scale ?: 1f
            scaleX = s
            scaleY = s
        }
        .clip(shape)
        .background(bgTint)
        .then(
            if (highlightAlpha > 0f) Modifier.border(1.dp, borderColor, shape) else Modifier
        )

    return if (feedback != null) {
        baseModifier.combinedClickable(
            enabled = enabled,
            onClick = onClick,
            onLongClick = feedback.trigger
        )
    } else {
        baseModifier.clickable(
            enabled = enabled,
            onClick = onClick
        )
    }
}

/**
 * Container hỗ trợ vuốt ngang trái/phải để chuyển đổi giữa giao diện bài hát mặc định
 * và dải tùy chọn hiển thị/thao tác nhanh cho bài hát đó (không tự động thêm vào hàng đợi khi vuốt).
 */
@Composable
fun SongSwipeOptionsRow(
    song: Song,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onPlayClick: (() -> Unit)? = null,
    onAddToQueue: (() -> Unit)? = null,
    onMoreClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val switchThresholdPx = with(density) { 44.dp.toPx() }
    val maxPreviewDragPx = with(density) { 76.dp.toPx() }

    val dragOffsetX = remember { Animatable(0f) }
    var activeTab by rememberSaveable(song.id) { mutableIntStateOf(0) }
    var swipeDir by remember { mutableIntStateOf(1) }

    val currentEnabled by rememberUpdatedState(enabled)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .pointerInput(currentEnabled) {
                if (!currentEnabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var startedHorizontal = false
                    val drag = awaitHorizontalTouchSlopOrCancellation(down.id) { change, overSlop ->
                        if (abs(overSlop) > 0f) {
                            startedHorizontal = true
                            change.consume()
                            val clamped = overSlop.coerceIn(-maxPreviewDragPx, maxPreviewDragPx)
                            scope.launch { dragOffsetX.snapTo(clamped) }
                        }
                    }
                    if (drag == null || !startedHorizontal) return@awaitEachGesture

                    val completed = horizontalDrag(drag.id) { change ->
                        val deltaX = change.positionChange().x
                        change.consume()
                        val next = (dragOffsetX.value + deltaX).coerceIn(-maxPreviewDragPx, maxPreviewDragPx)
                        scope.launch { dragOffsetX.snapTo(next) }
                    }

                    val finalOffset = dragOffsetX.value
                    scope.launch {
                        if (completed && abs(finalOffset) >= switchThresholdPx) {
                            swipeDir = if (finalOffset < 0f) 1 else -1
                            activeTab = if (activeTab == 0) 1 else 0
                        }
                        dragOffsetX.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
                    }
                }
            }
    ) {
        AnimatedContent(
            targetState = activeTab,
            transitionSpec = {
                val enterOffset = if (swipeDir >= 0) { w: Int -> w / 3 } else { w: Int -> -w / 3 }
                val exitOffset = if (swipeDir >= 0) { w: Int -> -w / 3 } else { w: Int -> w / 3 }
                (slideInHorizontally(tween(220, easing = LinearOutSlowInEasing), initialOffsetX = enterOffset) +
                    fadeIn(tween(180)))
                    .togetherWith(
                        slideOutHorizontally(tween(180, easing = FastOutSlowInEasing), targetOffsetX = exitOffset) +
                            fadeOut(tween(140))
                    ) using SizeTransform(clip = false)
            },
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset((dragOffsetX.value * 0.45f).roundToInt(), 0) },
            label = "song_row_tab_switch"
        ) { tab ->
            if (tab == 0) {
                content()
            } else {
                SongQuickOptionsStrip(
                    song = song,
                    onPlayClick = {
                        activeTab = 0
                        onPlayClick?.invoke()
                    },
                    onAddToQueue = onAddToQueue?.let { addAction ->
                        {
                            addAction()
                            activeTab = 0
                        }
                    },
                    onMoreClick = onMoreClick?.let { moreAction ->
                        {
                            activeTab = 0
                            moreAction()
                        }
                    },
                    onBackToSong = { activeTab = 0 }
                )
            }
        }
    }
}

@Composable
private fun SongQuickOptionsStrip(
    song: Song,
    onPlayClick: () -> Unit,
    onAddToQueue: (() -> Unit)?,
    onMoreClick: (() -> Unit)?,
    onBackToSong: () -> Unit
) {
    val metaParts = remember(song) {
        buildList {
            if (song.genre.isNotBlank()) add(song.genre)
            if (song.duration > 0L) add(DateTimeUtils.formatTrackDuration(song.duration))
        }.joinToString(" · ")
    }
    Surface(
        color = GrandSoniqPanel,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, GrandSoniqDivider),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onBackToSong,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    imageVector = GrandSoniqIcons.Back,
                    contentDescription = stringResource(R.string.song_swipe_back),
                    tint = GrandSoniqTextMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.title.ifBlank { song.id },
                    color = GrandSoniqTextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (metaParts.isNotBlank()) {
                    Text(
                        text = metaParts,
                        color = GrandSoniqTextMuted,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            QuickStripChip(
                icon = GrandSoniqIcons.Play,
                label = stringResource(R.string.song_swipe_play),
                containerColor = GrandSoniqAccent,
                contentColor = GrandSoniqOnAccent,
                onClick = onPlayClick
            )
            if (onAddToQueue != null) {
                QuickStripChip(
                    icon = GrandSoniqIcons.QueueMusic,
                    label = stringResource(R.string.song_swipe_queue),
                    containerColor = GrandSoniqElevated,
                    contentColor = GrandSoniqTextPrimary,
                    onClick = onAddToQueue
                )
            }
            if (onMoreClick != null) {
                IconButton(
                    onClick = onMoreClick,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(GrandSoniqElevated)
                ) {
                    Icon(
                        imageVector = GrandSoniqIcons.MoreVert,
                        contentDescription = stringResource(R.string.song_swipe_options),
                        tint = GrandSoniqTextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickStripChip(
    icon: ImageVector,
    label: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = containerColor,
        shape = RoundedCornerShape(50)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                color = contentColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

/**
 * Giữ chữ ký tương thích ngược nếu có caller cũ; không tự động thêm hàng đợi khi vuốt.
 */
@Composable
fun SwipeToQueueRow(
    onSwipeToQueue: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit
) {
    Box(modifier = modifier.fillMaxWidth()) {
        content()
    }
}

suspend fun showQueueAddedSnackbar(
    context: Context,
    snackbarHostState: SnackbarHostState,
    song: Song,
    result: QueueAddResult,
    onUndo: () -> Unit
) {
    val (message, type, actionLabel) = when (result) {
        QueueAddResult.ADDED_TO_QUEUE -> Triple(
            context.getString(R.string.queue_added),
            FeedbackType.SUCCESS,
            context.getString(R.string.common_undo)
        )
        QueueAddResult.STARTED_PLAYBACK -> Triple(
            context.getString(R.string.queue_started_playback, song.title),
            FeedbackType.INFO,
            null
        )
        QueueAddResult.ALREADY_IN_QUEUE -> Triple(
            context.getString(R.string.queue_already_in_queue, song.title),
            FeedbackType.WARNING,
            null
        )
    }
    val snackbarResult = snackbarHostState.showFeedback(
        message = message,
        type = type,
        actionLabel = actionLabel
    )
    if (snackbarResult == SnackbarResult.ActionPerformed && result == QueueAddResult.ADDED_TO_QUEUE) {
        onUndo()
    }
}
