package ntu.ntth.grandsoniq.core.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqPanel

/**
 * Trả về tiến độ animation shimmer dùng chung cho nhiều skeleton trong cùng màn hình,
 * giúp đồng bộ pha chuyển động và giảm chi phí animation.
 */
@Composable
fun rememberShimmerProgress(): State<Float> {
    val transition = rememberInfiniteTransition(label = "grandsoniq_shimmer")
    return transition.animateFloat(
        initialValue = -0.6f,
        targetValue = 1.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_sweep"
    )
}

@Composable
private fun rememberShimmerPalette(): Pair<Color, Color> {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return if (isDark) {
        Color(0xFF1F2622) to Color(0xFF2D3631)
    } else {
        Color(0xFFE3E7E4) to Color(0xFFF2F4F3)
    }
}

/**
 * Khối placeholder shimmer tái sử dụng. Đọc [shimmerProgress] trực tiếp trong `drawBehind`
 * để tránh recomposition mỗi khung hình.
 */
@Composable
fun SkeletonBox(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(6.dp),
    shimmerProgress: State<Float> = rememberShimmerProgress()
) {
    val (baseColor, highlightColor) = rememberShimmerPalette()
    Box(
        modifier = modifier
            .clip(shape)
            .drawBehind {
                val width = size.width.coerceAtLeast(1f)
                val height = size.height.coerceAtLeast(1f)
                val progress = shimmerProgress.value
                val sweepWidth = (width * 0.55f).coerceAtLeast(120f)
                val center = progress * width
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(baseColor, highlightColor, baseColor),
                        start = Offset(center - sweepWidth, 0f),
                        end = Offset(center + sweepWidth, height)
                    )
                )
            }
    )
}

@Composable
fun SongSkeleton(
    modifier: Modifier = Modifier,
    artworkSize: Dp = 48.dp,
    showRank: Boolean = false,
    showTrailing: Boolean = false,
    containerColor: Color? = null,
    shimmerProgress: State<Float> = rememberShimmerProgress()
) {
    val rowModifier = if (containerColor != null) {
        modifier
            .clip(RoundedCornerShape(10.dp))
            .background(containerColor)
    } else {
        modifier
    }

    Row(
        modifier = rowModifier.padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (showRank) {
            SkeletonBox(
                modifier = Modifier.size(width = 20.dp, height = 16.dp),
                shape = RoundedCornerShape(4.dp),
                shimmerProgress = shimmerProgress
            )
        }
        SkeletonBox(
            modifier = Modifier.size(artworkSize),
            shape = RoundedCornerShape(8.dp),
            shimmerProgress = shimmerProgress
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            SkeletonBox(
                modifier = Modifier
                    .fillMaxWidth(0.68f)
                    .height(14.dp),
                shape = RoundedCornerShape(4.dp),
                shimmerProgress = shimmerProgress
            )
            SkeletonBox(
                modifier = Modifier
                    .fillMaxWidth(0.42f)
                    .height(11.dp),
                shape = RoundedCornerShape(4.dp),
                shimmerProgress = shimmerProgress
            )
        }
        if (showTrailing) {
            SkeletonBox(
                modifier = Modifier.size(20.dp),
                shape = CircleShape,
                shimmerProgress = shimmerProgress
            )
        }
    }
}

@Composable
fun AlbumSkeleton(
    modifier: Modifier = Modifier,
    cardSize: Dp = 156.dp,
    shimmerProgress: State<Float> = rememberShimmerProgress()
) {
    Column(
        modifier = modifier.width(cardSize),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        SkeletonBox(
            modifier = Modifier.size(cardSize),
            shape = RoundedCornerShape(10.dp),
            shimmerProgress = shimmerProgress
        )
        SkeletonBox(
            modifier = Modifier
                .fillMaxWidth(0.78f)
                .height(14.dp),
            shape = RoundedCornerShape(4.dp),
            shimmerProgress = shimmerProgress
        )
        SkeletonBox(
            modifier = Modifier
                .fillMaxWidth(0.56f)
                .height(11.dp),
            shape = RoundedCornerShape(4.dp),
            shimmerProgress = shimmerProgress
        )
    }
}

