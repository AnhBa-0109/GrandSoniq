package ntu.ntth.grandsoniq.core.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.ui.PlayerSharedTransition.sharedPlayerArtist
import ntu.ntth.grandsoniq.core.ui.PlayerSharedTransition.sharedPlayerArtwork
import ntu.ntth.grandsoniq.core.ui.PlayerSharedTransition.sharedPlayerSurface
import ntu.ntth.grandsoniq.core.ui.PlayerSharedTransition.sharedPlayerTitle
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqBackground
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqDivider
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqPanel
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextMuted
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextPrimary
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTheme
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class MiniPlayerDragAxis {
    NONE,
    HORIZONTAL,
    VERTICAL_DOWN
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun MiniPlayerBar(
    song: Song,
    isPlaying: Boolean,
    progress: Float,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onPrevious: () -> Unit = {},
    onDismiss: () -> Unit = {},
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val horizontalThresholdPx = with(density) { 68.dp.toPx() }
    val maxHorizontalOffsetPx = with(density) { 120.dp.toPx() }
    val dismissThresholdPx = with(density) { 46.dp.toPx() }
    val maxVerticalOffsetPx = with(density) { 92.dp.toPx() }

    val offsetX = remember { Animatable(0f) }
    val offsetY = remember { Animatable(0f) }
    val contentAlpha = remember { Animatable(1f) }
    var slideDirection by remember { mutableIntStateOf(1) }
    var isDismissing by remember { mutableStateOf(false) }

    val currentOnNext by rememberUpdatedState(onNext)
    val currentOnPrevious by rememberUpdatedState(onPrevious)
    val currentOnDismiss by rememberUpdatedState(onDismiss)

    LaunchedEffect(song.id) {
        if (!isDismissing) {
            offsetX.snapTo(0f)
            offsetY.snapTo(0f)
            contentAlpha.snapTo(1f)
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(14.dp))
    ) {
        val showPrevHint = offsetX.value > 18f
        val showNextHint = offsetX.value < -18f
        val showDismissHint = offsetY.value > 14f

        if (showPrevHint || showNextHint || showDismissHint) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(GrandSoniqPanel.copy(alpha = 0.7f))
                    .padding(horizontal = 16.dp),
                contentAlignment = when {
                    showDismissHint -> Alignment.Center
                    showPrevHint -> Alignment.CenterStart
                    else -> Alignment.CenterEnd
                }
            ) {
                when {
                    showDismissHint -> Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = null,
                        tint = GrandSoniqTextMuted,
                        modifier = Modifier.size(20.dp)
                    )
                    showPrevHint -> Icon(
                        imageVector = Icons.Filled.SkipPrevious,
                        contentDescription = null,
                        tint = GrandSoniqAccent.copy(
                            alpha = (offsetX.value / horizontalThresholdPx).coerceIn(0.25f, 1f)
                        ),
                        modifier = Modifier.size(22.dp)
                    )
                    showNextHint -> Icon(
                        imageVector = Icons.Filled.SkipNext,
                        contentDescription = null,
                        tint = GrandSoniqAccent.copy(
                            alpha = (-offsetX.value / horizontalThresholdPx).coerceIn(0.25f, 1f)
                        ),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(offsetX.value.roundToInt(), offsetY.value.roundToInt()) }
                .graphicsLayer { alpha = contentAlpha.value }
                .sharedPlayerSurface(sharedTransitionScope, animatedVisibilityScope)
                .clip(RoundedCornerShape(14.dp))
                .background(GrandSoniqPanel)
                .pointerInput(Unit) {
                    var dragAxis = MiniPlayerDragAxis.NONE
                    detectDragGestures(
                        onDragStart = {
                            dragAxis = MiniPlayerDragAxis.NONE
                        },
                        onDragCancel = {
                            dragAxis = MiniPlayerDragAxis.NONE
                            scope.launch {
                                launch { offsetX.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow)) }
                                launch { offsetY.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow)) }
                                launch { contentAlpha.animateTo(1f, tween(150)) }
                            }
                        },
                        onDragEnd = {
                            val currentX = offsetX.value
                            val currentY = offsetY.value
                            val resolvedAxis = dragAxis
                            dragAxis = MiniPlayerDragAxis.NONE

                            scope.launch {
                                when (resolvedAxis) {
                                    MiniPlayerDragAxis.HORIZONTAL -> {
                                        if (currentX <= -horizontalThresholdPx) {
                                            slideDirection = 1
                                            offsetX.animateTo(-maxHorizontalOffsetPx * 0.45f, tween(90))
                                            currentOnNext()
                                            offsetX.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
                                        } else if (currentX >= horizontalThresholdPx) {
                                            slideDirection = -1
                                            offsetX.animateTo(maxHorizontalOffsetPx * 0.45f, tween(90))
                                            currentOnPrevious()
                                            offsetX.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
                                        } else {
                                            offsetX.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
                                        }
                                    }
                                    MiniPlayerDragAxis.VERTICAL_DOWN -> {
                                        if (currentY >= dismissThresholdPx) {
                                            isDismissing = true
                                            launch { offsetY.animateTo(maxVerticalOffsetPx, tween(160)) }
                                            contentAlpha.animateTo(0f, tween(160))
                                            currentOnDismiss()
                                            isDismissing = false
                                            offsetY.snapTo(0f)
                                            contentAlpha.snapTo(1f)
                                        } else {
                                            launch { offsetY.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow)) }
                                            contentAlpha.animateTo(1f, tween(150))
                                        }
                                    }
                                    MiniPlayerDragAxis.NONE -> Unit
                                }
                            }
                        },
                        onDrag = { change, dragAmount ->
                            if (isDismissing) return@detectDragGestures
                            if (dragAxis == MiniPlayerDragAxis.NONE) {
                                val dx = abs(dragAmount.x)
                                val dy = dragAmount.y
                                dragAxis = when {
                                    dy > abs(dragAmount.x) && dy > 2f -> MiniPlayerDragAxis.VERTICAL_DOWN
                                    dx >= abs(dragAmount.y) && dx > 2f -> MiniPlayerDragAxis.HORIZONTAL
                                    else -> MiniPlayerDragAxis.NONE
                                }
                            }
                            when (dragAxis) {
                                MiniPlayerDragAxis.HORIZONTAL -> {
                                    change.consume()
                                    val nextX = (offsetX.value + dragAmount.x)
                                        .coerceIn(-maxHorizontalOffsetPx, maxHorizontalOffsetPx)
                                    scope.launch { offsetX.snapTo(nextX) }
                                }
                                MiniPlayerDragAxis.VERTICAL_DOWN -> {
                                    change.consume()
                                    val nextY = (offsetY.value + dragAmount.y)
                                        .coerceIn(0f, maxVerticalOffsetPx)
                                    val nextAlpha = (1f - (nextY / maxVerticalOffsetPx) * 0.65f)
                                        .coerceIn(0.35f, 1f)
                                    scope.launch {
                                        offsetY.snapTo(nextY)
                                        contentAlpha.snapTo(nextAlpha)
                                    }
                                }
                                MiniPlayerDragAxis.NONE -> Unit
                            }
                        }
                    )
                }
                .clickable(onClick = onClick)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AnimatedContent(
                    targetState = song,
                    transitionSpec = {
                        val enterOffset = if (slideDirection >= 0) { fullWidth: Int -> fullWidth / 3 } else { fullWidth: Int -> -fullWidth / 3 }
                        val exitOffset = if (slideDirection >= 0) { fullWidth: Int -> -fullWidth / 3 } else { fullWidth: Int -> fullWidth / 3 }
                        (slideInHorizontally(tween(200), initialOffsetX = enterOffset) + fadeIn(tween(200)))
                            .togetherWith(
                                slideOutHorizontally(tween(180), targetOffsetX = exitOffset) + fadeOut(tween(150))
                            )
                    },
                    modifier = Modifier.weight(1f),
                    label = "mini_player_track_transition"
                ) { activeSong ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        GrandSoniqArtwork(
                            url = activeSong.coverUrl,
                            modifier = Modifier
                                .size(40.dp)
                                .sharedPlayerArtwork(
                                    songId = activeSong.id,
                                    sharedTransitionScope = sharedTransitionScope,
                                    animatedVisibilityScope = animatedVisibilityScope
                                ),
                            shape = RoundedCornerShape(7.dp),
                            fallbackIcon = Icons.Rounded.MusicNote
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeSong.title,
                                color = GrandSoniqTextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.sharedPlayerTitle(
                                    songId = activeSong.id,
                                    sharedTransitionScope = sharedTransitionScope,
                                    animatedVisibilityScope = animatedVisibilityScope
                                )
                            )
                            val artistDisplay = activeSong.artistName
                                .ifBlank { activeSong.resolvedArtistNames().joinToString(", ") }
                            if (artistDisplay.isNotBlank()) {
                                Text(
                                    text = artistDisplay,
                                    color = GrandSoniqTextMuted,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.sharedPlayerArtist(
                                        songId = activeSong.id,
                                        sharedTransitionScope = sharedTransitionScope,
                                        animatedVisibilityScope = animatedVisibilityScope
                                    )
                                )
                            }
                        }
                    }
                }
                IconButton(onClick = onTogglePlayPause) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (isPlaying) "Tạm dừng" else "Phát",
                        tint = GrandSoniqTextPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }
                IconButton(onClick = {
                    slideDirection = 1
                    onNext()
                }) {
                    Icon(
                        imageVector = Icons.Filled.SkipNext,
                        contentDescription = "Bài tiếp theo",
                        tint = GrandSoniqTextPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(GrandSoniqDivider)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress.coerceIn(0f, 1f))
                        .height(2.5.dp)
                        .background(GrandSoniqAccent)
                )
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF111514)
@Composable
private fun MiniPlayerBarPreview() {
    GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
        Box(modifier = Modifier.background(GrandSoniqBackground)) {
            MiniPlayerBar(
                song = Song(
                    id = "song_01",
                    title = "Sau cơn mưa",
                    artistName = "An Nhiên"
                ),
                isPlaying = true,
                progress = 0.35f,
                onTogglePlayPause = {},
                onNext = {},
                onClick = {}
            )
        }
    }
}
