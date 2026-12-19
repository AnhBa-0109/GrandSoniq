package ntu.ntth.grandsoniq.feature.governance.ui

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
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import ntu.ntth.grandsoniq.core.model.Subscription
import ntu.ntth.grandsoniq.core.model.User
import ntu.ntth.grandsoniq.core.ui.GrandSoniqArtwork
import ntu.ntth.grandsoniq.core.ui.icons.GrandSoniqIcons
import ntu.ntth.grandsoniq.feature.auth.ui.resolvePermissionDeniedMessage
import ntu.ntth.grandsoniq.feature.governance.data.AdminGovernanceService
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
    ARTISTS(R.string.gov_editor_sub_artists),
    EDITORIAL_PLAYLISTS(R.string.gov_editor_sub_playlists),
    BANNERS(R.string.gov_editor_sub_banners),
    REPORTS(R.string.gov_editor_sub_reports)
}

private enum class AdminSubSection(@param:StringRes val labelRes: Int) {
    USERS(R.string.gov_sub_users),
    PUBLISHERS(R.string.gov_sub_publishers),
    ARTISTS(R.string.gov_sub_artists),
    TIER_POLICIES(R.string.gov_sub_tiers),
    ORDERS_FEEDBACK(R.string.gov_sub_orders),
    AUDIT_LOGS(R.string.gov_sub_audit_logs)
}

/**
 * Màn hình Quản trị & Sáng tạo theo template chuẩn của GrandSoniq cho Artist, Editor, Admin và Publisher.
 */
