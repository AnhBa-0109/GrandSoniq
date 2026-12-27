package ntu.ntth.grandsoniq.core.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.delay
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqArtworkBg
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqBackground
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqDivider
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqElevated
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqOnAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqPanel
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextMuted
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextPrimary
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTheme
import ntu.ntth.grandsoniq.core.ui.icons.GrandSoniqIcons

@Composable
fun GrandSoniqArtwork(
    url: String,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(10.dp),
    fallbackIcon: ImageVector = GrandSoniqIcons.MusicNote,
    iconSizeFraction: Float = 0.42f
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(GrandSoniqArtworkBg),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = fallbackIcon,
            contentDescription = null,
            tint = GrandSoniqTextMuted,
            modifier = Modifier.fillMaxSize(iconSizeFraction)
        )
        if (url.isNotBlank()) {
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
        }
    }
}

/**
 * Avatar hình tròn chuẩn cho Nhà phát hành (`PUBLISHERS`):
 * khi `logoUrl` null/trống hoặc tải ảnh lỗi sẽ tự fallback sang chữ cái đầu viết hoa của tên nhà phát hành.
 */
@Composable
fun PublisherAvatar(
    name: String,
    logoUrl: String,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp
) {
    val cleanUrl = logoUrl.trim()
    val initial = remember(name) {
        name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "P"
    }
    var loadFailed by remember(cleanUrl) { mutableStateOf(false) }

    val borderWidth = if (size <= 20.dp) 0.75.dp else 1.dp
    val fontSizeSp = (size.value * 0.52f).coerceAtLeast(9f)
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(GrandSoniqAccent.copy(alpha = 0.16f))
            .border(borderWidth, GrandSoniqAccent.copy(alpha = 0.45f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initial,
            color = GrandSoniqAccent,
            fontSize = fontSizeSp.sp,
            lineHeight = (fontSizeSp + 1f).sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            softWrap = false,
            style = TextStyle(
                platformStyle = PlatformTextStyle(includeFontPadding = false),
                lineHeightStyle = LineHeightStyle(
                    alignment = LineHeightStyle.Alignment.Center,
                    trim = LineHeightStyle.Trim.Both
                )
            )
        )
        if (cleanUrl.isNotBlank() &&
            !ntu.ntth.grandsoniq.core.model.isPlaceholderAvatarUrl(cleanUrl) &&
            !loadFailed
        ) {
            AsyncImage(
                model = cleanUrl,
                contentDescription = name,
                contentScale = ContentScale.Crop,
                onError = { loadFailed = true },
                modifier = Modifier.matchParentSize()
            )
        }
    }
}

/**
 * Avatar hình tròn chuẩn cho Nghệ sĩ (`ARTISTS`):
 * chỉ hiển thị ảnh đại diện thật của chính nghệ sĩ; nếu chưa có, là ảnh mặc định hệ thống hoặc tải lỗi
 * thì tự động hiển thị chữ cái đầu viết hoa từ tên nghệ sĩ (không dùng ảnh bìa, ảnh bài hát hay icon mặc định).
 */