@Composable
fun PlaylistSkeleton(
    modifier: Modifier = Modifier,
    cardSize: Dp = 148.dp,
    shimmerProgress: State<Float> = rememberShimmerProgress()
) {
    Column(
        modifier = modifier.width(cardSize),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        SkeletonBox(
            modifier = Modifier.size(cardSize),
            shape = RoundedCornerShape(8.dp),
            shimmerProgress = shimmerProgress
        )
        SkeletonBox(
            modifier = Modifier
                .fillMaxWidth(0.75f)
                .height(14.dp),
            shape = RoundedCornerShape(4.dp),
            shimmerProgress = shimmerProgress
        )
        SkeletonBox(
            modifier = Modifier
                .fillMaxWidth(0.5f)
                .height(11.dp),
            shape = RoundedCornerShape(4.dp),
            shimmerProgress = shimmerProgress
        )
    }
}

@Composable
fun ArtistSkeleton(
    modifier: Modifier = Modifier,
    avatarSize: Dp = 128.dp,
    shimmerProgress: State<Float> = rememberShimmerProgress()
) {
    Column(
        modifier = modifier.width(avatarSize),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        SkeletonBox(
            modifier = Modifier.size(avatarSize),
            shape = CircleShape,
            shimmerProgress = shimmerProgress
        )
        SkeletonBox(
            modifier = Modifier
                .fillMaxWidth(0.72f)
                .height(14.dp),
            shape = RoundedCornerShape(4.dp),
            shimmerProgress = shimmerProgress
        )
        SkeletonBox(
            modifier = Modifier
                .fillMaxWidth(0.45f)
                .height(11.dp),
            shape = RoundedCornerShape(4.dp),
            shimmerProgress = shimmerProgress
        )
    }
}

@Composable
fun MediaListRowSkeleton(
    isRound: Boolean = false,
    modifier: Modifier = Modifier,
    shimmerProgress: State<Float> = rememberShimmerProgress()
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SkeletonBox(
            modifier = Modifier.size(56.dp),
            shape = if (isRound) CircleShape else RoundedCornerShape(8.dp),
            shimmerProgress = shimmerProgress
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            SkeletonBox(
                modifier = Modifier
                    .fillMaxWidth(0.62f)
                    .height(15.dp),
                shape = RoundedCornerShape(4.dp),
                shimmerProgress = shimmerProgress
            )
            SkeletonBox(
                modifier = Modifier
                    .fillMaxWidth(0.38f)
                    .height(12.dp),
                shape = RoundedCornerShape(4.dp),
                shimmerProgress = shimmerProgress
            )
        }
    }
}

@Composable
fun HomeLoadingSkeleton(
    sidePadding: Dp = 16.dp,
    modifier: Modifier = Modifier
) {
    val shimmer = rememberShimmerProgress()
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        // Section: Bắt đầu nghe (cột 3 bài xếp dọc, trượt ngang)
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SkeletonBox(
                modifier = Modifier
                    .padding(horizontal = sidePadding)
                    .size(width = 136.dp, height = 22.dp),
                shape = RoundedCornerShape(6.dp),
                shimmerProgress = shimmer
            )
            LazyRow(
                userScrollEnabled = false,
                contentPadding = PaddingValues(horizontal = sidePadding),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(2) {
                    Column(
                        modifier = Modifier.width(310.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        repeat(3) {
                            SongSkeleton(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp),
                                artworkSize = 48.dp,
                                showTrailing = true,
                                containerColor = GrandSoniqPanel,
                                shimmerProgress = shimmer
                            )
                        }
                    }
                }
            }
        }

        // Section: Playlist gợi ý
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SkeletonBox(
                modifier = Modifier
                    .padding(horizontal = sidePadding)
                    .size(width = 148.dp, height = 22.dp),
                shape = RoundedCornerShape(6.dp),
                shimmerProgress = shimmer
            )
            LazyRow(
                userScrollEnabled = false,
                contentPadding = PaddingValues(horizontal = sidePadding),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(3) {
                    PlaylistSkeleton(shimmerProgress = shimmer)
                }
            }
        }

        // Section: Album nổi bật
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SkeletonBox(
                modifier = Modifier
                    .padding(horizontal = sidePadding)
                    .size(width = 140.dp, height = 22.dp),
                shape = RoundedCornerShape(6.dp),
                shimmerProgress = shimmer
            )
            LazyRow(
                userScrollEnabled = false,
                contentPadding = PaddingValues(horizontal = sidePadding),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(3) {
                    AlbumSkeleton(shimmerProgress = shimmer)
                }
            }
        }

        // Section: Nghệ sĩ
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SkeletonBox(
                modifier = Modifier
                    .padding(horizontal = sidePadding)
                    .size(width = 110.dp, height = 22.dp),
                shape = RoundedCornerShape(6.dp),
                shimmerProgress = shimmer
            )
            LazyRow(
                userScrollEnabled = false,
                contentPadding = PaddingValues(horizontal = sidePadding),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(3) {
                    ArtistSkeleton(shimmerProgress = shimmer)
                }
            }
        }
    }
}

