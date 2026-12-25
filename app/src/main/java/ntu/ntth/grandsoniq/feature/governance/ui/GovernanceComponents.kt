package ntu.ntth.grandsoniq.feature.governance.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.model.Album
import ntu.ntth.grandsoniq.core.model.Artist
import ntu.ntth.grandsoniq.core.model.HomeBanner
import ntu.ntth.grandsoniq.core.model.Playlist
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.model.SongArtistRole
import ntu.ntth.grandsoniq.core.ui.DynamicFluidBannerSurface
import ntu.ntth.grandsoniq.core.ui.GrandSoniqArtwork
import ntu.ntth.grandsoniq.core.ui.icons.GrandSoniqIcons
import ntu.ntth.grandsoniq.feature.governance.data.GovernanceCatalogOptions
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqBackground
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqDivider
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqElevated
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqError
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqOnAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqPanel
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextMuted
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextPrimary
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTheme
import java.util.Locale

internal val DEFAULT_GENRES = listOf(
    "vpop" to "V-Pop",
    "pop" to "Pop",
    "ballad" to "Ballad",
    "rap" to "Rap / Hip-Hop",
    "rnb" to "R&B",
    "indie" to "Indie",
    "edm" to "EDM"
)

internal val previewCatalogSample = GovernanceCatalogOptions(
    genres = DEFAULT_GENRES,
    artists = listOf(
        Artist(id = "a1", name = "Sơn Tùng M-TP", bio = "Ca sĩ / Nhạc sĩ V-Pop", isVerified = true),
        Artist(id = "a2", name = "Mỹ Tâm", bio = "Họa mi tóc nâu", isVerified = true)
    ),
    albums = listOf(
        Album(id = "alb1", title = "Sky Tour", artistId = "a1", artistName = "Sơn Tùng M-TP")
    ),
    songs = listOf(
        Song(id = "s1", title = "Đừng Làm Trái Tim Anh Đau", artistName = "Sơn Tùng M-TP", duration = 225_000L),
        Song(id = "s2", title = "Đúng Cũng Thành Sai", artistName = "Mỹ Tâm", duration = 240_000L)
    ),
    playlists = listOf(
        Playlist(id = "pl1", name = "V-Pop Thịnh Hành", description = "Những bản hit nổi bật", category = "editorial")
    )
)

