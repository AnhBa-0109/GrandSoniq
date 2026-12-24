package ntu.ntth.grandsoniq.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqBackground
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTheme
import java.util.Locale

private data class FluidBannerPalette(
    val bgStart: Color,
    val bgEnd: Color,
    val waveOuter: Color,
    val waveMid: Color,
    val waveCore: Color,
    val ctaContainer: Color,
    val textColor: Color
)

private val FluidBannerPalettes = listOf(
    // Mango / Olive / Lavender-Violet (match mẫu đính kèm)
    FluidBannerPalette(
        bgStart = Color(0xFFFFCF63),
        bgEnd = Color(0xFFFFB84A),
        waveOuter = Color(0xFFFFF5DE),
        waveMid = Color(0xFF6B853D),
        waveCore = Color(0xFF7B73D9),
        ctaContainer = Color(0xFFADB6FF),
        textColor = Color(0xFF141414)
    ),
    // Peach / Teal / Cobalt
    FluidBannerPalette(
        bgStart = Color(0xFFFFC19B),
        bgEnd = Color(0xFFFFA578),
        waveOuter = Color(0xFFFFF3EC),
        waveMid = Color(0xFF2E7D78),
        waveCore = Color(0xFF4A69D6),
        ctaContainer = Color(0xFFB7D5FF),
        textColor = Color(0xFF141414)
    ),
    // Mint / Indigo / Gold
    FluidBannerPalette(
        bgStart = Color(0xFFB8F0CF),
        bgEnd = Color(0xFF8BE0B5),
        waveOuter = Color(0xFFF3FFF8),
        waveMid = Color(0xFF3E638E),
        waveCore = Color(0xFFE6B64E),
        ctaContainer = Color(0xFFE4D8FF),
        textColor = Color(0xFF102018)
    ),
    // Lavender / Coral / Cream
    FluidBannerPalette(
        bgStart = Color(0xFFD1C6FF),
        bgEnd = Color(0xFFB5A6FA),
        waveOuter = Color(0xFFF8F6FF),
        waveMid = Color(0xFFE07A5F),
        waveCore = Color(0xFF3D5A80),
        ctaContainer = Color(0xFFFFE08A),
        textColor = Color(0xFF161326)
    )
)

/**
 * Tự động tạo banner nghệ thuật sóng lỏng sinh động (theo mẫu đính kèm) khi Editor không tải ảnh.
 */