@Composable
fun ArtistInitialAvatar(
    name: String,
    avatarUrl: String,
    modifier: Modifier = Modifier,
    size: Dp? = 44.dp,
    contentDescription: String? = name.takeIf { it.isNotBlank() }
) {
    val cleanUrl = avatarUrl.trim()
    val initials = remember(name) {
        name.trim()
            .split(Regex("\\s+"))
            .filter { it.isNotEmpty() }
            .take(2)
            .mapNotNull { it.firstOrNull()?.uppercaseChar() }
            .joinToString("")
            .ifBlank { "A" }
    }
    var loadFailed by remember(cleanUrl) { mutableStateOf(false) }
    val baseModifier = if (size != null) modifier.size(size) else modifier

    BoxWithConstraints(
        modifier = baseModifier
            .clip(CircleShape)
            .background(GrandSoniqAccent.copy(alpha = 0.16f))
            .border(if (size != null && size <= 20.dp) 0.75.dp else 1.dp, GrandSoniqAccent.copy(alpha = 0.45f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        val rawSize = maxWidth.value.takeIf { it.isFinite() && it > 0f } ?: (size?.value ?: 44f)
        val fontSizeSp = (rawSize * if (initials.length > 1) 0.36f else 0.46f).coerceAtLeast(8f)
        Text(
            text = initials,
            color = GrandSoniqAccent,
            fontSize = fontSizeSp.sp,
            lineHeight = (fontSizeSp + 1f).sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            softWrap = false,
            style = TextStyle(
                platformStyle = PlatformTextStyle(includeFontPadding = false),
                lineHeightStyle = LineHeightStyle(
                    alignment = LineHeightStyle.Alignment.Center,
                    trim = LineHeightStyle.Trim.Both
                )
            )
        )
        if (cleanUrl.isNotBlank() &&
            !ntu.ntth.grandsoniq.core.model.isPlaceholderAvatarUrl(cleanUrl) &&
            !loadFailed
        ) {
            AsyncImage(
                model = cleanUrl,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                onError = { loadFailed = true },
                modifier = Modifier.matchParentSize()
            )
        }
    }
}

/**
 * Avatar hình tròn chuẩn cho mọi tài khoản người dùng (User / Editor / Admin / cộng tác viên):
 * hiển thị ảnh đại diện thật nếu có; khi chưa có, là ảnh mặc định hệ thống hoặc tải lỗi
 * thì tự động hiển thị chữ cái đầu viết hoa từ tên tài khoản.
 */
@Composable
fun UserInitialAvatar(
    name: String,
    avatarUrl: String,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    contentDescription: String? = name.takeIf { it.isNotBlank() }
) {
    val cleanUrl = avatarUrl.trim()
    val initials = remember(name) {
        name.trim()
            .split(Regex("\\s+"))
            .filter { it.isNotEmpty() }
            .take(2)
            .mapNotNull { it.firstOrNull()?.uppercaseChar() }
            .joinToString("")
            .ifBlank { "U" }
    }
    var loadFailed by remember(cleanUrl) { mutableStateOf(false) }
    val borderWidth = if (size <= 20.dp) 0.75.dp else 1.dp
    val fontSizeSp = (size.value * if (initials.length > 1) 0.36f else 0.46f).coerceAtLeast(8f)

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(GrandSoniqAccent.copy(alpha = 0.16f))
            .border(borderWidth, GrandSoniqAccent.copy(alpha = 0.45f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initials,
            color = GrandSoniqAccent,
            fontSize = fontSizeSp.sp,
            lineHeight = (fontSizeSp + 1f).sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            softWrap = false,
            style = TextStyle(
                platformStyle = PlatformTextStyle(includeFontPadding = false),
                lineHeightStyle = LineHeightStyle(
                    alignment = LineHeightStyle.Alignment.Center,
                    trim = LineHeightStyle.Trim.Both
                )
            )
        )
        if (cleanUrl.isNotBlank() &&
            !ntu.ntth.grandsoniq.core.model.isPlaceholderAvatarUrl(cleanUrl) &&
            !loadFailed
        ) {
            AsyncImage(
                model = cleanUrl,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                onError = { loadFailed = true },
                modifier = Modifier.matchParentSize()
            )
        }
    }
}

@Composable
fun PrimaryPlayPillButton(
    text: String = stringResource(R.string.common_play),
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        colors = ButtonDefaults.buttonColors(
            containerColor = GrandSoniqAccent,
            contentColor = GrandSoniqOnAccent
        ),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp),
        modifier = modifier.height(44.dp)
    ) {
        Icon(
            imageVector = GrandSoniqIcons.Play,
            contentDescription = null,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = text,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun RoundActionIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = GrandSoniqElevated,
    iconTint: Color = GrandSoniqTextPrimary,
    buttonSize: Dp = 44.dp,
    iconSize: Dp = 21.dp
) {
    Box(
        modifier = modifier
            .size(buttonSize)
            .clip(CircleShape)
            .background(containerColor)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
fun ErrorStateView(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = message,
            color = GrandSoniqTextMuted,
            fontSize = 14.sp,
            textAlign = TextAlign.Center
        )
        TextButton(onClick = onRetry) {
            Text(stringResource(R.string.common_retry), color = GrandSoniqAccent, fontWeight = FontWeight.SemiBold)
        }
    }
}

/**
 * Dải thông báo trạng thái mạng kiểu Spotify ở đầu màn hình:
 * hiện khi mất mạng và nhá xanh ngắn gọn khi kết nối lại.
 */
@Composable
fun SpotifyOfflineBanner(
    isOnline: Boolean,
    onOpenDownloads: () -> Unit,
    modifier: Modifier = Modifier
) {
    var wasOffline by remember { mutableStateOf(!isOnline) }
    var showReconnected by remember { mutableStateOf(false) }

    LaunchedEffect(isOnline) {
        if (!isOnline) {
            wasOffline = true
            showReconnected = false
        } else if (wasOffline) {
            wasOffline = false
            showReconnected = true
            delay(2_000L)
            showReconnected = false
        }
    }

    val visible = !isOnline || showReconnected
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(),
        exit = shrinkVertically(),
        modifier = modifier
    ) {
        val bgColor = if (isOnline) GrandSoniqAccent else GrandSoniqPanel
        val fgColor = if (isOnline) GrandSoniqOnAccent else GrandSoniqTextPrimary
        val icon = if (isOnline) GrandSoniqIcons.Wifi else GrandSoniqIcons.WifiOff
        val message = if (isOnline) {
            stringResource(R.string.network_reconnected)
        } else {
            stringResource(R.string.network_offline_banner)
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(bgColor)
                .clickable(enabled = !isOnline, onClick = onOpenDownloads)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isOnline) GrandSoniqOnAccent else GrandSoniqAccent,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = message,
                color = fgColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
            if (!isOnline) {
                Text(
                    text = stringResource(R.string.network_downloads_action),
                    color = GrandSoniqAccent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

/**
 * Trạng thái trống thống nhất khi người dùng mở ứng dụng lần đầu lúc chưa có kết nối Internet và chưa có cache.
 */
@Composable
fun OfflineEmptyState(
    onOpenDownloads: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    title: String = stringResource(R.string.offline_empty_title),
    subtitle: String = stringResource(R.string.offline_empty_subtitle)
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 20.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(GrandSoniqPanel)
            .border(1.dp, GrandSoniqDivider, RoundedCornerShape(18.dp))
            .padding(horizontal = 22.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(GrandSoniqElevated),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = GrandSoniqIcons.CloudOff,
                contentDescription = null,
                tint = GrandSoniqAccent,
                modifier = Modifier.size(28.dp)
            )
        }
        Text(
            text = title,
            color = GrandSoniqTextPrimary,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Text(
            text = subtitle,
            color = GrandSoniqTextMuted,
            fontSize = 13.sp,
            lineHeight = 19.sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(4.dp))
        Button(
            onClick = onOpenDownloads,
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.buttonColors(
                containerColor = GrandSoniqAccent,
                contentColor = GrandSoniqOnAccent
            ),
            contentPadding = PaddingValues(horizontal = 22.dp, vertical = 10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = stringResource(R.string.offline_open_downloads),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
        }
        OutlinedButton(
            onClick = onRetry,
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = GrandSoniqTextPrimary),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.common_retry), fontSize = 14.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF111514)
@Composable
private fun CommonComponentsPreview() {
    GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
        Column(
            modifier = Modifier
                .background(GrandSoniqBackground)
                .padding(top = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PrimaryPlayPillButton(text = "Phát", onClick = {})
                RoundActionIconButton(
                    icon = GrandSoniqIcons.Play,
                    contentDescription = null,
                    onClick = {}
                )
            }
            GrandSoniqBottomBar(
                selectedTab = MainTab.Library,
                enabledTabs = MainTab.entries.toSet(),
                onTabSelected = {}
            )
        }
    }
}
