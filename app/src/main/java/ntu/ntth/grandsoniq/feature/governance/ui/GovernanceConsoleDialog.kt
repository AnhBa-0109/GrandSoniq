package ntu.ntth.grandsoniq.feature.governance.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.ensureActive
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import ntu.ntth.grandsoniq.core.network.UploadedAudioMedia
import ntu.ntth.grandsoniq.core.ui.FeedbackType
import ntu.ntth.grandsoniq.core.ui.GrandSoniqSnackbarHost
import ntu.ntth.grandsoniq.core.ui.icons.GrandSoniqIcons
import ntu.ntth.grandsoniq.core.ui.showFeedback
import ntu.ntth.grandsoniq.feature.governance.data.AdminGovernanceService
import ntu.ntth.grandsoniq.feature.governance.data.GovernanceCatalogOptions
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqBackground
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqDivider
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqElevated
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqPanel
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextPrimary
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTheme

private enum class GovernanceTab(@param:StringRes val labelRes: Int) {
    ARTIST(R.string.gov_tab_artist),
    PUBLISHER(R.string.gov_tab_publisher),
    EDITOR(R.string.gov_tab_editor),
    ADMIN(R.string.gov_tab_admin)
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

    var catalogOptions by remember(user?.uid, summary) { mutableStateOf(GovernanceCatalogOptions()) }
    var artistSummaries by remember(user?.uid, summary) { mutableStateOf<List<ArtistAnalyticsSummary>>(emptyList()) }
    var artistSubmissions by remember(user?.uid, summary) { mutableStateOf<List<CatalogSubmission>>(emptyList()) }
    var publisherSummaries by remember(user?.uid, summary) { mutableStateOf<List<PublisherAnalyticsSummary>>(emptyList()) }
    var publisherSubmissions by remember(user?.uid, summary) { mutableStateOf<List<CatalogSubmission>>(emptyList()) }
    var moderationQueue by remember(user?.uid, summary) { mutableStateOf<List<CatalogSubmission>>(emptyList()) }
    var managedArtists by remember(user?.uid, summary) { mutableStateOf<List<Artist>>(emptyList()) }
    var editorialPlaylists by remember(user?.uid, summary) { mutableStateOf<List<Playlist>>(emptyList()) }
    var homeBanners by remember(user?.uid, summary) { mutableStateOf<List<HomeBanner>>(emptyList()) }
    var feedbackReports by remember(user?.uid, summary) { mutableStateOf<List<FeedbackReport>>(emptyList()) }
    var managedUsers by remember(user?.uid, summary) { mutableStateOf<List<User>>(emptyList()) }
    var allPublishers by remember(user?.uid, summary) { mutableStateOf<List<Publisher>>(emptyList()) }
    var subscriptions by remember(user?.uid, summary) { mutableStateOf<List<Subscription>>(emptyList()) }
    var paymentOrders by remember(user?.uid, summary) { mutableStateOf<List<PaymentOrderRecord>>(emptyList()) }
    var auditLogs by remember(user?.uid, summary) { mutableStateOf<List<AuditLogEntry>>(emptyList()) }
    var refreshNonce by remember { mutableIntStateOf(0) }

    var adminSection by remember(user?.uid) { mutableStateOf(AdminSubSection.USERS) }
    var editorSection by remember(user?.uid) { mutableStateOf(EditorSubSection.QUEUE) }
    val catalogCache = remember(user?.uid, summary) {
        mutableMapOf<Pair<GovernanceTab, EditorSubSection?>, Pair<Long, GovernanceCatalogOptions>>()
    }
    suspend fun loadOptions() {
        val key = selectedTab to editorSection.takeIf {
            selectedTab == GovernanceTab.EDITOR && it == EditorSubSection.BANNERS
        }
        val now = android.os.SystemClock.elapsedRealtime()
        val cached = catalogCache[key]
        if (cached != null && now - cached.first < 300_000L) {
            catalogOptions = cached.second
            return
        }
        val result = governanceService.loadGovernanceCatalogOptions(
            includeGenres = selectedTab != GovernanceTab.EDITOR,
            includeAlbums = selectedTab == GovernanceTab.ARTIST || key.second == EditorSubSection.BANNERS,
            includePlaylists = key.second == EditorSubSection.BANNERS,
            includeAudio = selectedTab == GovernanceTab.ARTIST
        )
        kotlinx.coroutines.currentCoroutineContext().ensureActive()
        result.onSuccess {
            catalogOptions = it
            catalogCache[key] = now to it
        }
    }

