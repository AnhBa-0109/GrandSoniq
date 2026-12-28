package ntu.ntth.grandsoniq.feature.social.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.delay
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.ui.GrandSoniqArtwork
import ntu.ntth.grandsoniq.core.ui.icons.GrandSoniqIcons
import ntu.ntth.grandsoniq.core.ui.stepVerticalDragSwap
import ntu.ntth.grandsoniq.feature.social.data.LiveJamRoom
import ntu.ntth.grandsoniq.ui.theme.BrowseDesign

private val QueueRow = Color.White.copy(alpha = 0.05f)
private val QueueRowBorder = Color.White.copy(alpha = 0.09f)
private val QueueMuted = Color.White.copy(alpha = 0.62f)
private val QueueAccent = BrowseDesign.Lime

/** Hàng chờ chung của phòng: mọi thành viên thấy cùng một danh sách. */
@Composable
internal fun LiveJamSharedQueue(
    room: LiveJamRoom,
    myUid: String,
    playerSongs: List<Song>,
    onSearch: suspend (String) -> List<Song>,
    onAdd: (Song) -> Unit,
    onVote: (String) -> Unit,
    onMove: (String, Int) -> Unit,
    onRemove: (String) -> Unit,
    onPlay: (String) -> Unit,
    onSkip: () -> Unit,
    onPermission: (String, Boolean) -> Unit,
    cachedCovers: Map<String, String> = emptyMap(),
    onCacheCovers: (Map<String, String>) -> Unit = {},
    onResolveSongs: suspend (List<String>) -> List<Song> = { emptyList() },
    onDraggingChange: (Boolean) -> Unit = {}
) {
    val isHost = room.hostId == myUid
    val canReorder = (isHost || room.allowReorder) && room.queue.size > 1
    var picking by rememberSaveable { mutableStateOf(false) }

    var expandedId by rememberSaveable { mutableStateOf<String?>(null) }
    var showPermissions by rememberSaveable { mutableStateOf(false) }

    var displayQueue by remember { mutableStateOf(room.queue) }
    var localCovers by remember { mutableStateOf(cachedCovers) }
    var draggedId by remember { mutableStateOf<String?>(null) }
    var dragStartIndex by remember { mutableIntStateOf(-1) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var rowHeightPx by remember { mutableFloatStateOf(160f) }
    val rowSpacingPx = with(LocalDensity.current) { 9.dp.toPx() }
    val haptic = LocalHapticFeedback.current
    val currentOnMove by rememberUpdatedState(onMove)
    val currentOnDraggingChange by rememberUpdatedState(onDraggingChange)
    val currentOnCacheCovers by rememberUpdatedState(onCacheCovers)

    val playerCoverMap = remember(playerSongs) {
        playerSongs.associate { it.id to it.coverUrl }.filterValues { it.isNotBlank() }
    }

    LaunchedEffect(cachedCovers) {
        if (cachedCovers.isNotEmpty()) {
            localCovers = cachedCovers + localCovers
        }
    }

    LaunchedEffect(room.queue, playerCoverMap, localCovers) {
        if (draggedId == null) {
            displayQueue = room.queue
        }
        val missingIds = room.queue
            .map { it.id }
            .distinct()
            .filter { it.isNotBlank() && it !in playerCoverMap && it !in localCovers }
        if (missingIds.isNotEmpty()) {
            val fetched = runCatching { onResolveSongs(missingIds) }.getOrDefault(emptyList())
            if (fetched.isNotEmpty()) {
                val added = fetched
                    .filter { it.coverUrl.isNotBlank() }
                    .associate { it.id to it.coverUrl }
                if (added.isNotEmpty()) {
                    localCovers = localCovers + added
                    currentOnCacheCovers(added)
                }
            }
        }
    }

    val finishDrag: (Boolean) -> Unit = { commit ->
        val id = draggedId
        val start = dragStartIndex
        val end = if (id != null) displayQueue.indexOfFirst { it.id == id } else -1
        draggedId = null
        dragStartIndex = -1
        dragOffsetY = 0f
        currentOnDraggingChange(false)
        if (commit && id != null && start >= 0 && end >= 0 && start != end) {
            currentOnMove(id, end - start)
        } else if (!commit) {
            displayQueue = room.queue
        }
    }

    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            val count = if (room.trackId.isBlank()) "${room.queue.size} bài tiếp theo"
            else "1 bài hiện tại · ${room.queue.size} bài tiếp theo"
            Text(count, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text("Nhiều phiếu nhất được phát trước", color = QueueMuted, fontSize = 11.sp)
        }
        if (isHost || room.allowAdd) {
            Surface(
                onClick = { picking = true },
                shape = CircleShape,
                color = QueueAccent
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = GrandSoniqIcons.Add,
                        contentDescription = null,
                        tint = BrowseDesign.Background,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Thêm bài",
                        color = BrowseDesign.Background,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }
    }

    if (picking && (isHost || room.allowAdd)) {
        SongSearchDialog(
            excludedIds = room.queue.map { it.id }.toSet() + room.trackId,
            suggestions = playerSongs,
            onSearch = onSearch,
            onAdd = onAdd,
            onDismiss = { picking = false }
        )
    }

    if (room.queue.isEmpty()) {
        Text(
            "Chưa có bài nào trong hàng chờ.",
            modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
            color = QueueMuted, fontSize = 13.sp, textAlign = TextAlign.Center
        )
    }

    // Mỗi dòng chỉ có tên bài, nút phiếu và tay kéo 6 chấm; chạm vào dòng để hiện thao tác khác
    displayQueue.forEachIndexed { index, track ->
        key(track.id) {
        val canManage = isHost || room.allowReorder || track.addedBy == myUid
        val isVoted = myUid in track.voters
        val isDragging = track.id == draggedId
        val rowShape = RoundedCornerShape(16.dp)
        Column(
            Modifier
                .fillMaxWidth()
                .zIndex(if (isDragging) 1f else 0f)
                .graphicsLayer {
                    if (isDragging) {
                        translationY = dragOffsetY
                        scaleX = 1.02f
                        scaleY = 1.02f
                    }
                }
                .onSizeChanged { size -> if (size.height > 0) rowHeightPx = size.height.toFloat() }
                .shadow(if (isDragging) 12.dp else 0.dp, rowShape)
                .clip(rowShape)
                .background(if (isDragging) Color.White.copy(alpha = 0.14f) else QueueRow)
                .border(
                    1.dp,
                    if (isDragging) QueueAccent.copy(alpha = 0.45f) else QueueRowBorder,
                    rowShape
                )
        ) {
            Row(
                Modifier.fillMaxWidth()
                    .clickable(enabled = canManage && draggedId == null) {
                        expandedId = if (expandedId == track.id) null else track.id
                    }
                    .padding(start = 11.dp, end = if (canReorder) 4.dp else 11.dp, top = 9.dp, bottom = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GrandSoniqArtwork(
                    url = playerCoverMap[track.id] ?: localCovers[track.id].orEmpty(),
                    modifier = Modifier.size(42.dp),
                    shape = RoundedCornerShape(10.dp),
                    fallbackIcon = GrandSoniqIcons.MusicNote
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        track.title, color = Color.White, fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    Text(track.artist, color = QueueMuted, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (isVoted) QueueAccent.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.08f))
                        .border(
                            1.dp,
                            if (isVoted) QueueAccent.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.14f),
                            CircleShape
                        )
                        .clickable(role = Role.Button) { onVote(track.id) }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = if (isVoted) GrandSoniqIcons.FavoriteFilled else GrandSoniqIcons.FavoriteOutline,
                        contentDescription = null,
                        tint = if (isVoted) QueueAccent else Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "${track.voters.size}",
                        color = if (isVoted) QueueAccent else Color.White,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (canReorder) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .pointerInput(track.id) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = {
                                        val startIdx = displayQueue.indexOfFirst { it.id == track.id }
                                        if (startIdx >= 0) {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            expandedId = null
                                            draggedId = track.id
                                            dragStartIndex = startIdx
                                            dragOffsetY = 0f
                                            currentOnDraggingChange(true)
                                        }
                                    },
                                    onDragEnd = { finishDrag(true) },
                                    onDragCancel = { finishDrag(false) },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        val activeIdx = displayQueue.indexOfFirst { it.id == track.id }
                                        if (activeIdx >= 0 && displayQueue.size > 1) {
                                            val step = stepVerticalDragSwap(
                                                currentIndex = activeIdx,
                                                itemCount = displayQueue.size,
                                                dragOffsetY = dragOffsetY + dragAmount.y,
                                                rowHeightPx = rowHeightPx + rowSpacingPx,
                                                onSwap = { from, to ->
                                                    displayQueue = displayQueue.toMutableList().apply {
                                                        add(to, removeAt(from))
                                                    }
                                                }
                                            )
                                            dragOffsetY = step.remainingOffsetY
                                        }
                                    }
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        JamSixDotDragHandle(
                            tint = if (isDragging) QueueAccent else Color.White.copy(alpha = 0.45f)
                        )
                    }
                }
            }
            if (canManage && expandedId == track.id) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(Color.White.copy(alpha = 0.03f)),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    if (isHost) QueueAction("▶ Phát") { onPlay(track.id) }
                    if (isHost || room.allowReorder) {
                        if (index > 0) QueueAction("↑ Lên") { onMove(track.id, -1) }
                        if (index < displayQueue.lastIndex) QueueAction("↓ Xuống") { onMove(track.id, 1) }
                    }
                    if (isHost || track.addedBy == myUid) QueueAction("Xóa") { onRemove(track.id) }
                }
            }
        }
        }
    }

    if (!isHost && room.allowSkip && room.queue.isNotEmpty()) QueueAction("Bỏ qua bài đang phát ⏭", onSkip)
    if (!isHost && !room.allowAdd) {
        Text("Chủ phòng đang tắt quyền thêm bài.", color = QueueMuted, fontSize = 12.sp)
    }

    if (isHost) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White.copy(alpha = 0.04f))
                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button) { showPermissions = !showPermissions }
                    .padding(horizontal = 13.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = GrandSoniqIcons.Settings,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Quyền của thành viên",
                        color = Color.White.copy(alpha = 0.88f),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = if (showPermissions) "▴" else "▾",
                    color = QueueMuted,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            if (showPermissions) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 13.dp)) {
                    PermissionRow("Thêm bài", room.allowAdd) { onPermission("allow_add", it) }
                    PermissionRow("Đổi thứ tự", room.allowReorder) { onPermission("allow_reorder", it) }
                    PermissionRow("Bỏ qua bài", room.allowSkip) { onPermission("allow_skip", it) }
                }
            }
        }
    }
}

