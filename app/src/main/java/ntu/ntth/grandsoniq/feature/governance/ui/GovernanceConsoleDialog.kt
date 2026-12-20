package ntu.ntth.grandsoniq.feature.governance.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.auth.AdminRole
import ntu.ntth.grandsoniq.core.auth.AppPermission
import ntu.ntth.grandsoniq.core.auth.PermissionCheckResult
import ntu.ntth.grandsoniq.core.auth.PermissionChecker
import ntu.ntth.grandsoniq.core.auth.TierQuotaConfig
import ntu.ntth.grandsoniq.core.model.Album
import ntu.ntth.grandsoniq.core.model.Artist
import ntu.ntth.grandsoniq.core.model.ArtistAnalyticsSummary
import ntu.ntth.grandsoniq.core.model.AuditLogEntry
import ntu.ntth.grandsoniq.core.model.CatalogSubmission
import ntu.ntth.grandsoniq.core.model.FeedbackReport
import ntu.ntth.grandsoniq.core.model.HomeBanner
import ntu.ntth.grandsoniq.core.model.ModerationStatus
import ntu.ntth.grandsoniq.core.model.PaymentOrderRecord
import ntu.ntth.grandsoniq.core.model.Playlist
import ntu.ntth.grandsoniq.core.model.Publisher
import ntu.ntth.grandsoniq.core.model.PublisherAnalyticsSummary
import ntu.ntth.grandsoniq.core.model.PublisherStatus
import ntu.ntth.grandsoniq.core.model.ReportStatus
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.model.Subscription
import ntu.ntth.grandsoniq.core.model.User
import ntu.ntth.grandsoniq.core.network.UploadedAudioMedia
import ntu.ntth.grandsoniq.core.ui.FeedbackType
import ntu.ntth.grandsoniq.core.ui.GrandSoniqArtwork
import ntu.ntth.grandsoniq.core.ui.GrandSoniqSnackbarHost
import ntu.ntth.grandsoniq.core.ui.icons.GrandSoniqIcons
import ntu.ntth.grandsoniq.core.ui.showFeedback
import ntu.ntth.grandsoniq.feature.auth.ui.resolvePermissionDeniedMessage
import ntu.ntth.grandsoniq.feature.governance.data.AdminGovernanceService
import ntu.ntth.grandsoniq.feature.governance.data.ArtistSearchMatcher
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class GovernanceTab(@param:StringRes val labelRes: Int) {
    ARTIST(R.string.gov_tab_artist),
    PUBLISHER(R.string.gov_tab_publisher),
    EDITOR(R.string.gov_tab_editor),
    ADMIN(R.string.gov_tab_admin)
}

private enum class EditorSubSection(@param:StringRes val labelRes: Int) {
    QUEUE(R.string.gov_editor_sub_queue),
    SONG_ARTISTS(R.string.gov_editor_sub_song_artists),
    ARTISTS(R.string.gov_editor_sub_artists),
    EDITORIAL_PLAYLISTS(R.string.gov_editor_sub_playlists),
    BANNERS(R.string.gov_editor_sub_banners),
    TIER_POLICIES(R.string.gov_sub_tiers),
    REPORTS(R.string.gov_editor_sub_reports)
}

private enum class AdminSubSection(@param:StringRes val labelRes: Int) {
    USERS(R.string.gov_sub_users),
    PUBLISHERS(R.string.gov_sub_publishers),
    TIER_POLICIES(R.string.gov_sub_tiers),
    ORDERS_FEEDBACK(R.string.gov_sub_orders),
    AUDIT_LOGS(R.string.gov_sub_audit_logs)
}

/**
 * Màn hình Quản trị & Sáng tạo theo template chuẩn của GrandSoniq cho Artist, Editor, Admin và Publisher.
 * Toàn bộ tạo mới dùng auto-ID từ Firestore; người dùng chỉ chọn theo tên và tải tệp trực tiếp.
 */