    LaunchedEffect(selectedTab, user?.uid, summary, refreshNonce, adminSection, editorSection) {
        isBusy = true
        when (selectedTab) {
            GovernanceTab.ARTIST -> {
                if (PermissionChecker.check(user, AppPermission.VIEW_OWN_ARTIST_ANALYTICS).isAllowed) {
                    loadOptions()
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
                    loadOptions()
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
                    when (editorSection) {
                        EditorSubSection.QUEUE -> governanceService.loadModerationQueue().onSuccess { moderationQueue = it }
                        EditorSubSection.ARTISTS -> governanceService.loadArtists().onSuccess { managedArtists = it }
                        EditorSubSection.SONG_ARTISTS -> loadOptions()
                        EditorSubSection.EDITORIAL_PLAYLISTS -> {
                            loadOptions()
                            governanceService.loadEditorialPlaylists().onSuccess { editorialPlaylists = it }
                        }
                        EditorSubSection.BANNERS -> {
                            loadOptions()
                            governanceService.loadHomeBanners().onSuccess { homeBanners = it }
                        }
                        EditorSubSection.REPORTS -> governanceService.loadFeedbackReports().onSuccess { feedbackReports = it }
                        EditorSubSection.TIER_POLICIES -> Unit
                    }
                } else {
                    moderationQueue = emptyList()
                }
            }

            GovernanceTab.ADMIN -> {
                if (PermissionChecker.check(user, AppPermission.MANAGE_USERS_AND_ROLES).isAllowed) {
                    when (adminSection) {
                        AdminSubSection.USERS -> governanceService.loadManagedUsers().onSuccess { managedUsers = it }
                        AdminSubSection.PUBLISHERS -> {
                            governanceService.loadUserDirectory().onSuccess { managedUsers = it }
                            governanceService.loadAllPublishers().onSuccess { allPublishers = it }
                        }
                        AdminSubSection.ORDERS_FEEDBACK -> {
                            governanceService.loadUserDirectory().onSuccess { managedUsers = it }
                            governanceService.loadFeedbackReports().onSuccess { feedbackReports = it }
                            governanceService.loadSubscriptionsAndOrders().onSuccess { (subs, orders) ->
                                subscriptions = subs
                                paymentOrders = orders
                            }
                        }
                        AdminSubSection.AUDIT_LOGS -> governanceService.loadAuditLogs().onSuccess { auditLogs = it }
                        AdminSubSection.TIER_POLICIES -> Unit
                    }
                } else {
                    managedUsers = emptyList()
                }
            }
        }
        isBusy = false
    }

    fun markReportResolved(reportId: String, note: String) {
        feedbackReports = feedbackReports.map { report ->
            if (report.id != reportId) report else report.copy(
                status = ReportStatus.RESOLVED,
                resolutionNote = note.trim(),
                handledBy = user?.uid.orEmpty(),
                updatedAt = System.currentTimeMillis()
            )
        }
    }

    fun refreshCatalog() {
        catalogCache.clear()
        refreshNonce++
    }