@Composable
fun DiscoverSongListSkeleton(
    count: Int = 5,
    ranked: Boolean = false,
    modifier: Modifier = Modifier
) {
    val shimmer = rememberShimmerProgress()
    Column(modifier = modifier.fillMaxWidth()) {
        repeat(count) {
            SongSkeleton(
                modifier = Modifier.fillMaxWidth(),
                artworkSize = 52.dp,
                showRank = ranked,
                shimmerProgress = shimmer
            )
        }
    }
}

@Composable
fun DiscoverReleasesSkeleton(modifier: Modifier = Modifier) {
    val shimmer = rememberShimmerProgress()
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        repeat(2) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SkeletonBox(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f),
                    shape = RoundedCornerShape(8.dp),
                    shimmerProgress = shimmer
                )
                SkeletonBox(
                    modifier = Modifier
                        .fillMaxWidth(0.74f)
                        .height(14.dp),
                    shape = RoundedCornerShape(4.dp),
                    shimmerProgress = shimmer
                )
                SkeletonBox(
                    modifier = Modifier
                        .fillMaxWidth(0.48f)
                        .height(12.dp),
                    shape = RoundedCornerShape(4.dp),
                    shimmerProgress = shimmer
                )
            }
        }
    }
}

@Composable
fun DiscoverGenresSkeleton(modifier: Modifier = Modifier) {
    val shimmer = rememberShimmerProgress()
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        repeat(2) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                repeat(2) {
                    SkeletonBox(
                        modifier = Modifier
                            .weight(1f)
                            .height(108.dp),
                        shape = RoundedCornerShape(12.dp),
                        shimmerProgress = shimmer
                    )
                }
            }
        }
    }
}

@Composable
fun LibraryLoadingSkeleton(
    showRoundItems: Boolean = false,
    showSquareItems: Boolean = true,
    songOnly: Boolean = false,
    modifier: Modifier = Modifier
) {
    val shimmer = rememberShimmerProgress()
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (songOnly) {
            repeat(6) {
                SongSkeleton(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    artworkSize = 48.dp,
                    showTrailing = true,
                    shimmerProgress = shimmer
                )
            }
        } else {
            repeat(3) {
                MediaListRowSkeleton(
                    isRound = !showSquareItems && showRoundItems,
                    shimmerProgress = shimmer
                )
            }
            if (showRoundItems && showSquareItems) {
                repeat(2) {
                    MediaListRowSkeleton(
                        isRound = true,
                        shimmerProgress = shimmer
                    )
                }
            } else {
                repeat(2) {
                    MediaListRowSkeleton(
                        isRound = showRoundItems && !showSquareItems,
                        shimmerProgress = shimmer
                    )
                }
            }
        }
    }
}

@Composable
fun DetailScreenSkeleton(
    isRoundHero: Boolean = false,
    modifier: Modifier = Modifier
) {
    val shimmer = rememberShimmerProgress()
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(24.dp))
        SkeletonBox(
            modifier = Modifier.size(if (isRoundHero) 128.dp else 196.dp),
            shape = if (isRoundHero) CircleShape else RoundedCornerShape(14.dp),
            shimmerProgress = shimmer
        )
        Spacer(Modifier.height(18.dp))
        SkeletonBox(
            modifier = Modifier
                .fillMaxWidth(0.58f)
                .height(22.dp),
            shape = RoundedCornerShape(6.dp),
            shimmerProgress = shimmer
        )
        Spacer(Modifier.height(8.dp))
        SkeletonBox(
            modifier = Modifier
                .fillMaxWidth(0.42f)
                .height(14.dp),
            shape = RoundedCornerShape(4.dp),
            shimmerProgress = shimmer
        )
        Spacer(Modifier.height(18.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SkeletonBox(modifier = Modifier.size(34.dp), shape = CircleShape, shimmerProgress = shimmer)
                SkeletonBox(modifier = Modifier.size(34.dp), shape = CircleShape, shimmerProgress = shimmer)
            }
            SkeletonBox(
                modifier = Modifier.size(width = 104.dp, height = 42.dp),
                shape = RoundedCornerShape(50),
                shimmerProgress = shimmer
            )
        }
        Spacer(Modifier.height(20.dp))
        repeat(6) {
            SongSkeleton(
                modifier = Modifier.fillMaxWidth(),
                artworkSize = 48.dp,
                showTrailing = true,
                shimmerProgress = shimmer
            )
        }
    }
}
