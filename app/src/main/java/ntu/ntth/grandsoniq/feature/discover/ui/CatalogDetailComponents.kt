package ntu.ntth.grandsoniq.feature.discover.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.ui.RoundActionIconButton
import ntu.ntth.grandsoniq.core.ui.SkeletonBox
import ntu.ntth.grandsoniq.core.ui.SongSkeleton
import ntu.ntth.grandsoniq.core.ui.homeEdgeTint
import ntu.ntth.grandsoniq.core.ui.homeScrollBlur
import ntu.ntth.grandsoniq.core.ui.rememberCoverColor
import ntu.ntth.grandsoniq.core.ui.rememberShimmerProgress
import ntu.ntth.grandsoniq.ui.theme.CatalogDetailDesign
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqOnAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextPrimary
import ntu.ntth.grandsoniq.ui.theme.HomeDesign
import ntu.ntth.grandsoniq.core.ui.icons.GrandSoniqIcons

@Composable
internal fun rememberCatalogAccent(
    artworkUrl: String,
    fallback: Color = CatalogDetailDesign.Fallback
): Color {
    val extracted = key(artworkUrl) {
        rememberCoverColor(artworkUrl, fallback)
    }
    val contrastAdjusted = remember(extracted) {
        var color = extracted
        // White text at 4.5:1 allows background luminance up to 0.1833.
        while (color.luminance() > 0.1833f) {
            color = lerp(color, Color.Black, 0.12f)
        }
        color
    }
    val accent by animateColorAsState(contrastAdjusted, tween(300), label = "Catalog artwork accent")
    return accent
}

internal val ArtistBannerHeight = 300.dp
internal val AlbumCoverShape = RoundedCornerShape(20.dp)

private const val ArtistBannerFadeStart = 0.78f
private const val ArtistFadeAtBannerStart = 0.65f
private const val ArtistFadeAtBannerEnd = 0.83f

internal fun Modifier.catalogHeroGradient(accent: Color, artist: Boolean): Modifier = drawWithCache {
    val bg = CatalogDetailDesign.Background
    val end = (if (artist) 450.dp else 500.dp).toPx().coerceAtMost(size.height).coerceAtLeast(1f)
    val brush = if (artist) {
        val bannerEnd = (ArtistBannerHeight.toPx() / end).coerceAtMost(1f)
        Brush.verticalGradient(
            0f to accent,
            bannerEnd * ArtistBannerFadeStart to lerp(accent, bg, ArtistFadeAtBannerStart),
            bannerEnd to lerp(accent, bg, ArtistFadeAtBannerEnd),
            1f to bg,
            endY = end
        )
    } else {
        Brush.verticalGradient(
            0f to accent,
            0.30f to lerp(accent, bg, 0.20f),
            0.60f to lerp(accent, bg, 0.56f),
            0.84f to lerp(accent, bg, 0.88f),
            1f to bg,
            endY = end
        )
    }
    onDrawBehind { drawRect(brush) }
}

internal fun Modifier.catalogArtistBannerFade(accent: Color): Modifier = drawWithCache {
    val bg = CatalogDetailDesign.Background
    val brush = Brush.verticalGradient(
        0f to lerp(accent, Color.Black, 0.80f).copy(alpha = 0.35f),
        0.30f to Color.Transparent,
        ArtistBannerFadeStart to lerp(accent, bg, ArtistFadeAtBannerStart).copy(alpha = 0.80f),
        1f to lerp(accent, bg, ArtistFadeAtBannerEnd)
    )
    onDrawBehind { drawRect(brush) }
}

