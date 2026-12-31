package ntu.ntth.grandsoniq.feature.governance.viewmodel

import android.content.Context
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.DocumentSnapshot
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.auth.AppPermission
import ntu.ntth.grandsoniq.core.auth.PermissionChecker
import ntu.ntth.grandsoniq.core.locale.AppLocaleManager
import ntu.ntth.grandsoniq.core.model.Album
import ntu.ntth.grandsoniq.core.model.Artist
import ntu.ntth.grandsoniq.core.model.ArtistAnalyticsSummary
import ntu.ntth.grandsoniq.core.model.AuditLogEntry
import ntu.ntth.grandsoniq.core.model.CatalogSubmission
import ntu.ntth.grandsoniq.core.model.DataExportLogEntry
import ntu.ntth.grandsoniq.core.model.FeedbackReport
import ntu.ntth.grandsoniq.core.model.GenreItem
import ntu.ntth.grandsoniq.core.model.HomeBanner
import ntu.ntth.grandsoniq.core.model.OpenLiveJamSummary
import ntu.ntth.grandsoniq.core.model.PaymentOrderRecord
import ntu.ntth.grandsoniq.core.model.Playlist
import ntu.ntth.grandsoniq.core.model.Publisher
import ntu.ntth.grandsoniq.core.model.PublisherAnalyticsSummary
import ntu.ntth.grandsoniq.core.model.ReportStatus
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.model.Subscription
import ntu.ntth.grandsoniq.core.model.User
import ntu.ntth.grandsoniq.feature.governance.data.AdminGovernanceService
import ntu.ntth.grandsoniq.feature.governance.data.ArtistChartEntry
import ntu.ntth.grandsoniq.feature.governance.data.BannerTargetStatus
import ntu.ntth.grandsoniq.feature.governance.data.EditorModerationDirectory
import ntu.ntth.grandsoniq.feature.governance.data.GovernanceCatalogOptions
import ntu.ntth.grandsoniq.feature.governance.data.computeArtistChartEntries
import ntu.ntth.grandsoniq.feature.governance.ui.AdminSubSection
import ntu.ntth.grandsoniq.feature.governance.ui.EditorGovernanceState
import ntu.ntth.grandsoniq.feature.governance.ui.EditorSubSection
import ntu.ntth.grandsoniq.feature.governance.ui.GovernanceTab
import ntu.ntth.grandsoniq.feature.governance.ui.PublisherGovernanceState
import ntu.ntth.grandsoniq.feature.governance.ui.PublisherSubSection
import ntu.ntth.grandsoniq.navigation.AppSessionStateStore
import org.json.JSONObject
import javax.inject.Inject

/**
 * ViewModel giữ toàn bộ phiên làm việc và cache dữ liệu của Studio Quản trị
 * (Artist / Publisher / Editor / Admin) xuyên suốt khi người dùng mở PlayerScreen
 * nghe thử bài hát hoặc chuyển qua màn hình khác rồi quay lại — không tải lại từ đầu
 * và không làm mất tiến trình đang thao tác.
 */
