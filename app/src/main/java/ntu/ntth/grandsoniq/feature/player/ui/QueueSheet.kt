package ntu.ntth.grandsoniq.feature.player.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlin.math.PI
import kotlin.math.sin
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.ui.GrandSoniqArtwork
import ntu.ntth.grandsoniq.core.ui.PlayingWaveBadge
import ntu.ntth.grandsoniq.core.ui.SavePlaylistFullScreenDialog
import ntu.ntth.grandsoniq.core.ui.SongPlaybackAvailability
import ntu.ntth.grandsoniq.core.ui.SongPlaybackStatusIcon
import ntu.ntth.grandsoniq.core.ui.icons.GrandSoniqIcons
import ntu.ntth.grandsoniq.core.ui.songPlaybackAvailability
import ntu.ntth.grandsoniq.core.ui.songPlaybackAvailabilityClick
import ntu.ntth.grandsoniq.core.ui.stepVerticalDragSwap
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqElevated
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqOnAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqPanel
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextMuted
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextPrimary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueSheet(
    queue: List<Song>,
    currentIndex: Int,
    isPlaying: Boolean,
    onPlayAt: (Int) -> Unit,
    onRemoveAt: (Int) -> Unit,
    onDismiss: () -> Unit,
    userQueuedSongIds: Set<String> = emptySet(),
    autoplaySongIds: Set<String> = emptySet(),
    sourceTitle: String = "",
    autoplayEnabled: Boolean = true,
    canReorderQueue: Boolean = true,
    onToggleAutoplay: (Boolean) -> Unit = {},
    onMoveAt: (fromIndex: Int, toIndex: Int) -> Unit = { _, _ -> },
    onReorderRestricted: () -> Unit = {},
    onSaveQueueAsPlaylist: () -> Unit = {}
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = GrandSoniqPanel,
        contentColor = GrandSoniqTextPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        QueueSheetContent(
            queue = queue,
            currentIndex = currentIndex,
            userQueuedSongIds = userQueuedSongIds,
            autoplaySongIds = autoplaySongIds,
            sourceTitle = sourceTitle,
            isPlaying = isPlaying,
            autoplayEnabled = autoplayEnabled,
            canReorderQueue = canReorderQueue,
            onPlayAt = onPlayAt,
            onRemoveAt = onRemoveAt,
            onMoveAt = onMoveAt,
            onReorderRestricted = onReorderRestricted,
            onToggleAutoplay = onToggleAutoplay,
            onSaveQueueAsPlaylist = onSaveQueueAsPlaylist
        )
    }
}