@Composable
fun DynamicFluidBannerSurface(
    seed: String,
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String = "",
    ctaLabel: String = "",
    compact: Boolean = false
) {
    val palette = remember(seed) {
        val idx = (seed.hashCode() and Int.MAX_VALUE) % FluidBannerPalettes.size
        FluidBannerPalettes[idx]
    }
    val currentLocale = LocalConfiguration.current.locales[0] ?: Locale.ROOT
    val hasTextOverlay = title.isNotBlank() || subtitle.isNotBlank() || (ctaLabel.isNotBlank() && compact)
    Box(
        modifier = modifier
            .clipToBounds()
            .drawWithCache {
                val w = size.width
                val h = size.height
                if (w <= 0f || h <= 0f) {
                    return@drawWithCache onDrawBehind {}
                }

                val bgBrush = Brush.linearGradient(
                    colors = listOf(palette.bgStart, palette.bgEnd),
                    start = Offset.Zero,
                    end = Offset(w, h)
                )

                val outerWave = Path().apply {
                    moveTo(w * 0.56f, 0f)
                    cubicTo(w * 0.44f, h * 0.24f, w * 0.72f, h * 0.28f, w * 0.58f, h * 0.54f)
                    cubicTo(w * 0.47f, h * 0.76f, w * 0.68f, h * 0.86f, w * 0.52f, h)
                    lineTo(w, h)
                    lineTo(w, 0f)
                    close()
                }
                val outerWaveBrush = Brush.horizontalGradient(
                    colors = listOf(
                        palette.waveOuter.copy(alpha = 0.0f),
                        palette.waveOuter.copy(alpha = 0.82f),
                        palette.waveOuter.copy(alpha = 0.94f)
                    ),
                    startX = w * 0.46f,
                    endX = w
                )

                val midWave = Path().apply {
                    moveTo(w * 0.66f, -h * 0.05f)
                    cubicTo(w * 0.56f, h * 0.20f, w * 0.86f, h * 0.26f, w * 0.68f, h * 0.52f)
                    cubicTo(w * 0.54f, h * 0.72f, w * 0.82f, h * 0.82f, w * 0.66f, h * 1.05f)
                    lineTo(w, h * 1.05f)
                    lineTo(w, -h * 0.05f)
                    close()
                }
                val midWaveCenter = Offset(w * 0.84f, h * 0.50f)
                val midWaveRadius = (w * 0.42f).coerceAtLeast(1f)
                val midWaveBrush = Brush.radialGradient(
                    colors = listOf(
                        palette.waveMid.copy(alpha = 0.85f),
                        palette.waveMid.copy(alpha = 0.35f),
                        palette.waveOuter.copy(alpha = 0.05f)
                    ),
                    center = midWaveCenter,
                    radius = midWaveRadius
                )

                val topCoreCenter = Offset(w * 0.88f, h * 0.22f)
                val topCoreRadius = (h * 0.44f).coerceAtLeast(1f)
                val topCoreBrush = Brush.radialGradient(
                    colors = listOf(
                        palette.waveCore.copy(alpha = 0.92f),
                        palette.waveCore.copy(alpha = 0.40f),
                        Color.Transparent
                    ),
                    center = topCoreCenter,
                    radius = topCoreRadius
                )

                val bottomCoreCenter = Offset(w * 0.84f, h * 0.78f)
                val bottomCoreRadius = (h * 0.46f).coerceAtLeast(1f)
                val bottomCoreBrush = Brush.radialGradient(
                    colors = listOf(
                        palette.waveCore.copy(alpha = 0.88f),
                        palette.waveCore.copy(alpha = 0.32f),
                        Color.Transparent
                    ),
                    center = bottomCoreCenter,
                    radius = bottomCoreRadius
                )

                val highlightCenter = Offset(w * 0.67f, h * 0.45f)
                val highlightRadius = (h * 0.28f).coerceAtLeast(1f)
                val highlightBrush = Brush.radialGradient(
                    colors = listOf(
                        palette.waveOuter.copy(alpha = 0.75f),
                        Color.Transparent
                    ),
                    center = highlightCenter,
                    radius = highlightRadius
                )

                onDrawBehind {
                    drawRect(brush = bgBrush)
                    drawPath(path = outerWave, brush = outerWaveBrush)
                    drawPath(path = midWave, brush = midWaveBrush)
                    drawCircle(brush = topCoreBrush, radius = topCoreRadius, center = topCoreCenter)
                    drawCircle(brush = bottomCoreBrush, radius = bottomCoreRadius, center = bottomCoreCenter)
                    drawCircle(brush = highlightBrush, radius = highlightRadius, center = highlightCenter)
                }
            }
    ) {
        if (hasTextOverlay) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        horizontal = if (compact) 16.dp else 20.dp,
                        vertical = if (compact) 12.dp else 20.dp
                    )
                    .padding(end = if (compact) 72.dp else 92.dp),
                verticalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 8.dp, Alignment.CenterVertically)
            ) {
                if (title.isNotBlank()) {
                    Text(
                        text = title,
                        color = palette.textColor,
                        fontSize = if (compact) 16.sp else 24.sp,
                        lineHeight = if (compact) 20.sp else 29.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = if (compact) 2 else 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        color = palette.textColor.copy(alpha = 0.86f),
                        fontSize = if (compact) 11.5.sp else 13.5.sp,
                        lineHeight = if (compact) 15.sp else 19.sp,
                        maxLines = if (compact) 1 else 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (ctaLabel.isNotBlank() && compact) {
                    Box(
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(palette.ctaContainer)
                            .padding(horizontal = 14.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = ctaLabel.uppercase(currentLocale),
                            color = palette.textColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF111514, widthDp = 380, name = "Dynamic Fluid Banners")
@Composable
private fun DynamicFluidBannerSurfacePreview() {
    GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(GrandSoniqBackground)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            listOf(
                "seed_mango" to "Cơ hội cuối: Nhận ưu đãi GrandSoniq",
                "seed_peach" to "Bảng xếp hạng V-Pop tuần mới",
                "seed_mint" to "Đêm nhạc Indie cuối tuần",
                "seed_lavender" to "Cập nhật tính năng mới"
            ).forEach { (seed, title) ->
                DynamicFluidBannerSurface(
                    seed = seed,
                    title = title,
                    subtitle = "Khám phá nội dung nổi bật vừa được biên tập dành riêng cho bạn.",
                    ctaLabel = "Xem chi tiết",
                    compact = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(142.dp)
                        .clip(RoundedCornerShape(18.dp))
                )
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF111514, widthDp = 380, name = "Dynamic Fluid Banner - Hero Art")
@Composable
private fun DynamicFluidBannerHeroPreview() {
    GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(GrandSoniqBackground)
                .padding(16.dp)
        ) {
            DynamicFluidBannerSurface(
                seed = "hero_preview",
                title = "",
                compact = false,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .clip(RoundedCornerShape(18.dp))
            )
        }
    }
}