@Stable
internal class CollapsingHeaderState(
    private val listState: LazyListState,
    private val fallbackStickyOffsetPx: Float,
    private val fadeRangePx: Float,
    private val heroTitleItemIndex: Int = 0,
    private val heroPlayItemIndex: Int = 0
) {
    private var rootTopY by mutableFloatStateOf(0f)
    private var measuredStickyBottomY by mutableFloatStateOf(Float.NaN)
    private var heroTitleBottomY by mutableFloatStateOf(Float.MAX_VALUE)
    private var heroPlayBottomY by mutableFloatStateOf(Float.MAX_VALUE)

    private val stickyBarBottomY: Float
        get() = if (!measuredStickyBottomY.isNaN()) {
            measuredStickyBottomY
        } else {
            rootTopY + fallbackStickyOffsetPx
        }

    val titleProgress: Float by derivedStateOf {
        when {
            listState.firstVisibleItemIndex > heroTitleItemIndex -> 1f
            heroTitleBottomY == Float.MAX_VALUE -> 0f
            else -> ((stickyBarBottomY + fadeRangePx * 0.35f - heroTitleBottomY) / fadeRangePx).coerceIn(0f, 1f)
        }
    }

    val playProgress: Float by derivedStateOf {
        when {
            listState.firstVisibleItemIndex > heroPlayItemIndex -> 1f
            heroPlayBottomY == Float.MAX_VALUE -> 0f
            else -> ((stickyBarBottomY + fadeRangePx * 0.35f - heroPlayBottomY) / fadeRangePx).coerceIn(0f, 1f)
        }
    }

    fun trackRoot(): Modifier = Modifier.onGloballyPositioned { rootTopY = it.positionInRoot().y }

    fun trackStickyBar(): Modifier = Modifier.onGloballyPositioned { measuredStickyBottomY = it.boundsInRoot().bottom }

    fun trackHeroTitle(): Modifier = Modifier.onGloballyPositioned { heroTitleBottomY = it.boundsInRoot().bottom }

    fun trackHeroPlay(): Modifier = Modifier.onGloballyPositioned { heroPlayBottomY = it.boundsInRoot().bottom }
}

@Composable
internal fun rememberCollapsingHeaderState(
    listState: LazyListState,
    heroTitleItemIndex: Int = 0,
    heroPlayItemIndex: Int = 0
): CollapsingHeaderState {
    val density = LocalDensity.current
    val statusBarTopPx = WindowInsets.statusBars.getTop(density).toFloat()
    val fallbackStickyOffsetPx = statusBarTopPx + with(density) { 52.dp.toPx() }
    val fadeRangePx = with(density) { 36.dp.toPx() }
    return remember(listState, fallbackStickyOffsetPx, fadeRangePx, heroTitleItemIndex, heroPlayItemIndex) {
        CollapsingHeaderState(
            listState = listState,
            fallbackStickyOffsetPx = fallbackStickyOffsetPx,
            fadeRangePx = fadeRangePx,
            heroTitleItemIndex = heroTitleItemIndex,
            heroPlayItemIndex = heroPlayItemIndex
        )
    }
}

@Composable
internal fun CatalogGlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.14f))
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    0f to Color.White.copy(alpha = 0.42f),
                    0.5f to Color.White.copy(alpha = 0.10f),
                    1f to Color.White.copy(alpha = 0.28f)
                ),
                shape = CircleShape
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = GrandSoniqTextPrimary,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
internal fun CatalogTopBar(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    trailingIcon: ImageVector? = GrandSoniqIcons.MoreVert,
    trailingContentDescription: String = "",
    onTrailingClick: (() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        CatalogGlassIconButton(
            icon = GrandSoniqIcons.Back,
            contentDescription = stringResource(R.string.common_back),
            onClick = onBack
        )
        if (trailingIcon != null && onTrailingClick != null) {
            CatalogGlassIconButton(
                icon = trailingIcon,
                contentDescription = trailingContentDescription,
                onClick = onTrailingClick
            )
        }
    }
}

