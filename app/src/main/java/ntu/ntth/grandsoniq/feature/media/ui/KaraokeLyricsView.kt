package ntu.ntth.grandsoniq.feature.media.ui

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import ntu.ntth.grandsoniq.core.common.DateTimeUtils
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.feature.media.data.LyricLine
import ntu.ntth.grandsoniq.feature.player.viewmodel.PlayerUiEvent
import ntu.ntth.grandsoniq.feature.player.viewmodel.PlayerUiState
import ntu.ntth.grandsoniq.feature.player.viewmodel.PlayerViewModel
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqBackground
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqDivider
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqElevated
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqOnAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqPanel
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextMuted
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextPrimary
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTheme

@Composable
fun KaraokeLyricsRoute(
    viewModel: PlayerViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is PlayerUiEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
                is PlayerUiEvent.ShareSong -> {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, event.shareText)
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "Chia sẻ bài hát"))
                }
            }
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        KaraokeLyricsScreen(
            state = state,
            onBack = onBack,
            onSeekTo = viewModel::seekTo,
            onTogglePlayPause = viewModel::togglePlayPause,
            onSkipPrevious = viewModel::skipPrevious,
            onSkipNext = viewModel::skipNext,
            onShare = { viewModel.shareSong(state.currentSong) },
            modifier = Modifier.padding(innerPadding)
        )
    }
}

