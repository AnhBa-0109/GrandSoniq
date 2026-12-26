package ntu.ntth.grandsoniq.feature.player.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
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
import ntu.ntth.grandsoniq.core.ui.rememberCoverColor
import ntu.ntth.grandsoniq.core.ui.songPlaybackAvailability
import ntu.ntth.grandsoniq.core.ui.songPlaybackAvailabilityClick
import ntu.ntth.grandsoniq.core.ui.stepVerticalDragSwap
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqAccent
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
    var isDraggingItem by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetGesturesEnabled = !isDraggingItem,
        dragHandle = null,
        containerColor = Color.Transparent,
        scrimColor = Color.Black.copy(alpha = 0.30f),
        contentColor = GrandSoniqTextPrimary,
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)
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
            onSaveQueueAsPlaylist = onSaveQueueAsPlaylist,
            onDraggingChange = { isDraggingItem = it }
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
    onReorderRestricted: () -> Unit = {},
    onDraggingChange: (Boolean) -> Unit = {}
) {
    val startUpcomingIndex = (currentIndex + 1).coerceAtLeast(0)
    val upcomingEntries = remember(queue, currentIndex) {
        queue.withIndex().drop(startUpcomingIndex)
    }
    val previousEntries = remember(queue, currentIndex) {
        queue.withIndex().take(currentIndex.coerceAtLeast(0))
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
        onDraggingChange(false)
    }

    val activeSong = queue.getOrNull(currentIndex)
    val coverTint = rememberCoverColor(activeSong?.coverUrl.orEmpty(), Color(0xFF425870))
    val glassTop = remember(coverTint) { lerp(coverTint, Color(0xFF1A2028), 0.72f).copy(alpha = 0.48f) }
    val glassMid = remember(coverTint) { lerp(coverTint, Color(0xFF14181E), 0.80f).copy(alpha = 0.60f) }
    val glassBottom = remember { Color(0xFF0E1116).copy(alpha = 0.72f) }
    val sheetShape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(sheetShape)
            .background(Brush.verticalGradient(listOf(glassTop, glassMid, glassBottom)))
            .drawWithCache {
                val topSheen = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.09f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.26f, 0f),
                    radius = size.width * 0.75f
                )
                onDrawBehind {
                    drawRect(topSheen)
                }
            }
            .border(1.dp, Color.White.copy(alpha = 0.20f), sheetShape)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(top = 10.dp, bottom = 22.dp)
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(38.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.32f))
            )

            Spacer(modifier = Modifier.height(12.dp))

            // ---------- Header + Autoplay & Save frosted pills ----------
            QueueHeader(
                isEmpty = queue.isEmpty(),
                subtitle = run {
                    val total = queue.size
                    when {
                        queue.isEmpty() -> stringResource(R.string.queue_empty_short)
                        canReorderQueue -> stringResource(R.string.queue_drag_hint, total)
                        else -> stringResource(R.string.queue_free_order_hint, total)
                    }
                },
                autoplayEnabled = autoplayEnabled,
                onToggleAutoplay = onToggleAutoplay,
                onSaveQueueAsPlaylist = onSaveQueueAsPlaylist
            )

            // ---------- Premium banner (hiển thị 1 lần duy nhất) ----------
            if (!canReorderQueue && queue.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                ReorderLockedBanner(onClick = onReorderRestricted)
            }

            Spacer(modifier = Modifier.height(14.dp))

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
                if (activeSong != null) {
                    NowPlayingCard(
                        song = activeSong,
                        isPlaying = isPlaying,
                        onClick = songPlaybackAvailabilityClick(activeSong) { onPlayAt(currentIndex) }
                    )
                    Spacer(modifier = Modifier.height(14.dp))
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
                    LazyColumn(
                        userScrollEnabled = draggedIndex < 0,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 430.dp),
                        contentPadding = PaddingValues(bottom = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        var start = 0
                        while (start < upcomingEntries.size) {
                            fun section(index: Int): Int {
                                val id = upcomingEntries[index].value.id
                                return when (id) {
                                    in userQueuedSongIds -> R.string.queue_section_user_added
                                    in autoplaySongIds -> R.string.queue_autoplay_title
                                    else -> R.string.queue_section_playlist_default
                                }
                            }
                            val label = section(start)
                            var end = start + 1
                            while (end < upcomingEntries.size && section(end) == label) end++
                            val entries = upcomingEntries.subList(start, end)
                            item(key = "header_${entries.first().index}") {
                                QueueSectionLabel(
                                    text = when {
                                        label == R.string.queue_section_user_added -> stringResource(label, entries.size)
                                        label == R.string.queue_section_playlist_default && sourceTitle.isNotBlank() ->
                                            stringResource(R.string.queue_section_from_source, sourceTitle)
                                        else -> stringResource(label)
                                    },
                                    highlighted = label == R.string.queue_section_user_added,
                                    modifier = Modifier.padding(bottom = 6.dp)
                                )
                            }
                            itemsIndexed(entries, key = { _, entry -> occurrenceCounts[entry.index] }) { _, entry ->
                                val itemKey = occurrenceCounts[entry.index]
                                val isDragging = entry.index == draggedIndex
                                QueueUpcomingRow(
                                    dragKey = itemKey,
                                    index = entry.index,
                                    song = entry.value,
                                    isCurrent = false,
                                    isDragging = isDragging,
                                    isAnyItemDragging = draggedIndex >= 0,
                                    dragOffsetY = dragOffsetY,
                                    canReorder = canReorderQueue,
                                    modifier = if (isDragging) Modifier else Modifier.animateItem(),
                                    onRowMeasured = { h -> if (h > 0) rowHeightPx = h.toFloat() },
                                    onStartDrag = { idx ->
                                        draggedIndex = idx
                                        dragOffsetY = 0f
                                        onDraggingChange(true)
                                    },
                                    onResetDrag = resetDrag,
                                    onDragDelta = handleDragDelta,
                                    onReorderRestricted = onReorderRestricted,
                                    onPlayAt = onPlayAt,
                                    onRemoveAt = onRemoveAt
                                )
                            }
                            start = end
                        }

                        if (previousEntries.isNotEmpty()) {
                            item(key = "header_previous_queue") {
                                Column(
                                    modifier = Modifier.padding(
                                        top = if (upcomingEntries.isNotEmpty()) 12.dp else 0.dp,
                                        bottom = 6.dp
                                    )
                                ) {
                                    if (upcomingEntries.isNotEmpty()) {
                                        HorizontalDivider(
                                            color = Color.White.copy(alpha = 0.12f),
                                            modifier = Modifier.padding(bottom = 10.dp)
                                        )
                                    }
                                    QueueSectionLabel(
                                        text = stringResource(
                                            R.string.queue_section_previous,
                                            previousEntries.size
                                        )
                                    )
                                }
                            }
                            itemsIndexed(
                                items = previousEntries,
                                key = { _, entry ->
                                    "prev_${occurrenceCounts.getOrElse(entry.index) { entry.index.toString() }}"
                                }
                            ) { _, entry ->
                                val itemKey = "prev_${occurrenceCounts.getOrElse(entry.index) { entry.index.toString() }}"
                                val isDragging = entry.index == draggedIndex
                                QueueUpcomingRow(
                                    dragKey = itemKey,
                                    index = entry.index,
                                    song = entry.value,
                                    isCurrent = false,
                                    isDragging = isDragging,
                                    isAnyItemDragging = draggedIndex >= 0,
                                    dragOffsetY = dragOffsetY,
                                    canReorder = canReorderQueue,
                                    modifier = if (isDragging) Modifier else Modifier.animateItem(),
                                    onRowMeasured = { h -> if (h > 0) rowHeightPx = h.toFloat() },
                                    onStartDrag = { idx ->
                                        draggedIndex = idx
                                        dragOffsetY = 0f
                                        onDraggingChange(true)
                                    },
                                    onResetDrag = resetDrag,
                                    onDragDelta = handleDragDelta,
                                    onReorderRestricted = onReorderRestricted,
                                    onPlayAt = onPlayAt,
                                    onRemoveAt = onRemoveAt
                                )
                            }
                        }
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
    autoplayEnabled: Boolean,
    onToggleAutoplay: (Boolean) -> Unit,
    onSaveQueueAsPlaylist: () -> Unit
) {
    val autoplayStateDesc = stringResource(
        if (autoplayEnabled) R.string.common_on else R.string.common_off
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.queue_title),
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = Color.White.copy(alpha = 0.68f),
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                onClick = { onToggleAutoplay(!autoplayEnabled) },
                shape = CircleShape,
                color = if (autoplayEnabled) GrandSoniqAccent.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.12f),
                border = BorderStroke(
                    1.dp,
                    if (autoplayEnabled) GrandSoniqAccent.copy(alpha = 0.40f) else Color.White.copy(alpha = 0.20f)
                ),
                modifier = Modifier
                    .testTag("queue_autoplay_switch")
                    .semantics {
                        role = Role.Switch
                        stateDescription = autoplayStateDesc
                    }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_autoplay),
                        contentDescription = null,
                        tint = if (autoplayEnabled) GrandSoniqAccent else Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = stringResource(R.string.queue_autoplay_chip),
                        color = if (autoplayEnabled) GrandSoniqAccent else Color.White,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }

            if (!isEmpty) {
                Surface(
                    onClick = onSaveQueueAsPlaylist,
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.20f)),
                    modifier = Modifier.testTag("queue_save_playlist_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    ) {
                        Icon(
                            imageVector = GrandSoniqIcons.PlaylistAdd,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = stringResource(R.string.queue_save_chip),
                            color = Color.White,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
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
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = Color.White.copy(alpha = 0.12f),
        border = BorderStroke(
            1.dp,
            if (isPlaying) {
                GrandSoniqAccent.copy(
                    alpha = 0.28f + 0.18f * sin(wavePhase * 2f * PI.toFloat()).let { (it + 1f) * 0.5f }
                )
            } else {
                Color.White.copy(alpha = 0.22f)
            }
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
                        .size(50.dp),
                    shape = RoundedCornerShape(12.dp),
                    fallbackIcon = GrandSoniqIcons.MusicNote
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.common_playing).uppercase(),
                        color = GrandSoniqAccent,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.7.sp
                    )
                    Spacer(modifier = Modifier.height(1.dp))
                    Text(
                        text = song.title,
                        color = GrandSoniqAccent,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(1.dp))
                    Text(
                        text = song.artistName,
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 12.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(GrandSoniqAccent.copy(alpha = 0.14f))
                        .border(1.dp, GrandSoniqAccent.copy(alpha = 0.28f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    PlayingWaveBadge(
                        isPlaying = isPlaying,
                        color = GrandSoniqAccent,
                        badgeSize = 34.dp,
                        waveSize = 16.dp,
                        modifier = Modifier.semantics { contentDescription = statusDescription }
                    )
                }
                SongPlaybackStatusIcon(availability)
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
        color = if (highlighted) GrandSoniqAccent else Color.White.copy(alpha = 0.64f),
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QueueUpcomingRow(
    dragKey: Any,
    index: Int,
    song: Song,
    isCurrent: Boolean,
    isDragging: Boolean,
    isAnyItemDragging: Boolean,
    dragOffsetY: Float,
    canReorder: Boolean,
    modifier: Modifier = Modifier,
    onRowMeasured: (Int) -> Unit,
    onStartDrag: (Int) -> Unit,
    onResetDrag: () -> Unit,
    onDragDelta: (Float) -> Unit,
    onReorderRestricted: () -> Unit,
    onPlayAt: (Int) -> Unit,
    onRemoveAt: (Int) -> Unit
) {
    val availability = songPlaybackAvailability(song)
    val playClick = songPlaybackAvailabilityClick(song) { onPlayAt(index) }
    val currentIndex by rememberUpdatedState(index)
    val currentOnStartDrag by rememberUpdatedState(onStartDrag)
    val currentOnResetDrag by rememberUpdatedState(onResetDrag)
    val currentOnDragDelta by rememberUpdatedState(onDragDelta)
    val currentOnReorderRestricted by rememberUpdatedState(onReorderRestricted)
    val currentOnRemoveAt by rememberUpdatedState(onRemoveAt)
    val haptic = LocalHapticFeedback.current
    val rowShape = RoundedCornerShape(14.dp)

    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                currentOnRemoveAt(currentIndex)
                true
            } else {
                false
            }
        }
    )
    val isSwiping = dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart
    val isArmed = dismissState.targetValue == SwipeToDismissBoxValue.EndToStart
    val swipeBgColor by animateColorAsState(
        targetValue = if (isArmed) Color(0xFFE53935).copy(alpha = 0.52f) else Color(0xFFE53935).copy(alpha = 0.24f),
        animationSpec = tween(150),
        label = "queue_swipe_bg"
    )
    val swipeBorderColor by animateColorAsState(
        targetValue = if (isArmed) Color(0xFFFF7676).copy(alpha = 0.72f) else Color(0xFFFF5C5C).copy(alpha = 0.35f),
        animationSpec = tween(150),
        label = "queue_swipe_border"
    )
    val indicatorScale by animateFloatAsState(
        targetValue = if (isArmed) 1.06f else 1f,
        animationSpec = tween(150),
        label = "queue_swipe_scale"
    )

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = !isAnyItemDragging,
        gesturesEnabled = !isAnyItemDragging,
        modifier = modifier
            .fillMaxWidth()
            .zIndex(if (isDragging) 1f else 0f)
            .graphicsLayer {
                if (isDragging) {
                    translationY = dragOffsetY
                    scaleX = 1.02f
                    scaleY = 1.02f
                }
            }
            .onSizeChanged { size -> onRowMeasured(size.height) },
        backgroundContent = {
            if (isSwiping) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(rowShape)
                        .background(swipeBgColor)
                        .border(1.dp, swipeBorderColor, rowShape)
                        .padding(end = 16.dp),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.graphicsLayer {
                            scaleX = indicatorScale
                            scaleY = indicatorScale
                        }
                    ) {
                        Icon(
                            imageVector = GrandSoniqIcons.Delete,
                            contentDescription = stringResource(R.string.queue_remove_item_desc),
                            tint = if (isArmed) Color.White else Color(0xFFFFD9D9),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(
                                if (isArmed) R.string.queue_swipe_release_remove else R.string.queue_remove_item_desc
                            ),
                            color = if (isArmed) Color.White else Color(0xFFFFD9D9),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(if (isDragging) 12.dp else 0.dp, rowShape)
                .clip(rowShape)
                .background(
                    when {
                        isDragging -> Color.White.copy(alpha = 0.16f)
                        isSwiping -> Color(0xFF1A212B).copy(alpha = 0.92f)
                        else -> Color.Transparent
                    }
                )
                .then(
                    if (isDragging) {
                        Modifier.border(1.dp, Color.White.copy(alpha = 0.24f), rowShape)
                    } else {
                        Modifier
                    }
                )
                .alpha(if (availability == SongPlaybackAvailability.AVAILABLE) 1f else 0.45f)
            .clickable(onClick = playClick)
            .padding(start = 4.dp, end = 0.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        GrandSoniqArtwork(
            url = song.coverUrl,
            modifier = Modifier
                .padding(end = 12.dp)
                .size(46.dp),
            shape = RoundedCornerShape(10.dp),
            fallbackIcon = GrandSoniqIcons.MusicNote
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                color = if (isCurrent) GrandSoniqAccent else Color.White,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = song.artistName,
                color = Color.White.copy(alpha = 0.65f),
                fontSize = 12.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        SongPlaybackStatusIcon(availability)

        // Tay kéo 6 chấm: bắt buộc nhấn giữ trực tiếp vào icon 6 chấm mới cho phép kéo liên tục nhiều bài
        if (canReorder) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .pointerInput(dragKey) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                currentOnStartDrag(currentIndex)
                            },
                            onDragEnd = { currentOnResetDrag() },
                            onDragCancel = { currentOnResetDrag() },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                currentOnDragDelta(dragAmount.y)
                            }
                        )
                    }
                    .semantics {
                        contentDescription = ""
                    },
                contentAlignment = Alignment.Center
            ) {
                SixDotDragHandleIcon(
                    tint = if (isDragging) GrandSoniqAccent else Color.White.copy(alpha = 0.45f),
                    contentDescription = stringResource(R.string.playlist_drag_reorder_desc)
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .testTag("queue_locked_reorder_$index")
                    .clickable(onClick = currentOnReorderRestricted)
                    .pointerInput(dragKey) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = { currentOnReorderRestricted() },
                            onDrag = { change, _ -> change.consume() }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = GrandSoniqIcons.Lock,
                    contentDescription = stringResource(R.string.queue_reorder_locked_desc),
                    tint = Color.White.copy(alpha = 0.45f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        }
    }
}

@Composable
private fun SixDotDragHandleIcon(
    tint: Color,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .size(16.dp)
            .semantics { this.contentDescription = contentDescription }
    ) {
        val radius = 1.6.dp.toPx()
        val colOffsets = listOf(size.width * 0.34f, size.width * 0.66f)
        val rowOffsets = listOf(size.height * 0.22f, size.height * 0.50f, size.height * 0.78f)
        rowOffsets.forEach { y ->
            colOffsets.forEach { x ->
                drawCircle(color = tint, radius = radius, center = Offset(x, y))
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