@Composable
internal fun CatalogStickyHeader(
    title: String,
    accent: Color,
    titleProgress: Float,
    playProgress: Float,
    showPlayButton: Boolean,
    onBack: () -> Unit,
    onPlayClick: () -> Unit,
    onTrailingClick: () -> Unit,
    modifier: Modifier = Modifier,
    headerState: CollapsingHeaderState? = null,
    centerTitleFixed: Boolean = false,
    trailingIcon: ImageVector? = GrandSoniqIcons.MoreVert,
    trailingContentDescription: String? = ""
) {
    val barProgress = maxOf(titleProgress, playProgress).coerceIn(0f, 1f)
    val topColor = lerp(accent, CatalogDetailDesign.Background, 0.32f).copy(alpha = 0.96f * barProgress)
    val midColor = lerp(accent, CatalogDetailDesign.Background, 0.62f).copy(alpha = 0.72f * barProgress)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (barProgress > 0.01f) {
                    Modifier.background(
                        Brush.verticalGradient(
                            0f to topColor,
                            0.62f to midColor,
                            1f to Color.Transparent
                        )
                    )
                } else {
                    Modifier
                }
            )
            .statusBarsPadding()
            .padding(bottom = 18.dp)
    ) {
        val barModifier = Modifier
            .fillMaxWidth()
            .then(headerState?.trackStickyBar() ?: Modifier)
            .padding(horizontal = 12.dp, vertical = 6.dp)

        if (centerTitleFixed) {
            Box(modifier = barModifier) {
                CatalogGlassIconButton(
                    icon = GrandSoniqIcons.Back,
                    contentDescription = stringResource(R.string.common_back),
                    onClick = onBack,
                    modifier = Modifier.align(Alignment.CenterStart)
                )

                if (titleProgress > 0.01f) {
                    Text(
                        text = title,
                        color = GrandSoniqTextPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 104.dp)
                            .graphicsLayer {
                                alpha = titleProgress
                                translationY = (1f - titleProgress) * 10f
                            }
                    )
                }

                Row(
                    modifier = Modifier.align(Alignment.CenterEnd),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (showPlayButton) {
                        CatalogHeaderPlayButton(
                            playProgress = playProgress,
                            onClick = onPlayClick
                        )
                    }
                    if (trailingIcon != null) {
                        CatalogGlassIconButton(
                            icon = trailingIcon,
                            contentDescription = trailingContentDescription.orEmpty(),
                            onClick = onTrailingClick
                        )
                    }
                }
            }
        } else {
            Row(
                modifier = barModifier,
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CatalogGlassIconButton(
                    icon = GrandSoniqIcons.Back,
                    contentDescription = stringResource(R.string.common_back),
                    onClick = onBack
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp)
                        .graphicsLayer {
                            alpha = titleProgress
                            translationY = (1f - titleProgress) * 10f
                        },
                    contentAlignment = BiasAlignment(
                        horizontalBias = if (showPlayButton) -playProgress else 0f,
                        verticalBias = 0f
                    )
                ) {
                    if (titleProgress > 0.01f) {
                        Text(
                            text = title,
                            color = GrandSoniqTextPrimary,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (showPlayButton) {
                    CatalogHeaderPlayButton(
                        playProgress = playProgress,
                        onClick = onPlayClick
                    )
                }

                if (trailingIcon != null) {
                    CatalogGlassIconButton(
                        icon = trailingIcon,
                        contentDescription = trailingContentDescription.orEmpty(),
                        onClick = onTrailingClick
                    )
                }
            }
        }
    }
}

@Composable
private fun CatalogHeaderPlayButton(
    playProgress: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(40.dp)
            .graphicsLayer {
                alpha = playProgress
                val scale = 0.88f + 0.12f * playProgress
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(GrandSoniqAccent)
            .clickable(enabled = playProgress > 0.1f, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = GrandSoniqIcons.Play,
            contentDescription = stringResource(R.string.common_play),
            tint = GrandSoniqOnAccent,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
internal fun CatalogDetailList(
    modifier: Modifier,
    listState: LazyListState = rememberLazyListState(),
    overlayContent: @Composable BoxScope.() -> Unit = {},
    content: LazyListScope.() -> Unit
) {
    Box(modifier.fillMaxSize().background(CatalogDetailDesign.Background)) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().homeScrollBlur(blurTop = false),
            contentPadding = PaddingValues(bottom = HomeDesign.DockContentPadding),
            content = content
        )
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(HomeDesign.DockFade).homeEdgeTint(top = false))
        overlayContent()
    }
}

