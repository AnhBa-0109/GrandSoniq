package ntu.ntth.grandsoniq.feature.governance.ui

import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.audio.AudioQuality
import ntu.ntth.grandsoniq.core.auth.AdminRole
import ntu.ntth.grandsoniq.core.auth.AppPermission
import ntu.ntth.grandsoniq.core.auth.PermissionCheckResult
import ntu.ntth.grandsoniq.core.auth.PermissionChecker
import ntu.ntth.grandsoniq.core.auth.TierQuotaConfig
import ntu.ntth.grandsoniq.core.model.Album
import ntu.ntth.grandsoniq.core.model.Artist
import ntu.ntth.grandsoniq.core.model.AudioUrls
import ntu.ntth.grandsoniq.core.model.CatalogSubmission
import ntu.ntth.grandsoniq.core.model.FeedbackReport
import ntu.ntth.grandsoniq.core.model.HomeBanner
import ntu.ntth.grandsoniq.core.model.ModerationStatus
import ntu.ntth.grandsoniq.core.model.Playlist
import ntu.ntth.grandsoniq.core.model.ReportStatus
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.model.SongArtistCredit
import ntu.ntth.grandsoniq.core.model.SubmissionTrackPreview
import ntu.ntth.grandsoniq.core.model.User
import ntu.ntth.grandsoniq.core.ui.GrandSoniqArtwork
import ntu.ntth.grandsoniq.core.ui.icons.GrandSoniqIcons
import ntu.ntth.grandsoniq.feature.auth.ui.resolvePermissionDeniedMessage
import ntu.ntth.grandsoniq.feature.governance.data.ArtistSearchMatcher
import ntu.ntth.grandsoniq.feature.governance.data.BannerTargetStatus
import ntu.ntth.grandsoniq.feature.governance.data.GovernanceCatalogOptions
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqBackground
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqDivider
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqError
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqOnAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqPanel
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextMuted
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextPrimary
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTheme
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val EDITOR_PAGE_SIZE = 10

