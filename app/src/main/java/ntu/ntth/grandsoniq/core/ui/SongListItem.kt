package ntu.ntth.grandsoniq.core.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.ui.theme.CatalogDetailDesign
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqBackground
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqOnAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextMuted
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextPrimary
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTheme
import ntu.ntth.grandsoniq.core.ui.icons.GrandSoniqIcons

@Composable
fun SongListItem(
    song: Song,
    isPlaying: Boolean,
    isPlaybackActive: Boolean = isPlaying,
    isDownloaded: Boolean = false,
    trackNumber: Int? = null,
    subtitleOverride: String? = null,
    showArtwork: Boolean = trackNumber == null,
    onClick: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier,
    catalogDetailStyle: Boolean = false,
    onLongClick: (() -> Unit)? = null,
) {
    val availability = songPlaybackAvailability(song, isDownloaded)
    val playbackActions = LocalSongPlaybackActions.current
    val handleClick = { dispatchSongPlaybackAction(availability, playbackActions, onClick) }
    val longPressFeedback = rememberSongLongPressFeedback(onLongClick)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .songRowInteractive(
                onClick = handleClick,
                feedback = longPressFeedback,
                shape = RoundedCornerShape(10.dp)
            )
            .alpha(if (availability == SongPlaybackAvailability.AVAILABLE) 1f else 0.45f)
            .then(
                if (catalogDetailStyle) Modifier.heightIn(min = 68.dp).padding(vertical = 8.dp)
                else Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (trackNumber != null) {
            Text(
                text = trackNumber.toString(),
                color = when {
                    catalogDetailStyle -> CatalogDetailDesign.Muted
                    isPlaying -> GrandSoniqAccent
                    else -> GrandSoniqTextMuted
                },
                fontSize = 14.sp,
                fontWeight = if (isPlaying) FontWeight.Bold else FontWeight.Medium,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(if (showArtwork) 20.dp else 24.dp)
            )
        }
        if (showArtwork || trackNumber == null) {
            GrandSoniqArtwork(
                url = song.coverUrl,
                modifier = Modifier.size(if (catalogDetailStyle) 52.dp else 48.dp),
                shape = RoundedCornerShape(if (catalogDetailStyle) 10.dp else 8.dp),
                fallbackIcon = GrandSoniqIcons.MusicNote
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(if (catalogDetailStyle) 3.dp else 2.dp)
        ) {
            Text(
                text = song.title,
                color = when {
                    catalogDetailStyle -> Color.White
                    isPlaying -> GrandSoniqAccent
                    else -> GrandSoniqTextPrimary
                },
                fontSize = if (catalogDetailStyle) 16.sp else 15.sp,
                fontWeight = if (catalogDetailStyle) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (isDownloaded && !catalogDetailStyle) {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(GrandSoniqAccent),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = GrandSoniqIcons.ArrowDownward,
                            contentDescription = stringResource(R.string.common_downloaded),
                            tint = GrandSoniqOnAccent,
                            modifier = Modifier.size(10.dp)
                        )
                    }
                }
                Text(
                    text = subtitleOverride ?: song.artistName,
                    color = if (catalogDetailStyle) CatalogDetailDesign.Muted else GrandSoniqTextMuted,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (isPlaying) {
            val playingDesc = stringResource(R.string.common_playing)
            val pausedDesc = stringResource(R.string.common_paused)
            PlayingWaveBadge(
                isPlaying = isPlaybackActive,
                color = GrandSoniqAccent,
                badgeSize = if (catalogDetailStyle) 32.dp else 28.dp,
                waveSize = if (catalogDetailStyle) 17.dp else 15.dp,
                modifier = Modifier.semantics {
                    contentDescription = if (isPlaybackActive) playingDesc else pausedDesc
                }
            )
        }

        if (!catalogDetailStyle) SongPlaybackStatusIcon(availability, Modifier.size(18.dp))

        IconButton(
            onClick = onMoreClick,
            modifier = Modifier.size(if (catalogDetailStyle) 44.dp else 32.dp)
        ) {
            Icon(
                imageVector = GrandSoniqIcons.MoreVert,
                contentDescription = stringResource(R.string.common_more_options),
                tint = if (catalogDetailStyle) Color.White else GrandSoniqTextMuted,
                modifier = Modifier.size(if (catalogDetailStyle) 24.dp else 19.dp)
            )
        }
    }
}

@Composable
fun EqualizerWaveBars(
    isAnimating: Boolean,
    color: Color = GrandSoniqAccent,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "equalizer_wave_bars")
    val barFractions = listOf(
        infiniteTransition.animateFloat(
            initialValue = 0.30f,
            targetValue = 0.95f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 420, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "bar_1"
        ),
        infiniteTransition.animateFloat(
            initialValue = 0.92f,
            targetValue = 0.28f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 540, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "bar_2"
        ),
        infiniteTransition.animateFloat(
            initialValue = 0.40f,
            targetValue = 1.00f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 360, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "bar_3"
        ),
        infiniteTransition.animateFloat(
            initialValue = 0.78f,
            targetValue = 0.25f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 480, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "bar_4"
        )
    )

    Canvas(modifier = modifier) {
        val barCount = barFractions.size
        val gap = size.width * 0.14f
        val barWidth = (size.width - gap * (barCount - 1)) / barCount
        val radius = CornerRadius(barWidth / 2f, barWidth / 2f)

        barFractions.forEachIndexed { index, state ->
            val fraction = if (isAnimating) state.value else 0.35f
            val barHeight = (size.height * fraction).coerceAtLeast(barWidth)
            val left = index * (barWidth + gap)
            val top = size.height - barHeight
            drawRoundRect(
                color = color,
                topLeft = Offset(left, top),
                size = Size(barWidth, barHeight),
                cornerRadius = radius
            )
        }
    }
}

/**
 * Icon gợn sóng đồng bộ cho bài hát đang phát (dùng chung giữa QueueSheet và HomeScreen):
 * vòng tròn nền nhẹ + gợn sóng lan tỏa khi đang phát + [EqualizerWaveBars].
 */
@Composable
fun PlayingWaveBadge(
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    color: Color = GrandSoniqAccent,
    badgeSize: Dp = 34.dp,
    waveSize: Dp = 18.dp
) {
    val ripplePhase = if (isPlaying) {
        val transition = rememberInfiniteTransition(label = "playing_wave_badge_ripple")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "ripple_phase"
        ).value
    } else {
        0f
    }

    Box(
        modifier = modifier
            .size(badgeSize)
            .clip(CircleShape)
            .background(color.copy(alpha = if (isPlaying) 0.16f else 0.10f)),
        contentAlignment = Alignment.Center
    ) {
        if (isPlaying) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val minRadius = size.minDimension * 0.28f
                val maxRadius = size.minDimension * 0.49f
                for (ring in 0..1) {
                    val progress = (ripplePhase + ring * 0.5f) % 1f
                    val radius = minRadius + (maxRadius - minRadius) * progress
                    val alpha = (1f - progress) * 0.36f
                    drawCircle(
                        color = color.copy(alpha = alpha),
                        radius = radius,
                        style = Stroke(width = 1.25.dp.toPx())
                    )
                }
            }
        }
        EqualizerWaveBars(
            isAnimating = isPlaying,
            color = color,
            modifier = Modifier.size(waveSize)
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF111514)
@Composable
private fun SongListItemPreview() {
    GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
        Column(modifier = Modifier.background(GrandSoniqBackground)) {
            SongListItem(
                song = Song(id = "1", title = "Sau cơn mưa", artistName = "An Nhiên"),
                isPlaying = true,
                isDownloaded = true,
                onClick = {},
                onMoreClick = {}
            )
            SongListItem(
                song = Song(id = "2", title = "Đèn phố", artistName = "Hải Nam"),
                isPlaying = false,
                isDownloaded = false,
                onClick = {},
                onMoreClick = {}
            )
        }
    }
}