@Composable
internal fun CatalogVerifiedBadge() {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(20.dp)) {
        Icon(
            GrandSoniqIcons.Verified,
            stringResource(R.string.album_verified_artist_desc),
            modifier = Modifier.size(20.dp),
            tint = CatalogDetailDesign.Gold
        )
        Icon(
            GrandSoniqIcons.Check, null, modifier = Modifier.size(10.dp),
            tint = GrandSoniqOnAccent
        )
    }
}

@Composable
internal fun CatalogPlaybackButtons(
    isShuffle: Boolean,
    onToggleShuffle: () -> Unit,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier,
    expandedLayout: Boolean = false
) {
    if (expandedLayout) {
        Row(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = onPlay,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 50.dp),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = GrandSoniqAccent,
                    contentColor = GrandSoniqOnAccent
                ),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp)
            ) {
                Icon(painterResource(R.drawable.ic_play), null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.common_play),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            OutlinedButton(
                onClick = onToggleShuffle,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 50.dp),
                shape = CircleShape,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isShuffle) GrandSoniqAccent else Color.White.copy(alpha = 0.32f)
                ),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = if (isShuffle) GrandSoniqAccent.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.08f),
                    contentColor = if (isShuffle) GrandSoniqAccent else Color.White
                ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Icon(
                    imageVector = GrandSoniqIcons.Shuffle,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.common_shuffle),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        return
    }
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RoundActionIconButton(
            icon = GrandSoniqIcons.Shuffle,
            contentDescription = stringResource(R.string.common_shuffle),
            onClick = onToggleShuffle,
            containerColor = Color.White.copy(alpha = 0.14f),
            iconTint = if (isShuffle) GrandSoniqAccent else Color.White,
            buttonSize = 56.dp,
            iconSize = 24.dp
        )
        Button(
            onClick = onPlay,
            modifier = Modifier.heightIn(min = 56.dp),
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = GrandSoniqAccent, contentColor = GrandSoniqOnAccent
            ),
            contentPadding = PaddingValues(start = 22.dp, end = 28.dp, top = 8.dp, bottom = 8.dp)
        ) {
            Icon(painterResource(R.drawable.ic_play), null, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.common_play), fontSize = 17.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
internal fun CatalogDetailSkeleton(artist: Boolean) {
    val shimmer = rememberShimmerProgress()
    Column {
        if (artist) {
            Box {
                SkeletonBox(Modifier.fillMaxWidth().height(ArtistBannerHeight), shimmerProgress = shimmer)
                SkeletonBox(Modifier.padding(start = 20.dp, top = 248.dp).size(104.dp), CircleShape, shimmer)
            }
        } else {
            Spacer(Modifier.height(72.dp))
            SkeletonBox(
                Modifier.align(Alignment.CenterHorizontally).padding(horizontal = 24.dp)
                    .widthIn(max = 260.dp).fillMaxWidth().aspectRatio(1f),
                AlbumCoverShape,
                shimmer
            )
        }
        SkeletonBox(
            Modifier.padding(start = 20.dp, top = 20.dp, bottom = 20.dp)
                .width(180.dp).height(24.dp),
            shimmerProgress = shimmer
        )
        repeat(3) {
            SongSkeleton(
                modifier = Modifier.heightIn(min = 68.dp),
                artworkSize = 52.dp,
                showRank = true,
                showTrailing = true,
                shimmerProgress = shimmer
            )
        }
    }
}
