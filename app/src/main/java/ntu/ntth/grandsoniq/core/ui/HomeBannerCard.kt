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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.model.HomeBanner
import ntu.ntth.grandsoniq.core.ui.icons.GrandSoniqIcons
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqBackground
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTheme
import ntu.ntth.grandsoniq.ui.theme.HomeDesign

private val FluidBannerInk = Color(0xFF141414)

/**
 * Thẻ banner dùng chung thống nhất cho toàn bộ loại đích (`news`, `playlist`, `album`, `artist`, `song`):
 * - Chiều cao, bo góc, cấu trúc 3 hàng (badge pill trên, tiêu đề/phụ đề giữa, CTA pill dưới) đồng bộ tuyệt đối.
 * - Có ảnh: nền chuyển sắc radial glow theo màu bìa + [BannerRightVisual] bên phải.
 * - Không có ảnh: nền fluid sóng động [DynamicFluidBannerSurface] với badge & CTA đồng nhất kiểu ink tối.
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
    val targetType = banner.normalizedTargetType
    val currentLocale = LocalConfiguration.current.locales[0] ?: Locale.ROOT
    val (badgeRes, ctaRes, isPlayAction) = when (targetType) {
        HomeBanner.TARGET_ALBUM -> Triple(R.string.home_banner_badge_album, R.string.home_banner_cta_listen, true)
        HomeBanner.TARGET_ARTIST -> Triple(R.string.home_banner_badge_artist, R.string.home_banner_cta_explore, false)
        HomeBanner.TARGET_NEWS -> Triple(R.string.home_banner_badge_news, R.string.home_banner_cta_detail, false)
        HomeBanner.TARGET_SONG -> Triple(R.string.home_banner_badge_song, R.string.home_banner_cta_play, true)
        else -> Triple(R.string.home_banner_badge_playlist, R.string.home_banner_cta_play, true)
    }

    if (banner.imageUrl.isBlank()) {
        Box(
            modifier = modifier
                .height(height)
                .clip(shape)
                .border(1.dp, Color.White.copy(alpha = 0.16f), shape)
                .then(clickModifier)
        ) {
            DynamicFluidBannerSurface(
                seed = banner.id.ifBlank { banner.title },
                title = "",
                compact = true,
                modifier = Modifier.fillMaxSize()
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
                    .padding(end = 68.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.10f))
                        .border(1.dp, Color.Black.copy(alpha = 0.16f), CircleShape)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = stringResource(badgeRes).uppercase(currentLocale),
                        color = FluidBannerInk,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.8.sp
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    if (banner.title.isNotBlank()) {
                        Text(
                            text = banner.title,
                            color = FluidBannerInk,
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
                            color = FluidBannerInk.copy(alpha = 0.78f),
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.10f))
                        .border(1.dp, Color.Black.copy(alpha = 0.16f), CircleShape)
                        .padding(start = 4.dp, end = 14.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(FluidBannerInk),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isPlayAction) GrandSoniqIcons.Play else GrandSoniqIcons.ChevronRight,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Text(
                        text = stringResource(ctaRes),
                        color = FluidBannerInk,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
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
                        text = stringResource(badgeRes).uppercase(currentLocale),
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

        HomeBanner.TARGET_NEWS -> {
            GrandSoniqArtwork(
                url = imageUrl,
                modifier = Modifier
                    .size(112.dp)
                    .graphicsLayer { rotationZ = -2f }
                    .dropShadow(
                        RoundedCornerShape(18.dp),
                        Shadow(radius = 22.dp, color = Color.Black.copy(alpha = 0.45f), offset = DpOffset(0.dp, 10.dp))
                    )
                    .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(18.dp)),
                shape = RoundedCornerShape(18.dp),
                fallbackIcon = GrandSoniqIcons.Campaign,
                iconSizeFraction = 0.36f
            )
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

@Preview(showBackground = true, backgroundColor = 0xFF0E0D14, widthDp = 390, name = "Unified Home Banner Cards")
@Composable
private fun GrandSoniqHomeBannerCardPreview() {
    GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(GrandSoniqBackground)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            listOf(
                HomeBanner(
                    id = "pv_news_fluid",
                    title = "Bản tin âm nhạc tuần mới",
                    subtitle = "Cập nhật những điểm nhấn nổi bật từ biên tập viên.",
                    imageUrl = "",
                    targetType = HomeBanner.TARGET_NEWS
                ),
                HomeBanner(
                    id = "pv_news_img",
                    title = "Đêm nhạc Indie cuối tuần",
                    subtitle = "Sự kiện đặc biệt sắp diễn ra",
                    imageUrl = "https://example.com/news.jpg",
                    targetType = HomeBanner.TARGET_NEWS
                ),
                HomeBanner(
                    id = "pv_playlist",
                    title = "Chill Đêm Muộn",
                    subtitle = "GrandSoniq Editorial",
                    imageUrl = "https://example.com/playlist.jpg",
                    targetType = HomeBanner.TARGET_PLAYLIST
                ),
                HomeBanner(
                    id = "pv_album",
                    title = "Chúng Ta Của Tương Lai",
                    subtitle = "Sơn Tùng M-TP",
                    imageUrl = "https://example.com/album.jpg",
                    targetType = HomeBanner.TARGET_ALBUM
                ),
                HomeBanner(
                    id = "pv_artist",
                    title = "Sơn Tùng M-TP",
                    subtitle = "Nghệ sĩ nổi bật tuần này",
                    imageUrl = "https://example.com/artist.jpg",
                    targetType = HomeBanner.TARGET_ARTIST
                )
            ).forEach { sample ->
                GrandSoniqHomeBannerCard(
                    banner = sample,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