@Composable
fun KaraokeLyricsScreen(
    state: PlayerUiState,
    onBack: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier
) {
    val song = state.currentSong
    var karaokeHighlightEnabled by remember { mutableStateOf(true) }
    var autoScrollPaused by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress && state.hasSyncedLyrics) {
            autoScrollPaused = true
        }
    }

    LaunchedEffect(state.activeLyricIndex, karaokeHighlightEnabled, autoScrollPaused) {
        if (karaokeHighlightEnabled && !autoScrollPaused && state.activeLyricIndex >= 0) {
            val targetIndex = (state.activeLyricIndex - 2).coerceAtLeast(0)
            listState.animateScrollToItem(targetIndex)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(GrandSoniqBackground)
            .padding(horizontal = 20.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("lyrics_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Quay lại trình phát",
                    tint = GrandSoniqTextPrimary
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = song?.title ?: "Lời bài hát",
                    color = GrandSoniqTextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (song != null) {
                    Text(
                        text = song.artistName,
                        color = GrandSoniqTextMuted,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Surface(
                onClick = { karaokeHighlightEnabled = !karaokeHighlightEnabled },
                shape = RoundedCornerShape(50),
                color = if (karaokeHighlightEnabled) GrandSoniqAccent else GrandSoniqPanel,
                modifier = Modifier.testTag("lyrics_karaoke_toggle")
            ) {
                Text(
                    text = "Karaoke",
                    color = if (karaokeHighlightEnabled) GrandSoniqOnAccent else GrandSoniqTextMuted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (state.lyrics.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lyrics,
                        contentDescription = null,
                        tint = GrandSoniqAccent,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Chưa có lời bài hát cho ca khúc này",
                        color = GrandSoniqTextPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Hãy chọn một bài hát có lời đồng bộ hoặc quay lại màn hình Đang phát.",
                        color = GrandSoniqTextMuted,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(vertical = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(
                        items = state.lyrics,
                        key = { index, line -> "${index}_${line.timeMs}_${line.text.hashCode()}" }
                    ) { index, line ->
                        val isActive = karaokeHighlightEnabled && index == state.activeLyricIndex
                        LyricLineRow(
                            line = line,
                            isActive = isActive,
                            onClick = {
                                if (line.timeMs >= 0L) {
                                    autoScrollPaused = false
                                    onSeekTo(line.timeMs)
                                }
                            }
                        )
                    }
                }
            }

            androidx.compose.animation.AnimatedVisibility(
                visible = autoScrollPaused && state.hasSyncedLyrics && state.activeLyricIndex >= 0,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 12.dp)
            ) {
                Surface(
                    onClick = {
                        autoScrollPaused = false
                        val target = (state.activeLyricIndex - 2).coerceAtLeast(0)
                        coroutineScope.launch {
                            listState.animateScrollToItem(target)
                        }
                    },
                    shape = RoundedCornerShape(50),
                    color = GrandSoniqElevated
                ) {
                    Text(
                        text = "Về đoạn đang phát",
                        color = GrandSoniqAccent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }
        }

        LyricsMiniTransportBar(
            currentPositionMs = state.currentPositionMs,
            durationMs = if (state.durationMs > 0L) state.durationMs else song?.duration ?: 0L,
            progress = state.progress,
            isPlaying = state.isPlaying,
            onTogglePlayPause = onTogglePlayPause,
            onSkipPrevious = onSkipPrevious,
            onSkipNext = onSkipNext,
            onShare = onShare
        )
    }
}

@Composable
private fun LyricLineRow(
    line: LyricLine,
    isActive: Boolean,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = line.timeMs >= 0L, onClick = onClick)
            .padding(vertical = 4.dp, horizontal = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .height(if (isActive) 28.dp else 18.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(if (isActive) GrandSoniqAccent else Color.Transparent)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = line.text,
            color = if (isActive) GrandSoniqTextPrimary else GrandSoniqTextMuted,
            fontSize = if (isActive) 21.sp else 17.sp,
            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
            lineHeight = if (isActive) 28.sp else 24.sp
        )
    }
}

@Composable
private fun LyricsMiniTransportBar(
    currentPositionMs: Long,
    durationMs: Long,
    progress: Float,
    isPlaying: Boolean,
    onTogglePlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onShare: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(GrandSoniqPanel)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            color = GrandSoniqAccent,
            trackColor = GrandSoniqDivider,
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
        )

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = DateTimeUtils.formatTrackDuration(currentPositionMs),
                color = GrandSoniqTextMuted,
                fontSize = 11.sp
            )
            Text(
                text = DateTimeUtils.formatTrackDuration(durationMs),
                color = GrandSoniqTextMuted,
                fontSize = 11.sp
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onShare) {
                Icon(
                    imageVector = Icons.Rounded.Share,
                    contentDescription = "Chia sẻ",
                    tint = GrandSoniqTextMuted
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onSkipPrevious) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = "Bài trước",
                        tint = GrandSoniqTextPrimary
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    onClick = onTogglePlayPause,
                    shape = CircleShape,
                    color = GrandSoniqAccent,
                    contentColor = GrandSoniqOnAccent,
                    modifier = Modifier.size(50.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isPlaying) "Tạm dừng" else "Phát",
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                IconButton(onClick = onSkipNext) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Bài tiếp theo",
                        tint = GrandSoniqTextPrimary
                    )
                }
            }

            Spacer(modifier = Modifier.width(48.dp))
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF111514, heightDp = 820)
@Composable
private fun KaraokeLyricsScreenPreview() {
    val song = Song(
        id = "s_lyrics",
        title = "Sau cơn mưa",
        artistName = "An Nhiên",
        duration = 220_000L
    )
    val state = PlayerUiState(
        currentSong = song,
        isPlaying = true,
        currentPositionMs = 42_000L,
        durationMs = 220_000L,
        progress = 42_000f / 220_000f,
        lyrics = listOf(
            LyricLine(0L, "Phố vắng đêm nay mưa rơi nhẹ nhàng"),
            LyricLine(18_000L, "Ánh đèn khuya hắt lên vệt nắng tàn"),
            LyricLine(38_000L, "Sau cơn mưa bầu trời lại trong xanh"),
            LyricLine(60_000L, "Gửi lại câu hát theo gió mây bay")
        ),
        hasSyncedLyrics = true,
        activeLyricIndex = 2
    )
    GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
        KaraokeLyricsScreen(
            state = state,
            onBack = {},
            onSeekTo = {},
            onTogglePlayPause = {},
            onSkipPrevious = {},
            onSkipNext = {},
            onShare = {}
        )
    }
}