@Composable
fun GovernanceScreen(
    user: User?,
    tierConfig: TierQuotaConfig,
    governanceService: AdminGovernanceService,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenArtistProfile: (String) -> Unit = {}
) {
    val resources by rememberUpdatedState(LocalResources.current)
    val summary = remember(user) { PermissionChecker.summarize(user) }
    val availableTabs = remember(summary) {
        if (AdminRole.ADMIN in summary.adminRoles) {
            // Admin chỉ quản lý tài khoản User / Publisher / Editor & chính sách hệ thống,
            // không hiển thị tab công việc tác nghiệp của Artist / Publisher / Editor.
            listOf(GovernanceTab.ADMIN)
        } else {
            buildList {
                if (PermissionChecker.check(user, AppPermission.VIEW_OWN_ARTIST_ANALYTICS).isAllowed) {
                    add(GovernanceTab.ARTIST)
                }
                if (AdminRole.PUBLISHER in summary.adminRoles) {
                    add(GovernanceTab.PUBLISHER)
                }
                if (PermissionChecker.check(user, AppPermission.REVIEW_SUBMISSIONS).isAllowed) {
                    add(GovernanceTab.EDITOR)
                }
            }.ifEmpty { listOf(GovernanceTab.ARTIST) }
        }
    }

    val initialTab = remember(summary, availableTabs) {
        when {
            GovernanceTab.ADMIN in availableTabs && AdminRole.ADMIN in summary.adminRoles -> GovernanceTab.ADMIN
            GovernanceTab.EDITOR in availableTabs && AdminRole.EDITOR in summary.adminRoles -> GovernanceTab.EDITOR
            GovernanceTab.ARTIST in availableTabs && AdminRole.ARTIST in summary.adminRoles -> GovernanceTab.ARTIST
            else -> availableTabs.first()
        }
    }
    var selectedTab by remember(user?.uid, initialTab) { mutableStateOf(initialTab) }
    var isBusy by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(statusMessage) {
        val current = statusMessage ?: return@LaunchedEffect
        snackbarHostState.showFeedback(
            message = current.second,
            type = if (current.first) FeedbackType.SUCCESS else FeedbackType.ERROR
        )
        statusMessage = null
    }

    var catalogOptions by remember { mutableStateOf(GovernanceCatalogOptions()) }
    var artistSummaries by remember { mutableStateOf<List<ArtistAnalyticsSummary>>(emptyList()) }
    var artistSubmissions by remember { mutableStateOf<List<CatalogSubmission>>(emptyList()) }
    var publisherSummaries by remember { mutableStateOf<List<PublisherAnalyticsSummary>>(emptyList()) }
    var publisherSubmissions by remember { mutableStateOf<List<CatalogSubmission>>(emptyList()) }
    var moderationQueue by remember { mutableStateOf<List<CatalogSubmission>>(emptyList()) }
    var managedArtists by remember { mutableStateOf<List<Artist>>(emptyList()) }
    var editorialPlaylists by remember { mutableStateOf<List<Playlist>>(emptyList()) }
    var homeBanners by remember { mutableStateOf<List<HomeBanner>>(emptyList()) }
    var feedbackReports by remember { mutableStateOf<List<FeedbackReport>>(emptyList()) }
    var managedUsers by remember { mutableStateOf<List<User>>(emptyList()) }
    var allPublishers by remember { mutableStateOf<List<Publisher>>(emptyList()) }
    var subscriptions by remember { mutableStateOf<List<Subscription>>(emptyList()) }
    var paymentOrders by remember { mutableStateOf<List<PaymentOrderRecord>>(emptyList()) }
    var auditLogs by remember { mutableStateOf<List<AuditLogEntry>>(emptyList()) }
    var refreshNonce by remember { mutableIntStateOf(0) }

    LaunchedEffect(selectedTab, user?.uid, refreshNonce) {
        isBusy = true
        governanceService.loadGovernanceCatalogOptions()
            .onSuccess { catalogOptions = it }

        when (selectedTab) {
            GovernanceTab.ARTIST -> {
                if (PermissionChecker.check(user, AppPermission.VIEW_OWN_ARTIST_ANALYTICS).isAllowed) {
                    governanceService.loadMyArtistOverview()
                        .onSuccess { (sums, subs) ->
                            artistSummaries = sums
                            artistSubmissions = subs
                        }
                        .onFailure {
                            statusMessage = false to (it.localizedMessage ?: resources.getString(R.string.gov_load_artist_failed))
                        }
                } else {
                    artistSummaries = emptyList()
                    artistSubmissions = emptyList()
                }
            }

            GovernanceTab.PUBLISHER -> {
                if (PermissionChecker.check(user, AppPermission.VIEW_OWN_PUBLISHER_ANALYTICS).isAllowed) {
                    governanceService.loadMyPublisherOverview()
                        .onSuccess { (sums, subs) ->
                            publisherSummaries = sums
                            publisherSubmissions = subs
                        }
                        .onFailure {
                            statusMessage = false to (it.localizedMessage ?: resources.getString(R.string.gov_load_publisher_failed))
                        }
                } else {
                    publisherSummaries = emptyList()
                    publisherSubmissions = emptyList()
                }
            }

            GovernanceTab.EDITOR -> {
                if (PermissionChecker.check(user, AppPermission.REVIEW_SUBMISSIONS).isAllowed) {
                    governanceService.loadModerationQueue().onSuccess { moderationQueue = it }
                    governanceService.loadArtists().onSuccess { managedArtists = it }
                    governanceService.loadEditorialPlaylists().onSuccess { editorialPlaylists = it }
                    governanceService.loadHomeBanners().onSuccess { homeBanners = it }
                    governanceService.loadFeedbackReports().onSuccess { feedbackReports = it }
                } else {
                    moderationQueue = emptyList()
                }
            }

            GovernanceTab.ADMIN -> {
                if (PermissionChecker.check(user, AppPermission.MANAGE_USERS_AND_ROLES).isAllowed) {
                    governanceService.loadManagedUsers().onSuccess { managedUsers = it }
                    governanceService.loadAllPublishers().onSuccess { allPublishers = it }
                    governanceService.loadArtists().onSuccess { managedArtists = it }
                    governanceService.loadFeedbackReports().onSuccess { feedbackReports = it }
                    governanceService.loadAuditLogs().onSuccess { auditLogs = it }
                    governanceService.loadSubscriptionsAndOrders().onSuccess { (subs, orders) ->
                        subscriptions = subs
                        paymentOrders = orders
                    }
                } else {
                    managedUsers = emptyList()
                }
            }
        }
        isBusy = false
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(GrandSoniqBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
        // Top App Bar theo template SettingsScreen / WidgetManagerScreen
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = GrandSoniqIcons.Back,
                    contentDescription = stringResource(R.string.common_back),
                    tint = GrandSoniqTextPrimary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.gov_title),
                    color = GrandSoniqTextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(R.string.gov_screen_subtitle),
                    color = GrandSoniqTextMuted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = {
                statusMessage = null
                refreshNonce++
            }) {
                Icon(
                    imageVector = GrandSoniqIcons.Refresh,
                    contentDescription = stringResource(R.string.gov_refresh),
                    tint = GrandSoniqAccent
                )
            }
        }

        if (isBusy) {
            LinearProgressIndicator(
                color = GrandSoniqAccent,
                trackColor = GrandSoniqElevated,
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            HorizontalDivider(color = GrandSoniqDivider)
        }

        // Role Tabs dạng pill chips
        if (availableTabs.size > 1) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(availableTabs) { tab ->
                    val active = selectedTab == tab
                    GovernanceChip(
                        label = stringResource(tab.labelRes),
                        selected = active,
                        onClick = {
                            statusMessage = null
                            selectedTab = tab
                        }
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                summary.adminRoles.forEach { role ->
                    StatusBadge(label = stringResource(role.displayNameRes), isPositive = true)
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                when (selectedTab) {
                    GovernanceTab.ARTIST -> ArtistGovernanceSection(
                        user = user,
                        summaries = artistSummaries,
                        submissions = artistSubmissions,
                        catalogOptions = catalogOptions,
                        onUploadImage = { uri, folder ->
                            governanceService.uploadImageMedia(uri, folder)
                                .onFailure { statusMessage = false to (it.localizedMessage ?: resources.getString(R.string.gov_update_failed)) }
                        },
                        onUploadAudio = { uri ->
                            governanceService.uploadAudioMedia(uri)
                                .onFailure { statusMessage = false to (it.localizedMessage ?: resources.getString(R.string.gov_submit_song_failed)) }
                        },
                        onUpdateProfile = { artistId, bio, avatarUrl, coverUrl ->
                            scope.launch {
                                isBusy = true
                                governanceService.updateOwnArtistProfile(artistId, bio, avatarUrl, coverUrl)
                                    .onSuccess {
                                        statusMessage = true to resources.getString(R.string.gov_artist_profile_updated)
                                        refreshNonce++
                                    }
                                    .onFailure { statusMessage = false to (it.localizedMessage ?: resources.getString(R.string.gov_update_failed)) }
                                isBusy = false
                            }
                        },
                        onSubmitSong = { artistId, title, genreId, audioUrl, coverUrl, lyrics, albumId, durationMs, featuredArtistIds ->
                            scope.launch {
                                isBusy = true
                                governanceService.submitArtistSong(
                                    artistId = artistId,
                                    title = title,
                                    genreId = genreId,
                                    audioUrl = audioUrl,
                                    coverUrl = coverUrl,
                                    lyrics = lyrics,
                                    albumId = albumId,
                                    durationMs = durationMs,
                                    participatingArtistIds = featuredArtistIds
                                )
                                    .onSuccess {
                                        statusMessage = true to resources.getString(R.string.gov_song_submitted, title)
                                        refreshNonce++
                                    }
                                    .onFailure { statusMessage = false to (it.localizedMessage ?: resources.getString(R.string.gov_submit_song_failed)) }
                                isBusy = false
                            }
                        },
                        onUpdateSong = { songId, title, genreId, audioUrl, coverUrl, lyrics, durationMs, featuredArtistIds ->
                            scope.launch {
                                isBusy = true
                                governanceService.updateArtistSong(
                                    songId = songId,
                                    title = title,
                                    genreId = genreId,
                                    audioUrl = audioUrl,
                                    coverUrl = coverUrl,
                                    lyrics = lyrics,
                                    durationMs = durationMs,
                                    participatingArtistIds = featuredArtistIds
                                )
                                    .onSuccess {
                                        statusMessage = true to resources.getString(R.string.gov_artist_song_updated, title)
                                        refreshNonce++
                                    }
                                    .onFailure { statusMessage = false to (it.localizedMessage ?: resources.getString(R.string.gov_update_failed)) }
                                isBusy = false
                            }
                        },
                        onSubmitAlbum = { artistId, title, coverUrl, songIds ->
                            scope.launch {
                                isBusy = true
                                governanceService.submitArtistAlbum(artistId, title, coverUrl, songIds)
                                    .onSuccess {
                                        statusMessage = true to resources.getString(R.string.gov_album_submitted, title)
                                        refreshNonce++
                                    }
                                    .onFailure { statusMessage = false to (it.localizedMessage ?: resources.getString(R.string.gov_submit_album_failed)) }
                                isBusy = false
                            }
                        }
                    )

                    GovernanceTab.PUBLISHER -> PublisherGovernanceSection(
                        user = user,
                        summaries = publisherSummaries,
                        submissions = publisherSubmissions,
                        catalogOptions = catalogOptions,
                        onUploadImage = { uri, folder ->
                            governanceService.uploadImageMedia(uri, folder)
                                .onFailure { statusMessage = false to (it.localizedMessage ?: resources.getString(R.string.gov_update_failed)) }
                        },
                        onUploadAudio = { uri ->
                            governanceService.uploadAudioMedia(uri)
                                .onFailure { statusMessage = false to (it.localizedMessage ?: resources.getString(R.string.gov_submit_song_failed)) }
                        },
                        onSubmitSong = { pubId, artistId, title, genreId, audioUrl, coverUrl, durationMs, participatingArtistIds ->
                            scope.launch {
                                isBusy = true
                                governanceService.submitSongForReview(
                                    publisherId = pubId,
                                    artistId = artistId,
                                    title = title,
                                    genreId = genreId,
                                    audioUrl = audioUrl,
                                    coverUrl = coverUrl,
                                    durationMs = durationMs,
                                    participatingArtistIds = participatingArtistIds
                                )
                                    .onSuccess {
                                        statusMessage = true to resources.getString(R.string.gov_song_submitted, title)
                                        refreshNonce++
                                    }
                                    .onFailure { statusMessage = false to (it.localizedMessage ?: resources.getString(R.string.gov_submit_song_failed)) }
                                isBusy = false
                            }
                        },
                        onSubmitAlbum = { pubId, artistId, title, coverUrl, songIds ->
                            scope.launch {
                                isBusy = true
                                governanceService.submitAlbumForReview(pubId, artistId, title, coverUrl, songIds)
                                    .onSuccess {
                                        statusMessage = true to resources.getString(R.string.gov_album_submitted, title)
                                        refreshNonce++
                                    }
                                    .onFailure { statusMessage = false to (it.localizedMessage ?: resources.getString(R.string.gov_submit_album_failed)) }
                                isBusy = false
                            }
                        },
                        onUpdatePublisherName = { pubId, newName ->
                            scope.launch {
                                isBusy = true
                                governanceService.updatePublisherProfile(pubId, newName)
                                    .onSuccess {
                                        statusMessage = true to resources.getString(R.string.gov_pub_updated)
                                        refreshNonce++
                                    }
                                    .onFailure { statusMessage = false to (it.localizedMessage ?: resources.getString(R.string.gov_update_failed)) }
                                isBusy = false
                            }
                        },
                        onEnsurePublisherArtist = { pubId, customName, fallbackCover ->
                            governanceService.ensurePublisherArtistProfile(
                                publisherId = pubId,
                                customArtistName = customName,
                                fallbackCoverUrl = fallbackCover
                            ).onSuccess { created ->
                                statusMessage = true to resources.getString(R.string.gov_pub_artist_created_msg, created.name)
                                refreshNonce++
                            }.onFailure {
                                statusMessage = false to (it.localizedMessage ?: resources.getString(R.string.gov_update_failed))
                            }
                        },
                        onOpenArtistProfile = onOpenArtistProfile
                    )

                    GovernanceTab.EDITOR -> EditorGovernanceSection(
                        user = user,
                        tierConfig = tierConfig,
                        queue = moderationQueue,
                        artists = managedArtists,
                        editorialPlaylists = editorialPlaylists,
                        homeBanners = homeBanners,
                        reports = feedbackReports,
                        catalogOptions = catalogOptions,
                        onUploadImage = { uri, folder ->
                            governanceService.uploadImageMedia(uri, folder)
                                .onFailure { statusMessage = false to (it.localizedMessage ?: resources.getString(R.string.gov_save_failed)) }
                        },
                        onReview = { sub, status, note ->
                            scope.launch {
                                isBusy = true
                                governanceService.reviewSubmission(sub.type, sub.id, status, note)
                                    .onSuccess {
                                        statusMessage = true to resources.getString(
                                            R.string.gov_review_updated,
                                            sub.title,
                                            resources.getString(status.displayNameRes)
                                        )
                                        refreshNonce++
                                    }
                                    .onFailure { statusMessage = false to (it.localizedMessage ?: resources.getString(R.string.gov_review_failed)) }
                                isBusy = false
                            }
                        },
                        onSaveArtist = { id, name, bio, avatarUrl, coverUrl, verified ->
                            scope.launch {
                                isBusy = true
                                governanceService.upsertArtist(id, name, bio, avatarUrl, coverUrl, verified)
                                    .onSuccess {
                                        statusMessage = true to resources.getString(R.string.gov_artist_saved, name)
                                        refreshNonce++
                                    }
                                    .onFailure { statusMessage = false to (it.localizedMessage ?: resources.getString(R.string.gov_save_failed)) }
                                isBusy = false
                            }
                        },
                        onDeleteArtist = { id, name ->
                            scope.launch {
                                isBusy = true
                                governanceService.deleteArtist(id)
                                    .onSuccess {
                                        statusMessage = true to resources.getString(R.string.gov_artist_deleted, name)
                                        refreshNonce++
                                    }
                                    .onFailure { statusMessage = false to (it.localizedMessage ?: resources.getString(R.string.gov_update_failed)) }
                                isBusy = false
                            }
                        },
                        onUpdateSongArtists = { songId, songTitle, artistIds ->
                            scope.launch {
                                isBusy = true
                                governanceService.updateSongParticipatingArtists(songId, artistIds)
                                    .onSuccess {
                                        statusMessage = true to resources.getString(R.string.gov_song_artists_saved, songTitle)
                                        refreshNonce++
                                    }
                                    .onFailure { statusMessage = false to (it.localizedMessage ?: resources.getString(R.string.gov_update_failed)) }
                                isBusy = false
                            }
                        },
                        onSaveEditorialPlaylist = { id, name, desc, coverUrl, songIds ->
                            scope.launch {
                                isBusy = true
                                governanceService.upsertEditorialPlaylist(id, name, desc, coverUrl, true, songIds)
                                    .onSuccess {
                                        statusMessage = true to resources.getString(R.string.gov_editorial_saved, name)
                                        refreshNonce++
                                    }
                                    .onFailure { statusMessage = false to (it.localizedMessage ?: resources.getString(R.string.gov_save_failed)) }
                                isBusy = false
                            }
                        },
                        onDeleteEditorialPlaylist = { id ->
                            scope.launch {
                                isBusy = true
                                governanceService.deleteEditorialPlaylist(id)
                                    .onSuccess {
                                        statusMessage = true to resources.getString(R.string.gov_editorial_deleted)
                                        refreshNonce++
                                    }
                                    .onFailure { statusMessage = false to (it.localizedMessage ?: resources.getString(R.string.gov_update_failed)) }
                                isBusy = false
                            }
                        },
                        onSaveBanner = { id, title, subtitle, imageUrl, targetType, targetId, isActive ->
                            scope.launch {
                                isBusy = true
                                governanceService.upsertHomeBanner(id, title, subtitle, imageUrl, targetType, targetId, 10, isActive)
                                    .onSuccess {
                                        statusMessage = true to resources.getString(R.string.gov_banner_saved, title)
                                        refreshNonce++
                                    }
                                    .onFailure { statusMessage = false to (it.localizedMessage ?: resources.getString(R.string.gov_save_failed)) }
                                isBusy = false
                            }
                        },
                        onDeleteBanner = { id ->
                            scope.launch {
                                isBusy = true
                                governanceService.deleteHomeBanner(id)
                                    .onSuccess {
                                        statusMessage = true to resources.getString(R.string.gov_banner_deleted)
                                        refreshNonce++
                                    }
                                    .onFailure { statusMessage = false to (it.localizedMessage ?: resources.getString(R.string.gov_update_failed)) }
                                isBusy = false
                            }
                        },
                        onUpdateTierPolicies = { updated ->
                            scope.launch {
                                isBusy = true
                                governanceService.updateTierPolicies(updated)
                                    .onSuccess {
                                        statusMessage = true to resources.getString(R.string.gov_tiers_updated)
                                        refreshNonce++
                                    }
                                    .onFailure { statusMessage = false to (it.localizedMessage ?: resources.getString(R.string.gov_tiers_failed)) }
                                isBusy = false
                            }
                        },
                        onResolveReport = { rep, note ->
                            scope.launch {
                                isBusy = true
                                governanceService.handleFeedbackReport(rep.id, ReportStatus.RESOLVED, note)
                                    .onSuccess {
                                        statusMessage = true to resources.getString(
                                            R.string.gov_report_resolved,
                                            rep.title.ifBlank { rep.targetType }
                                        )
                                        refreshNonce++
                                    }
                                    .onFailure { statusMessage = false to (it.localizedMessage ?: resources.getString(R.string.gov_report_failed)) }
                                isBusy = false
                            }
                        }
                    )

                    GovernanceTab.ADMIN -> AdminGovernanceSection(
                        user = user,
                        tierConfig = tierConfig,
                        managedUsers = managedUsers,
                        publishers = allPublishers,
                        reports = feedbackReports,
                        subscriptions = subscriptions,
                        paymentOrders = paymentOrders,
                        auditLogs = auditLogs,
                        onUploadImage = { uri, folder ->
                            governanceService.uploadImageMedia(uri, folder)
                                .onFailure { statusMessage = false to (it.localizedMessage ?: resources.getString(R.string.gov_save_failed)) }
                        },
                        onToggleLock = { target ->
                            scope.launch {
                                isBusy = true
                                val lockNext = target.accountStatus != "locked"
                                governanceService.setAccountLocked(
                                    target.uid,
                                    locked = lockNext,
                                    reason = if (lockNext) resources.getString(R.string.gov_lock_reason_default) else ""
                                ).onSuccess {
                                    val accountLabel = target.email.ifBlank { target.displayName.ifBlank { target.uid } }
                                    statusMessage = true to if (lockNext) {
                                        resources.getString(R.string.gov_account_locked_msg, accountLabel)
                                    } else {
                                        resources.getString(R.string.gov_account_unlocked_msg, accountLabel)
                                    }
                                    refreshNonce++
                                }.onFailure {
                                    statusMessage = false to (it.localizedMessage ?: resources.getString(R.string.gov_status_update_failed))
                                }
                                isBusy = false
                            }
                        },
                        onToggleRole = { target, role ->
                            scope.launch {
                                isBusy = true
                                val currentRoles = target.adminRoles.toMutableSet()
                                if (role in currentRoles) currentRoles.remove(role) else currentRoles.add(role)
                                governanceService.updateUserRoles(target.uid, currentRoles)
                                    .onSuccess {
                                        statusMessage = true to resources.getString(
                                            R.string.gov_roles_updated,
                                            target.email.ifBlank { target.displayName }
                                        )
                                        refreshNonce++
                                    }
                                    .onFailure { statusMessage = false to (it.localizedMessage ?: resources.getString(R.string.gov_roles_failed)) }
                                isBusy = false
                            }
                        },
                        onTogglePublisherStatus = { pub ->
                            scope.launch {
                                isBusy = true
                                val nextStatus = if (pub.isActive) PublisherStatus.SUSPENDED else PublisherStatus.ACTIVE
                                governanceService.setPublisherStatus(pub.id, nextStatus, pub.isVerified)
                                    .onSuccess {
                                        statusMessage = true to resources.getString(
                                            R.string.gov_pub_status_updated,
                                            pub.name,
                                            resources.getString(nextStatus.displayNameRes)
                                        )
                                        refreshNonce++
                                    }
                                    .onFailure { statusMessage = false to (it.localizedMessage ?: resources.getString(R.string.gov_pub_status_failed)) }
                                isBusy = false
                            }
                        },
                        onCreatePublisher = { name, repUid, logoUrl ->
                            scope.launch {
                                isBusy = true
                                governanceService.upsertPublisher(null, name, repUid, logoUrl, isVerified = false, status = PublisherStatus.ACTIVE)
                                    .onSuccess { id ->
                                        statusMessage = true to resources.getString(R.string.gov_pub_created, name, id)
                                        refreshNonce++
                                    }
                                    .onFailure { statusMessage = false to (it.localizedMessage ?: resources.getString(R.string.gov_pub_create_failed)) }
                                isBusy = false
                            }
                        },
                        onUpdateTierPolicies = { updated ->
                            scope.launch {
                                isBusy = true
                                governanceService.updateTierPolicies(updated)
                                    .onSuccess {
                                        statusMessage = true to resources.getString(R.string.gov_tiers_updated)
                                        refreshNonce++
                                    }
                                    .onFailure { statusMessage = false to (it.localizedMessage ?: resources.getString(R.string.gov_tiers_failed)) }
                                isBusy = false
                            }
                        },
                        onResolveReport = { rep ->
                            scope.launch {
                                isBusy = true
                                governanceService.handleFeedbackReport(
                                    rep.id,
                                    ReportStatus.RESOLVED,
                                    resources.getString(R.string.gov_resolve_default_note)
                                )
                                    .onSuccess {
                                        statusMessage = true to resources.getString(
                                            R.string.gov_report_resolved,
                                            rep.title.ifBlank { rep.targetType }
                                        )
                                        refreshNonce++
                                    }
                                    .onFailure { statusMessage = false to (it.localizedMessage ?: resources.getString(R.string.gov_report_failed)) }
                                isBusy = false
                            }
                        }
                    )
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
        }
        GrandSoniqSnackbarHost(
            hostState = snackbarHostState,
            showIcon = true,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        )
    }
}

/**
 * Wrapper dialog tương thích ngược khi cần mở dưới dạng modal.
 */
@Composable
fun GovernanceConsoleDialog(
    user: User?,
    tierConfig: TierQuotaConfig,
    governanceService: AdminGovernanceService,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GrandSoniqPanel,
        titleContentColor = GrandSoniqTextPrimary,
        textContentColor = GrandSoniqTextPrimary,
        text = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 560.dp)
            ) {
                GovernanceScreen(
                    user = user,
                    tierConfig = tierConfig,
                    governanceService = governanceService,
                    onBack = onDismiss
                )
            }
        },
        confirmButton = {}
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ArtistGovernanceSection(
    user: User?,
    summaries: List<ArtistAnalyticsSummary>,
    submissions: List<CatalogSubmission>,
    catalogOptions: GovernanceCatalogOptions,
    onUploadImage: suspend (Uri, String) -> Result<String>,
    onUploadAudio: suspend (Uri) -> Result<UploadedAudioMedia>,
    onUpdateProfile: (artistId: String, bio: String, avatarUrl: String, coverUrl: String) -> Unit,
    onSubmitSong: (artistId: String, title: String, genreId: String, audioUrl: String, coverUrl: String, lyrics: String, albumId: String, durationMs: Long, participatingArtistIds: List<String>) -> Unit,
    onUpdateSong: (songId: String, title: String, genreId: String, audioUrl: String, coverUrl: String, lyrics: String, durationMs: Long?, participatingArtistIds: List<String>) -> Unit,
    onSubmitAlbum: (artistId: String, title: String, coverUrl: String, songIds: List<String>) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val baseCheck = PermissionChecker.check(user, AppPermission.VIEW_OWN_ARTIST_ANALYTICS)
    if (baseCheck is PermissionCheckResult.Denied) {
        RoleGateNotice(resolvePermissionDeniedMessage(context, baseCheck))
        return
    }
    if (summaries.isEmpty()) {
        RoleGateNotice(stringResource(R.string.gov_no_linked_artist))
        return
    }

    var selectedArtistId by remember(summaries) { mutableStateOf(summaries.first().artistId) }
    val selectedArtist = summaries.firstOrNull { it.artistId == selectedArtistId } ?: summaries.first()

    var bioInput by remember(selectedArtist.artistId) { mutableStateOf(selectedArtist.bio) }
    var avatarUrlInput by remember(selectedArtist.artistId) { mutableStateOf(selectedArtist.avatarUrl) }
    var coverUrlInput by remember(selectedArtist.artistId) { mutableStateOf(selectedArtist.coverUrl) }

    var songMode by remember { mutableStateOf(true) }
    var songTitle by remember { mutableStateOf("") }
    var songLyrics by remember { mutableStateOf("") }
    var editingSongId by remember { mutableStateOf<String?>(null) }
    var albumTitle by remember { mutableStateOf("") }
    val genreOptions = remember(catalogOptions.genres) {
        catalogOptions.genres.ifEmpty { DEFAULT_GENRES }
    }
    var selectedGenreId by remember(genreOptions) { mutableStateOf(genreOptions.first().first) }
    var selectedAlbumId by remember(selectedArtist.artistId) { mutableStateOf("") }
    var albumSongIds by remember(selectedArtist.artistId) { mutableStateOf<List<String>>(emptyList()) }
    var featuredArtistIds by remember(selectedArtist.artistId) { mutableStateOf<List<String>>(emptyList()) }
    var audioUrl by remember { mutableStateOf("") }
    var audioDisplayName by remember { mutableStateOf("") }
    var audioDurationMs by remember { mutableLongStateOf(0L) }
    var itemCoverUrl by remember { mutableStateOf("") }
    var isUploadingMedia by remember { mutableStateOf(false) }

    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                isUploadingMedia = true
                onUploadImage(uri, "grandsoniq/artists/avatars").onSuccess { avatarUrlInput = it }
                isUploadingMedia = false
            }
        }
    }
    val profileCoverPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                isUploadingMedia = true
                onUploadImage(uri, "grandsoniq/artists/covers").onSuccess { coverUrlInput = it }
                isUploadingMedia = false
            }
        }
    }
    val itemCoverPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                isUploadingMedia = true
                onUploadImage(uri, "grandsoniq/catalog/covers").onSuccess { itemCoverUrl = it }
                isUploadingMedia = false
            }
        }
    }
    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                isUploadingMedia = true
                onUploadAudio(uri).onSuccess { media ->
                    audioUrl = media.url
                    audioDurationMs = media.durationMs
                    audioDisplayName = media.displayName
                }
                isUploadingMedia = false
            }
        }
    }

    val artistAlbums = remember(catalogOptions.albums, selectedArtist.artistId) {
        catalogOptions.albums.filter { it.artistId == selectedArtist.artistId || it.artistId.isBlank() }
    }
    val selectedGenreName = genreOptions.firstOrNull { it.first == selectedGenreId }?.second ?: selectedGenreId
    val selectedAlbumName = artistAlbums.firstOrNull { it.id == selectedAlbumId }?.title

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (summaries.size > 1) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(summaries) { sum ->
                    GovernanceChip(
                        label = sum.artistName,
                        selected = sum.artistId == selectedArtist.artistId,
                        onClick = { selectedArtistId = sum.artistId }
                    )
                }
            }
        }

        // 1. Thẻ tổng quan Nghệ sĩ + KPI lượt nghe
        GovernanceSectionCard(title = selectedArtist.artistName) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GrandSoniqArtwork(
                    url = avatarUrlInput.ifBlank { selectedArtist.avatarUrl },
                    modifier = Modifier.size(56.dp),
                    shape = CircleShape,
                    fallbackIcon = GrandSoniqIcons.Person
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = selectedArtist.artistName,
                            color = GrandSoniqTextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        if (selectedArtist.isVerified) {
                            Icon(
                                imageVector = GrandSoniqIcons.Verified,
                                contentDescription = null,
                                tint = GrandSoniqAccent,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Text(
                        text = bioInput.ifBlank { stringResource(R.string.gov_artist_bio) },
                        color = GrandSoniqTextMuted,
                        fontSize = 11.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GovernanceKpiTile(stringResource(R.string.gov_kpi_plays), selectedArtist.totalSongPlays.toString(), Modifier.weight(1f))
                GovernanceKpiTile(stringResource(R.string.gov_kpi_songs), selectedArtist.totalSongs.toString(), Modifier.weight(1f))
                GovernanceKpiTile(stringResource(R.string.gov_kpi_approved), selectedArtist.approvedSongs.toString(), Modifier.weight(1f))
                GovernanceKpiTile(stringResource(R.string.gov_kpi_pending), selectedArtist.pendingSongs.toString(), Modifier.weight(1f))
                GovernanceKpiTile(stringResource(R.string.gov_kpi_albums), selectedArtist.totalAlbums.toString(), Modifier.weight(1f))
            }
        }

        // 2. Hồ sơ Nghệ sĩ + Bản xem trước trực tiếp
        GovernanceSectionCard(title = stringResource(R.string.gov_artist_profile_section)) {
            ArtistProfilePreviewCard(
                name = selectedArtist.artistName,
                bio = bioInput,
                avatarUrl = avatarUrlInput.ifBlank { selectedArtist.avatarUrl },
                coverUrl = coverUrlInput.ifBlank { selectedArtist.coverUrl },
                isVerified = selectedArtist.isVerified
            )
            GovernanceField(
                value = bioInput,
                onValueChange = { bioInput = it },
                label = stringResource(R.string.gov_artist_bio),
                singleLine = false
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    enabled = !isUploadingMedia,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(stringResource(R.string.gov_pick_avatar_btn), fontSize = 12.sp, color = GrandSoniqAccent)
                }
                OutlinedButton(
                    onClick = { profileCoverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    enabled = !isUploadingMedia,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(stringResource(R.string.gov_pick_cover_btn), fontSize = 12.sp, color = GrandSoniqAccent)
                }
            }
            if (isUploadingMedia) {
                Text(stringResource(R.string.gov_uploading_media), fontSize = 11.sp, color = GrandSoniqAccent)
            }
            PrimaryActionButton(
                text = stringResource(R.string.gov_artist_profile_update_btn),
                enabled = !isUploadingMedia,
                onClick = { onUpdateProfile(selectedArtist.artistId, bioInput, avatarUrlInput, coverUrlInput) }
            )
        }

        // 3. Đăng & chỉnh sửa bài hát / album (không nhập ID, tự sinh trên Firestore, upload file nhạc & ảnh)
        GovernanceSectionCard(title = stringResource(R.string.gov_artist_submit_header)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GovernanceChip(
                    label = stringResource(R.string.gov_artist_song_tab),
                    selected = songMode,
                    onClick = { songMode = true }
                )
                GovernanceChip(
                    label = stringResource(R.string.gov_artist_album_tab),
                    selected = !songMode,
                    onClick = {
                        songMode = false
                        editingSongId = null
                    }
                )
            }

            if (songMode) {
                val previewSongArtistLabel = remember(selectedArtist.artistName, featuredArtistIds, catalogOptions.artists) {
                    buildList {
                        if (selectedArtist.artistName.isNotBlank()) add(selectedArtist.artistName)
                        featuredArtistIds.mapNotNull { fid -> catalogOptions.artists.firstOrNull { it.id == fid }?.name }
                            .forEach { add(it) }
                    }.distinct().joinToString(", ")
                }
                SongSubmissionPreviewCard(
                    title = songTitle,
                    artistName = previewSongArtistLabel,
                    genreName = selectedGenreName,
                    albumName = selectedAlbumName,
                    coverUrl = itemCoverUrl,
                    durationMs = audioDurationMs,
                    audioDisplayName = audioDisplayName
                )
                GovernanceField(
                    value = songTitle,
                    onValueChange = { songTitle = it },
                    label = stringResource(R.string.gov_song_title_label)
                )
                ParticipatingArtistsPicker(
                    label = stringResource(R.string.gov_participating_artists_optional_label),
                    allArtists = catalogOptions.artists,
                    selectedArtistIds = featuredArtistIds,
                    lockedPrimaryArtist = Artist(
                        id = selectedArtist.artistId,
                        name = selectedArtist.artistName,
                        avatarUrl = selectedArtist.avatarUrl,
                        isVerified = selectedArtist.isVerified
                    ),
                    allowReorderPrimary = false,
                    onSelectedArtistIdsChange = { featuredArtistIds = it }
                )
                PickerLabelText(stringResource(R.string.gov_genre_picker_label))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(genreOptions, key = { it.first }) { (gid, gname) ->
                        GovernanceChip(
                            label = gname,
                            selected = selectedGenreId == gid,
                            onClick = { selectedGenreId = gid }
                        )
                    }
                }
                if (editingSongId == null) {
                    PickerLabelText(stringResource(R.string.gov_album_picker_label))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            GovernanceChip(
                                label = stringResource(R.string.gov_album_single_option),
                                selected = selectedAlbumId.isBlank(),
                                onClick = { selectedAlbumId = "" }
                            )
                        }
                        items(artistAlbums, key = { it.id }) { album ->
                            GovernanceChip(
                                label = album.title,
                                selected = selectedAlbumId == album.id,
                                onClick = { selectedAlbumId = album.id }
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { itemCoverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        enabled = !isUploadingMedia,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(stringResource(R.string.gov_pick_cover_btn), fontSize = 12.sp, color = GrandSoniqAccent)
                    }
                    OutlinedButton(
                        onClick = { audioPicker.launch("audio/*") },
                        enabled = !isUploadingMedia,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(stringResource(R.string.gov_pick_audio_btn), fontSize = 12.sp, color = GrandSoniqAccent)
                    }
                }
                AudioUploadStatusText(
                    audioUrl = audioUrl,
                    audioDisplayName = audioDisplayName,
                    durationMs = audioDurationMs,
                    isUploading = isUploadingMedia
                )
                GovernanceField(
                    value = songLyrics,
                    onValueChange = { songLyrics = it },
                    label = stringResource(R.string.gov_lyrics_label),
                    singleLine = false
                )
                val canSubmitSong = songTitle.isNotBlank() && !isUploadingMedia && (editingSongId != null || audioUrl.isNotBlank())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    PrimaryActionButton(
                        text = stringResource(if (editingSongId != null) R.string.gov_artist_edit_song_btn else R.string.gov_submit_song_btn),
                        enabled = canSubmitSong,
                        onClick = {
                            val activeEditId = editingSongId
                            if (activeEditId != null) {
                                onUpdateSong(
                                    activeEditId,
                                    songTitle,
                                    selectedGenreId,
                                    audioUrl,
                                    itemCoverUrl,
                                    songLyrics,
                                    audioDurationMs.takeIf { it > 0L },
                                    featuredArtistIds
                                )
                                editingSongId = null
                            } else {
                                onSubmitSong(
                                    selectedArtist.artistId,
                                    songTitle,
                                    selectedGenreId,
                                    audioUrl,
                                    itemCoverUrl,
                                    songLyrics,
                                    selectedAlbumId,
                                    audioDurationMs,
                                    featuredArtistIds
                                )
                            }
                            songTitle = ""
                            songLyrics = ""
                            audioUrl = ""
                            audioDisplayName = ""
                            audioDurationMs = 0L
                            itemCoverUrl = ""
                            selectedAlbumId = ""
                            featuredArtistIds = emptyList()
                        },
                        modifier = Modifier.weight(1f)
                    )
                    if (editingSongId != null) {
                        OutlinedButton(
                            onClick = {
                                editingSongId = null
                                songTitle = ""
                                songLyrics = ""
                                audioUrl = ""
                                audioDisplayName = ""
                                audioDurationMs = 0L
                                itemCoverUrl = ""
                                featuredArtistIds = emptyList()
                            },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(stringResource(R.string.gov_artist_cancel_edit), fontSize = 12.sp, color = GrandSoniqTextMuted)
                        }
                    }
                }
            } else {
                val artistOwnSongs = remember(catalogOptions.songs, selectedArtist.artistId) {
                    catalogOptions.songs.filter {
                        it.artistId == selectedArtist.artistId || selectedArtist.artistId in it.artistIds
                    }.ifEmpty { catalogOptions.songs }
                }
                val autoAlbumCover = remember(itemCoverUrl, albumSongIds, catalogOptions.songs) {
                    itemCoverUrl.ifBlank {
                        albumSongIds.firstNotNullOfOrNull { sid ->
                            catalogOptions.songs.firstOrNull { it.id == sid }?.coverUrl?.takeIf(String::isNotBlank)
                        }.orEmpty()
                    }
                }
                AlbumSubmissionPreviewCard(
                    title = albumTitle,
                    artistName = selectedArtist.artistName,
                    coverUrl = autoAlbumCover
                )
                GovernanceField(
                    value = albumTitle,
                    onValueChange = { albumTitle = it },
                    label = stringResource(R.string.gov_album_title_label)
                )
                SongMultiPickerBlock(
                    label = stringResource(R.string.gov_album_song_picker_label, albumSongIds.size),
                    songs = artistOwnSongs,
                    selectedSongIds = albumSongIds,
                    onSelectedSongIdsChange = { albumSongIds = it }
                )
                OutlinedButton(
                    onClick = { itemCoverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    enabled = !isUploadingMedia,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.gov_pick_cover_btn), fontSize = 12.sp, color = GrandSoniqAccent)
                }
                if (isUploadingMedia) {
                    Text(stringResource(R.string.gov_uploading_media), fontSize = 11.sp, color = GrandSoniqAccent)
                }
                PrimaryActionButton(
                    text = stringResource(R.string.gov_submit_album_btn),
                    enabled = albumTitle.isNotBlank() && !isUploadingMedia,
                    onClick = {
                        onSubmitAlbum(selectedArtist.artistId, albumTitle, itemCoverUrl, albumSongIds)
                        albumTitle = ""
                        itemCoverUrl = ""
                        albumSongIds = emptyList()
                    }
                )
            }
        }

        // 4. Danh sách tác phẩm của nghệ sĩ
        GovernanceSectionCard(title = stringResource(R.string.gov_submissions_header, submissions.size)) {
            if (submissions.isEmpty()) {
                Text(stringResource(R.string.gov_queue_empty), fontSize = 12.sp, color = GrandSoniqTextMuted)
            }
            submissions.forEach { sub ->
                GovernanceItemCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (sub.type == "album") GrandSoniqIcons.Album else GrandSoniqIcons.MusicNote,
                            contentDescription = null,
                            tint = GrandSoniqAccent,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = sub.title,
                                color = GrandSoniqTextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusBadge(
                                    label = stringResource(sub.moderationStatus.displayNameRes),
                                    isPositive = sub.moderationStatus == ModerationStatus.APPROVED,
                                    isError = sub.moderationStatus == ModerationStatus.REJECTED || sub.moderationStatus == ModerationStatus.REMOVED
                                )
                                Text(
                                    text = "${sub.type.uppercase()} · ${sub.playCount}",
                                    fontSize = 11.sp,
                                    color = GrandSoniqTextMuted
                                )
                            }
                            if (sub.reviewNote.isNotBlank()) {
                                Text(
                                    text = stringResource(R.string.gov_review_note_format, sub.reviewNote),
                                    fontSize = 11.sp,
                                    color = GrandSoniqError
                                )
                            }
                        }
                        if (sub.type == "song") {
                            val matchedSong = catalogOptions.songs.firstOrNull { it.id == sub.id }
                            IconButton(onClick = {
                                songMode = true
                                editingSongId = sub.id
                                songTitle = matchedSong?.title ?: sub.title
                                selectedGenreId = matchedSong?.genreID?.takeIf { it.isNotBlank() } ?: genreOptions.first().first
                                itemCoverUrl = matchedSong?.coverUrl.orEmpty()
                                songLyrics = matchedSong?.lyrics.orEmpty()
                                audioUrl = matchedSong?.audioUrl.orEmpty()
                                audioDurationMs = matchedSong?.duration ?: 0L
                                audioDisplayName = matchedSong?.title ?: sub.title
                                featuredArtistIds = matchedSong?.resolvedArtistIds()
                                    ?.filter { it != selectedArtist.artistId }
                                    .orEmpty()
                            }) {
                                Icon(
                                    imageVector = GrandSoniqIcons.Edit,
                                    contentDescription = stringResource(R.string.gov_edit_item),
                                    tint = GrandSoniqAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PublisherGovernanceSection(
    user: User?,
    summaries: List<PublisherAnalyticsSummary>,
    submissions: List<CatalogSubmission>,
    catalogOptions: GovernanceCatalogOptions,
    onUploadImage: suspend (Uri, String) -> Result<String>,
    onUploadAudio: suspend (Uri) -> Result<UploadedAudioMedia>,
    onSubmitSong: (publisherId: String, artistId: String, title: String, genreId: String, audioUrl: String, coverUrl: String, durationMs: Long, participatingArtistIds: List<String>) -> Unit,
    onSubmitAlbum: (publisherId: String, artistId: String, title: String, coverUrl: String, songIds: List<String>) -> Unit,
    onUpdatePublisherName: (publisherId: String, newName: String) -> Unit,
    onEnsurePublisherArtist: suspend (publisherId: String, customArtistName: String, fallbackCoverUrl: String) -> Result<Artist> = { _, _, _ ->
        Result.failure(UnsupportedOperationException())
    },
    onOpenArtistProfile: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val baseCheck = PermissionChecker.check(user, AppPermission.VIEW_OWN_PUBLISHER_ANALYTICS)
    if (baseCheck is PermissionCheckResult.Denied) {
        RoleGateNotice(resolvePermissionDeniedMessage(context, baseCheck))
        return
    }
    if (summaries.isEmpty()) {
        RoleGateNotice(stringResource(R.string.gov_no_linked_pub))
        return
    }

    val selectedPub = summaries.first()
    var pubNameInput by remember(selectedPub.publisherId) { mutableStateOf(selectedPub.publisherName) }
    var showRenameField by remember(selectedPub.publisherId) { mutableStateOf(false) }
    var createdArtists by remember(selectedPub.publisherId) { mutableStateOf<List<Artist>>(emptyList()) }
    var songMode by remember { mutableStateOf(true) }
    var songTitle by remember { mutableStateOf("") }
    var albumTitle by remember { mutableStateOf("") }

    val artistOptions = remember(catalogOptions.artists, createdArtists) {
        (catalogOptions.artists + createdArtists).distinctBy { it.id }
    }
    val publisherArtist = remember(selectedPub.publisherName, user?.uid, artistOptions) {
        ArtistSearchMatcher.findExactMatch(selectedPub.publisherName, artistOptions)
            ?: user?.uid?.takeIf { it.isNotBlank() }?.let { uid ->
                artistOptions.firstOrNull { it.ownerUid == uid }
            }
    }
    var songArtistIds by remember(selectedPub.publisherId) { mutableStateOf<List<String>>(emptyList()) }
    var albumArtistId by remember(selectedPub.publisherId) { mutableStateOf("") }
    LaunchedEffect(publisherArtist?.id) {
        val pubArtId = publisherArtist?.id ?: return@LaunchedEffect
        if (songArtistIds.isEmpty()) {
            songArtistIds = listOf(pubArtId)
        }
        if (albumArtistId.isBlank()) {
            albumArtistId = pubArtId
        }
    }
    var albumSongIds by remember(selectedPub.publisherId) { mutableStateOf<List<String>>(emptyList()) }
    val genreOptions = remember(catalogOptions.genres) {
        catalogOptions.genres.ifEmpty { DEFAULT_GENRES }
    }
    var selectedGenreId by remember(genreOptions) { mutableStateOf(genreOptions.first().first) }
    var audioUrl by remember { mutableStateOf("") }
    var audioDisplayName by remember { mutableStateOf("") }
    var audioDurationMs by remember { mutableLongStateOf(0L) }
    var coverUrl by remember { mutableStateOf("") }
    var isUploadingMedia by remember { mutableStateOf(false) }

    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                isUploadingMedia = true
                onUploadImage(uri, "grandsoniq/catalog/covers").onSuccess { coverUrl = it }
                isUploadingMedia = false
            }
        }
    }
    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                isUploadingMedia = true
                onUploadAudio(uri).onSuccess { media ->
                    audioUrl = media.url
                    audioDurationMs = media.durationMs
                    audioDisplayName = media.displayName
                }
                isUploadingMedia = false
            }
        }
    }

    val handleCreateArtistFromQuery: (String, (Artist) -> Unit) -> Unit = { typedName, onCreated ->
        scope.launch {
            onEnsurePublisherArtist(selectedPub.publisherId, typedName, coverUrl).onSuccess { created ->
                createdArtists = (createdArtists + created).distinctBy { it.id }
                onCreated(created)
            }
        }
    }

    val songArtistsDisplay = remember(songArtistIds, artistOptions, selectedPub.publisherName) {
        songArtistIds.mapNotNull { aid -> artistOptions.firstOrNull { it.id == aid }?.name }
            .joinToString(", ")
            .ifBlank { selectedPub.publisherName }
    }
    val albumArtistName = remember(albumArtistId, artistOptions, selectedPub.publisherName) {
        artistOptions.firstOrNull { it.id == albumArtistId }?.name
            ?.ifBlank { selectedPub.publisherName }
            ?: selectedPub.publisherName
    }
    val selectedGenreName = genreOptions.firstOrNull { it.first == selectedGenreId }?.second ?: selectedGenreId

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        GovernanceSectionCard(title = selectedPub.publisherName) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = pubNameInput.ifBlank { selectedPub.publisherName },
                    color = GrandSoniqTextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TextButton(
                        onClick = { showRenameField = !showRenameField },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.gov_pub_rename_toggle),
                            fontSize = 11.sp,
                            color = GrandSoniqAccent
                        )
                    }
                    StatusBadge(
                        label = stringResource(selectedPub.status.displayNameRes),
                        isPositive = selectedPub.status == PublisherStatus.ACTIVE,
                        isError = selectedPub.status != PublisherStatus.ACTIVE
                    )
                }
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GovernanceKpiTile(stringResource(R.string.gov_kpi_plays), selectedPub.totalSongPlays.toString(), Modifier.weight(1f))
                GovernanceKpiTile(stringResource(R.string.gov_kpi_songs), selectedPub.totalSongs.toString(), Modifier.weight(1f))
                GovernanceKpiTile(stringResource(R.string.gov_kpi_approved), selectedPub.approvedSongs.toString(), Modifier.weight(1f))
                GovernanceKpiTile(stringResource(R.string.gov_kpi_pending), selectedPub.pendingSongs.toString(), Modifier.weight(1f))
                GovernanceKpiTile(stringResource(R.string.gov_kpi_albums), selectedPub.totalAlbums.toString(), Modifier.weight(1f))
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(GrandSoniqBackground)
                    .border(1.dp, GrandSoniqDivider, RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GrandSoniqArtwork(
                    url = publisherArtist?.avatarUrl.orEmpty(),
                    modifier = Modifier.size(34.dp),
                    shape = CircleShape,
                    fallbackIcon = GrandSoniqIcons.Person
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = publisherArtist?.name ?: selectedPub.publisherName,
                        color = GrandSoniqTextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.gov_pub_auto_artist_badge),
                        color = GrandSoniqTextMuted,
                        fontSize = 11.sp
                    )
                }
                if (publisherArtist != null) {
                    TextButton(
                        onClick = { onOpenArtistProfile(publisherArtist.id) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.gov_pub_open_artist_page),
                            color = GrandSoniqAccent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                } else {
                    TextButton(
                        onClick = {
                            handleCreateArtistFromQuery("") { created ->
                                if (songArtistIds.isEmpty()) songArtistIds = listOf(created.id)
                                if (albumArtistId.isBlank()) albumArtistId = created.id
                            }
                        },
                        enabled = selectedPub.status == PublisherStatus.ACTIVE,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.gov_pub_create_artist_page),
                            color = GrandSoniqAccent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
            if (selectedPub.status != PublisherStatus.ACTIVE) {
                RoleGateNotice(stringResource(R.string.gov_pub_suspended_notice))
            }
            if (showRenameField) {
                GovernanceField(
                    value = pubNameInput,
                    onValueChange = { pubNameInput = it },
                    label = stringResource(R.string.gov_pub_name_label)
                )
                OutlinedButton(
                    onClick = {
                        onUpdatePublisherName(selectedPub.publisherId, pubNameInput)
                        showRenameField = false
                    },
                    enabled = selectedPub.status == PublisherStatus.ACTIVE && pubNameInput.isNotBlank(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.gov_pub_update_btn), fontSize = 12.sp, color = GrandSoniqTextPrimary)
                }
            }
        }

        GovernanceSectionCard(title = stringResource(R.string.gov_pub_submit_header)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GovernanceChip(
                    label = stringResource(R.string.gov_artist_song_tab),
                    selected = songMode,
                    onClick = { songMode = true }
                )
                GovernanceChip(
                    label = stringResource(R.string.gov_artist_album_tab),
                    selected = !songMode,
                    onClick = { songMode = false }
                )
            }

            if (songMode) {
                SongSubmissionPreviewCard(
                    title = songTitle,
                    artistName = songArtistsDisplay,
                    genreName = selectedGenreName,
                    albumName = null,
                    coverUrl = coverUrl,
                    durationMs = audioDurationMs,
                    audioDisplayName = audioDisplayName
                )
                GovernanceField(
                    value = songTitle,
                    onValueChange = { songTitle = it },
                    label = stringResource(R.string.gov_song_title_label)
                )
                ParticipatingArtistsPicker(
                    label = stringResource(R.string.gov_participating_artists_label),
                    allArtists = artistOptions,
                    selectedArtistIds = songArtistIds,
                    allowReorderPrimary = true,
                    onSelectedArtistIdsChange = { songArtistIds = it },
                    onCreateArtistFromQuery = { typedName ->
                        handleCreateArtistFromQuery(typedName) { created ->
                            songArtistIds = (songArtistIds + created.id).distinct()
                        }
                    }
                )
                PickerLabelText(stringResource(R.string.gov_genre_picker_label))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(genreOptions, key = { it.first }) { (gid, gname) ->
                        GovernanceChip(
                            label = gname,
                            selected = selectedGenreId == gid,
                            onClick = { selectedGenreId = gid }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { coverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        enabled = !isUploadingMedia,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(stringResource(R.string.gov_pick_cover_btn), fontSize = 12.sp, color = GrandSoniqAccent)
                    }
                    OutlinedButton(
                        onClick = { audioPicker.launch("audio/*") },
                        enabled = !isUploadingMedia,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(stringResource(R.string.gov_pick_audio_btn), fontSize = 12.sp, color = GrandSoniqAccent)
                    }
                }
                AudioUploadStatusText(
                    audioUrl = audioUrl,
                    audioDisplayName = audioDisplayName,
                    durationMs = audioDurationMs,
                    isUploading = isUploadingMedia
                )
                PrimaryActionButton(
                    text = stringResource(R.string.gov_submit_song_btn),
                    enabled = selectedPub.status == PublisherStatus.ACTIVE &&
                        songTitle.isNotBlank() &&
                        audioUrl.isNotBlank() &&
                        !isUploadingMedia,
                    onClick = {
                        onSubmitSong(
                            selectedPub.publisherId,
                            songArtistIds.firstOrNull().orEmpty(),
                            songTitle,
                            selectedGenreId,
                            audioUrl,
                            coverUrl,
                            audioDurationMs,
                            songArtistIds
                        )
                        songTitle = ""
                        audioUrl = ""
                        audioDisplayName = ""
                        audioDurationMs = 0L
                        coverUrl = ""
                    }
                )
            } else {
                val publisherSongsForAlbum = remember(catalogOptions.songs, selectedPub.publisherId) {
                    val own = catalogOptions.songs.filter { it.publisherId == selectedPub.publisherId }
                    val others = catalogOptions.songs.filter { it.publisherId != selectedPub.publisherId }
                    own + others
                }
                val autoAlbumCover = remember(coverUrl, albumSongIds, catalogOptions.songs) {
                    coverUrl.ifBlank {
                        albumSongIds.firstNotNullOfOrNull { sid ->
                            catalogOptions.songs.firstOrNull { it.id == sid }?.coverUrl?.takeIf(String::isNotBlank)
                        }.orEmpty()
                    }
                }
                AlbumSubmissionPreviewCard(
                    title = albumTitle,
                    artistName = albumArtistName,
                    coverUrl = autoAlbumCover
                )
                GovernanceField(
                    value = albumTitle,
                    onValueChange = { albumTitle = it },
                    label = stringResource(R.string.gov_album_title_label)
                )
                SongMultiPickerBlock(
                    label = stringResource(R.string.gov_album_song_picker_label, albumSongIds.size),
                    songs = publisherSongsForAlbum,
                    selectedSongIds = albumSongIds,
                    onSelectedSongIdsChange = { albumSongIds = it }
                )
                ArtistAutocompleteField(
                    artists = artistOptions,
                    label = stringResource(R.string.gov_artist_picker_label),
                    selectedArtistId = albumArtistId,
                    clearQueryOnPick = true,
                    onSelectArtist = { art -> albumArtistId = art.id },
                    onCreateArtistFromQuery = { typedName ->
                        handleCreateArtistFromQuery(typedName) { created ->
                            albumArtistId = created.id
                        }
                    }
                )
                OutlinedButton(
                    onClick = { coverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    enabled = !isUploadingMedia,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.gov_pick_cover_btn), fontSize = 12.sp, color = GrandSoniqAccent)
                }
                if (isUploadingMedia) {
                    Text(stringResource(R.string.gov_uploading_media), fontSize = 11.sp, color = GrandSoniqAccent)
                }
                PrimaryActionButton(
                    text = stringResource(R.string.gov_submit_album_btn),
                    enabled = selectedPub.status == PublisherStatus.ACTIVE &&
                        albumTitle.isNotBlank() &&
                        !isUploadingMedia,
                    onClick = {
                        onSubmitAlbum(selectedPub.publisherId, albumArtistId, albumTitle, coverUrl, albumSongIds)
                        albumTitle = ""
                        coverUrl = ""
                        albumSongIds = emptyList()
                    }
                )
            }
        }

        GovernanceSectionCard(title = stringResource(R.string.gov_submissions_header, submissions.size)) {
            submissions.forEach { sub ->
                GovernanceItemCard {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                "[${sub.type.uppercase()}] ${sub.title}",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = GrandSoniqTextPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            StatusBadge(
                                label = stringResource(sub.moderationStatus.displayNameRes),
                                isPositive = sub.moderationStatus == ModerationStatus.APPROVED,
                                isError = sub.moderationStatus == ModerationStatus.REJECTED || sub.moderationStatus == ModerationStatus.REMOVED
                            )
                        }
                        if (sub.reviewNote.isNotBlank()) {
                            Text(stringResource(R.string.gov_review_note_format, sub.reviewNote), fontSize = 11.sp, color = GrandSoniqError)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditorGovernanceSection(
    user: User?,
    tierConfig: TierQuotaConfig,
    queue: List<CatalogSubmission>,
    artists: List<Artist>,
    editorialPlaylists: List<Playlist>,
    homeBanners: List<HomeBanner>,
    reports: List<FeedbackReport>,
    catalogOptions: GovernanceCatalogOptions,
    onUploadImage: suspend (Uri, String) -> Result<String>,
    onReview: (CatalogSubmission, ModerationStatus, String) -> Unit,
    onSaveArtist: (id: String?, name: String, bio: String, avatarUrl: String, coverUrl: String, verified: Boolean) -> Unit,
    onDeleteArtist: (id: String, name: String) -> Unit,
    onUpdateSongArtists: (songId: String, songTitle: String, artistIds: List<String>) -> Unit,
    onSaveEditorialPlaylist: (id: String?, name: String, desc: String, coverUrl: String, songIds: List<String>) -> Unit,
    onDeleteEditorialPlaylist: (id: String) -> Unit,
    onSaveBanner: (id: String?, title: String, subtitle: String, imageUrl: String, targetType: String, targetId: String, isActive: Boolean) -> Unit,
    onDeleteBanner: (id: String) -> Unit,
    onUpdateTierPolicies: (TierQuotaConfig) -> Unit,
    onResolveReport: (FeedbackReport, String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val canReview = PermissionChecker.check(user, AppPermission.REVIEW_SUBMISSIONS)
    if (canReview is PermissionCheckResult.Denied) {
        RoleGateNotice(resolvePermissionDeniedMessage(context, canReview))
        return
    }

    var subSection by remember { mutableStateOf(EditorSubSection.QUEUE) }
    var rejectNoteInput by remember { mutableStateOf("") }
    var preselectedSongIdForArtists by remember { mutableStateOf<String?>(null) }
    var artistSearchQuery by remember { mutableStateOf("") }
    var artistManageTab by remember { mutableStateOf(false) }
    var pendingDeleteArtist by remember { mutableStateOf<Artist?>(null) }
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
    var songPickerQuery by remember { mutableStateOf("") }

    var editingBannerId by remember { mutableStateOf<String?>(null) }
    var bannerTitle by remember { mutableStateOf("") }
    var bannerSubtitle by remember { mutableStateOf("") }
    var bannerImageUrl by remember { mutableStateOf("") }
    var bannerTargetType by remember { mutableStateOf("playlist") }
    var bannerTargetId by remember { mutableStateOf("") }
    var bannerIsActive by remember { mutableStateOf(true) }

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

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(EditorSubSection.entries) { item ->
                GovernanceChip(
                    label = stringResource(item.labelRes),
                    selected = subSection == item,
                    onClick = { subSection = item }
                )
            }
        }

        when (subSection) {
            EditorSubSection.QUEUE -> {
                GovernanceSectionCard(title = stringResource(R.string.gov_queue_header, queue.size)) {
                    GovernanceField(
                        value = rejectNoteInput,
                        onValueChange = { rejectNoteInput = it },
                        label = stringResource(R.string.gov_reject_note_label)
                    )
                    if (queue.isEmpty()) {
                        Text(stringResource(R.string.gov_queue_empty), fontSize = 12.sp, color = GrandSoniqTextMuted)
                    }
                    queue.forEach { item ->
                        val isOwnSubmission = !user?.uid.isNullOrBlank() && item.submittedByUid == user?.uid
                        GovernanceItemCard {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            "[${item.type.uppercase()}] ${item.title}",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = GrandSoniqTextPrimary
                                        )
                                        Text(
                                            item.artistName.ifBlank { item.publisherName },
                                            fontSize = 11.sp,
                                            color = GrandSoniqTextMuted
                                        )
                                    }
                                    StatusBadge(
                                        label = stringResource(item.moderationStatus.displayNameRes),
                                        isPositive = item.moderationStatus == ModerationStatus.APPROVED,
                                        isError = item.moderationStatus == ModerationStatus.REJECTED || item.moderationStatus == ModerationStatus.REMOVED
                                    )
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
                                                subSection = EditorSubSection.SONG_ARTISTS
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
                }
            }

            EditorSubSection.SONG_ARTISTS -> {
                SongParticipatingArtistsEditorCard(
                    songs = catalogOptions.songs,
                    artists = catalogOptions.artists,
                    preselectedSongId = preselectedSongIdForArtists,
                    onSaveSongArtists = onUpdateSongArtists
                )
            }

            EditorSubSection.ARTISTS -> {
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
                            ArtistSearchMatcher.suggestArtists(
                                query = artistSearchQuery,
                                artists = artists,
                                limit = 40
                            )
                        }
                        GovernanceField(
                            value = artistSearchQuery,
                            onValueChange = { artistSearchQuery = it },
                            label = stringResource(R.string.gov_artist_search_hint),
                            leadingIcon = GrandSoniqIcons.Search
                        )
                        if (artistSearchQuery.isNotBlank() && filteredArtists.isEmpty()) {
                            Text(stringResource(R.string.gov_artist_no_match), fontSize = 11.sp, color = GrandSoniqTextMuted)
                        }
                        filteredArtists.forEach { art ->
                            GovernanceItemCard {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    GrandSoniqArtwork(
                                        url = art.avatarUrl,
                                        modifier = Modifier.size(40.dp),
                                        shape = CircleShape,
                                        fallbackIcon = GrandSoniqIcons.Person
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(art.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = GrandSoniqTextPrimary)
                                            if (art.isVerified) {
                                                Icon(GrandSoniqIcons.Verified, contentDescription = null, tint = GrandSoniqAccent, modifier = Modifier.size(14.dp))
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
                    }
                }
            }

            EditorSubSection.EDITORIAL_PLAYLISTS -> {
                val selectedSongs = remember(catalogOptions.songs, selectedSongIds) {
                    selectedSongIds.mapNotNull { sid -> catalogOptions.songs.firstOrNull { it.id == sid } }
                }
                val autoPlaylistCover = remember(editorialCoverUrl, selectedSongs) {
                    editorialCoverUrl.ifBlank {
                        selectedSongs.firstOrNull { it.coverUrl.isNotBlank() }?.coverUrl.orEmpty()
                    }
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
                        onSelectedSongIdsChange = { selectedSongIds = it }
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
                    editorialPlaylists.forEach { pl ->
                        GovernanceItemCard {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                GrandSoniqArtwork(
                                    url = pl.coverUrl,
                                    modifier = Modifier.size(40.dp),
                                    shape = RoundedCornerShape(8.dp),
                                    fallbackIcon = GrandSoniqIcons.PlaylistPlay
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(pl.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = GrandSoniqTextPrimary)
                                    Text(
                                        "${pl.songIds.size} · ${pl.description.ifBlank { pl.category }}",
                                        fontSize = 11.sp,
                                        color = GrandSoniqTextMuted,
                                        maxLines = 1,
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
                }
            }

            EditorSubSection.BANNERS -> {
                val targetCandidates: List<Pair<String, String>> = remember(bannerTargetType, catalogOptions) {
                    when (bannerTargetType) {
                        "album" -> catalogOptions.albums.map { it.id to it.title }
                        "artist" -> catalogOptions.artists.map { it.id to it.name }
                        "song" -> catalogOptions.songs.map { it.id to it.title }
                        else -> catalogOptions.playlists.map { it.id to it.name }
                    }
                }
                val selectedTargetName = targetCandidates.firstOrNull { it.first == bannerTargetId }?.second.orEmpty()

                GovernanceSectionCard(title = stringResource(R.string.gov_banners_header, homeBanners.size)) {
                    HomeBannerPreviewCard(
                        title = bannerTitle,
                        subtitle = bannerSubtitle,
                        imageUrl = bannerImageUrl,
                        targetType = bannerTargetType,
                        targetName = selectedTargetName
                    )
                    GovernanceField(
                        value = bannerTitle,
                        onValueChange = { bannerTitle = it },
                        label = stringResource(R.string.gov_banner_title_label)
                    )
                    GovernanceField(
                        value = bannerSubtitle,
                        onValueChange = { bannerSubtitle = it },
                        label = stringResource(R.string.gov_banner_subtitle_label)
                    )
                    OutlinedButton(
                        onClick = { bannerImagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        enabled = !isUploadingImage,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.gov_pick_banner_image_btn), fontSize = 12.sp, color = GrandSoniqAccent)
                    }
                    PickerLabelText(stringResource(R.string.gov_banner_target_type_label))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("playlist", "album", "artist", "song").forEach { type ->
                            GovernanceChip(
                                label = type,
                                selected = bannerTargetType == type,
                                onClick = {
                                    if (bannerTargetType != type) {
                                        bannerTargetType = type
                                        bannerTargetId = ""
                                    }
                                }
                            )
                        }
                    }
                    if (bannerTargetType == "artist") {
                        ArtistAutocompleteField(
                            artists = catalogOptions.artists,
                            label = stringResource(R.string.gov_banner_target_picker_label),
                            selectedArtistId = bannerTargetId,
                            clearQueryOnPick = true,
                            onSelectArtist = { art -> bannerTargetId = art.id }
                        )
                    } else {
                        PickerLabelText(stringResource(R.string.gov_banner_target_picker_label))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(targetCandidates, key = { it.first }) { (tid, tname) ->
                                GovernanceChip(
                                    label = tname,
                                    selected = bannerTargetId == tid,
                                    onClick = { bannerTargetId = tid }
                                )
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
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        PrimaryActionButton(
                            text = stringResource(R.string.gov_banner_save_btn),
                            enabled = bannerTitle.isNotBlank() && !isUploadingImage,
                            onClick = {
                                onSaveBanner(editingBannerId, bannerTitle, bannerSubtitle, bannerImageUrl, bannerTargetType, bannerTargetId, bannerIsActive)
                                editingBannerId = null
                                bannerTitle = ""
                                bannerSubtitle = ""
                                bannerImageUrl = ""
                                bannerTargetId = ""
                                bannerIsActive = true
                            },
                            modifier = Modifier.weight(1f)
                        )
                        if (editingBannerId != null) {
                            OutlinedButton(
                                onClick = {
                                    editingBannerId = null
                                    bannerTitle = ""
                                    bannerSubtitle = ""
                                    bannerImageUrl = ""
                                    bannerTargetId = ""
                                },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(stringResource(R.string.gov_artist_cancel_edit), fontSize = 12.sp, color = GrandSoniqTextMuted)
                            }
                        }
                    }
                    homeBanners.forEach { banner ->
                        val resolvedTargetLabel = remember(banner, catalogOptions) {
                            when (banner.targetType) {
                                "album" -> catalogOptions.albums.firstOrNull { it.id == banner.targetId }?.title
                                "artist" -> catalogOptions.artists.firstOrNull { it.id == banner.targetId }?.name
                                "song" -> catalogOptions.songs.firstOrNull { it.id == banner.targetId }?.title
                                else -> catalogOptions.playlists.firstOrNull { it.id == banner.targetId }?.name
                            }.orEmpty()
                        }
                        GovernanceItemCard {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                GrandSoniqArtwork(
                                    url = banner.imageUrl,
                                    modifier = Modifier.size(44.dp),
                                    shape = RoundedCornerShape(8.dp),
                                    fallbackIcon = GrandSoniqIcons.Album
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(banner.title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = GrandSoniqTextPrimary)
                                    Text(
                                        if (resolvedTargetLabel.isNotBlank()) "${banner.targetType} · $resolvedTargetLabel" else banner.targetType,
                                        fontSize = 11.sp,
                                        color = GrandSoniqTextMuted
                                    )
                                }
                                StatusBadge(
                                    label = stringResource(if (banner.isActive) R.string.common_on else R.string.common_off),
                                    isPositive = banner.isActive
                                )
                                IconButton(onClick = {
                                    editingBannerId = banner.id
                                    bannerTitle = banner.title
                                    bannerSubtitle = banner.subtitle
                                    bannerImageUrl = banner.imageUrl
                                    bannerTargetType = banner.targetType
                                    bannerTargetId = banner.targetId
                                    bannerIsActive = banner.isActive
                                }) {
                                    Icon(GrandSoniqIcons.Edit, contentDescription = stringResource(R.string.gov_edit_item), tint = GrandSoniqAccent, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { onDeleteBanner(banner.id) }) {
                                    Icon(GrandSoniqIcons.Delete, contentDescription = stringResource(R.string.gov_remove_violation_btn), tint = GrandSoniqError, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }

            EditorSubSection.TIER_POLICIES -> {
                TierPoliciesEditorCard(
                    tierConfig = tierConfig,
                    onUpdateTierPolicies = onUpdateTierPolicies
                )
            }

            EditorSubSection.REPORTS -> {
                GovernanceSectionCard(title = stringResource(R.string.gov_reports_header, reports.size)) {
                    reports.forEach { rep ->
                        GovernanceItemCard {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("${rep.category}: ${rep.title.ifBlank { rep.targetType }}", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = GrandSoniqTextPrimary)
                                    Text(rep.content, fontSize = 11.sp, color = GrandSoniqTextMuted)
                                    StatusBadge(
                                        label = stringResource(rep.status.displayNameRes),
                                        isPositive = rep.status == ReportStatus.RESOLVED
                                    )
                                }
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
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminGovernanceSection(
    user: User?,
    tierConfig: TierQuotaConfig,
    managedUsers: List<User>,
    publishers: List<Publisher>,
    reports: List<FeedbackReport>,
    subscriptions: List<Subscription>,
    paymentOrders: List<PaymentOrderRecord>,
    auditLogs: List<AuditLogEntry>,
    onUploadImage: suspend (Uri, String) -> Result<String>,
    onToggleLock: (User) -> Unit,
    onToggleRole: (User, AdminRole) -> Unit,
    onTogglePublisherStatus: (Publisher) -> Unit,
    onCreatePublisher: (name: String, representativeUid: String, logoUrl: String) -> Unit,
    onUpdateTierPolicies: (TierQuotaConfig) -> Unit,
    onResolveReport: (FeedbackReport) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val canAdmin = PermissionChecker.check(user, AppPermission.MANAGE_USERS_AND_ROLES)
    if (canAdmin is PermissionCheckResult.Denied) {
        RoleGateNotice(resolvePermissionDeniedMessage(context, canAdmin))
        return
    }

    var section by remember { mutableStateOf(AdminSubSection.USERS) }
    var userSearchQuery by remember { mutableStateOf("") }
    var userRoleFilter by remember { mutableStateOf("all") }
    var logSearchQuery by remember { mutableStateOf("") }
    var isUploadingImage by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(AdminSubSection.entries) { item ->
                GovernanceChip(
                    label = stringResource(item.labelRes),
                    selected = section == item,
                    onClick = { section = item }
                )
            }
        }

        when (section) {
            AdminSubSection.USERS -> {
                val filteredUsers = remember(managedUsers, userSearchQuery, userRoleFilter) {
                    val q = userSearchQuery.trim().lowercase()
                    managedUsers.filter { u ->
                        val matchesQuery = q.isEmpty() ||
                            u.email.lowercase().contains(q) ||
                            u.displayName.lowercase().contains(q)
                        val matchesFilter = when (userRoleFilter) {
                            "editor" -> AdminRole.EDITOR in u.adminRoles
                            "artist" -> AdminRole.ARTIST in u.adminRoles
                            "publisher" -> AdminRole.PUBLISHER in u.adminRoles || u.representedPublishers.isNotEmpty()
                            "locked" -> u.accountStatus == "locked"
                            else -> true
                        }
                        matchesQuery && matchesFilter
                    }
                }
                GovernanceSectionCard(title = stringResource(R.string.gov_users_header, filteredUsers.size)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val filters = listOf(
                            "all" to R.string.gov_user_filter_all,
                            "editor" to R.string.gov_user_filter_editors,
                            "artist" to R.string.gov_user_filter_artists,
                            "publisher" to R.string.gov_user_filter_publishers,
                            "locked" to R.string.gov_user_filter_locked
                        )
                        items(filters, key = { it.first }) { (key, labelRes) ->
                            GovernanceChip(
                                label = stringResource(labelRes),
                                selected = userRoleFilter == key,
                                onClick = { userRoleFilter = key }
                            )
                        }
                    }
                    GovernanceField(
                        value = userSearchQuery,
                        onValueChange = { userSearchQuery = it },
                        label = stringResource(R.string.gov_search_users_hint),
                        leadingIcon = GrandSoniqIcons.Search
                    )
                    filteredUsers.forEach { target ->
                        GovernanceItemCard {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            target.displayName.ifBlank { target.email },
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = GrandSoniqTextPrimary
                                        )
                                        val tierText = if (target.adminRoles.any { it.isExemptFromPremium }) {
                                            stringResource(R.string.gov_user_role_exempt_tier)
                                        } else {
                                            target.listeningTier
                                        }
                                        Text(
                                            "${target.email} · $tierText",
                                            fontSize = 11.sp,
                                            color = GrandSoniqTextMuted
                                        )
                                    }
                                    StatusBadge(
                                        label = target.accountStatus,
                                        isPositive = target.accountStatus != "locked",
                                        isError = target.accountStatus == "locked"
                                    )
                                    if (target.uid != user?.uid) {
                                        Spacer(Modifier.width(6.dp))
                                        TextButton(onClick = { onToggleLock(target) }) {
                                            Text(
                                                text = stringResource(if (target.accountStatus == "locked") R.string.gov_unlock_btn else R.string.gov_lock_btn),
                                                color = if (target.accountStatus == "locked") GrandSoniqAccent else GrandSoniqError,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    AdminRole.governanceRoles.forEach { role ->
                                        val held = role in target.adminRoles
                                        GovernanceChip(
                                            label = "${if (held) "✓ " else "+ "}${stringResource(role.displayNameRes)}",
                                            selected = held,
                                            onClick = { onToggleRole(target, role) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            AdminSubSection.PUBLISHERS -> {
                var newPubName by remember { mutableStateOf("") }
                var selectedRepUid by remember(managedUsers) {
                    mutableStateOf(managedUsers.firstOrNull()?.uid.orEmpty())
                }
                var newPubLogoUrl by remember { mutableStateOf("") }
                val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
                    if (uri != null) {
                        scope.launch {
                            isUploadingImage = true
                            onUploadImage(uri, "grandsoniq/publishers").onSuccess { newPubLogoUrl = it }
                            isUploadingImage = false
                        }
                    }
                }
                val selectedRepLabel = managedUsers.firstOrNull { it.uid == selectedRepUid }
                    ?.let { it.displayName.ifBlank { it.email } }
                    .orEmpty()

                GovernanceSectionCard(title = stringResource(R.string.gov_pubs_header, publishers.size)) {
                    GovernanceItemCard {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            GrandSoniqArtwork(
                                url = newPubLogoUrl,
                                modifier = Modifier.size(46.dp),
                                shape = RoundedCornerShape(10.dp),
                                fallbackIcon = GrandSoniqIcons.Album
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.gov_preview_section_label),
                                    color = GrandSoniqAccent,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = newPubName.ifBlank { stringResource(R.string.gov_pub_name_label) },
                                    color = GrandSoniqTextPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                if (selectedRepLabel.isNotBlank()) {
                                    Text(selectedRepLabel, color = GrandSoniqTextMuted, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                    GovernanceField(
                        value = newPubName,
                        onValueChange = { newPubName = it },
                        label = stringResource(R.string.gov_pub_name_label)
                    )
                    PickerLabelText(stringResource(R.string.gov_rep_user_picker_label))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(managedUsers, key = { it.uid }) { u ->
                            GovernanceChip(
                                label = u.displayName.ifBlank { u.email },
                                selected = selectedRepUid == u.uid,
                                onClick = { selectedRepUid = u.uid }
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = { logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        enabled = !isUploadingImage,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.gov_pick_avatar_btn), fontSize = 12.sp, color = GrandSoniqAccent)
                    }
                    PrimaryActionButton(
                        text = stringResource(R.string.gov_pub_create_btn),
                        enabled = newPubName.isNotBlank() && selectedRepUid.isNotBlank() && !isUploadingImage,
                        onClick = {
                            onCreatePublisher(newPubName, selectedRepUid, newPubLogoUrl)
                            newPubName = ""
                            newPubLogoUrl = ""
                        }
                    )
                    publishers.forEach { pub ->
                        val repDisplay = managedUsers.firstOrNull { it.uid == pub.representativeUid }
                            ?.let { it.email.ifBlank { it.displayName } }
                            .orEmpty()
                        GovernanceItemCard {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                GrandSoniqArtwork(
                                    url = pub.logoUrl,
                                    modifier = Modifier.size(38.dp),
                                    shape = RoundedCornerShape(8.dp),
                                    fallbackIcon = GrandSoniqIcons.Album
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${pub.name} ${if (pub.isVerified) "✓" else ""}", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = GrandSoniqTextPrimary)
                                    Text(
                                        "${repDisplay.ifBlank { pub.name }} · ${stringResource(pub.status.displayNameRes)}",
                                        fontSize = 11.sp,
                                        color = GrandSoniqTextMuted
                                    )
                                }
                                TextButton(onClick = { onTogglePublisherStatus(pub) }) {
                                    Text(
                                        text = stringResource(if (pub.isActive) R.string.gov_pub_suspend_btn else R.string.gov_pub_activate_btn),
                                        color = if (pub.isActive) GrandSoniqError else GrandSoniqAccent,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            AdminSubSection.TIER_POLICIES -> {
                TierPoliciesEditorCard(
                    tierConfig = tierConfig,
                    onUpdateTierPolicies = onUpdateTierPolicies
                )
            }

            AdminSubSection.ORDERS_FEEDBACK -> {
                GovernanceSectionCard(title = stringResource(R.string.gov_orders_header, subscriptions.size, paymentOrders.size)) {
                    subscriptions.forEach { sub ->
                        val ownerEmail = managedUsers.firstOrNull { it.uid == sub.userId }?.email.orEmpty()
                        GovernanceItemCard {
                            Column {
                                Text("${sub.planType} · ${sub.amount} ${sub.currency} · ${sub.status}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = GrandSoniqTextPrimary)
                                Text(ownerEmail.ifBlank { sub.planType }, fontSize = 11.sp, color = GrandSoniqTextMuted)
                            }
                        }
                    }
                    paymentOrders.forEach { ord ->
                        val ownerEmail = managedUsers.firstOrNull { it.uid == ord.userId }?.email.orEmpty()
                        GovernanceItemCard {
                            Column {
                                Text("${ord.amount} VND · ${ord.status}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = GrandSoniqTextPrimary)
                                Text("${ownerEmail.ifBlank { ord.provider }} · ${ord.provider}", fontSize = 11.sp, color = GrandSoniqTextMuted)
                            }
                        }
                    }
                }
                GovernanceSectionCard(title = stringResource(R.string.gov_reports_admin_header, reports.size)) {
                    reports.forEach { rep ->
                        GovernanceItemCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${rep.category}: ${rep.title.ifBlank { rep.targetType }}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = GrandSoniqTextPrimary)
                                    Text("${rep.content} · ${stringResource(rep.status.displayNameRes)}", fontSize = 11.sp, color = GrandSoniqTextMuted)
                                }
                                TextButton(onClick = { onResolveReport(rep) }) {
                                    Text(stringResource(R.string.gov_resolve_btn), color = GrandSoniqAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            AdminSubSection.AUDIT_LOGS -> {
                val filteredLogs = remember(auditLogs, logSearchQuery) {
                    val q = logSearchQuery.trim().lowercase()
                    if (q.isEmpty()) auditLogs
                    else auditLogs.filter {
                        it.action.lowercase().contains(q) ||
                            it.actorEmail.lowercase().contains(q) ||
                            it.targetType.lowercase().contains(q) ||
                            it.summary.lowercase().contains(q)
                    }
                }
                GovernanceSectionCard(title = stringResource(R.string.gov_audit_logs_header, filteredLogs.size)) {
                    GovernanceField(
                        value = logSearchQuery,
                        onValueChange = { logSearchQuery = it },
                        label = stringResource(R.string.gov_search_logs_hint),
                        leadingIcon = GrandSoniqIcons.Search
                    )
                    if (filteredLogs.isEmpty()) {
                        Text(stringResource(R.string.gov_audit_logs_empty), fontSize = 12.sp, color = GrandSoniqTextMuted)
                    }
                    filteredLogs.forEach { log ->
                        GovernanceItemCard {
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    StatusBadge(label = log.action, isPositive = true)
                                    if (log.createdAt > 0L) {
                                        Text(
                                            text = remember(log.createdAt) {
                                                SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(Date(log.createdAt))
                                            },
                                            fontSize = 10.sp,
                                            color = GrandSoniqTextMuted
                                        )
                                    }
                                }
                                Text(log.summary, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = GrandSoniqTextPrimary)
                                Text(
                                    "${log.targetType} · ${log.actorEmail.ifBlank { log.actorRoles.joinToString(",") }}",
                                    fontSize = 11.sp,
                                    color = GrandSoniqTextMuted
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// region Live Preview Cards, Autocomplete & Participating Artists Helpers

@Composable
private fun ArtistAutocompleteField(
    artists: List<Artist>,
    label: String,
    selectedArtistId: String? = null,
    excludeIds: Set<String> = emptySet(),
    clearQueryOnPick: Boolean = false,
    onSelectArtist: (Artist) -> Unit,
    onCreateArtistFromQuery: ((String) -> Unit)? = null
) {
    var query by remember { mutableStateOf("") }
    var expandedWhenEmpty by remember { mutableStateOf(false) }
    val selectedArtist = remember(selectedArtistId, artists) {
        selectedArtistId?.takeIf { it.isNotBlank() }?.let { id -> artists.firstOrNull { it.id == id } }
    }
    val suggestions = remember(query, artists, excludeIds) {
        ArtistSearchMatcher.suggestArtists(
            query = query,
            artists = artists,
            excludeIds = excludeIds,
            limit = 6
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (selectedArtist != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(GrandSoniqAccent.copy(alpha = 0.12f))
                    .border(1.dp, GrandSoniqAccent.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                    .clickable { expandedWhenEmpty = !expandedWhenEmpty }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GrandSoniqArtwork(
                    url = selectedArtist.avatarUrl,
                    modifier = Modifier.size(28.dp),
                    shape = CircleShape,
                    fallbackIcon = GrandSoniqIcons.Person
                )
                Text(
                    text = selectedArtist.name,
                    color = GrandSoniqTextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (selectedArtist.isVerified) {
                    Icon(GrandSoniqIcons.Verified, contentDescription = null, tint = GrandSoniqAccent, modifier = Modifier.size(14.dp))
                }
                StatusBadge(label = stringResource(R.string.gov_artist_role_primary), isPositive = true)
            }
        }

        OutlinedTextField(
            value = query,
            onValueChange = {
                query = it
                expandedWhenEmpty = true
            },
            label = { Text(label, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            singleLine = true,
            leadingIcon = {
                Icon(GrandSoniqIcons.Search, contentDescription = null, tint = GrandSoniqTextMuted, modifier = Modifier.size(18.dp))
            },
            trailingIcon = if (query.isNotEmpty()) {
                {
                    IconButton(onClick = { query = "" }) {
                        Icon(GrandSoniqIcons.Close, contentDescription = null, tint = GrandSoniqTextMuted, modifier = Modifier.size(16.dp))
                    }
                }
            } else {
                {
                    IconButton(onClick = { expandedWhenEmpty = !expandedWhenEmpty }) {
                        Icon(GrandSoniqIcons.ArrowDropDown, contentDescription = null, tint = GrandSoniqAccent, modifier = Modifier.size(18.dp))
                    }
                }
            },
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
            modifier = Modifier.fillMaxWidth()
        )

        val trimmedQuery = query.trim()
        val canCreateCustom = onCreateArtistFromQuery != null &&
            trimmedQuery.length >= 2 &&
            ArtistSearchMatcher.findExactMatch(trimmedQuery, artists) == null
        val shouldShowList = query.isNotBlank() || expandedWhenEmpty
        if (shouldShowList) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(GrandSoniqBackground)
                    .border(1.dp, GrandSoniqDivider, RoundedCornerShape(12.dp))
            ) {
                if (suggestions.isEmpty() && !canCreateCustom) {
                    Text(
                        text = stringResource(R.string.gov_artist_no_match),
                        color = GrandSoniqTextMuted,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(12.dp)
                    )
                } else {
                    suggestions.forEachIndexed { idx, art ->
                        if (idx > 0) HorizontalDivider(color = GrandSoniqDivider)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelectArtist(art)
                                    if (clearQueryOnPick) query = "" else query = art.name
                                    expandedWhenEmpty = false
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            GrandSoniqArtwork(
                                url = art.avatarUrl,
                                modifier = Modifier.size(32.dp),
                                shape = CircleShape,
                                fallbackIcon = GrandSoniqIcons.Person
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = art.name,
                                        color = GrandSoniqTextPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (art.isVerified) {
                                        Icon(GrandSoniqIcons.Verified, contentDescription = null, tint = GrandSoniqAccent, modifier = Modifier.size(13.dp))
                                    }
                                }
                                if (art.bio.isNotBlank()) {
                                    Text(
                                        text = art.bio,
                                        color = GrandSoniqTextMuted,
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Icon(
                                imageVector = if (art.id == selectedArtistId) GrandSoniqIcons.CheckCircle else GrandSoniqIcons.AddCircle,
                                contentDescription = null,
                                tint = GrandSoniqAccent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    if (canCreateCustom) {
                        if (suggestions.isNotEmpty()) HorizontalDivider(color = GrandSoniqDivider)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onCreateArtistFromQuery.invoke(trimmedQuery)
                                    query = ""
                                    expandedWhenEmpty = false
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = GrandSoniqIcons.AddCircle,
                                contentDescription = null,
                                tint = GrandSoniqAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.gov_pub_create_artist_option, trimmedQuery),
                                color = GrandSoniqAccent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ParticipatingArtistsPicker(
    label: String,
    allArtists: List<Artist>,
    selectedArtistIds: List<String>,
    lockedPrimaryArtist: Artist? = null,
    allowReorderPrimary: Boolean = true,
    onSelectedArtistIdsChange: (List<String>) -> Unit,
    onCreateArtistFromQuery: ((String) -> Unit)? = null
) {
    val selectedExtraArtists = remember(selectedArtistIds, allArtists, lockedPrimaryArtist?.id) {
        selectedArtistIds
            .filter { it.isNotBlank() && it != lockedPrimaryArtist?.id }
            .mapNotNull { id -> allArtists.firstOrNull { it.id == id } }
    }
    val orderedArtists = remember(lockedPrimaryArtist, selectedExtraArtists) {
        buildList {
            if (lockedPrimaryArtist != null) add(lockedPrimaryArtist)
            addAll(selectedExtraArtists)
        }
    }
    val excludeIds = remember(lockedPrimaryArtist?.id, selectedArtistIds) {
        buildSet {
            lockedPrimaryArtist?.id?.takeIf { it.isNotBlank() }?.let(::add)
            selectedArtistIds.filter { it.isNotBlank() }.forEach(::add)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PickerLabelText(label)
        if (orderedArtists.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                orderedArtists.forEachIndexed { idx, art ->
                    val isLockedPrimary = lockedPrimaryArtist != null && idx == 0
                    val isPrimary = idx == 0
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(GrandSoniqBackground)
                            .border(
                                1.dp,
                                if (isPrimary) GrandSoniqAccent.copy(alpha = 0.45f) else GrandSoniqDivider,
                                RoundedCornerShape(10.dp)
                            )
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GrandSoniqArtwork(
                            url = art.avatarUrl,
                            modifier = Modifier.size(30.dp),
                            shape = CircleShape,
                            fallbackIcon = GrandSoniqIcons.Person
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = art.name,
                                    color = GrandSoniqTextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (art.isVerified) {
                                    Icon(GrandSoniqIcons.Verified, contentDescription = null, tint = GrandSoniqAccent, modifier = Modifier.size(13.dp))
                                }
                            }
                            StatusBadge(
                                label = stringResource(if (isPrimary) R.string.gov_artist_role_primary else R.string.gov_artist_role_featured),
                                isPositive = isPrimary
                            )
                        }
                        if (allowReorderPrimary && !isPrimary) {
                            TextButton(
                                onClick = {
                                    val reordered = listOf(art.id) + selectedArtistIds.filter { it != art.id }
                                    onSelectedArtistIdsChange(reordered)
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.gov_artist_make_primary),
                                    color = GrandSoniqAccent,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        if (!isLockedPrimary) {
                            IconButton(
                                onClick = {
                                    onSelectedArtistIdsChange(selectedArtistIds.filter { it != art.id })
                                },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(GrandSoniqIcons.Close, contentDescription = null, tint = GrandSoniqTextMuted, modifier = Modifier.size(15.dp))
                            }
                        }
                    }
                }
            }
        }
        ArtistAutocompleteField(
            artists = allArtists,
            label = stringResource(R.string.gov_artist_search_hint),
            excludeIds = excludeIds,
            clearQueryOnPick = true,
            onSelectArtist = { picked ->
                onSelectedArtistIdsChange((selectedArtistIds + picked.id).distinct())
            },
            onCreateArtistFromQuery = onCreateArtistFromQuery
        )
    }
}

@Composable
private fun SongParticipatingArtistsEditorCard(
    songs: List<Song>,
    artists: List<Artist>,
    preselectedSongId: String?,
    onSaveSongArtists: (songId: String, songTitle: String, artistIds: List<String>) -> Unit
) {
    var songQuery by remember { mutableStateOf("") }
    var selectedSongId by remember(preselectedSongId, songs) {
        mutableStateOf(preselectedSongId?.takeIf { sid -> songs.any { it.id == sid } } ?: songs.firstOrNull()?.id.orEmpty())
    }
    val selectedSong = remember(selectedSongId, songs) {
        songs.firstOrNull { it.id == selectedSongId }
    }
    var editedArtistIds by remember(selectedSong?.id, selectedSong?.artistIds) {
        mutableStateOf(selectedSong?.resolvedArtistIds().orEmpty())
    }

    val filteredSongs = remember(songs, songQuery) {
        val q = songQuery.trim().lowercase()
        if (q.isEmpty()) songs.take(15)
        else songs.filter {
            it.title.lowercase().contains(q) || it.artistName.lowercase().contains(q)
        }.take(15)
    }

    GovernanceSectionCard(title = stringResource(R.string.gov_song_artists_editor_header, songs.size)) {
        PickerLabelText(stringResource(R.string.gov_select_song_label))
        GovernanceField(
            value = songQuery,
            onValueChange = { songQuery = it },
            label = stringResource(R.string.gov_search_songs_hint),
            leadingIcon = GrandSoniqIcons.Search
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(filteredSongs, key = { it.id }) { song ->
                GovernanceChip(
                    label = if (song.artistName.isNotBlank()) "${song.title} · ${song.artistName}" else song.title,
                    selected = song.id == selectedSongId,
                    onClick = { selectedSongId = song.id }
                )
            }
        }
        if (selectedSong != null) {
            val previewArtistNames = remember(editedArtistIds, artists) {
                editedArtistIds.mapNotNull { aid -> artists.firstOrNull { it.id == aid }?.name }
                    .joinToString(", ")
                    .ifBlank { selectedSong.artistName }
            }
            SongSubmissionPreviewCard(
                title = selectedSong.title,
                artistName = previewArtistNames,
                genreName = selectedSong.genreID,
                albumName = null,
                coverUrl = selectedSong.coverUrl,
                durationMs = selectedSong.duration,
                audioDisplayName = ""
            )
            ParticipatingArtistsPicker(
                label = stringResource(R.string.gov_participating_artists_label),
                allArtists = artists,
                selectedArtistIds = editedArtistIds,
                allowReorderPrimary = true,
                onSelectedArtistIdsChange = { editedArtistIds = it }
            )
            if (editedArtistIds.isEmpty()) {
                Text(stringResource(R.string.gov_song_artists_required), fontSize = 11.sp, color = GrandSoniqError)
            }
            PrimaryActionButton(
                text = stringResource(R.string.gov_song_artists_save_btn),
                enabled = editedArtistIds.isNotEmpty(),
                onClick = {
                    onSaveSongArtists(selectedSong.id, selectedSong.title, editedArtistIds)
                }
            )
        } else {
            Text(stringResource(R.string.gov_queue_empty), fontSize = 12.sp, color = GrandSoniqTextMuted)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SongMultiPickerBlock(
    label: String,
    songs: List<Song>,
    selectedSongIds: List<String>,
    onSelectedSongIdsChange: (List<String>) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filteredSongs = remember(songs, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) songs.take(24)
        else songs.filter {
            it.title.lowercase().contains(q) || it.artistName.lowercase().contains(q)
        }.take(24)
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PickerLabelText(label)
        GovernanceField(
            value = query,
            onValueChange = { query = it },
            label = stringResource(R.string.gov_search_songs_hint),
            leadingIcon = GrandSoniqIcons.Search
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            filteredSongs.forEach { song ->
                val picked = song.id in selectedSongIds
                val chipLabel = if (song.artistName.isNotBlank()) {
                    "${if (picked) "✓ " else "+ "}${song.title} · ${song.artistName}"
                } else {
                    "${if (picked) "✓ " else "+ "}${song.title}"
                }
                GovernanceChip(
                    label = chipLabel,
                    selected = picked,
                    onClick = {
                        onSelectedSongIdsChange(
                            if (picked) selectedSongIds - song.id else selectedSongIds + song.id
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun TierPoliciesEditorCard(
    tierConfig: TierQuotaConfig,
    onUpdateTierPolicies: (TierQuotaConfig) -> Unit
) {
    var previewSecInput by remember(tierConfig.freePreviewSeconds) {
        mutableStateOf(tierConfig.freePreviewSeconds.toString())
    }
    var freeAiInput by remember(tierConfig.freeDailyAiPlaylistLimit) {
        mutableStateOf(tierConfig.freeDailyAiPlaylistLimit.toString())
    }
    var premAiInput by remember(tierConfig.premiumDailyAiPlaylistLimit) {
        mutableStateOf(tierConfig.premiumDailyAiPlaylistLimit.toString())
    }
    var skipLimitInput by remember(tierConfig.freeDailySkipLimit) {
        mutableStateOf(tierConfig.freeDailySkipLimit.toString())
    }
    var freeMusicDna by remember(tierConfig.freeCanUseMusicDna) {
        mutableStateOf(tierConfig.freeCanUseMusicDna)
    }

    GovernanceSectionCard(title = stringResource(R.string.gov_tiers_header)) {
        GovernanceField(
            value = previewSecInput,
            onValueChange = { previewSecInput = it.filter(Char::isDigit) },
            label = stringResource(R.string.gov_tiers_preview_sec)
        )
        GovernanceField(
            value = skipLimitInput,
            onValueChange = { skipLimitInput = it.filter(Char::isDigit) },
            label = stringResource(R.string.gov_tiers_skip_limit)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            GovernanceField(
                value = freeAiInput,
                onValueChange = { freeAiInput = it.filter(Char::isDigit) },
                label = stringResource(R.string.gov_tiers_free_ai),
                modifier = Modifier.weight(1f)
            )
            GovernanceField(
                value = premAiInput,
                onValueChange = { premAiInput = it.filter(Char::isDigit) },
                label = stringResource(R.string.gov_tiers_prem_ai),
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(
                    R.string.gov_tiers_free_dna_toggle,
                    stringResource(if (freeMusicDna) R.string.common_on else R.string.common_off)
                ),
                fontSize = 13.sp,
                color = GrandSoniqTextPrimary
            )
            Switch(
                checked = freeMusicDna,
                onCheckedChange = { freeMusicDna = it },
                colors = SwitchDefaults.colors(checkedThumbColor = GrandSoniqOnAccent, checkedTrackColor = GrandSoniqAccent)
            )
        }
        PrimaryActionButton(
            text = stringResource(R.string.gov_tiers_save_btn),
            onClick = {
                onUpdateTierPolicies(
                    tierConfig.copy(
                        freePreviewSeconds = previewSecInput.toIntOrNull() ?: tierConfig.freePreviewSeconds,
                        guestPreviewSeconds = previewSecInput.toIntOrNull() ?: tierConfig.guestPreviewSeconds,
                        freeDailySkipLimit = skipLimitInput.toIntOrNull() ?: tierConfig.freeDailySkipLimit,
                        freeDailyAiPlaylistLimit = freeAiInput.toIntOrNull() ?: tierConfig.freeDailyAiPlaylistLimit,
                        premiumDailyAiPlaylistLimit = premAiInput.toIntOrNull() ?: tierConfig.premiumDailyAiPlaylistLimit,
                        freeCanUseMusicDna = freeMusicDna
                    )
                )
            }
        )
    }
}

@Composable
private fun PickerLabelText(text: String) {
    Text(
        text = text,
        color = GrandSoniqTextMuted,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold
    )
}

@Composable
private fun AudioUploadStatusText(
    audioUrl: String,
    audioDisplayName: String,
    durationMs: Long,
    isUploading: Boolean
) {
    when {
        isUploading -> {
            Text(stringResource(R.string.gov_uploading_media), fontSize = 11.sp, color = GrandSoniqAccent)
        }
        audioUrl.isNotBlank() -> {
            val durStr = formatGovernanceDuration(durationMs)
            Text(
                text = stringResource(R.string.gov_audio_uploaded_status, audioDisplayName.ifBlank { "audio" }, durStr),
                fontSize = 11.sp,
                color = GrandSoniqAccent,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun ArtistProfilePreviewCard(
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
        ) {
            GrandSoniqArtwork(
                url = coverUrl,
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp),
                fallbackIcon = GrandSoniqIcons.Album
            )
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
            GrandSoniqArtwork(
                url = avatarUrl,
                modifier = Modifier.size(44.dp),
                shape = CircleShape,
                fallbackIcon = GrandSoniqIcons.Person
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = name.ifBlank { stringResource(R.string.gov_artist_new_name) },
                        color = GrandSoniqTextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (isVerified) {
                        Icon(GrandSoniqIcons.Verified, contentDescription = null, tint = GrandSoniqAccent, modifier = Modifier.size(14.dp))
                    }
                }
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
private fun SongSubmissionPreviewCard(
    title: String,
    artistName: String,
    genreName: String,
    albumName: String?,
    coverUrl: String,
    durationMs: Long,
    audioDisplayName: String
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
                Text(
                    text = stringResource(R.string.gov_preview_section_label),
                    color = GrandSoniqAccent,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold
                )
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
private fun AlbumSubmissionPreviewCard(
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
private fun EditorialPlaylistPreviewCard(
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
private fun HomeBannerPreviewCard(
    title: String,
    subtitle: String,
    imageUrl: String,
    targetType: String,
    targetName: String
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(120.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(GrandSoniqElevated)
            .border(1.dp, GrandSoniqDivider, RoundedCornerShape(14.dp))
    ) {
        GrandSoniqArtwork(
            url = imageUrl,
            modifier = Modifier.fillMaxSize(),
            shape = RoundedCornerShape(14.dp),
            fallbackIcon = GrandSoniqIcons.Album
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(Color.Black.copy(alpha = 0.78f), Color.Black.copy(alpha = 0.28f))
                    )
                )
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                StatusBadge(label = stringResource(R.string.gov_preview_section_label), isPositive = true)
                StatusBadge(label = if (targetName.isNotBlank()) "$targetType · $targetName" else targetType)
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title.ifBlank { stringResource(R.string.gov_banner_preview_placeholder_title) },
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle.ifBlank { stringResource(R.string.gov_banner_preview_placeholder_sub) },
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 12.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun formatGovernanceDuration(durationMs: Long): String {
    val totalSec = (durationMs / 1_000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}

private val DEFAULT_GENRES = listOf(
    "vpop" to "V-Pop",
    "pop" to "Pop",
    "ballad" to "Ballad",
    "rap" to "Rap / Hip-Hop",
    "rnb" to "R&B",
    "indie" to "Indie",
    "edm" to "EDM"
)

// endregion

@Composable
private fun GovernanceSectionCard(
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
private fun GovernanceItemCard(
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
private fun GovernanceChip(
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
private fun GovernanceKpiTile(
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
private fun GovernanceField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    leadingIcon: ImageVector? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        singleLine = singleLine,
        leadingIcon = leadingIcon?.let {
            { Icon(it, contentDescription = null, tint = GrandSoniqTextMuted, modifier = Modifier.size(18.dp)) }
        },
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
private fun PrimaryActionButton(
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
private fun StatusBadge(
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
private fun RoleGateNotice(message: String) {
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

// region Role Previews (@Preview)

private val previewCatalogSample = GovernanceCatalogOptions(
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

@Preview(showBackground = true, backgroundColor = 0xFF111514, name = "Artist Governance")
@Composable
private fun ArtistGovernanceSectionPreview() {
    val previewUser = User(
        uid = "artist_001",
        email = "artist@grandsoniq.com",
        adminRoles = listOf(AdminRole.ARTIST),
        managedArtistIds = listOf("a1"),
        accountStatus = "active"
    )
    GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
        Column(modifier = Modifier.background(GrandSoniqBackground).padding(16.dp)) {
            ArtistGovernanceSection(
                user = previewUser,
                summaries = listOf(
                    ArtistAnalyticsSummary(
                        artistId = "a1",
                        artistName = "Sơn Tùng M-TP",
                        bio = "Ca sĩ / Nhạc sĩ V-Pop",
                        isVerified = true,
                        totalSongs = 12,
                        approvedSongs = 10,
                        pendingSongs = 2,
                        totalAlbums = 3,
                        totalSongPlays = 1_250_000L
                    )
                ),
                submissions = listOf(
                    CatalogSubmission(
                        id = "s1",
                        type = "song",
                        title = "Chúng Ta Của Tương Lai",
                        artistName = "Sơn Tùng M-TP",
                        moderationStatus = ModerationStatus.PENDING,
                        playCount = 0L
                    )
                ),
                catalogOptions = previewCatalogSample,
                onUploadImage = { _, _ -> Result.success("") },
                onUploadAudio = { Result.success(UploadedAudioMedia("", 210_000L, "demo.mp3")) },
                onUpdateProfile = { _, _, _, _ -> },
                onSubmitSong = { _, _, _, _, _, _, _, _, _ -> },
                onUpdateSong = { _, _, _, _, _, _, _, _ -> },
                onSubmitAlbum = { _, _, _, _ -> }
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF111514, name = "Publisher Governance")
@Composable
private fun PublisherGovernanceSectionPreview() {
    val previewUser = User(
        uid = "pub_001",
        email = "publisher@grandsoniq.com",
        adminRoles = listOf(AdminRole.PUBLISHER),
        accountStatus = "active"
    )
    GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
        Column(modifier = Modifier.background(GrandSoniqBackground).padding(16.dp)) {
            PublisherGovernanceSection(
                user = previewUser,
                summaries = listOf(
                    PublisherAnalyticsSummary(
                        publisherId = "p1",
                        publisherName = "M-TP Entertainment",
                        status = PublisherStatus.ACTIVE,
                        totalSongs = 20,
                        approvedSongs = 18,
                        pendingSongs = 2,
                        totalAlbums = 4,
                        totalSongPlays = 5_400_000L
                    )
                ),
                submissions = emptyList(),
                catalogOptions = previewCatalogSample,
                onUploadImage = { _, _ -> Result.success("") },
                onUploadAudio = { Result.success(UploadedAudioMedia("", 210_000L, "demo.mp3")) },
                onSubmitSong = { _, _, _, _, _, _, _, _ -> },
                onSubmitAlbum = { _, _, _, _, _ -> },
                onUpdatePublisherName = { _, _ -> }
            )
        }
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
                onUpdateSongArtists = { _, _, _ -> },
                onSaveEditorialPlaylist = { _, _, _, _, _ -> },
                onDeleteEditorialPlaylist = {},
                onSaveBanner = { _, _, _, _, _, _, _ -> },
                onDeleteBanner = {},
                onUpdateTierPolicies = {},
                onResolveReport = { _, _ -> }
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF111514, name = "Admin Governance")
@Composable
private fun AdminGovernanceSectionPreview() {
    val previewUser = User(
        uid = "admin_001",
        email = "admin@grandsoniq.com",
        listeningTier = "premium",
        adminRoles = listOf(AdminRole.ADMIN),
        accountStatus = "active"
    )
    GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
        Column(modifier = Modifier.background(GrandSoniqBackground).padding(16.dp)) {
            AdminGovernanceSection(
                user = previewUser,
                tierConfig = TierQuotaConfig(freeDailySkipLimit = 6),
                managedUsers = listOf(previewUser),
                publishers = emptyList(),
                reports = emptyList(),
                subscriptions = emptyList(),
                paymentOrders = emptyList(),
                auditLogs = emptyList(),
                onUploadImage = { _, _ -> Result.success("") },
                onToggleLock = {},
                onToggleRole = { _, _ -> },
                onTogglePublisherStatus = {},
                onCreatePublisher = { _, _, _ -> },
                onUpdateTierPolicies = {},
                onResolveReport = {}
            )
        }
    }
}

// endregion