@Composable
fun GovernanceScreen(
    user: User?,
    tierConfig: TierQuotaConfig,
    governanceService: AdminGovernanceService,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val resources by rememberUpdatedState(LocalResources.current)
    val summary = remember(user) { PermissionChecker.summarize(user) }
    val availableTabs = remember(summary) {
        buildList {
            if (PermissionChecker.check(user, AppPermission.VIEW_OWN_ARTIST_ANALYTICS).isAllowed) {
                add(GovernanceTab.ARTIST)
            }
            if (AdminRole.PUBLISHER in summary.adminRoles ||
                (AdminRole.ADMIN in summary.adminRoles && summary.representedPublishers.isNotEmpty())
            ) {
                add(GovernanceTab.PUBLISHER)
            }
            if (PermissionChecker.check(user, AppPermission.REVIEW_SUBMISSIONS).isAllowed) {
                add(GovernanceTab.EDITOR)
            }
            if (PermissionChecker.check(user, AppPermission.MANAGE_USERS_AND_ROLES).isAllowed) {
                add(GovernanceTab.ADMIN)
            }
        }.ifEmpty { listOf(GovernanceTab.ARTIST) }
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
    val scope = rememberCoroutineScope()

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

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(GrandSoniqBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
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

        statusMessage?.let { (ok, msg) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (ok) GrandSoniqAccent.copy(alpha = 0.14f) else GrandSoniqError.copy(alpha = 0.14f))
                    .border(
                        1.dp,
                        if (ok) GrandSoniqAccent.copy(alpha = 0.45f) else GrandSoniqError.copy(alpha = 0.45f),
                        RoundedCornerShape(12.dp)
                    )
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (ok) GrandSoniqIcons.CheckCircle else GrandSoniqIcons.Error,
                    contentDescription = null,
                    tint = if (ok) GrandSoniqAccent else GrandSoniqError,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = msg,
                    color = if (ok) GrandSoniqAccent else GrandSoniqError,
                    fontSize = 12.sp,
                    modifier = Modifier.weight(1f)
                )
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
                        onSubmitSong = { artistId, title, genreId, audioUrl, coverUrl ->
                            scope.launch {
                                isBusy = true
                                governanceService.submitArtistSong(artistId, title, genreId, audioUrl, coverUrl)
                                    .onSuccess { songId ->
                                        statusMessage = true to resources.getString(R.string.gov_song_submitted, songId)
                                        refreshNonce++
                                    }
                                    .onFailure { statusMessage = false to (it.localizedMessage ?: resources.getString(R.string.gov_submit_song_failed)) }
                                isBusy = false
                            }
                        },
                        onUpdateSong = { songId, title, genreId, audioUrl, coverUrl ->
                            scope.launch {
                                isBusy = true
                                governanceService.updateArtistSong(songId, title, genreId, audioUrl, coverUrl)
                                    .onSuccess {
                                        statusMessage = true to resources.getString(R.string.gov_artist_song_updated, title)
                                        refreshNonce++
                                    }
                                    .onFailure { statusMessage = false to (it.localizedMessage ?: resources.getString(R.string.gov_update_failed)) }
                                isBusy = false
                            }
                        },
                        onSubmitAlbum = { artistId, title, coverUrl ->
                            scope.launch {
                                isBusy = true
                                governanceService.submitArtistAlbum(artistId, title, coverUrl)
                                    .onSuccess { albumId ->
                                        statusMessage = true to resources.getString(R.string.gov_album_submitted, albumId)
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
                        onSubmitSong = { pubId, artistId, title, genreId, audioUrl, coverUrl ->
                            scope.launch {
                                isBusy = true
                                governanceService.submitSongForReview(pubId, artistId, title, genreId, audioUrl, coverUrl)
                                    .onSuccess { songId ->
                                        statusMessage = true to resources.getString(R.string.gov_song_submitted, songId)
                                        refreshNonce++
                                    }
                                    .onFailure { statusMessage = false to (it.localizedMessage ?: resources.getString(R.string.gov_submit_song_failed)) }
                                isBusy = false
                            }
                        },
                        onSubmitAlbum = { pubId, artistId, title, coverUrl ->
                            scope.launch {
                                isBusy = true
                                governanceService.submitAlbumForReview(pubId, artistId, title, coverUrl)
                                    .onSuccess { albumId ->
                                        statusMessage = true to resources.getString(R.string.gov_album_submitted, albumId)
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
                        }
                    )

                    GovernanceTab.EDITOR -> EditorGovernanceSection(
                        user = user,
                        queue = moderationQueue,
                        artists = managedArtists,
                        editorialPlaylists = editorialPlaylists,
                        homeBanners = homeBanners,
                        reports = feedbackReports,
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
                        onSaveEditorialPlaylist = { id, name, desc, songIdsRaw ->
                            scope.launch {
                                isBusy = true
                                val ids = songIdsRaw.split(",").map { it.trim() }.filter { it.isNotBlank() }
                                governanceService.upsertEditorialPlaylist(id, name, desc, "", true, ids)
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
                        onResolveReport = { rep, note ->
                            scope.launch {
                                isBusy = true
                                governanceService.handleFeedbackReport(rep.id, ReportStatus.RESOLVED, note)
                                    .onSuccess {
                                        statusMessage = true to resources.getString(R.string.gov_report_resolved, rep.id)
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
                        artists = managedArtists,
                        reports = feedbackReports,
                        subscriptions = subscriptions,
                        paymentOrders = paymentOrders,
                        auditLogs = auditLogs,
                        onToggleLock = { target ->
                            scope.launch {
                                isBusy = true
                                val lockNext = target.accountStatus != "locked"
                                governanceService.setAccountLocked(
                                    target.uid,
                                    locked = lockNext,
                                    reason = if (lockNext) resources.getString(R.string.gov_lock_reason_default) else ""
                                ).onSuccess {
                                    val accountLabel = target.email.ifBlank { target.uid }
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
                                        statusMessage = true to resources.getString(R.string.gov_roles_updated, target.email.ifBlank { target.uid })
                                        refreshNonce++
                                    }
                                    .onFailure { statusMessage = false to (it.localizedMessage ?: resources.getString(R.string.gov_roles_failed)) }
                                isBusy = false
                            }
                        },
                        onLinkArtistId = { target, artistId ->
                            scope.launch {
                                isBusy = true
                                val nextRoles = (target.adminRoles + AdminRole.ARTIST).toSet()
                                val nextArtists = (target.managedArtistIds + artistId.trim()).filter { it.isNotBlank() }.distinct()
                                governanceService.updateUserRoles(target.uid, nextRoles, nextArtists)
                                    .onSuccess {
                                        statusMessage = true to resources.getString(R.string.gov_roles_updated, target.email.ifBlank { target.uid })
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
                        onCreatePublisher = { name, repUid ->
                            scope.launch {
                                isBusy = true
                                governanceService.upsertPublisher(null, name, repUid, "", isVerified = false, status = PublisherStatus.ACTIVE)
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
                        onSaveArtist = { id, name, bio, verified ->
                            scope.launch {
                                isBusy = true
                                governanceService.upsertArtist(id, name, bio, "", "", verified)
                                    .onSuccess {
                                        statusMessage = true to resources.getString(R.string.gov_artist_saved, name)
                                        refreshNonce++
                                    }
                                    .onFailure { statusMessage = false to (it.localizedMessage ?: resources.getString(R.string.gov_save_failed)) }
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
                                        statusMessage = true to resources.getString(R.string.gov_report_resolved, rep.id)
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
    onUpdateProfile: (artistId: String, bio: String, avatarUrl: String, coverUrl: String) -> Unit,
    onSubmitSong: (artistId: String, title: String, genreId: String, audioUrl: String, coverUrl: String) -> Unit,
    onUpdateSong: (songId: String, title: String, genreId: String, audioUrl: String, coverUrl: String) -> Unit,
    onSubmitAlbum: (artistId: String, title: String, coverUrl: String) -> Unit
) {
    val context = LocalContext.current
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
    var editingSongId by remember { mutableStateOf<String?>(null) }
    var albumTitle by remember { mutableStateOf("") }
    var genreId by remember { mutableStateOf("vpop") }
    var audioUrl by remember { mutableStateOf("https://www.soundhelix.com/examples/mp3/SoundHelix-Song-1.mp3") }
    var itemCoverUrl by remember { mutableStateOf("") }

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
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = selectedArtist.artistName,
                        color = GrandSoniqTextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "ID: ${selectedArtist.artistId}",
                        color = GrandSoniqTextMuted,
                        fontSize = 11.sp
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

        // 2. Hồ sơ Nghệ sĩ
        GovernanceSectionCard(title = stringResource(R.string.gov_artist_profile_section)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GrandSoniqArtwork(
                    url = coverUrlInput.ifBlank { selectedArtist.coverUrl },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(92.dp),
                    shape = RoundedCornerShape(12.dp),
                    fallbackIcon = GrandSoniqIcons.Album
                )
            }
            GovernanceField(
                value = bioInput,
                onValueChange = { bioInput = it },
                label = stringResource(R.string.gov_artist_bio),
                singleLine = false
            )
            GovernanceField(
                value = avatarUrlInput,
                onValueChange = { avatarUrlInput = it },
                label = stringResource(R.string.gov_artist_avatar_url_label)
            )
            GovernanceField(
                value = coverUrlInput,
                onValueChange = { coverUrlInput = it },
                label = stringResource(R.string.gov_artist_cover_url_label)
            )
            PrimaryActionButton(
                text = stringResource(R.string.gov_artist_profile_update_btn),
                onClick = { onUpdateProfile(selectedArtist.artistId, bioInput, avatarUrlInput, coverUrlInput) }
            )
        }

        // 3. Đăng & chỉnh sửa bài hát / album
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
                GovernanceField(
                    value = songTitle,
                    onValueChange = { songTitle = it },
                    label = stringResource(R.string.gov_song_title_label)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    GovernanceField(
                        value = genreId,
                        onValueChange = { genreId = it },
                        label = stringResource(R.string.gov_genre_id_label),
                        modifier = Modifier.weight(1f)
                    )
                    GovernanceField(
                        value = itemCoverUrl,
                        onValueChange = { itemCoverUrl = it },
                        label = stringResource(R.string.gov_artist_cover_url_label),
                        modifier = Modifier.weight(1f)
                    )
                }
                GovernanceField(
                    value = audioUrl,
                    onValueChange = { audioUrl = it },
                    label = stringResource(R.string.gov_artist_audio_url_label)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    PrimaryActionButton(
                        text = stringResource(if (editingSongId != null) R.string.gov_artist_edit_song_btn else R.string.gov_submit_song_btn),
                        onClick = {
                            if (songTitle.isNotBlank()) {
                                val activeEditId = editingSongId
                                if (activeEditId != null) {
                                    onUpdateSong(activeEditId, songTitle, genreId, audioUrl, itemCoverUrl)
                                    editingSongId = null
                                } else {
                                    onSubmitSong(selectedArtist.artistId, songTitle, genreId, audioUrl, itemCoverUrl)
                                }
                                songTitle = ""
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                    if (editingSongId != null) {
                        OutlinedButton(
                            onClick = {
                                editingSongId = null
                                songTitle = ""
                            },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(stringResource(R.string.gov_artist_cancel_edit), fontSize = 12.sp, color = GrandSoniqTextMuted)
                        }
                    }
                }
            } else {
                GovernanceField(
                    value = albumTitle,
                    onValueChange = { albumTitle = it },
                    label = stringResource(R.string.gov_album_title_label)
                )
                GovernanceField(
                    value = itemCoverUrl,
                    onValueChange = { itemCoverUrl = it },
                    label = stringResource(R.string.gov_artist_cover_url_label)
                )
                PrimaryActionButton(
                    text = stringResource(R.string.gov_submit_album_btn),
                    onClick = {
                        if (albumTitle.isNotBlank()) {
                            onSubmitAlbum(selectedArtist.artistId, albumTitle, itemCoverUrl)
                            albumTitle = ""
                        }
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
                                    text = "${sub.type.uppercase()} · plays=${sub.playCount}",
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
                            IconButton(onClick = {
                                songMode = true
                                editingSongId = sub.id
                                songTitle = sub.title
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
    onSubmitSong: (publisherId: String, artistId: String, title: String, genreId: String, audioUrl: String, coverUrl: String) -> Unit,
    onSubmitAlbum: (publisherId: String, artistId: String, title: String, coverUrl: String) -> Unit,
    onUpdatePublisherName: (publisherId: String, newName: String) -> Unit
) {
    val context = LocalContext.current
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
    var songTitle by remember { mutableStateOf("") }
    var albumTitle by remember { mutableStateOf("") }
    var artistId by remember { mutableStateOf("art_son_tung_m_tp") }
    var genreId by remember { mutableStateOf("vpop") }
    var audioUrl by remember { mutableStateOf("https://www.soundhelix.com/examples/mp3/SoundHelix-Song-1.mp3") }
    var coverUrl by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        GovernanceSectionCard(title = selectedPub.publisherName) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "ID: ${selectedPub.publisherId}",
                    color = GrandSoniqTextMuted,
                    fontSize = 11.sp
                )
                StatusBadge(
                    label = stringResource(selectedPub.status.displayNameRes),
                    isPositive = selectedPub.status == PublisherStatus.ACTIVE,
                    isError = selectedPub.status != PublisherStatus.ACTIVE
                )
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
            if (selectedPub.status != PublisherStatus.ACTIVE) {
                RoleGateNotice(stringResource(R.string.gov_pub_suspended_notice))
            }
            GovernanceField(
                value = pubNameInput,
                onValueChange = { pubNameInput = it },
                label = stringResource(R.string.gov_pub_name_label)
            )
            OutlinedButton(
                onClick = { onUpdatePublisherName(selectedPub.publisherId, pubNameInput) },
                enabled = selectedPub.status == PublisherStatus.ACTIVE,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.gov_pub_update_btn), fontSize = 12.sp, color = GrandSoniqTextPrimary)
            }
        }

        GovernanceSectionCard(title = stringResource(R.string.gov_pub_submit_header)) {
            GovernanceField(
                value = songTitle,
                onValueChange = { songTitle = it },
                label = stringResource(R.string.gov_song_title_label)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                GovernanceField(
                    value = artistId,
                    onValueChange = { artistId = it },
                    label = stringResource(R.string.gov_artist_id_label),
                    modifier = Modifier.weight(1f)
                )
                GovernanceField(
                    value = genreId,
                    onValueChange = { genreId = it },
                    label = stringResource(R.string.gov_genre_id_label),
                    modifier = Modifier.weight(1f)
                )
            }
            PrimaryActionButton(
                text = stringResource(R.string.gov_submit_song_btn),
                enabled = selectedPub.status == PublisherStatus.ACTIVE,
                onClick = {
                    if (songTitle.isNotBlank()) {
                        onSubmitSong(selectedPub.publisherId, artistId, songTitle, genreId, audioUrl, coverUrl)
                        songTitle = ""
                    }
                }
            )
            HorizontalDivider(color = GrandSoniqDivider)
            GovernanceField(
                value = albumTitle,
                onValueChange = { albumTitle = it },
                label = stringResource(R.string.gov_album_title_label)
            )
            OutlinedButton(
                onClick = {
                    if (albumTitle.isNotBlank()) {
                        onSubmitAlbum(selectedPub.publisherId, artistId, albumTitle, coverUrl)
                        albumTitle = ""
                    }
                },
                enabled = selectedPub.status == PublisherStatus.ACTIVE,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.gov_submit_album_btn), fontSize = 12.sp, color = GrandSoniqTextPrimary)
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
    queue: List<CatalogSubmission>,
    artists: List<Artist>,
    editorialPlaylists: List<Playlist>,
    homeBanners: List<HomeBanner>,
    reports: List<FeedbackReport>,
    onReview: (CatalogSubmission, ModerationStatus, String) -> Unit,
    onSaveArtist: (id: String?, name: String, bio: String, avatarUrl: String, coverUrl: String, verified: Boolean) -> Unit,
    onSaveEditorialPlaylist: (id: String?, name: String, desc: String, songIdsRaw: String) -> Unit,
    onDeleteEditorialPlaylist: (id: String) -> Unit,
    onSaveBanner: (id: String?, title: String, subtitle: String, imageUrl: String, targetType: String, targetId: String, isActive: Boolean) -> Unit,
    onDeleteBanner: (id: String) -> Unit,
    onResolveReport: (FeedbackReport, String) -> Unit
) {
    val context = LocalContext.current
    val canReview = PermissionChecker.check(user, AppPermission.REVIEW_SUBMISSIONS)
    if (canReview is PermissionCheckResult.Denied) {
        RoleGateNotice(resolvePermissionDeniedMessage(context, canReview))
        return
    }

    var subSection by remember { mutableStateOf(EditorSubSection.QUEUE) }
    var rejectNoteInput by remember { mutableStateOf("") }

    var editingArtistId by remember { mutableStateOf<String?>(null) }
    var artistName by remember { mutableStateOf("") }
    var artistBio by remember { mutableStateOf("") }
    var artistAvatar by remember { mutableStateOf("") }
    var artistVerified by remember { mutableStateOf(false) }

    var editingPlaylistId by remember { mutableStateOf<String?>(null) }
    var editorialName by remember { mutableStateOf("") }
    var editorialDesc by remember { mutableStateOf("") }
    var editorialSongIds by remember { mutableStateOf("") }

    var editingBannerId by remember { mutableStateOf<String?>(null) }
    var bannerTitle by remember { mutableStateOf("") }
    var bannerSubtitle by remember { mutableStateOf("") }
    var bannerImageUrl by remember { mutableStateOf("") }
    var bannerTargetType by remember { mutableStateOf("playlist") }
    var bannerTargetId by remember { mutableStateOf("") }
    var bannerIsActive by remember { mutableStateOf(true) }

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
                                            item.publisherName.ifBlank { item.artistName.ifBlank { item.publisherId } },
                                            fontSize = 11.sp,
                                            color = GrandSoniqTextMuted
                                        )
                                        if (item.submittedByUid.isNotBlank()) {
                                            Text(
                                                stringResource(R.string.gov_submitter_format, item.submittedByUid),
                                                fontSize = 10.sp,
                                                color = GrandSoniqTextMuted
                                            )
                                        }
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
                                } else {
                                    Text(stringResource(R.string.gov_self_submitted), fontSize = 11.sp, color = GrandSoniqError)
                                }
                            }
                        }
                    }
                }
            }

            EditorSubSection.ARTISTS -> {
                GovernanceSectionCard(title = stringResource(R.string.gov_artists_editor_header, artists.size)) {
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
                    GovernanceField(
                        value = artistAvatar,
                        onValueChange = { artistAvatar = it },
                        label = stringResource(R.string.gov_artist_avatar_url_label)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        PrimaryActionButton(
                            text = stringResource(R.string.gov_artist_add_btn),
                            onClick = {
                                if (artistName.isNotBlank()) {
                                    onSaveArtist(editingArtistId, artistName, artistBio, artistAvatar, "", artistVerified)
                                    editingArtistId = null
                                    artistName = ""
                                    artistBio = ""
                                    artistAvatar = ""
                                    artistVerified = false
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                        if (editingArtistId != null) {
                            OutlinedButton(
                                onClick = {
                                    editingArtistId = null
                                    artistName = ""
                                    artistBio = ""
                                    artistAvatar = ""
                                },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(stringResource(R.string.gov_artist_cancel_edit), fontSize = 12.sp, color = GrandSoniqTextMuted)
                            }
                        }
                    }
                    artists.forEach { art ->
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
                                    Text("id=${art.id}", fontSize = 11.sp, color = GrandSoniqTextMuted)
                                }
                                IconButton(onClick = {
                                    editingArtistId = art.id
                                    artistName = art.name
                                    artistBio = art.bio
                                    artistAvatar = art.avatarUrl
                                    artistVerified = art.isVerified
                                }) {
                                    Icon(GrandSoniqIcons.Edit, contentDescription = stringResource(R.string.gov_edit_item), tint = GrandSoniqAccent, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }

            EditorSubSection.EDITORIAL_PLAYLISTS -> {
                GovernanceSectionCard(title = stringResource(R.string.gov_editorial_header, editorialPlaylists.size)) {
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
                    GovernanceField(
                        value = editorialSongIds,
                        onValueChange = { editorialSongIds = it },
                        label = stringResource(R.string.gov_editorial_song_ids_label)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        PrimaryActionButton(
                            text = stringResource(R.string.gov_editorial_save_btn),
                            onClick = {
                                if (editorialName.isNotBlank()) {
                                    onSaveEditorialPlaylist(editingPlaylistId, editorialName, editorialDesc, editorialSongIds)
                                    editingPlaylistId = null
                                    editorialName = ""
                                    editorialDesc = ""
                                    editorialSongIds = ""
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                        if (editingPlaylistId != null) {
                            OutlinedButton(
                                onClick = {
                                    editingPlaylistId = null
                                    editorialName = ""
                                    editorialDesc = ""
                                    editorialSongIds = ""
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
                                Icon(GrandSoniqIcons.PlaylistPlay, contentDescription = null, tint = GrandSoniqAccent, modifier = Modifier.size(22.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(pl.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = GrandSoniqTextPrimary)
                                    Text("${pl.songIds.size} · id=${pl.id}", fontSize = 11.sp, color = GrandSoniqTextMuted)
                                }
                                IconButton(onClick = {
                                    editingPlaylistId = pl.id
                                    editorialName = pl.name
                                    editorialDesc = pl.description
                                    editorialSongIds = pl.songIds.joinToString(",")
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
                GovernanceSectionCard(title = stringResource(R.string.gov_banners_header, homeBanners.size)) {
                    if (bannerImageUrl.isNotBlank()) {
                        GrandSoniqArtwork(
                            url = bannerImageUrl,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(100.dp),
                            shape = RoundedCornerShape(12.dp),
                            fallbackIcon = GrandSoniqIcons.Album
                        )
                    }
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
                    GovernanceField(
                        value = bannerImageUrl,
                        onValueChange = { bannerImageUrl = it },
                        label = stringResource(R.string.gov_banner_image_url_label)
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("playlist", "album", "artist", "song").forEach { type ->
                            GovernanceChip(
                                label = type,
                                selected = bannerTargetType == type,
                                onClick = { bannerTargetType = type }
                            )
                        }
                    }
                    GovernanceField(
                        value = bannerTargetId,
                        onValueChange = { bannerTargetId = it },
                        label = stringResource(R.string.gov_banner_target_id_label)
                    )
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
                            onClick = {
                                if (bannerTitle.isNotBlank()) {
                                    onSaveBanner(editingBannerId, bannerTitle, bannerSubtitle, bannerImageUrl, bannerTargetType, bannerTargetId, bannerIsActive)
                                    editingBannerId = null
                                    bannerTitle = ""
                                    bannerSubtitle = ""
                                    bannerImageUrl = ""
                                    bannerTargetId = ""
                                    bannerIsActive = true
                                }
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
                                    Text("${banner.targetType}:${banner.targetId}", fontSize = 11.sp, color = GrandSoniqTextMuted)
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
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminGovernanceSection(
    user: User?,
    tierConfig: TierQuotaConfig,
    managedUsers: List<User>,
    publishers: List<Publisher>,
    artists: List<Artist>,
    reports: List<FeedbackReport>,
    subscriptions: List<Subscription>,
    paymentOrders: List<PaymentOrderRecord>,
    auditLogs: List<AuditLogEntry>,
    onToggleLock: (User) -> Unit,
    onToggleRole: (User, AdminRole) -> Unit,
    onLinkArtistId: (User, String) -> Unit,
    onTogglePublisherStatus: (Publisher) -> Unit,
    onCreatePublisher: (name: String, representativeUid: String) -> Unit,
    onUpdateTierPolicies: (TierQuotaConfig) -> Unit,
    onSaveArtist: (id: String?, name: String, bio: String, verified: Boolean) -> Unit,
    onResolveReport: (FeedbackReport) -> Unit
) {
    val context = LocalContext.current
    val canAdmin = PermissionChecker.check(user, AppPermission.MANAGE_USERS_AND_ROLES)
    if (canAdmin is PermissionCheckResult.Denied) {
        RoleGateNotice(resolvePermissionDeniedMessage(context, canAdmin))
        return
    }

    var section by remember { mutableStateOf(AdminSubSection.USERS) }
    var userSearchQuery by remember { mutableStateOf("") }
    var logSearchQuery by remember { mutableStateOf("") }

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
                val filteredUsers = remember(managedUsers, userSearchQuery) {
                    val q = userSearchQuery.trim().lowercase()
                    if (q.isEmpty()) managedUsers
                    else managedUsers.filter {
                        it.email.lowercase().contains(q) ||
                            it.displayName.lowercase().contains(q) ||
                            it.uid.lowercase().contains(q)
                    }
                }
                GovernanceSectionCard(title = stringResource(R.string.gov_users_header, filteredUsers.size)) {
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
                                            target.email.ifBlank { target.displayName.ifBlank { target.uid } },
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = GrandSoniqTextPrimary
                                        )
                                        Text(
                                            "uid=${target.uid} · tier=${target.listeningTier}",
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
                                var linkArtistInput by remember(target.uid, target.managedArtistIds) {
                                    mutableStateOf(target.managedArtistIds.firstOrNull().orEmpty())
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    GovernanceField(
                                        value = linkArtistInput,
                                        onValueChange = { linkArtistInput = it },
                                        label = stringResource(R.string.gov_managed_artist_id_label),
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedButton(
                                        onClick = {
                                            if (linkArtistInput.isNotBlank()) {
                                                onLinkArtistId(target, linkArtistInput)
                                            }
                                        },
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text(stringResource(R.string.gov_assign_artist_link_btn), fontSize = 11.sp, color = GrandSoniqAccent)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            AdminSubSection.PUBLISHERS -> {
                var newPubName by remember { mutableStateOf("") }
                var newRepUid by remember { mutableStateOf("") }
                GovernanceSectionCard(title = stringResource(R.string.gov_pubs_header, publishers.size)) {
                    GovernanceField(
                        value = newPubName,
                        onValueChange = { newPubName = it },
                        label = stringResource(R.string.gov_pub_name_label)
                    )
                    GovernanceField(
                        value = newRepUid,
                        onValueChange = { newRepUid = it },
                        label = stringResource(R.string.gov_pub_rep_uid_label)
                    )
                    PrimaryActionButton(
                        text = stringResource(R.string.gov_pub_create_btn),
                        onClick = {
                            if (newPubName.isNotBlank() && newRepUid.isNotBlank()) {
                                onCreatePublisher(newPubName, newRepUid)
                                newPubName = ""
                                newRepUid = ""
                            }
                        }
                    )
                    publishers.forEach { pub ->
                        GovernanceItemCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${pub.name} ${if (pub.isVerified) "✓" else ""}", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = GrandSoniqTextPrimary)
                                    Text("rep_uid=${pub.representativeUid} · ${stringResource(pub.status.displayNameRes)}", fontSize = 11.sp, color = GrandSoniqTextMuted)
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

            AdminSubSection.ARTISTS -> {
                var newArtistName by remember { mutableStateOf("") }
                var newArtistBio by remember { mutableStateOf("") }
                GovernanceSectionCard(title = stringResource(R.string.gov_artists_admin_header, artists.size)) {
                    GovernanceField(
                        value = newArtistName,
                        onValueChange = { newArtistName = it },
                        label = stringResource(R.string.gov_artist_new_name)
                    )
                    GovernanceField(
                        value = newArtistBio,
                        onValueChange = { newArtistBio = it },
                        label = stringResource(R.string.gov_artist_bio_short)
                    )
                    PrimaryActionButton(
                        text = stringResource(R.string.gov_artist_add_admin_btn),
                        onClick = {
                            if (newArtistName.isNotBlank()) {
                                onSaveArtist(null, newArtistName, newArtistBio, true)
                                newArtistName = ""
                                newArtistBio = ""
                            }
                        }
                    )
                    artists.forEach { art ->
                        GovernanceItemCard {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                GrandSoniqArtwork(
                                    url = art.avatarUrl,
                                    modifier = Modifier.size(38.dp),
                                    shape = CircleShape,
                                    fallbackIcon = GrandSoniqIcons.Person
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${art.name} ${if (art.isVerified) "✓" else ""}", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = GrandSoniqTextPrimary)
                                    Text("id=${art.id}", fontSize = 11.sp, color = GrandSoniqTextMuted)
                                }
                            }
                        }
                    }
                }
            }

            AdminSubSection.TIER_POLICIES -> {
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

            AdminSubSection.ORDERS_FEEDBACK -> {
                GovernanceSectionCard(title = stringResource(R.string.gov_orders_header, subscriptions.size, paymentOrders.size)) {
                    subscriptions.forEach { sub ->
                        GovernanceItemCard {
                            Column {
                                Text("${sub.planType} · ${sub.amount} ${sub.currency} · ${sub.status}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = GrandSoniqTextPrimary)
                                Text("uid=${sub.userId} · order=${sub.orderId}", fontSize = 11.sp, color = GrandSoniqTextMuted)
                            }
                        }
                    }
                    paymentOrders.forEach { ord ->
                        GovernanceItemCard {
                            Column {
                                Text("Order #${ord.id}: ${ord.amount} VND · ${ord.status}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = GrandSoniqTextPrimary)
                                Text("uid=${ord.userId} · ${ord.provider}", fontSize = 11.sp, color = GrandSoniqTextMuted)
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
                            it.actorUid.lowercase().contains(q) ||
                            it.targetType.lowercase().contains(q) ||
                            it.targetId.lowercase().contains(q) ||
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
                                    "${log.targetType}:${log.targetId} · ${log.actorEmail.ifBlank { log.actorUid }} [${log.actorRoles.joinToString(",")}]",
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
            fontWeight = FontWeight.SemiBold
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

@Preview(showBackground = true, backgroundColor = 0xFF111514)
@Composable
private fun GovernanceConsoleDialogPreview() {
    val previewUser = User(
        uid = "admin_001",
        email = "admin@grandsoniq.com",
        listeningTier = "premium",
        adminRoles = listOf(AdminRole.ADMIN),
        accountStatus = "active"
    )
    GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
        Column(
            modifier = Modifier
                .background(GrandSoniqBackground)
                .padding(16.dp)
        ) {
            AdminGovernanceSection(
                user = previewUser,
                tierConfig = TierQuotaConfig(freeDailySkipLimit = 6),
                managedUsers = emptyList(),
                publishers = emptyList(),
                artists = emptyList(),
                reports = emptyList(),
                subscriptions = emptyList(),
                paymentOrders = emptyList(),
                auditLogs = emptyList(),
                onToggleLock = {},
                onToggleRole = { _, _ -> },
                onLinkArtistId = { _, _ -> },
                onTogglePublisherStatus = {},
                onCreatePublisher = { _, _ -> },
                onUpdateTierPolicies = {},
                onSaveArtist = { _, _, _, _ -> },
                onResolveReport = {}
            )
        }
    }
}
