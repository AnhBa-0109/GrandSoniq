package ntu.ntth.grandsoniq.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.model.HomeBanner
import ntu.ntth.grandsoniq.core.ui.icons.GrandSoniqIcons
import ntu.ntth.grandsoniq.ui.theme.HomeDesign

/**
 * Thẻ banner dùng chung theo thiết kế PR #98:
 * - Không có ảnh: nền fluid động [DynamicFluidBannerSurface].
 * - Tin tức có ảnh: ảnh nền toàn khung kèm badge & khối glass tối ở đáy.
 * - Liên kết Album/Nghệ sĩ/Playlist/Bài hát có ảnh: nền chuyển sắc radial glow theo màu bìa + ảnh nổi bên phải.
 */
@Composable
internal fun GrandSoniqHomeBannerCard(
    banner: HomeBanner,
    modifier: Modifier = Modifier,
    height: Dp = 172.dp,
    onClick: (() -> Unit)? = null
) {
    val clickModifier = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
    val shape = RoundedCornerShape(26.dp)

    if (banner.imageUrl.isBlank()) {
        DynamicFluidBannerSurface(
            seed = banner.id.ifBlank { banner.title },
            title = banner.title,
            subtitle = banner.subtitle,
            ctaLabel = if (banner.isNewsBanner) stringResource(R.string.gov_banner_cta_label) else "",
            compact = true,
            modifier = modifier
                .height(height)
                .clip(shape)
                .then(clickModifier)
        )
        return
    }

    val targetType = banner.normalizedTargetType
    val (badgeRes, ctaRes, isPlayAction) = when (targetType) {
        HomeBanner.TARGET_ALBUM -> Triple(R.string.home_banner_badge_album, R.string.home_banner_cta_listen, true)
        HomeBanner.TARGET_ARTIST -> Triple(R.string.home_banner_badge_artist, R.string.home_banner_cta_explore, false)
        HomeBanner.TARGET_NEWS -> Triple(R.string.home_banner_badge_news, R.string.home_banner_cta_detail, false)
        HomeBanner.TARGET_SONG -> Triple(R.string.home_banner_badge_song, R.string.home_banner_cta_play, true)
        else -> Triple(R.string.home_banner_badge_playlist, R.string.home_banner_cta_play, true)
    }

    if (targetType == HomeBanner.TARGET_NEWS) {
        HomeNewsGlassBannerCard(
            banner = banner,
            badgeRes = badgeRes,
            ctaRes = ctaRes,
            height = height,
            modifier = modifier,
            onClick = onClick
        )
        return
    }

    val coverTint = rememberCoverColor(banner.imageUrl, HomeDesign.Artwork)
    val baseLeft = remember(coverTint) { lerp(coverTint, Color.Black, 0.44f) }
    val baseDeep = remember(coverTint) { lerp(coverTint, Color.Black, 0.62f) }
    val glowCenter = remember(coverTint) { lerp(coverTint, Color.White, 0.26f) }
    val ctaIconTint = remember(coverTint) { lerp(coverTint, Color.Black, 0.72f) }

    Box(
        modifier = modifier
            .height(height)
            .clip(shape)
            .background(Brush.linearGradient(listOf(baseLeft, baseDeep)))
            .drawWithCache {
                val rightGlow = Brush.radialGradient(
                    colors = listOf(
                        glowCenter.copy(alpha = 0.86f),
                        coverTint.copy(alpha = 0.46f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.78f, size.height * 0.42f),
                    radius = size.width * 0.78f
                )
                val leftAmbientGlow = Brush.radialGradient(
                    colors = listOf(
                        coverTint.copy(alpha = 0.34f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.14f, size.height * 0.82f),
                    radius = size.width * 0.65f
                )
                onDrawBehind {
                    drawRect(rightGlow)
                    drawRect(leftAmbientGlow)
                }
            }
            .border(1.dp, Color.White.copy(alpha = 0.16f), shape)
            .then(clickModifier)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f))
                        .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = stringResource(badgeRes).uppercase(),
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.8.sp
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    if (banner.title.isNotBlank()) {
                        Text(
                            text = banner.title,
                            color = Color.White,
                            fontSize = 18.sp,
                            lineHeight = 22.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (banner.subtitle.isNotBlank()) {
                        Text(
                            text = banner.subtitle,
                            color = Color.White.copy(alpha = 0.80f),
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f))
                        .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                        .padding(start = 4.dp, end = 14.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(Color.White),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isPlayAction) GrandSoniqIcons.Play else GrandSoniqIcons.ChevronRight,
                            contentDescription = null,
                            tint = ctaIconTint,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Text(
                        text = stringResource(ctaRes),
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            BannerRightVisual(
                targetType = targetType,
                imageUrl = banner.imageUrl
            )
        }
    }
}

@Composable
private fun BannerRightVisual(
    targetType: String,
    imageUrl: String
) {
    when (targetType) {
        HomeBanner.TARGET_ARTIST -> {
            val ringBrush = Brush.linearGradient(
                listOf(HomeDesign.Lime, Color(0xFFC084FC), Color(0xFFF472B6))
            )
            Box(
                modifier = Modifier
                    .size(110.dp)
                    .clip(CircleShape)
                    .background(ringBrush)
                    .padding(3.dp)
            ) {
                GrandSoniqArtwork(
                    url = imageUrl,
                    modifier = Modifier.fillMaxSize(),
                    shape = CircleShape,
                    fallbackIcon = GrandSoniqIcons.Person,
                    iconSizeFraction = 0.42f
                )
            }
        }

        HomeBanner.TARGET_PLAYLIST -> {
            Box(modifier = Modifier.size(114.dp), contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size(106.dp)
                        .graphicsLayer {
                            rotationZ = 6f
                            translationX = 6.dp.toPx()
                            translationY = (-5).dp.toPx()
                        }
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.White.copy(alpha = 0.14f))
                        .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(18.dp))
                )
                GrandSoniqArtwork(
                    url = imageUrl,
                    modifier = Modifier
                        .size(108.dp)
                        .dropShadow(
                            RoundedCornerShape(18.dp),
                            Shadow(radius = 20.dp, color = Color.Black.copy(alpha = 0.45f), offset = DpOffset(0.dp, 8.dp))
                        )
                        .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(18.dp)),
                    shape = RoundedCornerShape(18.dp),
                    fallbackIcon = GrandSoniqIcons.QueueMusic,
                    iconSizeFraction = 0.36f
                )
            }
        }

        else -> {
            GrandSoniqArtwork(
                url = imageUrl,
                modifier = Modifier
                    .size(112.dp)
                    .graphicsLayer { rotationZ = 3f }
                    .dropShadow(
                        RoundedCornerShape(18.dp),
                        Shadow(radius = 22.dp, color = Color.Black.copy(alpha = 0.45f), offset = DpOffset(0.dp, 10.dp))
                    )
                    .border(1.dp, Color.White.copy(alpha = 0.20f), RoundedCornerShape(18.dp)),
                shape = RoundedCornerShape(18.dp),
                fallbackIcon = GrandSoniqIcons.Album,
                iconSizeFraction = 0.36f
            )
        }
    }
}

@Composable
private fun HomeNewsGlassBannerCard(
    banner: HomeBanner,
    badgeRes: Int,
    ctaRes: Int,
    height: Dp,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val clickModifier = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
    val shape = RoundedCornerShape(26.dp)
    Box(
        modifier = modifier
            .height(height)
            .clip(shape)
            .background(HomeDesign.Artwork)
            .border(1.dp, Color.White.copy(alpha = 0.15f), shape)
            .then(clickModifier)
    ) {
        if (banner.imageUrl.isNotBlank()) {
            AsyncImage(
                model = banner.imageUrl,
                contentDescription = banner.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(badgeRes),
                color = HomeDesign.Lime,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.52f))
                    .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.Black.copy(alpha = 0.56f))
                    .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(18.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    if (banner.title.isNotBlank()) {
                        Text(
                            text = banner.title,
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (banner.subtitle.isNotBlank()) {
                        Text(
                            text = banner.subtitle,
                            color = Color.White.copy(alpha = 0.78f),
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(HomeDesign.Lime)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = stringResource(ctaRes),
                        color = HomeDesign.Background,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Icon(
                        imageVector = GrandSoniqIcons.ChevronRight,
                        contentDescription = null,
                        tint = HomeDesign.Background,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}