    GovernanceScreenScaffold(
        modifier = modifier,
        availableTabs = availableTabs,
        selectedTab = selectedTab,
        roles = summary.adminRoles.toList(),
        isBusy = isBusy,
        snackbarHostState = snackbarHostState,
        onBack = onBack,
        onRefresh = {
            statusMessage = null
            refreshCatalog()
        },
        onSelectTab = { tab ->
            statusMessage = null
            selectedTab = tab
        }
    ) {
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
                onReadLyrics = { uri ->
                    governanceService.readLyricsMedia(uri)
                        .onFailure { statusMessage = false to (it.localizedMessage ?: resources.getString(R.string.gov_err_lyrics_unreadable)) }
                },
                onUpdateProfile = { artistId, bio, avatarUrl, coverUrl ->
                    scope.launch {
                        isBusy = true
                        governanceService.updateOwnArtistProfile(artistId, bio, avatarUrl, coverUrl)
                            .onSuccess {
                                statusMessage = true to resources.getString(R.string.gov_artist_profile_updated)
                                refreshCatalog()
                            }
                            .onFailure { statusMessage = false to (it.localizedMessage ?: resources.getString(R.string.gov_update_failed)) }
                        isBusy = false
                    }
                },
                onSubmitSong = { artistId, title, genreId, audioTiers, coverUrl, lyrics, albumId, durationMs, featuredArtistIds ->
                    scope.launch {
                        isBusy = true
                        governanceService.submitArtistSong(
                            artistId = artistId,
                            title = title,
                            genreId = genreId,
                            audioUrl = audioTiers.primaryFallbackUrl(),
                            coverUrl = coverUrl,
                            lyrics = lyrics,
                            albumId = albumId,
                            durationMs = durationMs,
                            participatingArtistIds = featuredArtistIds,
                            audioTiers = audioTiers
                        )
                            .onSuccess {
                                statusMessage = true to resources.getString(R.string.gov_song_submitted, title)
                                refreshCatalog()
                            }
                            .onFailure { statusMessage = false to (it.localizedMessage ?: resources.getString(R.string.gov_submit_song_failed)) }
                        isBusy = false
                    }
                },
                onUpdateSong = { songId, title, genreId, audioTiers, coverUrl, lyrics, durationMs, featuredArtistIds ->
                    scope.launch {
                        isBusy = true
                        governanceService.updateArtistSong(
                            songId = songId,
                            title = title,
                            genreId = genreId,
                            audioUrl = audioTiers.primaryFallbackUrl(),
                            coverUrl = coverUrl,
                            lyrics = lyrics,
                            durationMs = durationMs,
                            participatingArtistIds = featuredArtistIds,
                            audioTiers = audioTiers
                        )
                            .onSuccess {
                                statusMessage = true to resources.getString(R.string.gov_artist_song_updated, title)
                                refreshCatalog()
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
                                refreshCatalog()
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
                onReadLyrics = { uri ->
                    governanceService.readLyricsMedia(uri)
                        .onFailure { statusMessage = false to (it.localizedMessage ?: resources.getString(R.string.gov_err_lyrics_unreadable)) }
                },
                onSubmitSong = { pubId, artistId, title, genreId, audioTiers, coverUrl, lyrics, durationMs, participatingArtistIds ->
                    isBusy = true
                    governanceService.submitSongForReview(
                        publisherId = pubId,
                        artistId = artistId,
                        title = title,
                        genreId = genreId,
                        audioUrl = audioTiers.primaryFallbackUrl(),
                        coverUrl = coverUrl,
                        durationMs = durationMs,
                        participatingArtistIds = participatingArtistIds,
                        lyrics = lyrics,
                        audioTiers = audioTiers
                    )
                        .onSuccess {
                            statusMessage = true to resources.getString(R.string.gov_song_submitted, title)
                            refreshCatalog()
                        }
                        .onFailure { statusMessage = false to (it.localizedMessage ?: resources.getString(R.string.gov_submit_song_failed)) }
                        .also { isBusy = false }
                },
                onSubmitAlbum = { pubId, artistId, title, coverUrl, songIds ->
                    isBusy = true
                    governanceService.submitAlbumForReview(pubId, artistId, title, coverUrl, songIds)
                        .onSuccess {
                            statusMessage = true to resources.getString(R.string.gov_album_submitted, title)
                            refreshCatalog()
                        }
                        .onFailure { statusMessage = false to (it.localizedMessage ?: resources.getString(R.string.gov_submit_album_failed)) }
                        .also { isBusy = false }
                },
                onUpdatePublisherName = { pubId, newName ->
                    scope.launch {
                        isBusy = true
                        governanceService.updatePublisherProfile(pubId, newName)
                            .onSuccess {
                                statusMessage = true to resources.getString(R.string.gov_pub_updated)
                                refreshCatalog()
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
                        refreshCatalog()
                    }.onFailure {
                        statusMessage = false to (it.localizedMessage ?: resources.getString(R.string.gov_update_failed))
                    }
                },
                onOpenArtistProfile = onOpenArtistProfile
            )

            GovernanceTab.EDITOR -> EditorGovernanceSection(
                initialSubSection = editorSection,
                onSectionChanged = { editorSection = it },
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
                                refreshCatalog()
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
                                refreshCatalog()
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
                                refreshCatalog()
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
                                refreshCatalog()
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
                                refreshCatalog()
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
                                refreshCatalog()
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
                                markReportResolved(rep.id, note)
                            }
                            .onFailure { statusMessage = false to (it.localizedMessage ?: resources.getString(R.string.gov_report_failed)) }
                        isBusy = false
                    }
                }
            )

            GovernanceTab.ADMIN -> AdminGovernanceSection(
                initialSection = adminSection,
                onSectionChanged = { adminSection = it },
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
                                markReportResolved(rep.id, resources.getString(R.string.gov_resolve_default_note))
                            }
                            .onFailure { statusMessage = false to (it.localizedMessage ?: resources.getString(R.string.gov_report_failed)) }
                        isBusy = false
                    }
                }
            )
        }
    }
}

@Composable
private fun GovernanceScreenScaffold(
    availableTabs: List<GovernanceTab>,
    selectedTab: GovernanceTab,
    roles: List<AdminRole>,
    isBusy: Boolean,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onSelectTab: (GovernanceTab) -> Unit,
    modifier: Modifier = Modifier,
    bodyContent: @Composable () -> Unit
) {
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
                }
                IconButton(onClick = onRefresh) {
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
                        GovernanceChip(
                            label = stringResource(tab.labelRes),
                            selected = selectedTab == tab,
                            onClick = { onSelectTab(tab) }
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
                    roles.forEach { role ->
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
                item { bodyContent() }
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

@Preview(showBackground = true, backgroundColor = 0xFF111514, widthDp = 412, heightDp = 892, name = "Governance Screen Shell")
@Composable
private fun GovernanceScreenScaffoldPreview() {
    val previewUser = User(
        uid = "artist_001",
        email = "artist@grandsoniq.com",
        adminRoles = listOf(AdminRole.ARTIST, AdminRole.EDITOR),
        managedArtistIds = listOf("a1"),
        accountStatus = "active"
    )
    GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
        GovernanceScreenScaffold(
            availableTabs = listOf(GovernanceTab.ARTIST, GovernanceTab.EDITOR),
            selectedTab = GovernanceTab.ARTIST,
            roles = previewUser.adminRoles,
            isBusy = false,
            snackbarHostState = remember { SnackbarHostState() },
            onBack = {},
            onRefresh = {},
            onSelectTab = {}
        ) {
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
                        moderationStatus = ModerationStatus.PENDING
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