internal enum class EditorSubSection(@param:StringRes val labelRes: Int) {
    MODERATION(R.string.gov_editor_sub_queue),
    ARTISTS(R.string.gov_editor_sub_artists),
    CURATION(R.string.gov_editor_sub_curation),
    OPERATIONS(R.string.gov_editor_sub_operations)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EditorGovernanceSection(
    user: User?,
    tierConfig: TierQuotaConfig,
    queue: List<CatalogSubmission>,
    artists: List<Artist>,
    editorialPlaylists: List<Playlist>,
    homeBanners: List<HomeBanner>,
    bannerTargetStatuses: Map<String, BannerTargetStatus> = emptyMap(),
    reports: List<FeedbackReport>,
    catalogOptions: GovernanceCatalogOptions,
    catalogSongs: List<Song> = catalogOptions.songs,
    catalogAlbums: List<Album> = catalogOptions.albums,
    onUploadImage: suspend (Uri, String) -> Result<String>,
    onReview: (CatalogSubmission, ModerationStatus, String) -> Unit,
    onRemoveSong: (songId: String, title: String, reason: String) -> Unit = { _, _, _ -> },
    onRemoveAlbum: (albumId: String, title: String, reason: String) -> Unit = { _, _, _ -> },
    onSaveArtist: (id: String?, name: String, bio: String, avatarUrl: String, coverUrl: String, verified: Boolean) -> Unit,
    onDeleteArtist: (id: String, name: String) -> Unit,
    onUpdateSongArtists: (songId: String, songTitle: String, artistIds: List<String>, artistCredits: List<SongArtistCredit>) -> Unit,
    onSaveEditorialPlaylist: (id: String?, name: String, desc: String, coverUrl: String, songIds: List<String>) -> Unit,
    onDeleteEditorialPlaylist: (id: String) -> Unit,
    onSaveBanner: (id: String?, title: String, subtitle: String, detailContent: String, imageUrl: String, targetType: String, targetId: String, isActive: Boolean) -> Unit,
    onDeleteBanner: (id: String) -> Unit,
    onUpdateTierPolicies: (TierQuotaConfig) -> Unit,
    onResolveReport: (FeedbackReport, String) -> Unit,
    initialSubSection: EditorSubSection = EditorSubSection.MODERATION,
    initialInnerMode: String = "",
    selectedSubSection: EditorSubSection? = null,
    onSelectSubSection: ((EditorSubSection) -> Unit)? = null,
    showSectionTabs: Boolean = true,
    onSectionChanged: (EditorSubSection) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val canReview = PermissionChecker.check(user, AppPermission.REVIEW_SUBMISSIONS)
    if (canReview is PermissionCheckResult.Denied) {
        RoleGateNotice(resolvePermissionDeniedMessage(context, canReview))
        return
    }

    var localSubSection by remember { mutableStateOf(initialSubSection) }
    val subSection = selectedSubSection ?: localSubSection
    val setSubSection: (EditorSubSection) -> Unit = { next ->
        if (onSelectSubSection != null) onSelectSubSection(next) else localSubSection = next
        onSectionChanged(next)
    }
    var rejectNoteInput by remember { mutableStateOf("") }
    var moderationTab by remember(initialInnerMode) {
        mutableStateOf(
            when (initialInnerMode) {
                "catalog" -> "catalog"
                "albums" -> "catalog_albums"
                else -> "queue"
            }
        )
    }
    var queueTypeFilter by remember { mutableStateOf("all") }
    var queueSearchQuery by remember { mutableStateOf("") }
    var catalogSearchQuery by remember { mutableStateOf("") }
    var catalogStatusFilter by remember { mutableStateOf("all") }
    var albumSearchQuery by remember { mutableStateOf("") }
    var albumStatusFilter by remember { mutableStateOf("all") }
    var pendingRemoveSong by remember { mutableStateOf<Song?>(null) }
    var pendingRemoveAlbum by remember { mutableStateOf<Album?>(null) }
    var removeSongReason by remember { mutableStateOf("") }
    var artistSectionTab by remember(initialInnerMode) {
        mutableStateOf(if (initialInnerMode == "song_artists") "song_artists" else "profiles")
    }
    var preselectedSongIdForArtists by remember { mutableStateOf<String?>(null) }
    var artistSearchQuery by remember { mutableStateOf("") }
    var artistManageTab by remember { mutableStateOf(false) }
    var pendingDeleteArtist by remember { mutableStateOf<Artist?>(null) }
    var curationTab by remember(initialInnerMode) {
        mutableStateOf(if (initialInnerMode == "banners") "banners" else "playlists")
    }
    var operationsTab by remember(initialInnerMode) {
        mutableStateOf(if (initialInnerMode == "tiers") "tiers" else "reports")
    }
    var reportStatusFilter by remember { mutableStateOf("all") }
    var isUploadingImage by remember { mutableStateOf(false) }

    var editingArtistId by remember { mutableStateOf<String?>(null) }
    var artistName by remember { mutableStateOf("") }
    var artistBio by remember { mutableStateOf("") }
    var artistAvatar by remember { mutableStateOf("") }
    var artistCover by remember { mutableStateOf("") }
    var artistVerified by remember { mutableStateOf(false) }

    var editingPlaylistId by remember { mutableStateOf<String?>(null) }
    var editorialName by remember { mutableStateOf("") }
    var editorialDesc by remember { mutableStateOf("") }
    var editorialCoverUrl by remember { mutableStateOf("") }
    var selectedSongIds by remember { mutableStateOf<List<String>>(emptyList()) }

    var editingBannerId by remember { mutableStateOf<String?>(null) }
    var bannerTitle by remember { mutableStateOf("") }
    var bannerSubtitle by remember { mutableStateOf("") }
    var bannerDetailContent by remember { mutableStateOf("") }
    var bannerImageUrl by remember { mutableStateOf("") }
    var bannerTargetType by remember { mutableStateOf(HomeBanner.TARGET_PLAYLIST) }
    var bannerTargetId by remember { mutableStateOf("") }
    var bannerIsActive by remember { mutableStateOf(true) }
    var pendingDeleteBanner by remember { mutableStateOf<HomeBanner?>(null) }

    val artistAvatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                isUploadingImage = true
                onUploadImage(uri, "grandsoniq/artists/avatars").onSuccess { artistAvatar = it }
                isUploadingImage = false
            }
        }
    }
    val artistCoverPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                isUploadingImage = true
                onUploadImage(uri, "grandsoniq/artists/covers").onSuccess { artistCover = it }
                isUploadingImage = false
            }
        }
    }
    val editorialCoverPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                isUploadingImage = true
                onUploadImage(uri, "grandsoniq/playlists").onSuccess { editorialCoverUrl = it }
                isUploadingImage = false
            }
        }
    }
    val bannerImagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                isUploadingImage = true
                onUploadImage(uri, "grandsoniq/banners").onSuccess { bannerImageUrl = it }
                isUploadingImage = false
            }
        }
    }

    val approveDefaultNote = stringResource(R.string.gov_approve_default_note)
    val removeDefaultNote = stringResource(R.string.gov_remove_default_note)
    val resolveDefaultNote = stringResource(R.string.gov_resolve_default_note)

    var activeAudioKey by remember { mutableStateOf<String?>(null) }
    var isAudioPreparing by remember { mutableStateOf(false) }
    var isAudioPlaying by remember { mutableStateOf(false) }
    var audioPosMs by remember { mutableLongStateOf(0L) }
    var audioTotalMs by remember { mutableLongStateOf(0L) }
    var audioPreviewFailedKey by remember { mutableStateOf<String?>(null) }
    val mediaPlayerHolder = remember { mutableStateOf<MediaPlayer?>(null) }

    val stopPreviewAudio: () -> Unit = {
        runCatching {
            mediaPlayerHolder.value?.let { mp ->
                if (mp.isPlaying) mp.stop()
                mp.release()
            }
        }
        mediaPlayerHolder.value = null
        activeAudioKey = null
        isAudioPreparing = false
        isAudioPlaying = false
        audioPosMs = 0L
        audioTotalMs = 0L
    }

    DisposableEffect(subSection, moderationTab) {
        if (subSection != EditorSubSection.MODERATION || moderationTab != "queue") {
            stopPreviewAudio()
        }
        onDispose {
            stopPreviewAudio()
        }
    }

    LaunchedEffect(activeAudioKey, isAudioPlaying) {
        while (activeAudioKey != null && isAudioPlaying) {
            runCatching {
                mediaPlayerHolder.value?.let { mp ->
                    if (mp.isPlaying) {
                        audioPosMs = mp.currentPosition.toLong().coerceAtLeast(0L)
                        if (mp.duration > 0) audioTotalMs = mp.duration.toLong()
                    }
                }
            }
            delay(300L)
        }
    }

    val togglePreviewAudio: (key: String, url: String) -> Unit = { key, url ->
        val cleanUrl = url.trim()
        if (activeAudioKey == key) {
            val mp = mediaPlayerHolder.value
            if (mp != null && !isAudioPreparing) {
                runCatching {
                    if (mp.isPlaying) {
                        mp.pause()
                        isAudioPlaying = false
                    } else {
                        mp.start()
                        isAudioPlaying = true
                    }
                }
            } else {
                stopPreviewAudio()
            }
        } else if (cleanUrl.isNotBlank()) {
            stopPreviewAudio()
            activeAudioKey = key
            isAudioPreparing = true
            audioPreviewFailedKey = null
            runCatching {
                val mp = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .build()
                    )
                    setDataSource(cleanUrl)
                    setOnPreparedListener { prepared ->
                        isAudioPreparing = false
                        audioTotalMs = prepared.duration.toLong().coerceAtLeast(0L)
                        prepared.start()
                        isAudioPlaying = true
                    }
                    setOnCompletionListener { completed ->
                        isAudioPlaying = false
                        audioPosMs = 0L
                        runCatching { completed.seekTo(0) }
                    }
                    setOnErrorListener { _, _, _ ->
                        isAudioPreparing = false
                        isAudioPlaying = false
                        audioPreviewFailedKey = key
                        true
                    }
                    prepareAsync()
                }
                mediaPlayerHolder.value = mp
            }.onFailure {
                isAudioPreparing = false
                isAudioPlaying = false
                audioPreviewFailedKey = key
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (subSection == EditorSubSection.MODERATION && moderationTab == "queue") {
            GovernanceSectionCard(title = stringResource(R.string.gov_dashboard_editor_title)) {
                val openReportsCount = remember(reports) { reports.count { it.status == ReportStatus.OPEN || it.status == ReportStatus.IN_REVIEW } }
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GovernanceKpiTile(stringResource(R.string.gov_kpi_pending), queue.size.toString(), Modifier.weight(1f))
                    GovernanceKpiTile(stringResource(R.string.gov_kpi_songs), catalogSongs.size.toString(), Modifier.weight(1f))
                    GovernanceKpiTile(stringResource(R.string.gov_kpi_albums), catalogAlbums.size.toString(), Modifier.weight(1f))
                    GovernanceKpiTile(stringResource(R.string.gov_kpi_open_reports), openReportsCount.toString(), Modifier.weight(1f))
                }
                if (editorialPlaylists.isNotEmpty()) {
                    HorizontalDivider(color = GrandSoniqDivider.copy(alpha = 0.6f))
                    PickerLabelText(stringResource(R.string.gov_editor_recent_playlists_title))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        editorialPlaylists.take(5).forEach { pl ->
                            GovernanceChip(
                                label = "${pl.name} (${pl.songIds.size})",
                                selected = false,
                                onClick = {
                                    curationTab = "playlists"
                                    editingPlaylistId = pl.id
                                    editorialName = pl.name
                                    editorialDesc = pl.description
                                    editorialCoverUrl = pl.coverUrl
                                    selectedSongIds = pl.songIds
                                    setSubSection(EditorSubSection.CURATION)
                                }
                            )
                        }
                    }
                }
            }
        }
        if (showSectionTabs) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                EditorSubSection.entries.forEach { item ->
                    GovernanceChip(
                        label = stringResource(item.labelRes),
                        selected = subSection == item,
                        onClick = { setSubSection(item) }
                    )
                }
            }
        }

        val editorDateFormatter = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()) }
        val numberFormatter = remember { NumberFormat.getNumberInstance(Locale.US) }

        when (subSection) {
            EditorSubSection.MODERATION -> {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GovernanceChip(
                        label = stringResource(R.string.gov_editor_mode_queue_count, queue.size),
                        selected = moderationTab == "queue",
                        onClick = { moderationTab = "queue" }
                    )
                    GovernanceChip(
                        label = stringResource(R.string.gov_editor_mode_catalog_count, catalogSongs.size),
                        selected = moderationTab == "catalog",
                        onClick = { moderationTab = "catalog" }
                    )
                    GovernanceChip(
                        label = stringResource(R.string.gov_editor_mode_albums_count, catalogAlbums.size),
                        selected = moderationTab == "catalog_albums",
                        onClick = { moderationTab = "catalog_albums" }
                    )
                }

                if (moderationTab == "queue") {
                    val filteredQueue = remember(queue, queueSearchQuery, queueTypeFilter) {
                        val q = queueSearchQuery.trim().lowercase()
                        queue.filter {
                            val matchesType = when (queueTypeFilter) {
                                "song" -> it.type != "album"
                                "album" -> it.type == "album"
                                else -> true
                            }
                            val matchesQuery = q.isEmpty() ||
                                it.title.lowercase().contains(q) ||
                                it.artistName.lowercase().contains(q) ||
                                it.publisherName.lowercase().contains(q)
                            matchesType && matchesQuery
                        }
                    }
                    var queuePage by remember { mutableIntStateOf(0) }
                    LaunchedEffect(queueSearchQuery, queueTypeFilter) { queuePage = 0 }
                    val totalQueuePages = ((filteredQueue.size + EDITOR_PAGE_SIZE - 1) / EDITOR_PAGE_SIZE).coerceAtLeast(1)
                    val safeQueuePage = queuePage.coerceIn(0, totalQueuePages - 1)
                    val pagedQueue = remember(filteredQueue, safeQueuePage) {
                        filteredQueue.drop(safeQueuePage * EDITOR_PAGE_SIZE).take(EDITOR_PAGE_SIZE)
                    }

                    GovernanceSectionCard(title = stringResource(R.string.gov_queue_header, filteredQueue.size)) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                "all" to R.string.gov_song_filter_all,
                                "song" to R.string.gov_artist_song_tab,
                                "album" to R.string.gov_artist_album_tab
                            ).forEach { (key, labelRes) ->
                                GovernanceChip(
                                    label = stringResource(labelRes),
                                    selected = queueTypeFilter == key,
                                    onClick = { queueTypeFilter = key }
                                )
                            }
                        }
                        GovernanceField(
                            value = queueSearchQuery,
                            onValueChange = { queueSearchQuery = it },
                            label = stringResource(R.string.gov_editor_search_queue_hint),
                            leadingIcon = GrandSoniqIcons.Search
                        )
                        GovernanceField(
                            value = rejectNoteInput,
                            onValueChange = { rejectNoteInput = it },
                            label = stringResource(R.string.gov_reject_note_label)
                        )
                        if (filteredQueue.isEmpty()) {
                            Text(stringResource(R.string.gov_queue_empty), fontSize = 12.sp, color = GrandSoniqTextMuted)
                        }
                        pagedQueue.forEach { item ->
                            val isOwnSubmission = !user?.uid.isNullOrBlank() && item.submittedByUid == user?.uid
                            GovernanceItemCard {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        GrandSoniqArtwork(
                                            url = item.coverUrl,
                                            modifier = Modifier.size(62.dp),
                                            shape = RoundedCornerShape(10.dp),
                                            fallbackIcon = if (item.type == "album") GrandSoniqIcons.Album else GrandSoniqIcons.MusicNote
                                        )
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text(
                                                    text = item.title,
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = GrandSoniqTextPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Spacer(Modifier.width(6.dp))
                                                StatusBadge(
                                                    label = stringResource(item.moderationStatus.displayNameRes),
                                                    isPositive = item.moderationStatus == ModerationStatus.APPROVED,
                                                    isError = item.moderationStatus == ModerationStatus.REJECTED || item.moderationStatus == ModerationStatus.REMOVED
                                                )
                                            }
                                            val subtitleParts = buildList {
                                                if (item.artistName.isNotBlank()) add(item.artistName)
                                                if (item.publisherName.isNotBlank() && item.publisherName != item.artistName) {
                                                    add(item.publisherName)
                                                }
                                                if (item.genreId.isNotBlank()) add(item.genreId.uppercase())
                                                if (item.type == "album") {
                                                    val trackCount = maxOf(item.albumTracks.size, item.songIds.size)
                                                    if (trackCount > 0) {
                                                        add(stringResource(R.string.gov_editor_album_tracks_count, trackCount))
                                                    }
                                                } else if (item.durationMs > 0L) {
                                                    add(formatGovernanceDuration(item.durationMs))
                                                }
                                                if (item.createdAt > 0L) {
                                                    add(editorDateFormatter.format(Date(item.createdAt)))
                                                }
                                            }.joinToString(" · ")
                                            if (subtitleParts.isNotBlank()) {
                                                Text(
                                                    text = subtitleParts,
                                                    fontSize = 11.sp,
                                                    color = GrandSoniqTextMuted,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            if (item.coverUrl.isBlank()) {
                                                Text(
                                                    text = stringResource(R.string.gov_editor_no_cover),
                                                    fontSize = 10.sp,
                                                    color = GrandSoniqError
                                                )
                                            }
                                        }
                                    }
                                    if (item.type == "song") {
                                        val availableTiers = remember(item.id, item.audioUrls, item.audioUrl) {
                                            buildList {
                                                if (item.audioUrls.normal.isNotBlank()) add(AudioQuality.NORMAL to item.audioUrls.normal)
                                                if (item.audioUrls.high.isNotBlank()) add(AudioQuality.HIGH to item.audioUrls.high)
                                                if (item.audioUrls.lossless.isNotBlank()) add(AudioQuality.LOSSLESS to item.audioUrls.lossless)
                                                if (isEmpty() && item.audioUrl.isNotBlank()) add(AudioQuality.HIGH to item.audioUrl)
                                            }
                                        }
                                        var selectedPreviewTier by remember(item.id, availableTiers) {
                                            mutableStateOf(
                                                availableTiers.firstOrNull { it.first == AudioQuality.HIGH }?.first
                                                    ?: availableTiers.firstOrNull()?.first
                                                    ?: AudioQuality.HIGH
                                            )
                                        }
                                        val previewAudioUrl = availableTiers.firstOrNull { it.first == selectedPreviewTier }?.second
                                            ?: item.audioUrl
                                        val songAudioKey = "sub_${item.type}_${item.id}_${selectedPreviewTier.name}"
                                        if (availableTiers.size > 1) {
                                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                items(availableTiers, key = { it.first.name }) { (tier, _) ->
                                                    val tierLabel = when (tier) {
                                                        AudioQuality.NORMAL -> stringResource(R.string.gov_tier_normal_short)
                                                        AudioQuality.HIGH -> stringResource(R.string.gov_tier_high_short)
                                                        AudioQuality.LOSSLESS -> stringResource(R.string.gov_tier_lossless_short)
                                                    }
                                                    GovernanceChip(
                                                        label = tierLabel,
                                                        selected = selectedPreviewTier == tier,
                                                        onClick = {
                                                            val wasPlayingThisItem = activeAudioKey?.startsWith("sub_${item.type}_${item.id}_") == true
                                                            selectedPreviewTier = tier
                                                            val tierUrl = availableTiers.firstOrNull { it.first == tier }?.second.orEmpty()
                                                            if (wasPlayingThisItem && tierUrl.isNotBlank()) {
                                                                togglePreviewAudio("sub_${item.type}_${item.id}_${tier.name}", tierUrl)
                                                            }
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                        SubmissionAudioPreviewBar(
                                            audioUrl = previewAudioUrl,
                                            durationMs = if (activeAudioKey == songAudioKey && audioTotalMs > 0L) audioTotalMs else item.durationMs,
                                            positionMs = if (activeAudioKey == songAudioKey) audioPosMs else 0L,
                                            isActive = activeAudioKey == songAudioKey,
                                            isPlaying = activeAudioKey == songAudioKey && isAudioPlaying,
                                            isPreparing = activeAudioKey == songAudioKey && isAudioPreparing,
                                            hasError = audioPreviewFailedKey == songAudioKey,
                                            onTogglePlay = { togglePreviewAudio(songAudioKey, previewAudioUrl) }
                                        )
                                        if (item.lyrics.isNotBlank()) {
                                            var showLyricsPreview by remember(item.id) { mutableStateOf(false) }
                                            TextButton(
                                                onClick = { showLyricsPreview = !showLyricsPreview },
                                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.gov_editor_lyrics_toggle),
                                                    color = GrandSoniqAccent,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                            if (showLyricsPreview) {
                                                Text(
                                                    text = item.lyrics,
                                                    color = GrandSoniqTextMuted,
                                                    fontSize = 11.sp,
                                                    maxLines = 10,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .background(GrandSoniqPanel)
                                                        .padding(8.dp)
                                                )
                                            }
                                        }
                                    } else if (item.albumTracks.isNotEmpty()) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(GrandSoniqPanel)
                                                .border(1.dp, GrandSoniqDivider, RoundedCornerShape(10.dp))
                                                .padding(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            item.albumTracks.forEachIndexed { idx, track ->
                                                val trackKey = "alb_${item.id}_${track.id}"
                                                if (idx > 0) HorizontalDivider(color = GrandSoniqDivider)
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    GrandSoniqArtwork(
                                                        url = track.coverUrl.ifBlank { item.coverUrl },
                                                        modifier = Modifier.size(34.dp),
                                                        shape = RoundedCornerShape(6.dp),
                                                        fallbackIcon = GrandSoniqIcons.MusicNote
                                                    )
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = "${idx + 1}. ${track.title}",
                                                            fontSize = 12.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = GrandSoniqTextPrimary,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            text = buildList {
                                                                if (track.artistName.isNotBlank()) add(track.artistName)
                                                                if (track.durationMs > 0L) add(formatGovernanceDuration(track.durationMs))
                                                            }.joinToString(" · "),
                                                            fontSize = 10.sp,
                                                            color = GrandSoniqTextMuted,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                    IconButton(
                                                        onClick = { togglePreviewAudio(trackKey, track.audioUrl) },
                                                        enabled = track.audioUrl.isNotBlank(),
                                                        modifier = Modifier.size(32.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = if (activeAudioKey == trackKey && isAudioPlaying) GrandSoniqIcons.Pause else GrandSoniqIcons.Play,
                                                            contentDescription = stringResource(
                                                                if (activeAudioKey == trackKey && isAudioPlaying) R.string.gov_editor_pause_audio else R.string.gov_editor_play_audio
                                                            ),
                                                            tint = if (track.audioUrl.isNotBlank()) GrandSoniqAccent else GrandSoniqTextMuted,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    if (!isOwnSubmission || PermissionChecker.hasAdminRole(user, AdminRole.ADMIN)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            OutlinedButton(
                                                onClick = { onReview(item, ModerationStatus.APPROVED, approveDefaultNote) },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                shape = RoundedCornerShape(8.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text(stringResource(R.string.gov_approve_btn), color = GrandSoniqAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }
                                            OutlinedButton(
                                                onClick = { onReview(item, ModerationStatus.REJECTED, rejectNoteInput) },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                shape = RoundedCornerShape(8.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text(stringResource(R.string.gov_reject_btn), color = GrandSoniqError, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }
                                            OutlinedButton(
                                                onClick = { onReview(item, ModerationStatus.REMOVED, rejectNoteInput.ifBlank { removeDefaultNote }) },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                shape = RoundedCornerShape(8.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text(stringResource(R.string.gov_remove_violation_btn), color = GrandSoniqError, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                        if (item.type == "song") {
                                            TextButton(
                                                onClick = {
                                                    preselectedSongIdForArtists = item.id
                                                    artistSectionTab = "song_artists"
                                                    setSubSection(EditorSubSection.ARTISTS)
                                                },
                                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.gov_edit_artists_btn),
                                                    color = GrandSoniqAccent,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                        }
                                    } else {
                                        Text(stringResource(R.string.gov_self_submitted), fontSize = 11.sp, color = GrandSoniqError)
                                    }
                                }
                            }
                        }
                        GovernancePaginationBar(
                            currentPage = safeQueuePage,
                            totalPages = totalQueuePages,
                            totalItems = filteredQueue.size,
                            onPageChange = { queuePage = it }
                        )
                    }
                } else if (moderationTab == "catalog") {
                    val filteredCatalogSongs = remember(catalogSongs, catalogSearchQuery, catalogStatusFilter) {
                        val q = catalogSearchQuery.trim().lowercase()
                        catalogSongs.filter { s ->
                            val matchesQuery = q.isEmpty() ||
                                s.title.lowercase().contains(q) ||
                                s.artistName.lowercase().contains(q)
                            val matchesStatus = when (catalogStatusFilter) {
                                "approved" -> s.moderationStatus == ModerationStatus.APPROVED
                                "pending" -> s.moderationStatus == ModerationStatus.PENDING
                                "removed" -> s.moderationStatus == ModerationStatus.REMOVED
                                else -> true
                            }
                            matchesQuery && matchesStatus
                        }
                    }
                    var catalogPage by remember { mutableIntStateOf(0) }
                    LaunchedEffect(catalogSearchQuery, catalogStatusFilter) { catalogPage = 0 }
                    val totalCatalogPages = ((filteredCatalogSongs.size + EDITOR_PAGE_SIZE - 1) / EDITOR_PAGE_SIZE).coerceAtLeast(1)
                    val safeCatalogPage = catalogPage.coerceIn(0, totalCatalogPages - 1)
                    val pagedCatalogSongs = remember(filteredCatalogSongs, safeCatalogPage) {
                        filteredCatalogSongs.drop(safeCatalogPage * EDITOR_PAGE_SIZE).take(EDITOR_PAGE_SIZE)
                    }

                    GovernanceSectionCard(title = stringResource(R.string.gov_editor_catalog_songs_header, filteredCatalogSongs.size)) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val filters = listOf(
                                "all" to R.string.gov_song_filter_all,
                                "approved" to R.string.gov_song_filter_approved,
                                "pending" to R.string.gov_song_filter_pending,
                                "removed" to R.string.gov_song_filter_removed
                            )
                            filters.forEach { (key, labelRes) ->
                                GovernanceChip(
                                    label = stringResource(labelRes),
                                    selected = catalogStatusFilter == key,
                                    onClick = { catalogStatusFilter = key }
                                )
                            }
                        }
                        GovernanceField(
                            value = catalogSearchQuery,
                            onValueChange = { catalogSearchQuery = it },
                            label = stringResource(R.string.gov_search_songs_hint),
                            leadingIcon = GrandSoniqIcons.Search
                        )
                        if (filteredCatalogSongs.isEmpty()) {
                            Text(stringResource(R.string.gov_banner_target_no_match), fontSize = 12.sp, color = GrandSoniqTextMuted)
                        }
                        pagedCatalogSongs.forEach { song ->
                            val modStatus = song.moderationStatus
                            GovernanceItemCard {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        GrandSoniqArtwork(
                                            url = song.coverUrl,
                                            modifier = Modifier.size(50.dp),
                                            shape = RoundedCornerShape(10.dp),
                                            fallbackIcon = GrandSoniqIcons.MusicNote
                                        )
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = song.title,
                                                    color = GrandSoniqTextPrimary,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                if (song.shortVideoUrl.isNotBlank()) {
                                                    StatusBadge(label = stringResource(R.string.gov_preview_canvas_tag), isPositive = true)
                                                }
                                            }
                                            val songMeta = buildList {
                                                if (song.artistName.isNotBlank()) add(song.artistName)
                                                if (song.genreID.isNotBlank()) add(song.genreID.uppercase())
                                                if (song.duration > 0L) add(formatGovernanceDuration(song.duration))
                                                add(stringResource(R.string.gov_editor_plays_count, numberFormatter.format(song.playCount)))
                                            }.joinToString(" · ")
                                            Text(
                                                text = songMeta,
                                                color = GrandSoniqTextMuted,
                                                fontSize = 11.sp,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                StatusBadge(
                                                    label = stringResource(modStatus.displayNameRes),
                                                    isPositive = modStatus == ModerationStatus.APPROVED,
                                                    isError = modStatus == ModerationStatus.REMOVED || modStatus == ModerationStatus.REJECTED
                                                )
                                                if (song.reviewNote.isNotBlank() && modStatus != ModerationStatus.APPROVED) {
                                                    Text(
                                                        text = song.reviewNote,
                                                        color = GrandSoniqError,
                                                        fontSize = 10.sp,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        TextButton(
                                            onClick = {
                                                preselectedSongIdForArtists = song.id
                                                artistSectionTab = "song_artists"
                                                setSubSection(EditorSubSection.ARTISTS)
                                            },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                        ) {
                                            Text(stringResource(R.string.gov_edit_artists_btn), color = GrandSoniqAccent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                        }
                                        if (modStatus != ModerationStatus.REMOVED) {
                                            OutlinedButton(
                                                onClick = {
                                                    pendingRemoveSong = song
                                                    removeSongReason = ""
                                                },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.gov_remove_song_btn),
                                                    color = GrandSoniqError,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        GovernancePaginationBar(
                            currentPage = safeCatalogPage,
                            totalPages = totalCatalogPages,
                            totalItems = filteredCatalogSongs.size,
                            onPageChange = { catalogPage = it }
                        )
                    }
                } else {
                    val filteredCatalogAlbums = remember(catalogAlbums, albumSearchQuery, albumStatusFilter) {
                        val q = albumSearchQuery.trim().lowercase()
                        catalogAlbums.filter { alb ->
                            val matchesQuery = q.isEmpty() ||
                                alb.title.lowercase().contains(q) ||
                                alb.artistName.lowercase().contains(q)
                            val matchesStatus = when (albumStatusFilter) {
                                "approved" -> alb.moderationStatus == ModerationStatus.APPROVED
                                "pending" -> alb.moderationStatus == ModerationStatus.PENDING
                                "removed" -> alb.moderationStatus == ModerationStatus.REMOVED
                                else -> true
                            }
                            matchesQuery && matchesStatus
                        }
                    }
                    var albumsPage by remember { mutableIntStateOf(0) }
                    LaunchedEffect(albumSearchQuery, albumStatusFilter) { albumsPage = 0 }
                    val totalAlbumPages = ((filteredCatalogAlbums.size + EDITOR_PAGE_SIZE - 1) / EDITOR_PAGE_SIZE).coerceAtLeast(1)
                    val safeAlbumsPage = albumsPage.coerceIn(0, totalAlbumPages - 1)
                    val pagedCatalogAlbums = remember(filteredCatalogAlbums, safeAlbumsPage) {
                        filteredCatalogAlbums.drop(safeAlbumsPage * EDITOR_PAGE_SIZE).take(EDITOR_PAGE_SIZE)
                    }

                    GovernanceSectionCard(title = stringResource(R.string.gov_editor_mode_albums_count, filteredCatalogAlbums.size)) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                "all" to R.string.gov_song_filter_all,
                                "approved" to R.string.gov_song_filter_approved,
                                "pending" to R.string.gov_song_filter_pending,
                                "removed" to R.string.gov_song_filter_removed
                            ).forEach { (key, labelRes) ->
                                GovernanceChip(
                                    label = stringResource(labelRes),
                                    selected = albumStatusFilter == key,
                                    onClick = { albumStatusFilter = key }
                                )
                            }
                        }
                        GovernanceField(
                            value = albumSearchQuery,
                            onValueChange = { albumSearchQuery = it },
                            label = stringResource(R.string.gov_editor_search_albums_hint),
                            leadingIcon = GrandSoniqIcons.Search
                        )
                        if (filteredCatalogAlbums.isEmpty()) {
                            Text(stringResource(R.string.gov_banner_target_no_match), fontSize = 12.sp, color = GrandSoniqTextMuted)
                        }
                        pagedCatalogAlbums.forEach { album ->
                            val modStatus = album.moderationStatus
                            val asSubmission = CatalogSubmission(
                                id = album.id,
                                type = "album",
                                title = album.title,
                                publisherId = album.publisherId,
                                artistId = album.artistId,
                                artistName = album.artistName,
                                coverUrl = album.coverUrl,
                                songIds = album.songIds,
                                submittedByUid = album.submittedByUid,
                                moderationStatus = modStatus,
                                createdAt = album.createdAt
                            )
                            GovernanceItemCard {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        GrandSoniqArtwork(
                                            url = album.coverUrl,
                                            modifier = Modifier.size(50.dp),
                                            shape = RoundedCornerShape(10.dp),
                                            fallbackIcon = GrandSoniqIcons.Album
                                        )
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = album.title,
                                                color = GrandSoniqTextPrimary,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            val albMeta = buildList {
                                                if (album.artistName.isNotBlank()) add(album.artistName)
                                                if (album.songIds.isNotEmpty()) {
                                                    add(stringResource(R.string.gov_editor_album_tracks_count, album.songIds.size))
                                                }
                                                if (album.createdAt > 0L) {
                                                    add(editorDateFormatter.format(Date(album.createdAt)))
                                                }
                                            }.joinToString(" · ")
                                            if (albMeta.isNotBlank()) {
                                                Text(
                                                    text = albMeta,
                                                    color = GrandSoniqTextMuted,
                                                    fontSize = 11.sp,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                StatusBadge(
                                                    label = stringResource(modStatus.displayNameRes),
                                                    isPositive = modStatus == ModerationStatus.APPROVED,
                                                    isError = modStatus == ModerationStatus.REMOVED || modStatus == ModerationStatus.REJECTED
                                                )
                                                if (album.reviewNote.isNotBlank() && modStatus != ModerationStatus.APPROVED) {
                                                    Text(
                                                        text = album.reviewNote,
                                                        color = GrandSoniqError,
                                                        fontSize = 10.sp,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (modStatus != ModerationStatus.APPROVED) {
                                            OutlinedButton(
                                                onClick = { onReview(asSubmission, ModerationStatus.APPROVED, approveDefaultNote) },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.gov_approve_btn),
                                                    color = GrandSoniqAccent,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                        if (modStatus != ModerationStatus.REMOVED) {
                                            Spacer(Modifier.width(6.dp))
                                            OutlinedButton(
                                                onClick = {
                                                    pendingRemoveAlbum = album
                                                    removeSongReason = ""
                                                },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.gov_remove_album_btn),
                                                    color = GrandSoniqError,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        GovernancePaginationBar(
                            currentPage = safeAlbumsPage,
                            totalPages = totalAlbumPages,
                            totalItems = filteredCatalogAlbums.size,
                            onPageChange = { albumsPage = it }
                        )
                    }
                }
            }

            EditorSubSection.ARTISTS -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GovernanceChip(
                        label = stringResource(R.string.gov_editor_mode_artist_profiles_count, artists.size),
                        selected = artistSectionTab == "profiles",
                        onClick = { artistSectionTab = "profiles" }
                    )
                    GovernanceChip(
                        label = stringResource(R.string.gov_editor_sub_song_artists),
                        selected = artistSectionTab == "song_artists",
                        onClick = { artistSectionTab = "song_artists" }
                    )
                }

                if (artistSectionTab == "song_artists") {
                    SongParticipatingArtistsEditorCard(
                        songs = catalogSongs.ifEmpty { catalogOptions.songs },
                        artists = catalogOptions.artists,
                        preselectedSongId = preselectedSongIdForArtists,
                        onSaveSongArtists = onUpdateSongArtists
                    )
                } else {
                    GovernanceSectionCard(title = stringResource(R.string.gov_artists_editor_header, artists.size)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GovernanceChip(
                                label = stringResource(R.string.gov_artist_add_tab),
                                selected = !artistManageTab,
                                onClick = {
                                    artistManageTab = false
                                    editingArtistId = null
                                    artistName = ""
                                    artistBio = ""
                                    artistAvatar = ""
                                    artistCover = ""
                                    artistVerified = false
                                }
                            )
                            GovernanceChip(
                                label = stringResource(R.string.gov_artist_manage_tab),
                                selected = artistManageTab,
                                onClick = { artistManageTab = true }
                            )
                        }

                        if (!artistManageTab) {
                            ArtistProfilePreviewCard(
                                name = artistName,
                                bio = artistBio,
                                avatarUrl = artistAvatar,
                                coverUrl = artistCover,
                                isVerified = artistVerified
                            )
                            GovernanceField(
                                value = artistName,
                                onValueChange = { artistName = it },
                                label = stringResource(R.string.gov_artist_new_name)
                            )
                            GovernanceField(
                                value = artistBio,
                                onValueChange = { artistBio = it },
                                label = stringResource(R.string.gov_artist_bio),
                                singleLine = false
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = { artistAvatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                    enabled = !isUploadingImage,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(stringResource(R.string.gov_pick_avatar_btn), fontSize = 12.sp, color = GrandSoniqAccent)
                                }
                                OutlinedButton(
                                    onClick = { artistCoverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                    enabled = !isUploadingImage,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(stringResource(R.string.gov_pick_cover_btn), fontSize = 12.sp, color = GrandSoniqAccent)
                                }
                            }
                            if (isUploadingImage) {
                                Text(stringResource(R.string.gov_uploading_media), fontSize = 11.sp, color = GrandSoniqAccent)
                            }
                            PrimaryActionButton(
                                text = stringResource(R.string.gov_artist_add_btn),
                                enabled = artistName.isNotBlank() && !isUploadingImage,
                                onClick = {
                                    onSaveArtist(null, artistName, artistBio, artistAvatar, artistCover, artistVerified)
                                    artistName = ""
                                    artistBio = ""
                                    artistAvatar = ""
                                    artistCover = ""
                                    artistVerified = false
                                }
                            )
                        } else {
                            if (editingArtistId != null) {
                                ArtistProfilePreviewCard(
                                    name = artistName,
                                    bio = artistBio,
                                    avatarUrl = artistAvatar,
                                    coverUrl = artistCover,
                                    isVerified = artistVerified
                                )
                                GovernanceField(
                                    value = artistName,
                                    onValueChange = { artistName = it },
                                    label = stringResource(R.string.gov_artist_new_name)
                                )
                                GovernanceField(
                                    value = artistBio,
                                    onValueChange = { artistBio = it },
                                    label = stringResource(R.string.gov_artist_bio),
                                    singleLine = false
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedButton(
                                        onClick = { artistAvatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                        enabled = !isUploadingImage,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(stringResource(R.string.gov_pick_avatar_btn), fontSize = 12.sp, color = GrandSoniqAccent)
                                    }
                                    OutlinedButton(
                                        onClick = { artistCoverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                        enabled = !isUploadingImage,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(stringResource(R.string.gov_pick_cover_btn), fontSize = 12.sp, color = GrandSoniqAccent)
                                    }
                                }
                                if (isUploadingImage) {
                                    Text(stringResource(R.string.gov_uploading_media), fontSize = 11.sp, color = GrandSoniqAccent)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    PrimaryActionButton(
                                        text = stringResource(R.string.gov_artist_add_btn),
                                        enabled = artistName.isNotBlank() && !isUploadingImage,
                                        onClick = {
                                            onSaveArtist(editingArtistId, artistName, artistBio, artistAvatar, artistCover, artistVerified)
                                            editingArtistId = null
                                            artistName = ""
                                            artistBio = ""
                                            artistAvatar = ""
                                            artistCover = ""
                                            artistVerified = false
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedButton(
                                        onClick = {
                                            editingArtistId = null
                                            artistName = ""
                                            artistBio = ""
                                            artistAvatar = ""
                                            artistCover = ""
                                            artistVerified = false
                                        },
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text(stringResource(R.string.gov_artist_cancel_edit), fontSize = 12.sp, color = GrandSoniqTextMuted)
                                    }
                                }
                                HorizontalDivider(color = GrandSoniqDivider)
                            }

                            val filteredArtists = remember(artists, artistSearchQuery) {
                                if (artistSearchQuery.isBlank()) artists
                                else ArtistSearchMatcher.suggestArtists(
                                    query = artistSearchQuery,
                                    artists = artists,
                                    limit = artists.size.coerceAtLeast(40)
                                )
                            }
                            var artistsPage by remember { mutableIntStateOf(0) }
                            LaunchedEffect(artistSearchQuery) { artistsPage = 0 }
                            val totalArtistPages = ((filteredArtists.size + EDITOR_PAGE_SIZE - 1) / EDITOR_PAGE_SIZE).coerceAtLeast(1)
                            val safeArtistsPage = artistsPage.coerceIn(0, totalArtistPages - 1)
                            val pagedArtists = remember(filteredArtists, safeArtistsPage) {
                                filteredArtists.drop(safeArtistsPage * EDITOR_PAGE_SIZE).take(EDITOR_PAGE_SIZE)
                            }

                            GovernanceField(
                                value = artistSearchQuery,
                                onValueChange = { artistSearchQuery = it },
                                label = stringResource(R.string.gov_artist_search_hint),
                                leadingIcon = GrandSoniqIcons.Search
                            )
                            if (filteredArtists.isEmpty()) {
                                Text(stringResource(R.string.gov_artist_no_match), fontSize = 11.sp, color = GrandSoniqTextMuted)
                            }
                            pagedArtists.forEach { art ->
                                GovernanceItemCard {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        GrandSoniqArtwork(
                                            url = art.avatarUrl.ifBlank { art.coverUrl },
                                            modifier = Modifier.size(44.dp),
                                            shape = CircleShape,
                                            fallbackIcon = GrandSoniqIcons.Person
                                        )
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = art.name,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = GrandSoniqTextPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                if (art.isVerified) {
                                                    StatusBadge(label = stringResource(R.string.gov_editor_artist_verified_badge), isPositive = true)
                                                }
                                            }
                                            Text(
                                                art.bio.ifBlank { stringResource(R.string.gov_artist_bio) },
                                                fontSize = 11.sp,
                                                color = GrandSoniqTextMuted,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        IconButton(onClick = {
                                            editingArtistId = art.id
                                            artistName = art.name
                                            artistBio = art.bio
                                            artistAvatar = art.avatarUrl
                                            artistCover = art.coverUrl
                                            artistVerified = art.isVerified
                                        }) {
                                            Icon(GrandSoniqIcons.Edit, contentDescription = stringResource(R.string.gov_edit_item), tint = GrandSoniqAccent, modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = { pendingDeleteArtist = art }) {
                                            Icon(GrandSoniqIcons.Delete, contentDescription = stringResource(R.string.gov_remove_violation_btn), tint = GrandSoniqError, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                            GovernancePaginationBar(
                                currentPage = safeArtistsPage,
                                totalPages = totalArtistPages,
                                totalItems = filteredArtists.size,
                                onPageChange = { artistsPage = it }
                            )
                        }
                    }
                }
            }

            EditorSubSection.CURATION -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GovernanceChip(
                        label = stringResource(R.string.gov_editor_mode_playlists_count, editorialPlaylists.size),
                        selected = curationTab == "playlists",
                        onClick = { curationTab = "playlists" }
                    )
                    GovernanceChip(
                        label = stringResource(R.string.gov_editor_mode_banners_count, homeBanners.size),
                        selected = curationTab == "banners",
                        onClick = { curationTab = "banners" }
                    )
                }

                if (curationTab == "playlists") {
                    val selectedSongs = remember(catalogOptions.songs, selectedSongIds) {
                        selectedSongIds.mapNotNull { sid -> catalogOptions.songs.firstOrNull { it.id == sid } }
                    }
                    val autoPlaylistCover = remember(editorialCoverUrl, selectedSongs) {
                        editorialCoverUrl.ifBlank {
                            selectedSongs.firstOrNull { it.coverUrl.isNotBlank() }?.coverUrl.orEmpty()
                        }
                    }
                    var playlistsPage by remember { mutableIntStateOf(0) }
                    val totalPlaylistPages = ((editorialPlaylists.size + EDITOR_PAGE_SIZE - 1) / EDITOR_PAGE_SIZE).coerceAtLeast(1)
                    val safePlaylistsPage = playlistsPage.coerceIn(0, totalPlaylistPages - 1)
                    val pagedPlaylists = remember(editorialPlaylists, safePlaylistsPage) {
                        editorialPlaylists.drop(safePlaylistsPage * EDITOR_PAGE_SIZE).take(EDITOR_PAGE_SIZE)
                    }

                    GovernanceSectionCard(title = stringResource(R.string.gov_editorial_header, editorialPlaylists.size)) {
                        EditorialPlaylistPreviewCard(
                            name = editorialName,
                            description = editorialDesc,
                            coverUrl = autoPlaylistCover,
                            selectedSongs = selectedSongs
                        )
                        GovernanceField(
                            value = editorialName,
                            onValueChange = { editorialName = it },
                            label = stringResource(R.string.gov_editorial_name_label)
                        )
                        GovernanceField(
                            value = editorialDesc,
                            onValueChange = { editorialDesc = it },
                            label = stringResource(R.string.gov_editorial_desc_label)
                        )
                        OutlinedButton(
                            onClick = { editorialCoverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            enabled = !isUploadingImage,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(stringResource(R.string.gov_pick_cover_btn), fontSize = 12.sp, color = GrandSoniqAccent)
                        }
                        SongMultiPickerBlock(
                            label = stringResource(R.string.gov_song_picker_label, selectedSongIds.size),
                            songs = catalogOptions.songs,
                            selectedSongIds = selectedSongIds,
                            onSelectedSongIdsChange = { selectedSongIds = it },
                            allowReorder = true
                        )
                        if (isUploadingImage) {
                            Text(stringResource(R.string.gov_uploading_media), fontSize = 11.sp, color = GrandSoniqAccent)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            PrimaryActionButton(
                                text = stringResource(R.string.gov_editorial_save_btn),
                                enabled = editorialName.isNotBlank() && !isUploadingImage,
                                onClick = {
                                    onSaveEditorialPlaylist(editingPlaylistId, editorialName, editorialDesc, editorialCoverUrl, selectedSongIds)
                                    editingPlaylistId = null
                                    editorialName = ""
                                    editorialDesc = ""
                                    editorialCoverUrl = ""
                                    selectedSongIds = emptyList()
                                },
                                modifier = Modifier.weight(1f)
                            )
                            if (editingPlaylistId != null) {
                                OutlinedButton(
                                    onClick = {
                                        editingPlaylistId = null
                                        editorialName = ""
                                        editorialDesc = ""
                                        editorialCoverUrl = ""
                                        selectedSongIds = emptyList()
                                    },
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text(stringResource(R.string.gov_artist_cancel_edit), fontSize = 12.sp, color = GrandSoniqTextMuted)
                                }
                            }
                        }
                        pagedPlaylists.forEach { pl ->
                            GovernanceItemCard {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    GrandSoniqArtwork(
                                        url = pl.coverUrl,
                                        modifier = Modifier.size(46.dp),
                                        shape = RoundedCornerShape(8.dp),
                                        fallbackIcon = GrandSoniqIcons.PlaylistPlay
                                    )
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(pl.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = GrandSoniqTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        val plMeta = buildList {
                                            add(stringResource(R.string.gov_editor_playlist_tracks_count, pl.songIds.size))
                                            if (pl.description.isNotBlank()) add(pl.description)
                                            if (pl.updatedAt > 0L) add(editorDateFormatter.format(Date(pl.updatedAt)))
                                        }.joinToString(" · ")
                                        Text(
                                            text = plMeta,
                                            fontSize = 11.sp,
                                            color = GrandSoniqTextMuted,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(onClick = {
                                        editingPlaylistId = pl.id
                                        editorialName = pl.name
                                        editorialDesc = pl.description
                                        editorialCoverUrl = pl.coverUrl
                                        selectedSongIds = pl.songIds
                                    }) {
                                        Icon(GrandSoniqIcons.Edit, contentDescription = stringResource(R.string.gov_edit_item), tint = GrandSoniqAccent, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { onDeleteEditorialPlaylist(pl.id) }) {
                                        Icon(GrandSoniqIcons.Delete, contentDescription = stringResource(R.string.gov_remove_violation_btn), tint = GrandSoniqError, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                        GovernancePaginationBar(
                            currentPage = safePlaylistsPage,
                            totalPages = totalPlaylistPages,
                            totalItems = editorialPlaylists.size,
                            onPageChange = { playlistsPage = it }
                        )
                    }
                } else {
                    val isNewsBanner = bannerTargetType == HomeBanner.TARGET_NEWS
                    val verifiedArtistLabel = stringResource(R.string.gov_banner_artist_verified)
                    val artistLabel = stringResource(R.string.common_artist)
                    val songLabel = stringResource(R.string.gov_artist_song_tab)
                    val targetOptions: List<BannerTargetOption> = remember(bannerTargetType, catalogOptions, verifiedArtistLabel, artistLabel) {
                        when (bannerTargetType) {
                            HomeBanner.TARGET_ALBUM -> catalogOptions.albums
                                .filter { it.isPubliclyApproved }
                                .map { BannerTargetOption(id = it.id, title = it.title, subtitle = it.artistName, imageUrl = it.coverUrl) }
                            HomeBanner.TARGET_ARTIST -> catalogOptions.artists
                                .map {
                                    BannerTargetOption(
                                        id = it.id,
                                        title = it.name,
                                        subtitle = if (it.isVerified) verifiedArtistLabel else artistLabel,
                                        imageUrl = it.avatarUrl.ifBlank { it.coverUrl }
                                    )
                                }
                            HomeBanner.TARGET_SONG -> catalogOptions.songs
                                .filter { it.isPubliclyApproved }
                                .map { BannerTargetOption(id = it.id, title = it.title, subtitle = it.artistName, imageUrl = it.coverUrl) }
                            HomeBanner.TARGET_PLAYLIST -> catalogOptions.playlists
                                .filter { it.isPublic }
                                .map { BannerTargetOption(id = it.id, title = it.name, subtitle = it.ownerName, imageUrl = it.coverUrl) }
                            else -> emptyList()
                        }
                    }
                    val selectedTargetOption = remember(targetOptions, bannerTargetId) {
                        targetOptions.firstOrNull { it.id == bannerTargetId }
                    }
                    val selectedTargetName = selectedTargetOption?.title.orEmpty()
                    val effectiveBannerImageUrl = if (isNewsBanner) {
                        bannerImageUrl
                    } else {
                        selectedTargetOption?.imageUrl?.ifBlank { bannerImageUrl } ?: bannerImageUrl
                    }
                    val resetBannerForm = {
                        editingBannerId = null
                        bannerTitle = ""
                        bannerSubtitle = ""
                        bannerDetailContent = ""
                        bannerImageUrl = ""
                        bannerTargetType = HomeBanner.TARGET_PLAYLIST
                        bannerTargetId = ""
                        bannerIsActive = true
                    }
                    val bannerTypes = remember(bannerTargetType) {
                        if (bannerTargetType == HomeBanner.TARGET_SONG) {
                            HomeBanner.CREATE_TARGET_TYPES + HomeBanner.TARGET_SONG
                        } else {
                            HomeBanner.CREATE_TARGET_TYPES
                        }
                    }
                    val canSaveBanner = bannerTitle.isNotBlank() &&
                        !isUploadingImage &&
                        if (isNewsBanner) bannerDetailContent.isNotBlank() else bannerTargetId.isNotBlank()

                    var bannersPage by remember { mutableIntStateOf(0) }
                    val totalBannerPages = ((homeBanners.size + EDITOR_PAGE_SIZE - 1) / EDITOR_PAGE_SIZE).coerceAtLeast(1)
                    val safeBannersPage = bannersPage.coerceIn(0, totalBannerPages - 1)
                    val pagedBanners = remember(homeBanners, safeBannersPage) {
                        homeBanners.drop(safeBannersPage * EDITOR_PAGE_SIZE).take(EDITOR_PAGE_SIZE)
                    }

                    GovernanceSectionCard(title = stringResource(R.string.gov_banners_header, homeBanners.size)) {
                        PickerLabelText(stringResource(R.string.gov_preview_section_label))
                        HomeBannerPreviewCard(
                            title = bannerTitle,
                            subtitle = bannerSubtitle,
                            imageUrl = effectiveBannerImageUrl,
                            targetType = bannerTargetType,
                            targetName = selectedTargetName,
                            detailContent = bannerDetailContent
                        )
                        if (editingBannerId != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                StatusBadge(label = stringResource(R.string.gov_banner_editing_badge), isPositive = true)
                                TextButton(onClick = resetBannerForm) {
                                    Text(stringResource(R.string.gov_banner_new_btn), fontSize = 12.sp, color = GrandSoniqAccent)
                                }
                            }
                        }

                        PickerLabelText(stringResource(R.string.gov_banner_target_type_label))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            bannerTypes.forEach { type ->
                                val typeLabel = when (type) {
                                    HomeBanner.TARGET_ALBUM -> stringResource(R.string.home_banner_badge_album)
                                    HomeBanner.TARGET_ARTIST -> stringResource(R.string.home_banner_badge_artist)
                                    HomeBanner.TARGET_NEWS -> stringResource(R.string.gov_banner_type_news)
                                    HomeBanner.TARGET_SONG -> songLabel
                                    else -> stringResource(R.string.home_banner_badge_playlist)
                                }
                                GovernanceChip(
                                    label = typeLabel,
                                    selected = bannerTargetType == type,
                                    onClick = {
                                        if (bannerTargetType != type) {
                                            bannerTargetType = type
                                            bannerTargetId = ""
                                            bannerImageUrl = ""
                                        }
                                    }
                                )
                            }
                        }

                        if (isNewsBanner) {
                            GovernanceField(
                                value = bannerTitle,
                                onValueChange = { bannerTitle = it },
                                label = stringResource(R.string.gov_banner_news_title_label)
                            )
                            GovernanceField(
                                value = bannerSubtitle,
                                onValueChange = { bannerSubtitle = it },
                                label = stringResource(R.string.gov_banner_news_summary_label),
                                singleLine = false
                            )
                            GovernanceField(
                                value = bannerDetailContent,
                                onValueChange = { bannerDetailContent = it },
                                label = stringResource(R.string.gov_banner_news_detail_label),
                                singleLine = false
                            )
                        } else {
                            val pickerSearchHint = when (bannerTargetType) {
                                HomeBanner.TARGET_ALBUM -> stringResource(R.string.gov_banner_search_album_hint)
                                HomeBanner.TARGET_ARTIST -> stringResource(R.string.gov_artist_search_hint)
                                HomeBanner.TARGET_SONG -> stringResource(R.string.gov_search_songs_hint)
                                else -> stringResource(R.string.gov_banner_search_playlist_hint)
                            }
                            BannerTargetSearchPicker(
                                label = stringResource(R.string.gov_banner_target_picker_label),
                                searchPlaceholder = pickerSearchHint,
                                emptyMessage = stringResource(R.string.gov_banner_target_no_match),
                                options = targetOptions,
                                selectedId = bannerTargetId,
                                onSelect = { option ->
                                    bannerTargetId = option.id
                                    bannerImageUrl = option.imageUrl
                                    if (bannerTitle.isBlank()) {
                                        bannerTitle = option.title
                                    }
                                },
                                onClearSelection = {
                                    bannerTargetId = ""
                                    bannerImageUrl = ""
                                }
                            )
                            GovernanceField(
                                value = bannerTitle,
                                onValueChange = { bannerTitle = it },
                                label = stringResource(R.string.gov_banner_title_label)
                            )
                            GovernanceField(
                                value = bannerSubtitle,
                                onValueChange = { bannerSubtitle = it },
                                label = stringResource(R.string.gov_banner_subtitle_optional_label)
                            )
                        }

                        if (isNewsBanner) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { bannerImagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                    enabled = !isUploadingImage,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = stringResource(
                                            if (bannerImageUrl.isBlank()) R.string.gov_pick_banner_image_btn
                                            else R.string.gov_replace_banner_image_btn
                                        ),
                                        fontSize = 12.sp,
                                        color = GrandSoniqAccent
                                    )
                                }
                                if (bannerImageUrl.isNotBlank()) {
                                    TextButton(
                                        onClick = { bannerImageUrl = "" },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text(stringResource(R.string.gov_banner_clear_image_btn), fontSize = 11.sp, color = GrandSoniqTextMuted)
                                    }
                                }
                            }
                        }

                        if (isUploadingImage) {
                            Text(stringResource(R.string.gov_uploading_media), fontSize = 11.sp, color = GrandSoniqAccent)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.gov_banner_active_toggle,
                                    stringResource(if (bannerIsActive) R.string.common_on else R.string.common_off)
                                ),
                                color = GrandSoniqTextPrimary,
                                fontSize = 13.sp
                            )
                            Switch(
                                checked = bannerIsActive,
                                onCheckedChange = { bannerIsActive = it },
                                colors = SwitchDefaults.colors(checkedThumbColor = GrandSoniqOnAccent, checkedTrackColor = GrandSoniqAccent)
                            )
                        }

                        if (bannerTitle.isNotBlank() && !canSaveBanner && !isUploadingImage) {
                            Text(
                                text = stringResource(
                                    if (isNewsBanner) R.string.gov_err_banner_detail_required
                                    else R.string.gov_err_banner_target_required
                                ),
                                fontSize = 11.sp,
                                color = GrandSoniqError
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            PrimaryActionButton(
                                text = stringResource(
                                    if (editingBannerId != null) R.string.gov_banner_update_btn
                                    else R.string.gov_banner_save_btn
                                ),
                                enabled = canSaveBanner,
                                onClick = {
                                    onSaveBanner(
                                        editingBannerId,
                                        bannerTitle,
                                        bannerSubtitle,
                                        bannerDetailContent,
                                        effectiveBannerImageUrl,
                                        bannerTargetType,
                                        bannerTargetId,
                                        bannerIsActive
                                    )
                                    resetBannerForm()
                                },
                                modifier = Modifier.weight(1f)
                            )
                            if (editingBannerId != null) {
                                OutlinedButton(
                                    onClick = resetBannerForm,
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text(stringResource(R.string.gov_artist_cancel_edit), fontSize = 12.sp, color = GrandSoniqTextMuted)
                                }
                            }
                        }

                        if (homeBanners.isNotEmpty()) {
                            HorizontalDivider(color = GrandSoniqDivider.copy(alpha = 0.6f))
                        } else {
                            Text(
                                text = stringResource(R.string.gov_banners_empty),
                                fontSize = 12.sp,
                                color = GrandSoniqTextMuted
                            )
                        }

                        pagedBanners.forEach { banner ->
                            val normType = banner.normalizedTargetType
                            val statusFromServer = bannerTargetStatuses[banner.id]
                            val localResolvedName = remember(banner, catalogOptions) {
                                when (normType) {
                                    HomeBanner.TARGET_ALBUM -> catalogOptions.albums.firstOrNull { it.id == banner.targetId }?.title
                                    HomeBanner.TARGET_ARTIST -> catalogOptions.artists.firstOrNull { it.id == banner.targetId }?.name
                                    HomeBanner.TARGET_SONG -> catalogOptions.songs.firstOrNull { it.id == banner.targetId }?.title
                                    HomeBanner.TARGET_PLAYLIST -> catalogOptions.playlists.firstOrNull { it.id == banner.targetId }?.name
                                    else -> null
                                }.orEmpty()
                            }
                            val targetName = statusFromServer?.displayName?.ifBlank { localResolvedName } ?: localResolvedName
                            val isTargetMissing = !banner.isNewsBanner &&
                                (banner.targetId.isBlank() || statusFromServer?.isAvailable == false)
                            val bannerTypeLabel = when (normType) {
                                HomeBanner.TARGET_NEWS -> stringResource(R.string.home_banner_badge_news)
                                HomeBanner.TARGET_ALBUM -> stringResource(R.string.home_banner_badge_album)
                                HomeBanner.TARGET_ARTIST -> stringResource(R.string.home_banner_badge_artist)
                                HomeBanner.TARGET_SONG -> songLabel
                                else -> stringResource(R.string.home_banner_badge_playlist)
                            }

                            GovernanceItemCard {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        val resolvedBannerImageUrl = if (banner.isNewsBanner) {
                                            banner.imageUrl
                                        } else {
                                            statusFromServer?.imageUrl?.ifBlank { banner.imageUrl } ?: banner.imageUrl
                                        }
                                        GrandSoniqArtwork(
                                            url = resolvedBannerImageUrl,
                                            modifier = Modifier.size(48.dp),
                                            shape = RoundedCornerShape(8.dp),
                                            fallbackIcon = GrandSoniqIcons.Album
                                        )
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = banner.title,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = GrandSoniqTextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (banner.subtitle.isNotBlank()) {
                                                Text(
                                                    text = banner.subtitle,
                                                    fontSize = 11.sp,
                                                    color = GrandSoniqTextMuted,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            val metaText = when {
                                                banner.isNewsBanner -> bannerTypeLabel
                                                isTargetMissing -> stringResource(R.string.gov_banner_item_broken_target, bannerTypeLabel)
                                                targetName.isNotBlank() -> "$bannerTypeLabel · $targetName"
                                                else -> bannerTypeLabel
                                            }
                                            Text(
                                                text = metaText,
                                                fontSize = 11.sp,
                                                color = if (isTargetMissing) GrandSoniqError else GrandSoniqTextMuted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        StatusBadge(
                                            label = stringResource(if (banner.isActive) R.string.common_on else R.string.common_off),
                                            isPositive = banner.isActive
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        TextButton(
                                            onClick = {
                                                editingBannerId = banner.id
                                                bannerTitle = banner.title
                                                bannerSubtitle = banner.subtitle
                                                bannerDetailContent = banner.detailContent
                                                bannerImageUrl = banner.imageUrl
                                                bannerTargetType = banner.normalizedTargetType
                                                bannerTargetId = banner.targetId
                                                bannerIsActive = banner.isActive
                                            },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                        ) {
                                            Text(stringResource(R.string.gov_edit_item), fontSize = 12.sp, color = GrandSoniqAccent)
                                        }
                                        TextButton(
                                            onClick = { pendingDeleteBanner = banner },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                        ) {
                                            Text(stringResource(R.string.gov_delete_item_btn), fontSize = 12.sp, color = GrandSoniqError)
                                        }
                                    }
                                }
                            }
                        }
                        GovernancePaginationBar(
                            currentPage = safeBannersPage,
                            totalPages = totalBannerPages,
                            totalItems = homeBanners.size,
                            onPageChange = { bannersPage = it }
                        )
                    }

                    pendingDeleteBanner?.let { toDelete ->
                        AlertDialog(
                            onDismissRequest = { pendingDeleteBanner = null },
                            containerColor = GrandSoniqPanel,
                            title = {
                                Text(
                                    text = stringResource(R.string.gov_banner_delete_confirm_title),
                                    color = GrandSoniqTextPrimary,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            text = {
                                Text(
                                    text = stringResource(R.string.gov_banner_delete_confirm_body, toDelete.title),
                                    color = GrandSoniqTextMuted,
                                    fontSize = 13.sp
                                )
                            },
                            confirmButton = {
                                TextButton(
                                    onClick = {
                                        pendingDeleteBanner = null
                                        if (editingBannerId == toDelete.id) {
                                            resetBannerForm()
                                        }
                                        onDeleteBanner(toDelete.id)
                                    }
                                ) {
                                    Text(stringResource(R.string.gov_delete_item_btn), color = GrandSoniqError, fontWeight = FontWeight.Bold)
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = { pendingDeleteBanner = null }) {
                                    Text(stringResource(R.string.common_cancel), color = GrandSoniqTextMuted)
                                }
                            }
                        )
                    }
                }
            }

            EditorSubSection.OPERATIONS -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GovernanceChip(
                        label = stringResource(R.string.gov_editor_mode_reports_count, reports.size),
                        selected = operationsTab == "reports",
                        onClick = { operationsTab = "reports" }
                    )
                    GovernanceChip(
                        label = stringResource(R.string.gov_sub_tiers),
                        selected = operationsTab == "tiers",
                        onClick = { operationsTab = "tiers" }
                    )
                }

                if (operationsTab == "tiers") {
                    TierPoliciesEditorCard(
                        tierConfig = tierConfig,
                        onUpdateTierPolicies = onUpdateTierPolicies
                    )
                } else {
                    val filteredReports = remember(reports, reportStatusFilter) {
                        when (reportStatusFilter) {
                            "open" -> reports.filter { it.status == ReportStatus.OPEN || it.status == ReportStatus.IN_REVIEW }
                            "resolved" -> reports.filter { it.status == ReportStatus.RESOLVED || it.status == ReportStatus.DISMISSED }
                            else -> reports
                        }
                    }
                    var reportsPage by remember { mutableIntStateOf(0) }
                    LaunchedEffect(reportStatusFilter) { reportsPage = 0 }
                    val totalReportPages = ((filteredReports.size + EDITOR_PAGE_SIZE - 1) / EDITOR_PAGE_SIZE).coerceAtLeast(1)
                    val safeReportsPage = reportsPage.coerceIn(0, totalReportPages - 1)
                    val pagedReports = remember(filteredReports, safeReportsPage) {
                        filteredReports.drop(safeReportsPage * EDITOR_PAGE_SIZE).take(EDITOR_PAGE_SIZE)
                    }

                    GovernanceSectionCard(title = stringResource(R.string.gov_reports_header, filteredReports.size)) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            val filters = listOf(
                                "all" to R.string.gov_song_filter_all,
                                "open" to R.string.gov_kpi_open_reports,
                                "resolved" to R.string.gov_resolve_btn
                            )
                            items(filters, key = { "rep_filter_${it.first}" }) { (key, labelRes) ->
                                GovernanceChip(
                                    label = stringResource(labelRes),
                                    selected = reportStatusFilter == key,
                                    onClick = { reportStatusFilter = key }
                                )
                            }
                        }
                        if (filteredReports.isEmpty()) {
                            Text(stringResource(R.string.gov_queue_empty), fontSize = 12.sp, color = GrandSoniqTextMuted)
                        }
                        pagedReports.forEach { rep ->
                            GovernanceItemCard {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "${rep.category}: ${rep.title.ifBlank { rep.targetType }}",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = GrandSoniqTextPrimary,
                                            modifier = Modifier.weight(1f)
                                        )
                                        StatusBadge(
                                            label = stringResource(rep.status.displayNameRes),
                                            isPositive = rep.status == ReportStatus.RESOLVED,
                                            isError = rep.status == ReportStatus.OPEN
                                        )
                                    }
                                    if (rep.content.isNotBlank()) {
                                        Text(rep.content, fontSize = 11.sp, color = GrandSoniqTextMuted)
                                    }
                                    val reportMeta = buildList {
                                        if (rep.targetType.isNotBlank()) add(rep.targetType)
                                        if (rep.createdAt > 0L) add(editorDateFormatter.format(Date(rep.createdAt)))
                                    }.joinToString(" · ")
                                    if (reportMeta.isNotBlank()) {
                                        Text(reportMeta, fontSize = 10.sp, color = GrandSoniqTextMuted)
                                    }
                                    if (rep.resolutionNote.isNotBlank()) {
                                        Text(
                                            text = stringResource(R.string.gov_editor_report_resolved_note, rep.resolutionNote),
                                            fontSize = 11.sp,
                                            color = GrandSoniqAccent
                                        )
                                    }
                                    if (rep.status != ReportStatus.RESOLVED) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                            OutlinedButton(
                                                onClick = { onResolveReport(rep, resolveDefaultNote) },
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Text(stringResource(R.string.gov_resolve_btn), color = GrandSoniqAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        GovernancePaginationBar(
                            currentPage = safeReportsPage,
                            totalPages = totalReportPages,
                            totalItems = filteredReports.size,
                            onPageChange = { reportsPage = it }
                        )
                    }
                }
            }
        }
    }

    pendingDeleteArtist?.let { targetArtist ->
        AlertDialog(
            onDismissRequest = { pendingDeleteArtist = null },
            containerColor = GrandSoniqPanel,
            title = {
                Text(stringResource(R.string.gov_artist_delete_confirm_title), color = GrandSoniqTextPrimary, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(stringResource(R.string.gov_artist_delete_confirm_body, targetArtist.name), color = GrandSoniqTextMuted, fontSize = 13.sp)
            },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteArtist(targetArtist.id, targetArtist.name)
                    if (editingArtistId == targetArtist.id) {
                        editingArtistId = null
                        artistName = ""
                        artistBio = ""
                        artistAvatar = ""
                        artistCover = ""
                        artistVerified = false
                    }
                    pendingDeleteArtist = null
                }) {
                    Text(stringResource(R.string.gov_remove_violation_btn), color = GrandSoniqError, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteArtist = null }) {
                    Text(stringResource(R.string.gov_artist_cancel_edit), color = GrandSoniqTextMuted)
                }
            }
        )
    }

    val songToRemove = pendingRemoveSong
    if (songToRemove != null) {
        val cleanReason = removeSongReason.trim()
        AlertDialog(
            onDismissRequest = { pendingRemoveSong = null },
            containerColor = GrandSoniqPanel,
            title = {
                Text(
                    text = stringResource(R.string.gov_remove_song_dialog_title, songToRemove.title),
                    color = GrandSoniqTextPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.gov_remove_song_dialog_desc),
                        color = GrandSoniqTextMuted,
                        fontSize = 12.sp
                    )
                    GovernanceField(
                        value = removeSongReason,
                        onValueChange = { removeSongReason = it },
                        label = stringResource(R.string.gov_remove_song_reason_label),
                        singleLine = false
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = cleanReason.isNotEmpty(),
                    onClick = {
                        onRemoveSong(songToRemove.id, songToRemove.title, cleanReason)
                        pendingRemoveSong = null
                        removeSongReason = ""
                    }
                ) {
                    Text(
                        text = stringResource(R.string.gov_remove_violation_btn),
                        color = if (cleanReason.isNotEmpty()) GrandSoniqError else GrandSoniqTextMuted,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
        dismissButton = {
            TextButton(onClick = { pendingRemoveSong = null }) {
                Text(stringResource(R.string.gov_confirm_cancel), color = GrandSoniqTextMuted)
            }
        }
        )
    }

    val albumToRemove = pendingRemoveAlbum
    if (albumToRemove != null) {
        val cleanReason = removeSongReason.trim()
        AlertDialog(
            onDismissRequest = { pendingRemoveAlbum = null },
            containerColor = GrandSoniqPanel,
            title = {
                Text(
                    text = stringResource(R.string.gov_remove_album_dialog_title, albumToRemove.title),
                    color = GrandSoniqTextPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.gov_remove_album_dialog_desc),
                        color = GrandSoniqTextMuted,
                        fontSize = 12.sp
                    )
                    GovernanceField(
                        value = removeSongReason,
                        onValueChange = { removeSongReason = it },
                        label = stringResource(R.string.gov_remove_song_reason_label),
                        singleLine = false
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = cleanReason.isNotEmpty(),
                    onClick = {
                        onRemoveAlbum(albumToRemove.id, albumToRemove.title, cleanReason)
                        pendingRemoveAlbum = null
                        removeSongReason = ""
                    }
                ) {
                    Text(
                        text = stringResource(R.string.gov_remove_violation_btn),
                        color = if (cleanReason.isNotEmpty()) GrandSoniqError else GrandSoniqTextMuted,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRemoveAlbum = null }) {
                    Text(stringResource(R.string.gov_confirm_cancel), color = GrandSoniqTextMuted)
                }
            }
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF111514, name = "Editor Governance")
@Composable
private fun EditorGovernanceSectionPreview() {
    val previewUser = User(
        uid = "editor_001",
        email = "editor@grandsoniq.com",
        adminRoles = listOf(AdminRole.EDITOR),
        accountStatus = "active"
    )
    GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
        Column(modifier = Modifier.background(GrandSoniqBackground).padding(16.dp)) {
            EditorGovernanceSection(
                user = previewUser,
                tierConfig = TierQuotaConfig(freeDailySkipLimit = 6),
                queue = listOf(
                    CatalogSubmission(
                        id = "s_q1",
                        type = "song",
                        title = "Bản Nháp Mới",
                        artistName = "Sơn Tùng M-TP",
                        publisherName = "M-TP Entertainment",
                        genreId = "vpop",
                        durationMs = 218_000L,
                        audioUrl = "https://cdn.example/song_320.mp3",
                        audioUrls = AudioUrls(
                            normal = "https://cdn.example/song_128.mp3",
                            high = "https://cdn.example/song_320.mp3",
                            lossless = "https://cdn.example/song_flac.flac"
                        ),
                        lyrics = "[00:10.00] Giai điệu mới vang lên...",
                        moderationStatus = ModerationStatus.PENDING
                    ),
                    CatalogSubmission(
                        id = "a_q1",
                        type = "album",
                        title = "Sky Tour Live",
                        artistName = "Sơn Tùng M-TP",
                        albumTracks = listOf(
                            SubmissionTrackPreview(
                                id = "t1",
                                title = "Chạy Ngay Đi",
                                artistName = "Sơn Tùng M-TP",
                                audioUrl = "https://cdn.example/t1.mp3",
                                durationMs = 248_000L
                            )
                        ),
                        moderationStatus = ModerationStatus.PENDING
                    )
                ),
                artists = previewCatalogSample.artists,
                editorialPlaylists = previewCatalogSample.playlists,
                homeBanners = emptyList(),
                reports = emptyList(),
                catalogOptions = previewCatalogSample,
                onUploadImage = { _, _ -> Result.success("") },
                onReview = { _, _, _ -> },
                onSaveArtist = { _, _, _, _, _, _ -> },
                onDeleteArtist = { _, _ -> },
                onUpdateSongArtists = { _, _, _, _ -> },
                onSaveEditorialPlaylist = { _, _, _, _, _ -> },
                onDeleteEditorialPlaylist = {},
                onSaveBanner = { _, _, _, _, _, _, _, _ -> },
                onDeleteBanner = {},
                onUpdateTierPolicies = {},
                onResolveReport = { _, _ -> }
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF111514, name = "Editor Governance - Artists")
@Composable
private fun EditorGovernanceArtistsPreview() {
    EditorSubSectionPreviewShell(EditorSubSection.ARTISTS)
}

@Preview(showBackground = true, backgroundColor = 0xFF111514, name = "Editor Governance - Playlists")
@Composable
private fun EditorGovernancePlaylistsPreview() {
    EditorSubSectionPreviewShell(EditorSubSection.CURATION, initialInnerMode = "playlists")
}

@Preview(showBackground = true, backgroundColor = 0xFF111514, name = "Editor Governance - Banners")
@Composable
private fun EditorGovernanceBannersPreview() {
    EditorSubSectionPreviewShell(EditorSubSection.CURATION, initialInnerMode = "banners")
}

@Composable
private fun EditorSubSectionPreviewShell(
    initialSubSection: EditorSubSection,
    initialInnerMode: String = ""
) {
    val previewUser = User(
        uid = "editor_001",
        email = "editor@grandsoniq.com",
        adminRoles = listOf(AdminRole.EDITOR),
        accountStatus = "active"
    )
    GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
        Column(modifier = Modifier.background(GrandSoniqBackground).padding(16.dp)) {
            EditorGovernanceSection(
                user = previewUser,
                tierConfig = TierQuotaConfig(freeDailySkipLimit = 6),
                queue = emptyList(),
                artists = previewCatalogSample.artists,
                editorialPlaylists = previewCatalogSample.playlists,
                homeBanners = listOf(
                    HomeBanner(
                        id = "b1",
                        title = "V-Pop Cuối Tuần",
                        subtitle = "Tổng hợp những ca khúc thịnh hành",
                        targetType = HomeBanner.TARGET_PLAYLIST,
                        targetId = "pl1",
                        isActive = true
                    ),
                    HomeBanner(
                        id = "b2",
                        title = "Lịch Phát Hành Tháng Mới",
                        subtitle = "Cập nhật loạt sản phẩm âm nhạc độc quyền sắp ra mắt",
                        detailContent = "Trong tháng này, GrandSoniq hợp tác cùng nhiều nghệ sĩ trẻ phát hành các bản thu Lossless độc quyền hàng tuần.",
                        targetType = HomeBanner.TARGET_NEWS,
                        isActive = true
                    )
                ),
                reports = emptyList(),
                catalogOptions = previewCatalogSample,
                onUploadImage = { _, _ -> Result.success("") },
                onReview = { _, _, _ -> },
                onSaveArtist = { _, _, _, _, _, _ -> },
                onDeleteArtist = { _, _ -> },
                onUpdateSongArtists = { _, _, _, _ -> },
                onSaveEditorialPlaylist = { _, _, _, _, _ -> },
                onDeleteEditorialPlaylist = {},
                onSaveBanner = { _, _, _, _, _, _, _, _ -> },
                onDeleteBanner = {},
                onUpdateTierPolicies = {},
                onResolveReport = { _, _ -> },
                initialSubSection = initialSubSection,
                initialInnerMode = initialInnerMode
            )
        }
    }
}