internal fun formatGovernanceDuration(durationMs: Long): String {
    val totalSec = (durationMs / 1_000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}

@Composable
internal fun PickerLabelText(text: String) {
    Text(
        text = text,
        color = GrandSoniqTextMuted,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold
    )
}

internal fun SongArtistRole.labelRes(): Int = when (this) {
    SongArtistRole.MAIN -> R.string.gov_artist_role_primary
    SongArtistRole.FEATURED -> R.string.gov_artist_role_featured
    SongArtistRole.COMPOSER -> R.string.gov_artist_role_composer
    SongArtistRole.PRODUCER -> R.string.gov_artist_role_producer
}

// region Live Preview Cards

@Composable
internal fun ArtistProfilePreviewCard(
    name: String,
    bio: String,
    avatarUrl: String,
    coverUrl: String,
    isVerified: Boolean
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(GrandSoniqElevated)
            .border(1.dp, GrandSoniqDivider, RoundedCornerShape(12.dp))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(84.dp)
                .background(GrandSoniqBackground)
        ) {
            if (!ntu.ntth.grandsoniq.core.model.isPlaceholderAvatarUrl(coverUrl)) {
                GrandSoniqArtwork(
                    url = coverUrl,
                    modifier = Modifier.fillMaxSize(),
                    shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp),
                    fallbackIcon = GrandSoniqIcons.Album
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Black.copy(alpha = 0.25f), Color.Black.copy(alpha = 0.65f))
                        )
                    )
            )
            StatusBadge(
                label = stringResource(R.string.gov_preview_section_label),
                isPositive = true
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ntu.ntth.grandsoniq.core.ui.ArtistInitialAvatar(
                name = name.ifBlank { "A" },
                avatarUrl = avatarUrl,
                size = 44.dp
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = name.ifBlank { stringResource(R.string.gov_artist_new_name) },
                    color = GrandSoniqTextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = bio.ifBlank { stringResource(R.string.gov_artist_bio) },
                    color = GrandSoniqTextMuted,
                    fontSize = 11.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
internal fun SongSubmissionPreviewCard(
    title: String,
    artistName: String,
    genreName: String,
    albumName: String?,
    coverUrl: String,
    durationMs: Long,
    audioDisplayName: String,
    hasShortVideo: Boolean = false
) {
    GovernanceItemCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GrandSoniqArtwork(
                url = coverUrl,
                modifier = Modifier.size(56.dp),
                shape = RoundedCornerShape(10.dp),
                fallbackIcon = GrandSoniqIcons.MusicNote
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.gov_preview_section_label),
                        color = GrandSoniqAccent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (hasShortVideo) {
                        StatusBadge(
                            label = stringResource(R.string.gov_preview_canvas_tag),
                            isPositive = true
                        )
                    }
                }
                Text(
                    text = title.ifBlank { stringResource(R.string.gov_song_preview_placeholder) },
                    color = GrandSoniqTextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val metaParts = buildList {
                    if (artistName.isNotBlank()) add(artistName)
                    if (genreName.isNotBlank()) add(genreName)
                    if (!albumName.isNullOrBlank()) add(albumName)
                    if (durationMs > 0L) add(formatGovernanceDuration(durationMs))
                }
                Text(
                    text = metaParts.joinToString(" · "),
                    color = GrandSoniqTextMuted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (audioDisplayName.isNotBlank()) {
                    Text(
                        text = audioDisplayName,
                        color = GrandSoniqAccent,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
internal fun AlbumSubmissionPreviewCard(
    title: String,
    artistName: String,
    coverUrl: String
) {
    GovernanceItemCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GrandSoniqArtwork(
                url = coverUrl,
                modifier = Modifier.size(56.dp),
                shape = RoundedCornerShape(10.dp),
                fallbackIcon = GrandSoniqIcons.Album
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = stringResource(R.string.gov_preview_section_label),
                    color = GrandSoniqAccent,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = title.ifBlank { stringResource(R.string.gov_album_preview_placeholder) },
                    color = GrandSoniqTextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = artistName.ifBlank { stringResource(R.string.gov_tab_artist) },
                    color = GrandSoniqTextMuted,
                    fontSize = 11.sp
                )
            }
        }
    }
}

@Composable
internal fun EditorialPlaylistPreviewCard(
    name: String,
    description: String,
    coverUrl: String,
    selectedSongs: List<Song>
) {
    GovernanceItemCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GrandSoniqArtwork(
                    url = coverUrl,
                    modifier = Modifier.size(56.dp),
                    shape = RoundedCornerShape(10.dp),
                    fallbackIcon = GrandSoniqIcons.PlaylistPlay
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.gov_preview_section_label),
                        color = GrandSoniqAccent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = name.ifBlank { stringResource(R.string.gov_playlist_preview_placeholder) },
                        color = GrandSoniqTextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = description.ifBlank { stringResource(R.string.gov_editorial_desc_label) },
                        color = GrandSoniqTextMuted,
                        fontSize = 11.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (selectedSongs.isNotEmpty()) {
                HorizontalDivider(color = GrandSoniqDivider)
                selectedSongs.take(3).forEachIndexed { idx, song ->
                    Text(
                        text = "${idx + 1}. ${song.title}${if (song.artistName.isNotBlank()) " — ${song.artistName}" else ""}",
                        color = GrandSoniqTextPrimary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
internal fun HomeBannerPreviewCard(
    title: String,
    subtitle: String,
    imageUrl: String,
    targetType: String,
    targetName: String,
    detailContent: String = ""
) {
    val normalizedType = HomeBanner.normalizeTargetType(targetType)
    val typeBadgeLabel = when (normalizedType) {
        HomeBanner.TARGET_NEWS -> stringResource(R.string.home_banner_badge_news)
        HomeBanner.TARGET_ALBUM -> stringResource(R.string.home_banner_badge_album)
        HomeBanner.TARGET_ARTIST -> stringResource(R.string.home_banner_badge_artist)
        HomeBanner.TARGET_PREMIUM -> stringResource(R.string.home_banner_badge_premium)
        HomeBanner.TARGET_SONG -> stringResource(R.string.home_banners_badge)
        else -> stringResource(R.string.home_banner_badge_playlist)
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(136.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(GrandSoniqElevated)
                .border(1.dp, GrandSoniqDivider, RoundedCornerShape(16.dp))
        ) {
            val cleanTitle = title.trim()
            val cleanSub = subtitle.trim().ifBlank {
                if (normalizedType == HomeBanner.TARGET_NEWS) detailContent.trim() else ""
            }
            if (imageUrl.isNotBlank()) {
                GrandSoniqArtwork(
                    url = imageUrl,
                    modifier = Modifier.fillMaxSize(),
                    shape = RoundedCornerShape(16.dp),
                    fallbackIcon = GrandSoniqIcons.Album
                )
                if (cleanTitle.isNotBlank() || cleanSub.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        Color.Black.copy(alpha = 0.78f),
                                        Color.Black.copy(alpha = 0.35f),
                                        Color.Black.copy(alpha = 0.12f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.Bottom
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            if (cleanTitle.isNotBlank()) {
                                Text(
                                    text = cleanTitle,
                                    color = Color.White,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (cleanSub.isNotBlank()) {
                                Text(
                                    text = cleanSub,
                                    color = Color.White.copy(alpha = 0.86f),
                                    fontSize = 12.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            } else {
                DynamicFluidBannerSurface(
                    seed = cleanTitle.ifBlank { targetName.ifBlank { "banner" } },
                    title = cleanTitle.ifBlank { stringResource(R.string.gov_banner_preview_placeholder_title) },
                    subtitle = cleanSub,
                    ctaLabel = if (normalizedType == HomeBanner.TARGET_NEWS) stringResource(R.string.gov_banner_cta_label) else "",
                    compact = true,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        val tapHint = when {
            normalizedType == HomeBanner.TARGET_NEWS -> {
                if (detailContent.isNotBlank()) {
                    stringResource(R.string.gov_banner_preview_action_news_ready)
                } else {
                    stringResource(R.string.gov_banner_preview_action_news_missing)
                }
            }
            targetName.isNotBlank() -> stringResource(
                R.string.gov_banner_preview_action_linked,
                typeBadgeLabel,
                targetName
            )
            else -> stringResource(R.string.gov_banner_preview_action_missing_target)
        }
        Text(
            text = tapHint,
            color = GrandSoniqTextMuted,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

// endregion

// region Base Governance UI Primitives

@Composable
internal fun GovernanceSectionCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            color = GrandSoniqAccent,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(GrandSoniqPanel)
                .border(1.dp, GrandSoniqDivider, RoundedCornerShape(16.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content
        )
    }
}

@Composable
internal fun GovernanceItemCard(
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(GrandSoniqElevated)
            .border(1.dp, GrandSoniqDivider, RoundedCornerShape(12.dp))
            .padding(12.dp)
    ) {
        content()
    }
}

@Composable
internal fun GovernanceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (selected) GrandSoniqAccent else GrandSoniqPanel)
            .border(1.dp, if (selected) GrandSoniqAccent else GrandSoniqDivider, RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) GrandSoniqOnAccent else GrandSoniqTextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun GovernanceKpiTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(GrandSoniqElevated)
            .border(1.dp, GrandSoniqDivider, RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = value,
            color = GrandSoniqAccent,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = label,
            color = GrandSoniqTextMuted,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun GovernanceField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 6,
    leadingIcon: ImageVector? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    visualTransformation: VisualTransformation = VisualTransformation.None
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        singleLine = singleLine,
        minLines = if (singleLine) 1 else minLines,
        maxLines = if (singleLine) 1 else maxLines,
        leadingIcon = leadingIcon?.let {
            { Icon(it, contentDescription = null, tint = GrandSoniqTextMuted, modifier = Modifier.size(18.dp)) }
        },
        trailingIcon = trailingIcon,
        visualTransformation = visualTransformation,
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = GrandSoniqTextPrimary,
            unfocusedTextColor = GrandSoniqTextPrimary,
            focusedBorderColor = GrandSoniqAccent,
            unfocusedBorderColor = GrandSoniqDivider,
            focusedLabelColor = GrandSoniqAccent,
            unfocusedLabelColor = GrandSoniqTextMuted,
            cursorColor = GrandSoniqAccent,
            focusedContainerColor = GrandSoniqBackground,
            unfocusedContainerColor = GrandSoniqBackground
        ),
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
internal fun PrimaryActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = GrandSoniqAccent,
            contentColor = GrandSoniqOnAccent
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Text(text = text, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
}

@Composable
internal fun StatusBadge(
    label: String,
    isPositive: Boolean = false,
    isError: Boolean = false
) {
    val bg: Color
    val fg: Color
    when {
        isError -> {
            bg = GrandSoniqError.copy(alpha = 0.16f)
            fg = GrandSoniqError
        }
        isPositive -> {
            bg = GrandSoniqAccent.copy(alpha = 0.16f)
            fg = GrandSoniqAccent
        }
        else -> {
            bg = GrandSoniqPanel
            fg = GrandSoniqTextMuted
        }
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(text = label, color = fg, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
internal fun RoleGateNotice(message: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(GrandSoniqError.copy(alpha = 0.14f))
            .border(1.dp, GrandSoniqError.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(GrandSoniqIcons.Error, contentDescription = null, tint = GrandSoniqError, modifier = Modifier.size(18.dp))
        Text(text = message, color = GrandSoniqError, fontSize = 12.sp)
    }
}

// endregion

// region Sidebar Components

@Composable
internal fun GovernanceSidebarSectionRow(
    label: String,
    selected: Boolean,
    icon: ImageVector? = null,
    badgeCount: Int = 0,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) GrandSoniqAccent.copy(alpha = 0.16f) else Color.Transparent,
        border = if (selected) BorderStroke(1.dp, GrandSoniqAccent.copy(alpha = 0.45f)) else null
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) GrandSoniqAccent else GrandSoniqTextMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = label,
                color = if (selected) GrandSoniqAccent else GrandSoniqTextPrimary,
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (badgeCount > 0) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(GrandSoniqAccent)
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (badgeCount > 99) "99+" else badgeCount.toString(),
                        color = GrandSoniqOnAccent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
internal fun GovernanceSidebarLogoutButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(46.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = GrandSoniqError,
            contentColor = Color.White
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp)
    ) {
        Icon(
            imageVector = GrandSoniqIcons.Logout,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = stringResource(R.string.common_sign_out),
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
internal fun GovernancePaginationBar(
    currentPage: Int,
    totalPages: Int,
    totalItems: Int,
    onPageChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (totalPages <= 1) return
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedButton(
            onClick = { onPageChange((currentPage - 1).coerceAtLeast(0)) },
            enabled = currentPage > 0,
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(
                text = stringResource(R.string.gov_page_prev),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (currentPage > 0) GrandSoniqAccent else GrandSoniqTextMuted
            )
        }
        Text(
            text = stringResource(R.string.gov_page_indicator, currentPage + 1, totalPages, totalItems),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = GrandSoniqTextMuted
        )
        OutlinedButton(
            onClick = { onPageChange((currentPage + 1).coerceAtMost(totalPages - 1)) },
            enabled = currentPage < totalPages - 1,
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(
                text = stringResource(R.string.gov_page_next),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (currentPage < totalPages - 1) GrandSoniqAccent else GrandSoniqTextMuted
            )
        }
    }
}

// endregion

// region Previews

@Preview(showBackground = true, backgroundColor = 0xFF111514, name = "Governance Preview Cards")
@Composable
private fun GovernancePreviewCardsPreview() {
    GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
        Column(
            modifier = Modifier
                .background(GrandSoniqBackground)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ArtistProfilePreviewCard(
                name = "Sơn Tùng M-TP",
                bio = "Ca sĩ / Nhạc sĩ V-Pop",
                avatarUrl = "",
                coverUrl = "",
                isVerified = true
            )
            SongSubmissionPreviewCard(
                title = "Chúng Ta Của Tương Lai",
                artistName = "Sơn Tùng M-TP",
                genreName = "V-Pop",
                albumName = "Sky Tour",
                coverUrl = "",
                durationMs = 245_000L,
                audioDisplayName = "320k · Lossless"
            )
            AlbumSubmissionPreviewCard(
                title = "m-tp M-TP",
                artistName = "Sơn Tùng M-TP",
                coverUrl = ""
            )
            EditorialPlaylistPreviewCard(
                name = "V-Pop Thịnh Hành",
                description = "Những ca khúc nổi bật tuần này",
                coverUrl = "",
                selectedSongs = previewCatalogSample.songs
            )
            HomeBannerPreviewCard(
                title = "Tuyển Tập Cuối Tuần",
                subtitle = "Nghe ngay danh sách chọn lọc bởi Editor",
                imageUrl = "",
                targetType = "playlist",
                targetName = "V-Pop Thịnh Hành"
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF111514, name = "Governance UI Primitives")
@Composable
private fun GovernancePrimitivesPreview() {
    GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
        Column(
            modifier = Modifier
                .background(GrandSoniqBackground)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GovernanceSectionCard(title = "Thành phần giao diện") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GovernanceChip(label = "Đang chọn", selected = true, onClick = {})
                    GovernanceChip(label = "Mặc định", selected = false, onClick = {})
                    StatusBadge(label = "Đã duyệt", isPositive = true)
                    StatusBadge(label = "Từ chối", isError = true)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    GovernanceKpiTile(label = "Lượt nghe", value = "1.25M", modifier = Modifier.weight(1f))
                    GovernanceKpiTile(label = "Bài hát", value = "24", modifier = Modifier.weight(1f))
                }
                GovernanceField(
                    value = "GrandSoniq Studio",
                    onValueChange = {},
                    label = "Tên hiển thị"
                )
                PrimaryActionButton(text = "Lưu thay đổi", onClick = {})
                GovernanceSidebarSectionRow(
                    label = "Thông báo",
                    selected = false,
                    icon = GrandSoniqIcons.Notifications,
                    badgeCount = 3,
                    onClick = {}
                )
                GovernanceSidebarSectionRow(
                    label = "Cài đặt",
                    selected = false,
                    icon = GrandSoniqIcons.Settings,
                    onClick = {}
                )
                GovernanceSidebarLogoutButton(onClick = {})
                RoleGateNotice(message = "Tài khoản cần quyền Editor hoặc Admin để thao tác.")
            }
        }
    }
}

// endregion