@Composable
internal fun QueueSheetContent(
    queue: List<Song>,
    currentIndex: Int,
    isPlaying: Boolean,
    autoplayEnabled: Boolean,
    onPlayAt: (Int) -> Unit,
    onRemoveAt: (Int) -> Unit,
    onMoveAt: (Int, Int) -> Unit,
    onToggleAutoplay: (Boolean) -> Unit,
    onSaveQueueAsPlaylist: () -> Unit,
    modifier: Modifier = Modifier,
    userQueuedSongIds: Set<String> = emptySet(),
    autoplaySongIds: Set<String> = emptySet(),
    sourceTitle: String = "",
    canReorderQueue: Boolean = true,
    onReorderRestricted: () -> Unit = {}
) {
    val startUpcomingIndex = (currentIndex + 1).coerceAtLeast(0)
    val upcomingEntries = remember(queue, currentIndex, autoplaySongIds) {
        if (startUpcomingIndex > queue.lastIndex) emptyList()
        else (startUpcomingIndex until queue.size)
            .map { idx -> IndexedValue(idx, queue[idx]) }
            .filter { entry -> entry.value.id !in autoplaySongIds }
    }
    val previousEntries = remember(queue, currentIndex, autoplaySongIds) {
        if (currentIndex <= 0 || queue.isEmpty()) emptyList()
        else (0 until currentIndex.coerceAtMost(queue.size))
            .map { idx -> IndexedValue(idx, queue[idx]) }
            .filter { entry -> entry.value.id !in autoplaySongIds }
    }
    val upcomingUserEntries = remember(upcomingEntries, userQueuedSongIds) {
        upcomingEntries.takeWhile { it.value.id in userQueuedSongIds }
    }
    val upcomingContextEntries = remember(upcomingEntries, upcomingUserEntries) {
        upcomingEntries.drop(upcomingUserEntries.size)
    }
    val minUpcomingIdx = upcomingEntries.firstOrNull()?.index ?: -1
    val maxUpcomingIdx = upcomingEntries.lastOrNull()?.index ?: -1
    val minPreviousIdx = previousEntries.firstOrNull()?.index ?: -1
    val maxPreviousIdx = previousEntries.lastOrNull()?.index ?: -1

    var draggedIndex by remember { mutableIntStateOf(-1) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var rowHeightPx by remember { mutableFloatStateOf(168f) }

    val handleDragDelta: (Float) -> Unit = { deltaY ->
        if (canReorderQueue) {
            val activeRange = when {
                upcomingEntries.isNotEmpty() && draggedIndex in minUpcomingIdx..maxUpcomingIdx ->
                    minUpcomingIdx..maxUpcomingIdx
                previousEntries.isNotEmpty() && draggedIndex in minPreviousIdx..maxPreviousIdx ->
                    minPreviousIdx..maxPreviousIdx
                else -> null
            }
            if (activeRange != null && activeRange.last > activeRange.first) {
                val localOffset = draggedIndex - activeRange.first
                val step = stepVerticalDragSwap(
                    currentIndex = localOffset,
                    itemCount = activeRange.last - activeRange.first + 1,
                    dragOffsetY = dragOffsetY + deltaY,
                    rowHeightPx = rowHeightPx,
                    onSwap = { fromLocal, toLocal ->
                        onMoveAt(activeRange.first + fromLocal, activeRange.first + toLocal)
                    }
                )
                draggedIndex = activeRange.first + step.nextIndex
                dragOffsetY = step.remainingOffsetY
            }
        }
    }

    val resetDrag: () -> Unit = {
        draggedIndex = -1
        dragOffsetY = 0f
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp)
    ) {
        // ---------- Header ----------
        QueueHeader(
            isEmpty = queue.isEmpty(),
            subtitle = run {
                val activeVisibleCount =
                    if (queue.getOrNull(currentIndex)?.let { it.id !in autoplaySongIds } == true) 1 else 0
                val total = previousEntries.size + activeVisibleCount + upcomingEntries.size
                when {
                    queue.isEmpty() -> stringResource(R.string.queue_empty_short)
                    canReorderQueue -> stringResource(R.string.queue_drag_hint, total)
                    else -> stringResource(R.string.queue_free_order_hint, total)
                }
            },
            onSaveQueueAsPlaylist = onSaveQueueAsPlaylist
        )

        Spacer(modifier = Modifier.height(16.dp))

        // ---------- Autoplay ----------
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(GrandSoniqElevated)
                .padding(start = 16.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.queue_autoplay_title),
                color = GrandSoniqTextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            Switch(
                checked = autoplayEnabled,
                onCheckedChange = onToggleAutoplay,
                modifier = Modifier.testTag("queue_autoplay_switch"),
                colors = SwitchDefaults.colors(
                    checkedThumbColor = GrandSoniqOnAccent,
                    checkedTrackColor = GrandSoniqAccent,
                    uncheckedThumbColor = GrandSoniqTextMuted,
                    uncheckedTrackColor = GrandSoniqPanel,
                    uncheckedBorderColor = GrandSoniqTextMuted.copy(alpha = 0.4f)
                )
            )
        }

        // ---------- Premium banner (hiển thị 1 lần duy nhất) ----------
        if (!canReorderQueue && queue.isNotEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            ReorderLockedBanner(onClick = onReorderRestricted)
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (queue.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 32.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.queue_empty_card),
                    color = GrandSoniqTextMuted,
                    fontSize = 14.sp
                )
            }
        } else {
            val activeSong = queue.getOrNull(currentIndex)
            if (activeSong != null) {
                NowPlayingCard(
                    song = activeSong,
                    isPlaying = isPlaying,
                    onClick = songPlaybackAvailabilityClick(activeSong) { onPlayAt(currentIndex) }
                )
                Spacer(modifier = Modifier.height(16.dp))
            }

            val occurrenceCounts = remember(queue) {
                val seen = HashMap<String, Int>()
                queue.map { song ->
                    val occ = seen.getOrDefault(song.id, 0)
                    seen[song.id] = occ + 1
                    "${song.id}#$occ"
                }
            }

            if (upcomingEntries.isEmpty() && previousEntries.isEmpty()) {
                Text(
                    text = stringResource(R.string.queue_upcoming_empty),
                    color = GrandSoniqTextMuted,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp)
                )
            } else {
                // Dùng chung 1 lambda cho cả 3 nhóm để tránh lặp code
                val renderRow: @Composable (IndexedValue<Song>, Boolean) -> Unit = { entry, isCurrent ->
                    QueueUpcomingRow(
                        index = entry.index,
                        song = entry.value,
                        queueSize = queue.size,
                        isCurrent = isCurrent,
                        isDragging = entry.index == draggedIndex,
                        dragOffsetY = dragOffsetY,
                        canReorder = canReorderQueue,
                        onRowMeasured = { h -> if (h > 0) rowHeightPx = h.toFloat() },
                        onStartDrag = { idx ->
                            draggedIndex = idx
                            dragOffsetY = 0f
                        },
                        onResetDrag = resetDrag,
                        onDragDelta = handleDragDelta,
                        onReorderRestricted = onReorderRestricted,
                        onPlayAt = onPlayAt
                    )
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    contentPadding = PaddingValues(bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (upcomingUserEntries.isNotEmpty()) {
                        item(key = "header_user_queue") {
                            QueueSectionLabel(
                                text = stringResource(
                                    R.string.queue_section_user_added,
                                    upcomingUserEntries.size
                                ),
                                highlighted = true,
                                modifier = Modifier.padding(top = 0.dp, bottom = 6.dp)
                            )
                        }
                        itemsIndexed(
                            items = upcomingUserEntries,
                            key = { _, entry ->
                                "user_${occurrenceCounts.getOrElse(entry.index) { entry.index.toString() }}"
                            }
                        ) { _, entry -> renderRow(entry, entry.index == currentIndex) }
                    }

                    if (upcomingContextEntries.isNotEmpty()) {
                        item(key = "header_context_queue") {
                            QueueSectionLabel(
                                text = if (sourceTitle.isNotBlank()) {
                                    stringResource(R.string.queue_section_from_source, sourceTitle)
                                } else {
                                    stringResource(R.string.queue_section_playlist_default)
                                },
                                modifier = Modifier.padding(
                                    top = if (upcomingUserEntries.isNotEmpty()) 16.dp else 0.dp,
                                    bottom = 6.dp
                                )
                            )
                        }
                        itemsIndexed(
                            items = upcomingContextEntries,
                            key = { _, entry ->
                                "ctx_${occurrenceCounts.getOrElse(entry.index) { entry.index.toString() }}"
                            }
                        ) { _, entry -> renderRow(entry, entry.index == currentIndex) }
                    }

                    if (previousEntries.isNotEmpty()) {
                        item(key = "header_previous_queue") {
                            QueueSectionLabel(
                                text = stringResource(
                                    R.string.queue_section_previous,
                                    previousEntries.size
                                ),
                                modifier = Modifier.padding(
                                    top = if (upcomingEntries.isNotEmpty()) 16.dp else 0.dp,
                                    bottom = 6.dp
                                )
                            )
                        }
                        itemsIndexed(
                            items = previousEntries,
                            key = { _, entry ->
                                "prev_${occurrenceCounts.getOrElse(entry.index) { entry.index.toString() }}"
                            }
                        ) { _, entry -> renderRow(entry, false) }
                    }
                }
            }
        }
    }
}