@Composable
private fun JamSixDotDragHandle(
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(16.dp)) {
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
private fun SongSearchDialog(
    excludedIds: Set<String>,
    suggestions: List<Song>,
    onSearch: suspend (String) -> List<Song>,
    onAdd: (Song) -> Unit,
    onDismiss: () -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Song>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }

    LaunchedEffect(query) {
        failed = false
        results = emptyList()
        if (query.isBlank()) {
            searching = false
            return@LaunchedEffect
        }
        searching = true
        delay(300L) // chờ gõ xong
        try {
            results = onSearch(query)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.e("LiveJamSearch", "Search failed", e)
            failed = true
        }
        searching = false
    }

    SocialDialog("Thêm bài vào hàng chờ", onDismiss) {
        val inputStyle = LocalTextStyle.current.copy(color = Color.White, fontSize = 14.sp, lineHeight = 20.sp)
        BasicTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            textStyle = inputStyle,
            cursorBrush = SolidColor(QueueAccent),
            decorationBox = { field ->
                Box(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFF0F0F15))
                        .padding(14.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (query.isEmpty()) Text("Tìm tên bài hát hoặc nghệ sĩ", color = QueueMuted, style = inputStyle, maxLines = 1)
                    field()
                }
            }
        )
        val shown = (if (query.isBlank()) suggestions else results)
            .filter { it.id.isNotBlank() && it.id !in excludedIds }
            .distinctBy { it.id }
            .let { if (query.isBlank()) it.take(15) else it }
        val status = when {
            searching -> "Đang tìm…"
            failed -> "Không tìm được, vui lòng thử lại."
            query.isNotBlank() && shown.isEmpty() -> "Không có bài phù hợp."
            query.isBlank() && shown.isEmpty() -> "Nhập tên bài để tìm."
            query.isBlank() -> "Gợi ý từ trình phát của bạn"
            else -> null
        }
        status?.let { Text(it, color = QueueMuted, fontSize = 12.sp) }
        LazyColumn(Modifier.heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(shown, key = { it.id }) { song ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(QueueRow)
                        .padding(start = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            song.title, color = Color.White, fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                        Text(song.artistName, color = QueueMuted, fontSize = 11.sp, maxLines = 1)
                    }
                    QueueAction("Thêm") { onAdd(song) }
                }
            }
        }
    }
}

@Composable
private fun QueueAction(label: String, onClick: () -> Unit) {
    Text(
        label,
        modifier = Modifier.clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 12.dp),
        color = QueueAccent,
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun PermissionRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f), color = QueueMuted, fontSize = 13.sp)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
