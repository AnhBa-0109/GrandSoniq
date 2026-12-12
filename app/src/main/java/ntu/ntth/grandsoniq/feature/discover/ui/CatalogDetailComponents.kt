package ntu.ntth.grandsoniq.feature.discover.ui

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import ntu.ntth.grandsoniq.ui.theme.HomeDesign

@Composable
internal fun rememberCatalogAccent(artworkUrl: String): Color {
    val extracted = key(artworkUrl) {
        rememberCoverColor(artworkUrl, CatalogDetailDesign.Fallback)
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

@Composable
internal fun CatalogDetailList(modifier: Modifier, content: LazyListScope.() -> Unit) {
    Box(modifier.fillMaxSize().background(CatalogDetailDesign.Background)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().homeScrollBlur(blurTop = false),
            contentPadding = PaddingValues(bottom = HomeDesign.DockContentPadding),
            content = content
        )
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(HomeDesign.DockFade).homeEdgeTint(top = false))
    }
}

@Composable
internal fun CatalogVerifiedBadge() {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(20.dp)) {
        Icon(
            Icons.Filled.Verified,
            stringResource(R.string.album_verified_artist_desc),
            modifier = Modifier.size(20.dp),
            tint = CatalogDetailDesign.Gold
        )
        Icon(
            Icons.Filled.Check, null, modifier = Modifier.size(10.dp),
            tint = GrandSoniqOnAccent
        )
    }
}

@Composable
internal fun CatalogPlaybackButtons(
    isShuffle: Boolean,
    onToggleShuffle: () -> Unit,
    onPlay: () -> Unit
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        RoundActionIconButton(
            icon = Icons.Filled.Shuffle,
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