@Composable
private fun QueueHeader(
    isEmpty: Boolean,
    subtitle: String,
    onSaveQueueAsPlaylist: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.queue_title),
                color = GrandSoniqTextPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = GrandSoniqTextMuted,
                fontSize = 13.sp
            )
        }
        if (!isEmpty) {
            Spacer(modifier = Modifier.width(12.dp))
            Surface(
                onClick = onSaveQueueAsPlaylist,
                shape = CircleShape,
                color = GrandSoniqAccent.copy(alpha = 0.14f),
                modifier = Modifier.testTag("queue_save_playlist_button")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = GrandSoniqIcons.PlaylistAdd,
                        contentDescription = null,
                        tint = GrandSoniqAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.queue_save_playlist_btn),
                        color = GrandSoniqAccent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun ReorderLockedBanner(onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = GrandSoniqAccent.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, GrandSoniqAccent.copy(alpha = 0.25f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("queue_premium_reorder_banner")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(GrandSoniqAccent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = GrandSoniqIcons.Premium,
                    contentDescription = null,
                    tint = GrandSoniqAccent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = stringResource(R.string.queue_free_reorder_banner),
                color = GrandSoniqTextPrimary,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun NowPlayingCard(
    song: Song,
    isPlaying: Boolean,
    onClick: () -> Unit
) {
    val availability = songPlaybackAvailability(song)
    val statusDescription = stringResource(
        if (isPlaying) R.string.common_playing else R.string.common_paused
    )
    val wavePhase = if (isPlaying) {
        val transition = rememberInfiniteTransition(label = "queue_now_playing_wave")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2400, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "wave_phase"
        ).value
    } else {
        0f
    }
    Column {
        QueueSectionLabel(
            text = stringResource(R.string.common_playing),
            highlighted = true,
            modifier = Modifier.padding(bottom = 6.dp)
        )
        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(16.dp),
            color = GrandSoniqAccent.copy(alpha = 0.10f),
            border = BorderStroke(
                1.dp,
                GrandSoniqAccent.copy(
                    alpha = if (isPlaying) {
                        0.32f + 0.16f * sin(wavePhase * 2f * PI.toFloat()).let { (it + 1f) * 0.5f }
                    } else {
                        0.35f
                    }
                )
            ),
            modifier = Modifier
                .fillMaxWidth()
                .alpha(if (availability == SongPlaybackAvailability.AVAILABLE) 1f else 0.45f)
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                if (isPlaying) {
                    Canvas(modifier = Modifier.matchParentSize()) {
                        // Dải sóng sin dịu nhẹ chạy dọc cạnh dưới card đang phát
                        val wavePath = Path()
                        val baseY = size.height * 0.84f
                        val amplitude = 4.dp.toPx()
                        val phaseRad = wavePhase * 2f * PI.toFloat()
                        wavePath.moveTo(0f, size.height)
                        wavePath.lineTo(0f, baseY)
                        val steps = 36
                        for (i in 0..steps) {
                            val x = size.width * (i.toFloat() / steps)
                            val angle = (i.toFloat() / steps) * (3.2f * PI.toFloat()) - phaseRad
                            val y = baseY + sin(angle) * amplitude
                            wavePath.lineTo(x, y)
                        }
                        wavePath.lineTo(size.width, size.height)
                        wavePath.close()
                        drawPath(
                            path = wavePath,
                            color = GrandSoniqAccent.copy(alpha = 0.08f)
                        )
                    }
                }
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GrandSoniqArtwork(
                        url = song.coverUrl,
                        modifier = Modifier
                            .padding(end = 12.dp)
                            .size(56.dp),
                        shape = RoundedCornerShape(12.dp),
                        fallbackIcon = GrandSoniqIcons.MusicNote
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = song.title,
                            color = GrandSoniqAccent,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = song.artistName,
                            color = GrandSoniqTextMuted,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    PlayingWaveBadge(
                        isPlaying = isPlaying,
                        color = GrandSoniqAccent,
                        badgeSize = 34.dp,
                        waveSize = 18.dp,
                        modifier = Modifier
                            .padding(horizontal = 8.dp)
                            .semantics { contentDescription = statusDescription }
                    )
                    SongPlaybackStatusIcon(availability)
                }
            }
        }
    }
}

@Composable
private fun QueueSectionLabel(
    text: String,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false
) {
    Text(
        text = text,
        color = if (highlighted) GrandSoniqAccent else GrandSoniqTextMuted,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = modifier
    )
}

@Composable
private fun QueueUpcomingRow(
    index: Int,
    song: Song,
    queueSize: Int,
    isCurrent: Boolean,
    isDragging: Boolean,
    dragOffsetY: Float,
    canReorder: Boolean,
    onRowMeasured: (Int) -> Unit,
    onStartDrag: (Int) -> Unit,
    onResetDrag: () -> Unit,
    onDragDelta: (Float) -> Unit,
    onReorderRestricted: () -> Unit,
    onPlayAt: (Int) -> Unit
) {
    val availability = songPlaybackAvailability(song)
    val playClick = songPlaybackAvailabilityClick(song) { onPlayAt(index) }
    val latestOnReorderRestricted by rememberUpdatedState(onReorderRestricted)
    val rowShape = RoundedCornerShape(14.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .zIndex(if (isDragging) 1f else 0f)
            .graphicsLayer {
                if (isDragging) {
                    translationY = dragOffsetY
                    scaleX = 1.02f
                    scaleY = 1.02f
                }
            }
            .onSizeChanged { size -> onRowMeasured(size.height) }
            .shadow(if (isDragging) 10.dp else 0.dp, rowShape)
            .clip(rowShape)
            .background(if (isDragging) GrandSoniqElevated else Color.Transparent)
            .alpha(if (availability == SongPlaybackAvailability.AVAILABLE) 1f else 0.45f)
            .pointerInput(index, queueSize, canReorder) {
                if (canReorder) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { onStartDrag(index) },
                        onDragEnd = onResetDrag,
                        onDragCancel = onResetDrag,
                        onDrag = { change, dragAmount ->
                            change.consume()
                            onDragDelta(dragAmount.y)
                        }
                    )
                } else {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { latestOnReorderRestricted() },
                        onDrag = { change, _ -> change.consume() }
                    )
                }
            }
            .clickable(onClick = playClick)
            .padding(start = 4.dp, end = 0.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        GrandSoniqArtwork(
            url = song.coverUrl,
            modifier = Modifier
                .padding(end = 12.dp)
                .size(48.dp),
            shape = RoundedCornerShape(10.dp),
            fallbackIcon = GrandSoniqIcons.MusicNote
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                color = if (isCurrent) GrandSoniqAccent else GrandSoniqTextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = song.artistName,
                color = GrandSoniqTextMuted,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        SongPlaybackStatusIcon(availability)

        // Tay kéo / khoá đặt bên phải (giống các app nghe nhạc phổ biến)
        if (canReorder) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .pointerInput(index, queueSize) {
                        detectDragGestures(
                            onDragStart = { onStartDrag(index) },
                            onDragEnd = onResetDrag,
                            onDragCancel = onResetDrag,
                            onDrag = { change, dragAmount ->
                                change.consume()
                                onDragDelta(dragAmount.y)
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = GrandSoniqIcons.DragHandle,
                    contentDescription = stringResource(R.string.playlist_drag_reorder_desc),
                    tint = if (isDragging) GrandSoniqAccent else GrandSoniqTextMuted,
                    modifier = Modifier.size(24.dp)
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .testTag("queue_locked_reorder_$index")
                    .clickable(onClick = latestOnReorderRestricted)
                    .pointerInput(index, queueSize) {
                        detectDragGestures(
                            onDragStart = { latestOnReorderRestricted() },
                            onDrag = { change, _ -> change.consume() }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = GrandSoniqIcons.Lock,
                    contentDescription = stringResource(R.string.queue_reorder_locked_desc),
                    tint = GrandSoniqTextMuted.copy(alpha = 0.6f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
internal fun SaveQueueAsPlaylistDialog(
    songCount: Int,
    defaultName: String,
    onDismiss: () -> Unit,
    onConfirm: (name: String, description: String, isPublic: Boolean) -> Unit,
    coverUrl: String = ""
) {
    var localSubmitted by remember(defaultName) { mutableStateOf(false) }

    SavePlaylistFullScreenDialog(
        title = stringResource(R.string.queue_save_title, songCount),
        defaultName = defaultName,
        defaultDescription = "",
        defaultPublic = true,
        coverUrl = coverUrl,
        songCount = songCount,
        confirmLabel = stringResource(R.string.queue_save_playlist_btn),
        isSaving = localSubmitted,
        onDismiss = onDismiss,
        onConfirm = { name, description, isPublic ->
            if (!localSubmitted && name.isNotBlank()) {
                localSubmitted = true
                onConfirm(name, description, isPublic)
            }
        }
    )
}

private fun sampleQueueSongs() = listOf(
    Song(id = "song_1", title = "Cơn Mưa Ngang Qua", artistName = "Sơn Tùng M-TP", coverUrl = ""),
    Song(id = "song_2", title = "Chúng Ta Của Hiện Tại", artistName = "Sơn Tùng M-TP", coverUrl = ""),
    Song(id = "song_3", title = "Nơi Này Có Anh", artistName = "Sơn Tùng M-TP", coverUrl = ""),
    Song(id = "song_4", title = "Lạc Trôi", artistName = "Sơn Tùng M-TP", coverUrl = ""),
    Song(id = "song_5", title = "Hãy Trao Cho Anh", artistName = "Sơn Tùng M-TP", coverUrl = "")
)

@Preview(showBackground = true, backgroundColor = 0xFF121212)
@Composable
private fun QueueSheetContentPreview() {
    val sampleSongs = sampleQueueSongs()
    Surface(
        color = GrandSoniqPanel,
        contentColor = GrandSoniqTextPrimary
    ) {
        QueueSheetContent(
            queue = sampleSongs,
            currentIndex = 1,
            isPlaying = true,
            autoplayEnabled = true,
            userQueuedSongIds = setOf("song_3"),
            sourceTitle = "Top Hits V-Pop",
            onPlayAt = {},
            onRemoveAt = {},
            onMoveAt = { _, _ -> },
            onToggleAutoplay = {},
            onSaveQueueAsPlaylist = {}
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF121212)
@Composable
private fun QueueSheetFreePreview() {
    val sampleSongs = sampleQueueSongs()
    Surface(
        color = GrandSoniqPanel,
        contentColor = GrandSoniqTextPrimary
    ) {
        QueueSheetContent(
            queue = sampleSongs,
            currentIndex = 1,
            isPlaying = true,
            autoplayEnabled = true,
            canReorderQueue = false,
            userQueuedSongIds = setOf("song_3"),
            sourceTitle = "Top Hits V-Pop",
            onPlayAt = {},
            onRemoveAt = {},
            onMoveAt = { _, _ -> },
            onToggleAutoplay = {},
            onSaveQueueAsPlaylist = {}
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF121212)
@Composable
private fun QueueSheetEmptyPreview() {
    Surface(
        color = GrandSoniqPanel,
        contentColor = GrandSoniqTextPrimary
    ) {
        QueueSheetContent(
            queue = emptyList(),
            currentIndex = -1,
            isPlaying = false,
            autoplayEnabled = false,
            onPlayAt = {},
            onRemoveAt = {},
            onMoveAt = { _, _ -> },
            onToggleAutoplay = {},
            onSaveQueueAsPlaylist = {}
        )
    }
}