@HiltViewModel
class GovernanceViewModel @Inject constructor(
    private val governanceService: AdminGovernanceService,
    private val appLocaleManager: AppLocaleManager,
    @param:ApplicationContext private val appContext: Context
) : ViewModel() {

    var boundUid by mutableStateOf<String?>(null)
        private set

    internal var selectedTab by mutableStateOf(GovernanceTab.ARTIST)
    internal var adminSection by mutableStateOf(AdminSubSection.USERS)
    internal var editorSection by mutableStateOf(EditorSubSection.MODERATION)
    internal var publisherSection by mutableStateOf(PublisherSubSection.OVERVIEW)
    var isBusy by mutableStateOf(false)
    var statusMessage by mutableStateOf<Pair<Boolean, String>?>(null)

    var catalogOptions by mutableStateOf(GovernanceCatalogOptions())
    var artistSummaries by mutableStateOf<List<ArtistAnalyticsSummary>>(emptyList())
    var artistSubmissions by mutableStateOf<List<CatalogSubmission>>(emptyList())
    var artistChartEntriesByArtist by mutableStateOf<Map<String, List<ArtistChartEntry>>>(emptyMap())
    var publisherSummaries by mutableStateOf<List<PublisherAnalyticsSummary>>(emptyList())
    var publisherSubmissions by mutableStateOf<List<CatalogSubmission>>(emptyList())
    var publisherArtistReports by mutableStateOf<List<FeedbackReport>>(emptyList())
    var moderationQueue by mutableStateOf<List<CatalogSubmission>>(emptyList())
    var editorModerationDirectory by mutableStateOf(EditorModerationDirectory())
    var managedArtists by mutableStateOf<List<Artist>>(emptyList())
    var editorCatalogSongs by mutableStateOf<List<Song>>(emptyList())
    var editorCatalogAlbums by mutableStateOf<List<Album>>(emptyList())
    var editorialPlaylists by mutableStateOf<List<Playlist>>(emptyList())
    var homeBanners by mutableStateOf<List<HomeBanner>>(emptyList())
    var bannerTargetStatuses by mutableStateOf<Map<String, BannerTargetStatus>>(emptyMap())
    var feedbackReports by mutableStateOf<List<FeedbackReport>>(emptyList())
    var managedUsers by mutableStateOf<List<User>>(emptyList())
    var allPublishers by mutableStateOf<List<Publisher>>(emptyList())
    var allArtists by mutableStateOf<List<Artist>>(emptyList())
    var genresWithUsage by mutableStateOf<List<GenreItem>>(emptyList())
    var chartSongs by mutableStateOf<List<Song>>(emptyList())
    var openLiveJamRooms by mutableStateOf<List<OpenLiveJamSummary>>(emptyList())
    var dataExportLogs by mutableStateOf<List<DataExportLogEntry>>(emptyList())
    var subscriptions by mutableStateOf<List<Subscription>>(emptyList())
    var paymentOrders by mutableStateOf<List<PaymentOrderRecord>>(emptyList())
    var auditLogs by mutableStateOf<List<AuditLogEntry>>(emptyList())
    var auditLogTotalCount by mutableStateOf<Int?>(null)
    var auditLogPageIndex by mutableIntStateOf(0)
    var auditLogPages by mutableStateOf<Map<Int, List<AuditLogEntry>>>(emptyMap())
    var auditLogCursors by mutableStateOf<Map<Int, DocumentSnapshot>>(emptyMap())
    var auditLogHasMore by mutableStateOf(false)
    var isAuditLogPageLoading by mutableStateOf(false)

    private val catalogCache = mutableMapOf<Pair<GovernanceTab, EditorSubSection?>, Pair<Long, GovernanceCatalogOptions>>()
    private val loadedSectionTimestamps = mutableMapOf<String, Long>()
    private val retainedPublisherStates = mutableMapOf<String, PublisherGovernanceState>()
    private val retainedEditorStates = mutableMapOf<String, EditorGovernanceState>()
    private val scrollPositions = mutableMapOf<String, Pair<Int, Int>>()

    private var activeLoadJob: Job? = null
    private var activeLoadKey: String? = null

    fun clearSession() {
        activeLoadJob?.cancel()
        activeLoadJob = null
        activeLoadKey = null
        boundUid = null
        isBusy = false
        statusMessage = null
        catalogOptions = GovernanceCatalogOptions()
        artistSummaries = emptyList()
        artistSubmissions = emptyList()
        artistChartEntriesByArtist = emptyMap()
        publisherSummaries = emptyList()
        publisherSubmissions = emptyList()
        publisherArtistReports = emptyList()
        moderationQueue = emptyList()
        editorModerationDirectory = EditorModerationDirectory()
        managedArtists = emptyList()
        editorCatalogSongs = emptyList()
        editorCatalogAlbums = emptyList()
        editorialPlaylists = emptyList()
        homeBanners = emptyList()
        bannerTargetStatuses = emptyMap()
        feedbackReports = emptyList()
        managedUsers = emptyList()
        allPublishers = emptyList()
        allArtists = emptyList()
        genresWithUsage = emptyList()
        chartSongs = emptyList()
        openLiveJamRooms = emptyList()
        dataExportLogs = emptyList()
        subscriptions = emptyList()
        paymentOrders = emptyList()
        auditLogs = emptyList()
        auditLogTotalCount = null
        auditLogPageIndex = 0
        auditLogPages = emptyMap()
        auditLogCursors = emptyMap()
        auditLogHasMore = false
        isAuditLogPageLoading = false
        catalogCache.clear()
        loadedSectionTimestamps.clear()
        retainedPublisherStates.clear()
        retainedEditorStates.clear()
        scrollPositions.clear()
    }

    internal fun bindAccount(
        user: User?,
        availableTabs: List<GovernanceTab>,
        defaultTab: GovernanceTab
    ) {
        val nextUid = user?.uid
        if (nextUid != boundUid) {
            clearSession()
            boundUid = nextUid
            val (savedTabName, savedSectionName) = AppSessionStateStore.readStudioSection(appContext, nextUid)
            val restoredTab = GovernanceTab.entries.firstOrNull { it.name == savedTabName }
                ?.takeIf { it in availableTabs }
                ?: defaultTab
            selectedTab = restoredTab
            if (!savedSectionName.isNullOrBlank()) {
                when (restoredTab) {
                    GovernanceTab.ADMIN -> AdminSubSection.entries.firstOrNull { it.name == savedSectionName }
                        ?.let { adminSection = it }
                    GovernanceTab.EDITOR -> EditorSubSection.entries.firstOrNull { it.name == savedSectionName }
                        ?.let { editorSection = it }
                    GovernanceTab.PUBLISHER -> PublisherSubSection.entries.firstOrNull { it.name == savedSectionName }
                        ?.let { publisherSection = it }
                    GovernanceTab.ARTIST -> Unit
                }
            }
            return
        }
        if (selectedTab !in availableTabs) {
            selectedTab = defaultTab
        }
    }

    internal fun selectTab(tab: GovernanceTab) {
        if (selectedTab != tab) {
            selectedTab = tab
            persistStudioSection()
        }
    }

    internal fun selectAdminSection(section: AdminSubSection) {
        if (adminSection != section) {
            adminSection = section
            persistStudioSection()
        }
    }

    internal fun selectEditorSection(section: EditorSubSection) {
        if (editorSection != section) {
            editorSection = section
            persistStudioSection()
        }
    }

    internal fun selectPublisherSection(section: PublisherSubSection) {
        if (publisherSection != section) {
            publisherSection = section
            persistStudioSection()
        }
    }

    private fun currentSubSectionName(): String = when (selectedTab) {
        GovernanceTab.ADMIN -> adminSection.name
        GovernanceTab.EDITOR -> editorSection.name
        GovernanceTab.PUBLISHER -> publisherSection.name
        GovernanceTab.ARTIST -> "MAIN"
    }

    internal fun currentScrollKey(): String = "${selectedTab.name}:${currentSubSectionName()}"

    fun saveScrollPosition(sectionKey: String, index: Int, offset: Int) {
        scrollPositions[sectionKey] = index to offset
    }

    fun readScrollPosition(sectionKey: String): Pair<Int, Int> =
        scrollPositions[sectionKey] ?: (0 to 0)

    private fun persistStudioSection() {
        AppSessionStateStore.saveStudioSection(
            context = appContext,
            uid = boundUid,
            tabName = selectedTab.name,
            sectionName = currentSubSectionName()
        )
    }

    internal fun getOrCreatePublisherState(
        publisherId: String,
        publisherName: String,
        defaultGenreId: String,
        initialSongMode: Boolean
    ): PublisherGovernanceState = retainedPublisherStates.getOrPut(publisherId) {
        PublisherGovernanceState(
            initialPubName = publisherName,
            initialGenreId = defaultGenreId,
            initialSongMode = initialSongMode
        )
    }

    internal fun getOrCreateEditorState(
        uid: String,
        initialSubSection: EditorSubSection
    ): EditorGovernanceState = retainedEditorStates.getOrPut(uid.ifBlank { "default" }) {
        EditorGovernanceState(
            initialSubSection = initialSubSection,
            initialInnerMode = ""
        )
    }

    fun markReportResolved(reportId: String, note: String, actorUid: String) {
        feedbackReports = feedbackReports.map { report ->
            if (report.id != reportId) report else report.copy(
                status = ReportStatus.RESOLVED,
                resolutionNote = note.trim(),
                handledBy = actorUid,
                updatedAt = System.currentTimeMillis()
            )
        }
    }

    fun invalidateAndRefresh(user: User?) {
        catalogCache.clear()
        loadedSectionTimestamps.clear()
        auditLogPages = emptyMap()
        auditLogCursors = emptyMap()
        ensureLoaded(user, forceRefresh = true)
    }

    private fun cacheKeyForCurrentSection(uid: String?): String {
        val safeUid = uid.orEmpty()
        return when (selectedTab) {
            GovernanceTab.ARTIST -> "${safeUid}_ARTIST"
            // Tất cả sub-tab Publisher dùng chung bộ dữ liệu overview + submissions + reports,
            // nên chuyển tab nội bộ không bao giờ phải tải lại từ Firestore.
            GovernanceTab.PUBLISHER -> "${safeUid}_PUBLISHER"
            GovernanceTab.EDITOR -> "${safeUid}_EDITOR_${editorSection.name}"
            GovernanceTab.ADMIN -> "${safeUid}_ADMIN_${adminSection.name}"
        }
    }

    private fun isCacheFresh(cacheKey: String): Boolean {
        val loadedAt = loadedSectionTimestamps[cacheKey] ?: return false
        return (SystemClock.elapsedRealtime() - loadedAt) < SECTION_CACHE_TTL_MS
    }

    private fun markCacheFresh(cacheKey: String) {
        loadedSectionTimestamps[cacheKey] = SystemClock.elapsedRealtime()
    }

    private suspend fun loadOptions(tab: GovernanceTab, editorSub: EditorSubSection) {
        val key = tab to editorSub.takeIf {
            tab == GovernanceTab.EDITOR && (it == EditorSubSection.CURATION || it == EditorSubSection.ARTISTS)
        }
        val now = SystemClock.elapsedRealtime()
        val cached = catalogCache[key]
        if (cached != null && now - cached.first < CATALOG_CACHE_TTL_MS) {
            catalogOptions = cached.second
            return
        }
        val result = governanceService.loadGovernanceCatalogOptions(
            includeGenres = tab != GovernanceTab.EDITOR,
            includeAlbums = tab == GovernanceTab.ARTIST || key.second == EditorSubSection.CURATION,
            includePlaylists = tab == GovernanceTab.ARTIST ||
                tab == GovernanceTab.PUBLISHER ||
                key.second == EditorSubSection.CURATION,
            // Audio URLs cho bài hát của Artist/Publisher/Editor đã được nạp riêng trong loader chính,
            // nên không cần tải lặp lại audio_tiers của 80 bài hát toàn cục.
            includeAudio = tab == GovernanceTab.EDITOR && key.second == EditorSubSection.CURATION
        )
        kotlinx.coroutines.currentCoroutineContext().ensureActive()
        result.onSuccess {
            catalogOptions = it
            catalogCache[key] = now to it
        }
    }

    fun loadAuditLogPage(pageIndex: Int, forceReload: Boolean = false) {
        if (pageIndex < 0) return
        val cachedPage = if (forceReload) null else auditLogPages[pageIndex]
        if (cachedPage != null) {
            auditLogPageIndex = pageIndex
            auditLogs = cachedPage
            auditLogHasMore = auditLogCursors.containsKey(pageIndex)
            return
        }
        val cursor = if (pageIndex == 0) null else auditLogCursors[pageIndex - 1]
        if (pageIndex > 0 && cursor == null) return
        viewModelScope.launch {
            isAuditLogPageLoading = true
            if (pageIndex == 0 || forceReload || auditLogTotalCount == null) {
                governanceService.countAuditLogs().onSuccess { count ->
                    auditLogTotalCount = count
                }
            }
            governanceService.loadAuditLogsPage(
                pageSize = AdminGovernanceService.AUDIT_LOG_PAGE_SIZE,
                cursor = cursor
            ).onSuccess { page ->
                auditLogPages = if (forceReload) {
                    mapOf(pageIndex to page.items)
                } else {
                    auditLogPages + (pageIndex to page.items)
                }
                auditLogCursors = when {
                    forceReload -> page.nextCursor?.let { mapOf(pageIndex to it) }.orEmpty()
                    page.nextCursor != null -> auditLogCursors + (pageIndex to page.nextCursor)
                    else -> auditLogCursors - pageIndex
                }
                auditLogPageIndex = pageIndex
                auditLogs = page.items
                auditLogHasMore = page.hasMore
            }.onFailure {
                statusMessage = false to (it.localizedMessage ?: appLocaleManager.getString(R.string.gov_err_operation_failed))
            }
            isAuditLogPageLoading = false
        }
    }

    fun ensureLoaded(user: User?, forceRefresh: Boolean = false) {
        val cacheKey = cacheKeyForCurrentSection(user?.uid)
        if (!forceRefresh && isCacheFresh(cacheKey)) {
            isBusy = false
            return
        }
        if (!forceRefresh && activeLoadKey == cacheKey && activeLoadJob?.isActive == true) {
            return
        }
        activeLoadJob?.cancel()
        activeLoadKey = cacheKey
        val tabSnapshot = selectedTab
        val adminSubSnapshot = adminSection
        val editorSubSnapshot = editorSection

        activeLoadJob = viewModelScope.launch {
            isBusy = true
            try {
                when (tabSnapshot) {
                    GovernanceTab.ARTIST -> loadArtistSection(user, cacheKey, tabSnapshot, editorSubSnapshot)
                    GovernanceTab.PUBLISHER -> loadPublisherSection(user, cacheKey, tabSnapshot, editorSubSnapshot)
                    GovernanceTab.EDITOR -> loadEditorSection(user, cacheKey, tabSnapshot, editorSubSnapshot)
                    GovernanceTab.ADMIN -> loadAdminSection(user, cacheKey, adminSubSnapshot, forceRefresh)
                }
            } finally {
                if (activeLoadKey == cacheKey) {
                    isBusy = false
                }
            }
        }
    }

    private suspend fun loadArtistSection(
        user: User?,
        cacheKey: String,
        tabSnapshot: GovernanceTab,
        editorSubSnapshot: EditorSubSection
    ) {
        if (!PermissionChecker.check(user, AppPermission.VIEW_OWN_ARTIST_ANALYTICS).isAllowed) {
            artistSummaries = emptyList()
            artistSubmissions = emptyList()
            artistChartEntriesByArtist = emptyMap()
            return
        }
        coroutineScope {
            val overviewDeferred = async { governanceService.loadMyArtistOverview() }
            val optionsDeferred = async { loadOptions(tabSnapshot, editorSubSnapshot) }
            val topChartsDeferred = async { governanceService.loadTopCharts(limit = 50) }

            var loadedSummaries: List<ArtistAnalyticsSummary> = emptyList()
            overviewDeferred.await()
                .onSuccess { (sums, subs) ->
                    loadedSummaries = sums
                    artistSummaries = sums
                    artistSubmissions = subs
                    markCacheFresh(cacheKey)
                }
                .onFailure {
                    statusMessage = false to (it.localizedMessage ?: appLocaleManager.getString(R.string.gov_load_artist_failed))
                }
            // Hiển thị nội dung Studio ngay lập tức sau khi có dữ liệu chính,
            // các dữ liệu phụ (danh mục gợi ý + BXH) chạy nền song song.
            isBusy = false

            optionsDeferred.await()
            if (loadedSummaries.isNotEmpty()) {
                topChartsDeferred.await().onSuccess { topSongs ->
                    chartSongs = topSongs
                    val prefs = appContext.getSharedPreferences(ARTIST_CHART_PREFS_NAME, Context.MODE_PRIVATE)
                    val editor = prefs.edit()
                    val targetUid = user?.uid.orEmpty()
                    val entriesByArtist = mutableMapOf<String, List<ArtistChartEntry>>()
                    loadedSummaries.forEach { summary ->
                        val artistId = summary.artistId.trim()
                        if (artistId.isEmpty()) return@forEach
                        val prefKey = "$ARTIST_CHART_KEY_PREFIX$artistId"
                        val previousRanks = readChartSnapshot(prefs.getString(prefKey, null))
                        val entries = computeArtistChartEntries(
                            topSongs = topSongs,
                            artistIds = setOf(artistId),
                            previousRanks = previousRanks
                        )
                        entriesByArtist[artistId] = entries
                        val movedEntries = entries.filter { it.previousRank != null && it.rankDelta != 0 }
                        if (movedEntries.isNotEmpty() && targetUid.isNotBlank()) {
                            governanceService.notifyArtistChartRankChanges(
                                targetUid = targetUid,
                                artistId = artistId,
                                changes = movedEntries
                            )
                        }
                        val currentRanks = entries.associate { it.song.id to it.rank }
                        editor.putString(prefKey, writeChartSnapshot(currentRanks))
                    }
                    editor.apply()
                    artistChartEntriesByArtist = entriesByArtist
                }
            } else {
                topChartsDeferred.cancel()
                artistChartEntriesByArtist = emptyMap()
            }
        }
    }

    private suspend fun loadPublisherSection(
        user: User?,
        cacheKey: String,
        tabSnapshot: GovernanceTab,
        editorSubSnapshot: EditorSubSection
    ) {
        if (!PermissionChecker.check(user, AppPermission.VIEW_OWN_PUBLISHER_ANALYTICS).isAllowed) {
            publisherSummaries = emptyList()
            publisherSubmissions = emptyList()
            publisherArtistReports = emptyList()
            return
        }
        coroutineScope {
            val overviewDeferred = async { governanceService.loadMyPublisherOverview() }
            val optionsDeferred = async { loadOptions(tabSnapshot, editorSubSnapshot) }

            var loadedPubIds: List<String> = emptyList()
            overviewDeferred.await()
                .onSuccess { (sums, subs) ->
                    loadedPubIds = sums.map { it.publisherId }
                    publisherSummaries = sums
                    publisherSubmissions = subs
                    markCacheFresh(cacheKey)
                }
                .onFailure {
                    statusMessage = false to (it.localizedMessage ?: appLocaleManager.getString(R.string.gov_load_publisher_failed))
                }
            // Mở khóa hiển thị Studio ngay khi có danh sách tác phẩm & tổng quan NPH.
            isBusy = false

            val reportsDeferred = async {
                if (loadedPubIds.isEmpty()) Result.success(emptyList())
                else governanceService.loadPublisherArtistReports(loadedPubIds)
            }
            optionsDeferred.await()
            reportsDeferred.await().onSuccess { reports ->
                publisherArtistReports = reports
            }
        }
    }

    private suspend fun loadEditorSection(
        user: User?,
        cacheKey: String,
        tabSnapshot: GovernanceTab,
        editorSubSnapshot: EditorSubSection
    ) {
        if (!PermissionChecker.check(user, AppPermission.REVIEW_SUBMISSIONS).isAllowed) {
            moderationQueue = emptyList()
            editorCatalogSongs = emptyList()
            editorCatalogAlbums = emptyList()
            return
        }
        when (editorSubSnapshot) {
            EditorSubSection.MODERATION -> coroutineScope {
                val queueTask = async { governanceService.loadModerationQueue() }
                val songsTask = async { governanceService.loadCatalogSongsForEditor() }
                val albumsTask = async { governanceService.loadCatalogAlbumsForEditor() }
                val playlistsTask = async { governanceService.loadEditorialPlaylists() }
                val reportsTask = async { governanceService.loadFeedbackReports() }

                queueTask.await().onSuccess {
                    moderationQueue = it
                    markCacheFresh(cacheKey)
                }
                // Cho hiển thị hàng đợi duyệt ngay khi tải xong, các danh mục phụ hoàn tất nền.
                isBusy = false

                songsTask.await().onSuccess { editorCatalogSongs = it }
                albumsTask.await().onSuccess { editorCatalogAlbums = it }
                playlistsTask.await().onSuccess { editorialPlaylists = it }
                reportsTask.await().onSuccess { feedbackReports = it }
                governanceService.loadEditorModerationDirectory(
                    songs = editorCatalogSongs,
                    albums = editorCatalogAlbums,
                    queue = moderationQueue
                ).onSuccess { editorModerationDirectory = it }
            }

            EditorSubSection.ARTISTS -> coroutineScope {
                val optionsTask = async { loadOptions(tabSnapshot, editorSubSnapshot) }
                val artistsTask = async { governanceService.loadArtists() }
                val songsTask = async {
                    if (editorCatalogSongs.isEmpty()) governanceService.loadCatalogSongsForEditor()
                    else Result.success(editorCatalogSongs)
                }
                artistsTask.await().onSuccess {
                    managedArtists = it
                    markCacheFresh(cacheKey)
                }
                isBusy = false
                optionsTask.await()
                songsTask.await().onSuccess { editorCatalogSongs = it }
            }

            EditorSubSection.CURATION -> coroutineScope {
                val optionsTask = async { loadOptions(tabSnapshot, editorSubSnapshot) }
                val playlistsTask = async { governanceService.loadEditorialPlaylists() }
                val bannersTask = async { governanceService.loadHomeBanners() }

                playlistsTask.await().onSuccess { editorialPlaylists = it }
                val loadedBanners = bannersTask.await().getOrNull()
                if (loadedBanners != null) {
                    homeBanners = loadedBanners
                    markCacheFresh(cacheKey)
                }
                isBusy = false

                optionsTask.await()
                if (loadedBanners != null) {
                    bannerTargetStatuses = governanceService.resolveBannerTargets(loadedBanners)
                }
            }

            EditorSubSection.OPERATIONS -> coroutineScope {
                val reportsTask = async { governanceService.loadFeedbackReports() }
                val genresTask = async { governanceService.loadGenresWithUsageCount() }
                val chartsTask = async { governanceService.loadTopCharts() }
                reportsTask.await().onSuccess { feedbackReports = it }
                genresTask.await().onSuccess { genresWithUsage = it }
                chartsTask.await().onSuccess { chartSongs = it }
                markCacheFresh(cacheKey)
            }
        }
    }

    private suspend fun loadAdminSection(
        user: User?,
        cacheKey: String,
        adminSubSnapshot: AdminSubSection,
        forceRefresh: Boolean
    ) {
        if (!PermissionChecker.check(user, AppPermission.MANAGE_USERS_AND_ROLES).isAllowed) {
            managedUsers = emptyList()
            return
        }
        when (adminSubSnapshot) {
            AdminSubSection.USERS -> coroutineScope {
                val usersTask = async { governanceService.loadManagedUsers() }
                val publishersTask = async { governanceService.loadAllPublishers() }
                val artistsTask = async { governanceService.loadArtists() }
                usersTask.await().onSuccess { managedUsers = it }
                publishersTask.await().onSuccess { allPublishers = it }
                artistsTask.await().onSuccess { allArtists = it }
                markCacheFresh(cacheKey)
            }

            AdminSubSection.GENRES -> {
                governanceService.loadGenresWithUsageCount().onSuccess {
                    genresWithUsage = it
                    markCacheFresh(cacheKey)
                }
            }

            AdminSubSection.ORDERS_FEEDBACK -> coroutineScope {
                val dirTask = async { governanceService.loadUserDirectory() }
                val reportsTask = async { governanceService.loadFeedbackReports() }
                val subsOrdersTask = async { governanceService.loadSubscriptionsAndOrders() }
                dirTask.await().onSuccess { managedUsers = it }
                reportsTask.await().onSuccess { feedbackReports = it }
                subsOrdersTask.await().onSuccess { (subs, orders) ->
                    subscriptions = subs
                    paymentOrders = orders
                }
                markCacheFresh(cacheKey)
            }

            AdminSubSection.MONITORING -> coroutineScope {
                val chartsTask = async { governanceService.loadTopCharts() }
                val roomsTask = async { governanceService.loadOpenLiveJamRooms() }
                val exportsTask = async { governanceService.loadDataExportLogs() }
                chartsTask.await().onSuccess { chartSongs = it }
                roomsTask.await().onSuccess { openLiveJamRooms = it }
                exportsTask.await().onSuccess { dataExportLogs = it }
                markCacheFresh(cacheKey)
            }

            AdminSubSection.AUDIT_LOGS -> {
                loadAuditLogPage(pageIndex = 0, forceReload = forceRefresh || auditLogs.isEmpty())
                markCacheFresh(cacheKey)
            }

            AdminSubSection.TIER_POLICIES -> {
                markCacheFresh(cacheKey)
            }
        }
    }

    companion object {
        private const val SECTION_CACHE_TTL_MS = 120_000L
        private const val CATALOG_CACHE_TTL_MS = 300_000L
        private const val ARTIST_CHART_PREFS_NAME = "artist_chart_snapshots"
        private const val ARTIST_CHART_KEY_PREFIX = "artist_"

        private fun readChartSnapshot(rawJson: String?): Map<String, Int> {
            if (rawJson.isNullOrBlank()) return emptyMap()
            return runCatching {
                val obj = JSONObject(rawJson)
                val result = mutableMapOf<String, Int>()
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val rank = obj.optInt(key, 0)
                    if (rank > 0) result[key] = rank
                }
                result
            }.getOrDefault(emptyMap())
        }

        private fun writeChartSnapshot(ranks: Map<String, Int>): String {
            val obj = JSONObject()
            ranks.forEach { (songId, rank) ->
                if (songId.isNotBlank() && rank > 0) {
                    obj.put(songId, rank)
                }
            }
            return obj.toString()
        }
    }
}
