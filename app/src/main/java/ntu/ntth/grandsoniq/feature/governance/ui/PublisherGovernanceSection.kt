package ntu.ntth.grandsoniq.feature.governance.ui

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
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
import kotlinx.coroutines.launch
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.audio.AudioQuality
import ntu.ntth.grandsoniq.core.auth.AdminRole
import ntu.ntth.grandsoniq.core.auth.AppPermission
import ntu.ntth.grandsoniq.core.auth.PermissionCheckResult
import ntu.ntth.grandsoniq.core.auth.PermissionChecker
import ntu.ntth.grandsoniq.core.model.Artist
import ntu.ntth.grandsoniq.core.model.AudioTierUploadInput
import ntu.ntth.grandsoniq.core.model.CatalogSubmission
import ntu.ntth.grandsoniq.core.model.ModerationStatus
import ntu.ntth.grandsoniq.core.model.Publisher
import ntu.ntth.grandsoniq.core.model.PublisherAnalyticsSummary
import ntu.ntth.grandsoniq.core.model.PublisherStatus
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.model.SongArtistCredit
import ntu.ntth.grandsoniq.core.model.SongArtistRole
import ntu.ntth.grandsoniq.core.model.User
import ntu.ntth.grandsoniq.core.network.UploadedAudioMedia
import ntu.ntth.grandsoniq.core.network.UploadedVideoMedia
import ntu.ntth.grandsoniq.core.ui.GrandSoniqArtwork
import ntu.ntth.grandsoniq.core.ui.icons.GrandSoniqIcons
import ntu.ntth.grandsoniq.feature.auth.ui.resolvePermissionDeniedMessage
import ntu.ntth.grandsoniq.feature.governance.data.ArtistSearchMatcher
import ntu.ntth.grandsoniq.feature.governance.data.GovernanceCatalogOptions
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqBackground
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqDivider
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqError
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqPanel
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextMuted
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextPrimary
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTheme
import java.text.NumberFormat
import java.util.Locale

private const val PUB_PAGE_SIZE = 10

internal enum class PublisherSubSection(@param:StringRes val labelRes: Int) {
    OVERVIEW(R.string.gov_pub_sub_overview),
    SUBMIT_SONG(R.string.gov_artist_song_tab),
    SUBMIT_ALBUM(R.string.gov_artist_album_tab),
    SUBMISSIONS(R.string.gov_pub_sub_submissions)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PublisherGovernanceSection(
    user: User?,
    summaries: List<PublisherAnalyticsSummary>,
    submissions: List<CatalogSubmission>,
    catalogOptions: GovernanceCatalogOptions,
    onUploadImage: suspend (Uri, String) -> Result<String>,
    onUploadAudio: suspend (Uri) -> Result<UploadedAudioMedia>,
    onUploadShortVideo: suspend (Uri) -> Result<UploadedVideoMedia> = { Result.failure(UnsupportedOperationException()) },
    onReadLyrics: suspend (Uri) -> Result<String> = { Result.failure(UnsupportedOperationException()) },
    onSubmitSong: suspend (publisherId: String, artistId: String, title: String, genreId: String, audioTiers: AudioTierUploadInput, coverUrl: String, lyrics: String, durationMs: Long, participatingArtistIds: List<String>, shortVideoUrl: String, artistCredits: List<SongArtistCredit>) -> Result<String>,
    onSubmitAlbum: suspend (publisherId: String, artistId: String, title: String, coverUrl: String, songIds: List<String>) -> Result<String>,
    onUpdatePublisherName: (publisherId: String, newName: String) -> Unit,
    onEnsurePublisherArtist: suspend (publisherId: String, customArtistName: String, fallbackCoverUrl: String) -> Result<Artist> = { _, _, _ ->
        Result.failure(UnsupportedOperationException())
    },
    onOpenArtistProfile: (String) -> Unit = {},
    initialSongMode: Boolean = true,
    selectedSubSection: PublisherSubSection? = null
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
    var createdAlbumSongs by remember(selectedPub.publisherId) { mutableStateOf<List<Song>>(emptyList()) }
    var songMode by remember { mutableStateOf(initialSongMode) }
    var songTitle by remember { mutableStateOf("") }
    var songLyrics by remember { mutableStateOf("") }
    var lyricsLoadedFileName by remember { mutableStateOf("") }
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
    var songArtistCredits by remember(selectedPub.publisherId) { mutableStateOf<List<SongArtistCredit>>(emptyList()) }
    var albumArtistId by remember(selectedPub.publisherId) { mutableStateOf("") }
    LaunchedEffect(publisherArtist?.id) {
        val pubArtId = publisherArtist?.id ?: return@LaunchedEffect
        if (songArtistCredits.isEmpty()) {
            songArtistCredits = listOf(SongArtistCredit(artistId = pubArtId, role = SongArtistRole.MAIN, position = 1))
        }
        if (albumArtistId.isBlank()) {
            albumArtistId = pubArtId
        }
    }
    var shortVideoUrl by remember { mutableStateOf("") }
    var shortVideoName by remember { mutableStateOf("") }
    var shortVideoDurationMs by remember { mutableLongStateOf(0L) }
    var isUploadingVideo by remember { mutableStateOf(false) }
    var albumSongIds by remember(selectedPub.publisherId) { mutableStateOf<List<String>>(emptyList()) }
    val genreOptions = remember(catalogOptions.genres) {
        catalogOptions.genres.ifEmpty { DEFAULT_GENRES }
    }
    var selectedGenreId by remember(genreOptions) { mutableStateOf(genreOptions.first().first) }
    var normalAudioUrl by remember { mutableStateOf("") }
    var normalAudioName by remember { mutableStateOf("") }
    var highAudioUrl by remember { mutableStateOf("") }
    var highAudioName by remember { mutableStateOf("") }
    var losslessAudioUrl by remember { mutableStateOf("") }
    var losslessAudioName by remember { mutableStateOf("") }
    var activeAudioPickTier by remember { mutableStateOf(AudioQuality.HIGH) }
    var audioDurationMs by remember { mutableLongStateOf(0L) }
    var coverUrl by remember { mutableStateOf("") }
    var isUploadingMedia by remember { mutableStateOf(false) }
    var uploadingTier by remember { mutableStateOf<AudioQuality?>(null) }
    var isReadingLyrics by remember { mutableStateOf(false) }
    var showMissingCoverConfirm by remember { mutableStateOf(false) }

    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                isUploadingMedia = true
                onUploadImage(uri, "grandsoniq/catalog/covers").onSuccess { coverUrl = it }
                isUploadingMedia = false
            }
        }
    }
    val shortVideoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                isUploadingVideo = true
                onUploadShortVideo(uri).onSuccess { media ->
                    shortVideoUrl = media.url
                    shortVideoName = media.displayName
                    shortVideoDurationMs = media.durationMs
                }
                isUploadingVideo = false
            }
        }
    }
    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            val targetTier = activeAudioPickTier
            scope.launch {
                isUploadingMedia = true
                uploadingTier = targetTier
                onUploadAudio(uri).onSuccess { media ->
                    when (targetTier) {
                        AudioQuality.NORMAL -> {
                            normalAudioUrl = media.url
                            normalAudioName = media.displayName
                        }
                        AudioQuality.HIGH -> {
                            highAudioUrl = media.url
                            highAudioName = media.displayName
                        }
                        AudioQuality.LOSSLESS -> {
                            losslessAudioUrl = media.url
                            losslessAudioName = media.displayName
                        }
                    }
                    if (media.durationMs > 0L) {
                        audioDurationMs = media.durationMs
                    }
                }
                uploadingTier = null
                isUploadingMedia = false
            }
        }
    }
    val lyricsPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                isReadingLyrics = true
                onReadLyrics(uri).onSuccess { loaded ->
                    songLyrics = loaded
                    lyricsLoadedFileName = uri.lastPathSegment?.substringAfterLast('/').orEmpty()
                }
                isReadingLyrics = false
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

    val songArtistsDisplay = remember(songArtistCredits, artistOptions, selectedPub.publisherName) {
        val performing = songArtistCredits.filter { it.role.isPerforming }.ifEmpty { songArtistCredits }
        performing.mapNotNull { c -> artistOptions.firstOrNull { it.id == c.artistId }?.name }
            .joinToString(", ")
            .ifBlank { selectedPub.publisherName }
    }
    val albumArtistName = remember(albumArtistId, artistOptions, selectedPub.publisherName) {
        artistOptions.firstOrNull { it.id == albumArtistId }?.name
            ?.ifBlank { selectedPub.publisherName }
            ?: selectedPub.publisherName
    }
    val selectedGenreName = genreOptions.firstOrNull { it.first == selectedGenreId }?.second ?: selectedGenreId
    val showOverviewCard = selectedSubSection == null || selectedSubSection == PublisherSubSection.OVERVIEW
    val showSubmitCard = selectedSubSection == null ||
        selectedSubSection == PublisherSubSection.SUBMIT_SONG ||
        selectedSubSection == PublisherSubSection.SUBMIT_ALBUM
    val showSubmissionsCard = selectedSubSection == null || selectedSubSection == PublisherSubSection.SUBMISSIONS
    val activeSongMode = when (selectedSubSection) {
        PublisherSubSection.SUBMIT_SONG -> true
        PublisherSubSection.SUBMIT_ALBUM -> false
        else -> songMode
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (showOverviewCard) {
            GovernanceSectionCard(title = selectedPub.publisherName) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                StatusBadge(
                    label = stringResource(selectedPub.status.displayNameRes),
                    isPositive = selectedPub.status == PublisherStatus.ACTIVE,
                    isError = selectedPub.status != PublisherStatus.ACTIVE
                )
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
                                if (songArtistCredits.isEmpty()) {
                                    songArtistCredits = listOf(SongArtistCredit(artistId = created.id, role = SongArtistRole.MAIN, position = 1))
                                }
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
        val ownPlaylists = remember(catalogOptions.playlists, user?.uid) {
            val uid = user?.uid.orEmpty()
            if (uid.isBlank()) emptyList() else catalogOptions.playlists.filter { it.ownerId == uid }
        }
        val ownAlbums = remember(submissions) { submissions.filter { it.type == "album" } }
        val ownSongs = remember(submissions) { submissions.filter { it.type == "song" } }
        var overviewCatalogTab by remember(selectedPub.publisherId) { mutableStateOf("all") }
        var overviewPage by remember(selectedPub.publisherId) { mutableIntStateOf(0) }
        LaunchedEffect(overviewCatalogTab) { overviewPage = 0 }

        val overviewCount = ownAlbums.size + ownPlaylists.size + ownSongs.size
        val numberFormatter = remember { NumberFormat.getNumberInstance(Locale.US) }

        GovernanceSectionCard(title = stringResource(R.string.gov_pub_overview_catalog_title, overviewCount)) {
            val allTabLabel = stringResource(R.string.gov_pub_catalog_all, overviewCount)
            val albumTabLabel = stringResource(R.string.gov_pub_catalog_albums, ownAlbums.size)
            val playlistTabLabel = stringResource(R.string.gov_pub_catalog_playlists, ownPlaylists.size)
            val songTabLabel = stringResource(R.string.gov_pub_catalog_songs, ownSongs.size)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val tabs = listOf(
                    "all" to allTabLabel,
                    "album" to albumTabLabel,
                    "playlist" to playlistTabLabel,
                    "song" to songTabLabel
                )
                tabs.forEach { (key, label) ->
                    GovernanceChip(
                        label = label,
                        selected = overviewCatalogTab == key,
                        onClick = { overviewCatalogTab = key }
                    )
                }
            }
            val combinedRows = remember(overviewCatalogTab, ownAlbums, ownPlaylists, ownSongs) {
                buildList<Triple<String, String, String>> {
                    if (overviewCatalogTab == "all" || overviewCatalogTab == "album") {
                        ownAlbums.forEach { alb ->
                            add(Triple("alb_${alb.id}", alb.coverUrl, "ALBUM|${alb.title}|${alb.artistName}|${alb.moderationStatus.key}|0"))
                        }
                    }
                    if (overviewCatalogTab == "all" || overviewCatalogTab == "playlist") {
                        ownPlaylists.forEach { pl ->
                            add(Triple("pl_${pl.id}", pl.coverUrl, "PLAYLIST|${pl.name}|${pl.ownerName}|approved|${pl.songIds.size}"))
                        }
                    }
                    if (overviewCatalogTab == "all" || overviewCatalogTab == "song") {
                        ownSongs.forEach { s ->
                            add(Triple("song_${s.id}", s.coverUrl, "SONG|${s.title}|${s.artistName}|${s.moderationStatus.key}|${s.playCount}"))
                        }
                    }
                }
            }
            val totalOverviewPages = ((combinedRows.size + PUB_PAGE_SIZE - 1) / PUB_PAGE_SIZE).coerceAtLeast(1)
            val safeOverviewPage = overviewPage.coerceIn(0, totalOverviewPages - 1)
            val pagedOverviewRows = remember(combinedRows, safeOverviewPage) {
                combinedRows.drop(safeOverviewPage * PUB_PAGE_SIZE).take(PUB_PAGE_SIZE)
            }
            if (combinedRows.isEmpty()) {
                Text(stringResource(R.string.gov_pub_catalog_empty), fontSize = 12.sp, color = GrandSoniqTextMuted)
            }
            pagedOverviewRows.forEach { (_, rowCover, encoded) ->
                val parts = encoded.split("|", limit = 5)
                val kind = parts.getOrElse(0) { "SONG" }
                val title = parts.getOrElse(1) { "" }
                val artist = parts.getOrElse(2) { "" }
                val modKey = parts.getOrElse(3) { "approved" }
                val metric = parts.getOrElse(4) { "0" }.toLongOrNull() ?: 0L
                val status = ModerationStatus.fromKey(modKey)
                GovernanceItemCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        GrandSoniqArtwork(
                            url = rowCover,
                            modifier = Modifier.size(44.dp),
                            shape = RoundedCornerShape(8.dp),
                            fallbackIcon = when (kind) {
                                "ALBUM" -> GrandSoniqIcons.Album
                                "PLAYLIST" -> GrandSoniqIcons.QueueMusic
                                else -> GrandSoniqIcons.MusicNote
                            }
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = title,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = GrandSoniqTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val meta = buildList {
                                if (artist.isNotBlank()) add(artist)
                                when (kind) {
                                    "PLAYLIST" -> add(stringResource(R.string.gov_editor_playlist_tracks_count, metric.toInt()))
                                    "SONG" -> add(stringResource(R.string.gov_editor_plays_count, numberFormatter.format(metric)))
                                    else -> add(stringResource(R.string.home_banner_badge_album))
                                }
                            }.joinToString(" · ")
                            Text(meta, fontSize = 11.sp, color = GrandSoniqTextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (kind != "PLAYLIST") {
                            StatusBadge(
                                label = stringResource(status.displayNameRes),
                                isPositive = status == ModerationStatus.APPROVED,
                                isError = status == ModerationStatus.REJECTED || status == ModerationStatus.REMOVED
                            )
                        }
                    }
                }
            }
            GovernancePaginationBar(
                currentPage = safeOverviewPage,
                totalPages = totalOverviewPages,
                totalItems = combinedRows.size,
                onPageChange = { overviewPage = it }
            )
        }
        }

        if (showSubmitCard) {
        GovernanceSectionCard(title = stringResource(R.string.gov_pub_submit_header)) {
            if (selectedSubSection == null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GovernanceChip(
                        label = stringResource(R.string.gov_artist_song_tab),
                        selected = activeSongMode,
                        onClick = { songMode = true }
                    )
                    GovernanceChip(
                        label = stringResource(R.string.gov_artist_album_tab),
                        selected = !activeSongMode,
                        onClick = { songMode = false }
                    )
                }
            }

            if (activeSongMode) {
                val currentAudioTiers = AudioTierUploadInput(
                    normalUrl = normalAudioUrl,
                    highUrl = highAudioUrl,
                    losslessUrl = losslessAudioUrl
                )
                val primaryAudioName = listOf(highAudioName, normalAudioName, losslessAudioName)
                    .firstOrNull { it.isNotBlank() }
                    .orEmpty()
                SongSubmissionPreviewCard(
                    title = songTitle,
                    artistName = songArtistsDisplay,
                    genreName = selectedGenreName,
                    albumName = null,
                    coverUrl = coverUrl,
                    durationMs = audioDurationMs,
                    audioDisplayName = primaryAudioName,
                    hasShortVideo = shortVideoUrl.isNotBlank()
                )
                GovernanceField(
                    value = songTitle,
                    onValueChange = { songTitle = it },
                    label = stringResource(R.string.gov_song_title_label)
                )
                ParticipatingArtistsPicker(
                    label = stringResource(R.string.gov_participating_artists_label),
                    allArtists = artistOptions,
                    selectedArtistIds = songArtistCredits.map { it.artistId },
                    allowReorderPrimary = true,
                    onSelectedArtistIdsChange = {},
                    selectedCredits = songArtistCredits,
                    onSelectedCreditsChange = { songArtistCredits = it },
                    onCreateArtistFromQuery = { typedName ->
                        handleCreateArtistFromQuery(typedName) { created ->
                            val role = if (songArtistCredits.none { it.role == SongArtistRole.MAIN }) {
                                SongArtistRole.MAIN
                            } else {
                                SongArtistRole.FEATURED
                            }
                            if (songArtistCredits.none { it.artistId == created.id }) {
                                songArtistCredits = songArtistCredits + SongArtistCredit(
                                    artistId = created.id,
                                    role = role,
                                    position = songArtistCredits.size + 1
                                )
                            }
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
                OutlinedButton(
                    onClick = { coverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    enabled = !isUploadingMedia && !isUploadingVideo,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.gov_pick_cover_btn), fontSize = 12.sp, color = GrandSoniqAccent)
                }
                ShortVideoCanvasPicker(
                    shortVideoUrl = shortVideoUrl,
                    durationMs = shortVideoDurationMs,
                    displayName = shortVideoName,
                    isUploading = isUploadingVideo,
                    onPickVideo = {
                        shortVideoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                    },
                    onClearVideo = {
                        shortVideoUrl = ""
                        shortVideoName = ""
                        shortVideoDurationMs = 0L
                    }
                )
                AudioTierUploadSlots(
                    normalUrl = normalAudioUrl,
                    normalName = normalAudioName,
                    highUrl = highAudioUrl,
                    highName = highAudioName,
                    losslessUrl = losslessAudioUrl,
                    losslessName = losslessAudioName,
                    isUploading = isUploadingMedia,
                    uploadingTier = uploadingTier,
                    onPickTier = { tier ->
                        activeAudioPickTier = tier
                        audioPicker.launch("audio/*")
                    },
                    onClearTier = { tier ->
                        when (tier) {
                            AudioQuality.NORMAL -> {
                                normalAudioUrl = ""
                                normalAudioName = ""
                            }
                            AudioQuality.HIGH -> {
                                highAudioUrl = ""
                                highAudioName = ""
                            }
                            AudioQuality.LOSSLESS -> {
                                losslessAudioUrl = ""
                                losslessAudioName = ""
                            }
                        }
                    }
                )
                LyricsInputWithFileUpload(
                    lyrics = songLyrics,
                    onLyricsChange = {
                        songLyrics = it
                        if (it.isBlank()) lyricsLoadedFileName = ""
                    },
                    loadedFileName = lyricsLoadedFileName,
                    isReading = isReadingLyrics,
                    onPickLyricsFile = { lyricsPicker.launch(arrayOf("*/*")) }
                )
                val primaryArtist = remember(songArtistCredits, artistOptions, publisherArtist) {
                    val mainId = songArtistCredits.firstOrNull { it.role == SongArtistRole.MAIN }?.artistId
                        ?: songArtistCredits.firstOrNull()?.artistId
                    mainId?.let { aid -> artistOptions.firstOrNull { it.id == aid } } ?: publisherArtist
                }
                val primaryArtistName = primaryArtist?.name?.takeIf { it.isNotBlank() }
                    ?: selectedPub.publisherName
                val primaryArtistCoverFallback = remember(primaryArtist) {
                    primaryArtist?.avatarUrl?.trim()?.ifBlank { primaryArtist.coverUrl.trim() }.orEmpty()
                }
                val performSongSubmit: (String) -> Unit = { resolvedCover ->
                    scope.launch {
                        val submitCredits = songArtistCredits
                        val submitArtistIds = submitCredits.map { it.artistId }
                        val primaryId = submitCredits.firstOrNull { it.role == SongArtistRole.MAIN }?.artistId
                            ?: submitArtistIds.firstOrNull().orEmpty()
                        onSubmitSong(
                            selectedPub.publisherId,
                            primaryId,
                            songTitle,
                            selectedGenreId,
                            currentAudioTiers,
                            resolvedCover,
                            songLyrics,
                            audioDurationMs,
                            submitArtistIds,
                            shortVideoUrl,
                            submitCredits
                        ).onSuccess {
                            songTitle = ""
                            songLyrics = ""
                            lyricsLoadedFileName = ""
                            normalAudioUrl = ""
                            normalAudioName = ""
                            highAudioUrl = ""
                            highAudioName = ""
                            losslessAudioUrl = ""
                            losslessAudioName = ""
                            audioDurationMs = 0L
                            coverUrl = ""
                            shortVideoUrl = ""
                            shortVideoName = ""
                            shortVideoDurationMs = 0L
                        }
                    }
                }

                PrimaryActionButton(
                    text = stringResource(R.string.gov_submit_song_btn),
                    enabled = selectedPub.status == PublisherStatus.ACTIVE &&
                        songTitle.isNotBlank() &&
                        currentAudioTiers.hasAnyUrl &&
                        !isUploadingMedia &&
                        !isUploadingVideo,
                    onClick = {
                        if (coverUrl.isBlank()) {
                            showMissingCoverConfirm = true
                        } else {
                            performSongSubmit(coverUrl)
                        }
                    }
                )

                if (showMissingCoverConfirm) {
                    AlertDialog(
                        onDismissRequest = { showMissingCoverConfirm = false },
                        containerColor = GrandSoniqPanel,
                        title = {
                            Text(
                                text = stringResource(R.string.gov_missing_cover_confirm_title),
                                color = GrandSoniqTextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (primaryArtistCoverFallback.isNotBlank()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        GrandSoniqArtwork(
                                            url = primaryArtistCoverFallback,
                                            modifier = Modifier.size(48.dp),
                                            shape = RoundedCornerShape(10.dp),
                                            fallbackIcon = GrandSoniqIcons.Person
                                        )
                                        Text(
                                            text = stringResource(
                                                R.string.gov_missing_cover_confirm_body,
                                                primaryArtistName
                                            ),
                                            color = GrandSoniqTextMuted,
                                            fontSize = 13.sp,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                } else {
                                    Text(
                                        text = stringResource(R.string.gov_missing_cover_no_artist_body),
                                        color = GrandSoniqTextMuted,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = {
                                showMissingCoverConfirm = false
                                performSongSubmit(primaryArtistCoverFallback)
                            }) {
                                Text(
                                    text = stringResource(R.string.gov_confirm_ok),
                                    color = GrandSoniqAccent,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showMissingCoverConfirm = false }) {
                                Text(
                                    text = stringResource(R.string.gov_confirm_cancel),
                                    color = GrandSoniqTextMuted
                                )
                            }
                        }
                    )
                }
            } else {
                val submittedOwnSongs = remember(submissions, selectedPub.publisherId) {
                    submissions
                        .filter { it.type == "song" }
                        .map { sub ->
                            Song(
                                id = sub.id,
                                title = sub.title,
                                artistId = sub.artistId,
                                artistName = sub.artistName,
                                publisherId = sub.publisherId.ifBlank { selectedPub.publisherId },
                                coverUrl = sub.coverUrl,
                                duration = sub.durationMs,
                                moderationStatus = sub.moderationStatus
                            )
                        }
                }
                val publisherSongsForAlbum = remember(catalogOptions.songs, submittedOwnSongs, createdAlbumSongs, selectedPub.publisherId) {
                    val combined = (createdAlbumSongs + submittedOwnSongs + catalogOptions.songs).distinctBy { it.id }
                    val own = combined.filter { it.publisherId == selectedPub.publisherId }
                    val others = combined.filter { it.publisherId != selectedPub.publisherId }
                    own + others
                }
                val autoAlbumCover = remember(coverUrl, albumSongIds, publisherSongsForAlbum) {
                    coverUrl.ifBlank {
                        albumSongIds.firstNotNullOfOrNull { sid ->
                            publisherSongsForAlbum.firstOrNull { it.id == sid }?.coverUrl?.takeIf(String::isNotBlank)
                        }.orEmpty()
                    }
                }
                var showInlineTrackUploader by remember(selectedPub.publisherId) { mutableStateOf(false) }
                var inlineTrackTitle by remember { mutableStateOf("") }
                var inlineTrackLyrics by remember { mutableStateOf("") }
                var inlineTrackLyricsFile by remember { mutableStateOf("") }
                var inlineTrackGenreId by remember(genreOptions) { mutableStateOf(genreOptions.first().first) }
                var inlineTrackCredits by remember(albumArtistId) {
                    mutableStateOf(
                        if (albumArtistId.isNotBlank()) {
                            listOf(SongArtistCredit(artistId = albumArtistId, role = SongArtistRole.MAIN, position = 1))
                        } else {
                            emptyList()
                        }
                    )
                }
                var inlineTrackCoverUrl by remember { mutableStateOf("") }
                var inlineTrackVideoUrl by remember { mutableStateOf("") }
                var inlineTrackVideoName by remember { mutableStateOf("") }
                var inlineTrackVideoDurationMs by remember { mutableLongStateOf(0L) }
                var inlineNormalUrl by remember { mutableStateOf("") }
                var inlineNormalName by remember { mutableStateOf("") }
                var inlineHighUrl by remember { mutableStateOf("") }
                var inlineHighName by remember { mutableStateOf("") }
                var inlineLosslessUrl by remember { mutableStateOf("") }
                var inlineLosslessName by remember { mutableStateOf("") }
                var inlineActiveAudioTier by remember { mutableStateOf(AudioQuality.HIGH) }
                var inlineDurationMs by remember { mutableLongStateOf(0L) }
                var inlineUploadingMedia by remember { mutableStateOf(false) }
                var inlineUploadingTier by remember { mutableStateOf<AudioQuality?>(null) }
                var inlineUploadingVideo by remember { mutableStateOf(false) }
                var inlineReadingLyrics by remember { mutableStateOf(false) }

                val inlineTrackCoverPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
                    if (uri != null) {
                        scope.launch {
                            inlineUploadingMedia = true
                            onUploadImage(uri, "grandsoniq/catalog/covers").onSuccess { inlineTrackCoverUrl = it }
                            inlineUploadingMedia = false
                        }
                    }
                }
                val inlineTrackVideoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
                    if (uri != null) {
                        scope.launch {
                            inlineUploadingVideo = true
                            onUploadShortVideo(uri).onSuccess { media ->
                                inlineTrackVideoUrl = media.url
                                inlineTrackVideoName = media.displayName
                                inlineTrackVideoDurationMs = media.durationMs
                            }
                            inlineUploadingVideo = false
                        }
                    }
                }
                val inlineTrackAudioPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
                    if (uri != null) {
                        val targetTier = inlineActiveAudioTier
                        scope.launch {
                            inlineUploadingMedia = true
                            inlineUploadingTier = targetTier
                            onUploadAudio(uri).onSuccess { media ->
                                when (targetTier) {
                                    AudioQuality.NORMAL -> {
                                        inlineNormalUrl = media.url
                                        inlineNormalName = media.displayName
                                    }
                                    AudioQuality.HIGH -> {
                                        inlineHighUrl = media.url
                                        inlineHighName = media.displayName
                                    }
                                    AudioQuality.LOSSLESS -> {
                                        inlineLosslessUrl = media.url
                                        inlineLosslessName = media.displayName
                                    }
                                }
                                if (media.durationMs > 0L) inlineDurationMs = media.durationMs
                            }
                            inlineUploadingTier = null
                            inlineUploadingMedia = false
                        }
                    }
                }
                val inlineTrackLyricsPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                    if (uri != null) {
                        scope.launch {
                            inlineReadingLyrics = true
                            onReadLyrics(uri).onSuccess { loaded ->
                                inlineTrackLyrics = loaded
                                inlineTrackLyricsFile = uri.lastPathSegment?.substringAfterLast('/').orEmpty()
                            }
                            inlineReadingLyrics = false
                        }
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
                ArtistAutocompleteField(
                    artists = artistOptions,
                    label = stringResource(R.string.gov_artist_picker_label),
                    selectedArtistId = albumArtistId,
                    clearQueryOnPick = true,
                    onSelectArtist = { art ->
                        albumArtistId = art.id
                        if (inlineTrackCredits.isEmpty()) {
                            inlineTrackCredits = listOf(SongArtistCredit(artistId = art.id, role = SongArtistRole.MAIN, position = 1))
                        }
                    },
                    onCreateArtistFromQuery = { typedName ->
                        handleCreateArtistFromQuery(typedName) { created ->
                            albumArtistId = created.id
                            if (inlineTrackCredits.isEmpty()) {
                                inlineTrackCredits = listOf(SongArtistCredit(artistId = created.id, role = SongArtistRole.MAIN, position = 1))
                            }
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
                SongMultiPickerBlock(
                    label = stringResource(R.string.gov_album_song_picker_label, albumSongIds.size),
                    songs = publisherSongsForAlbum,
                    selectedSongIds = albumSongIds,
                    onSelectedSongIdsChange = { albumSongIds = it },
                    allowReorder = true
                )
                OutlinedButton(
                    onClick = { showInlineTrackUploader = !showInlineTrackUploader },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(
                            if (showInlineTrackUploader) R.string.gov_album_upload_inline_close
                            else R.string.gov_album_upload_inline_toggle
                        ),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = GrandSoniqAccent
                    )
                }
                if (showInlineTrackUploader) {
                    val inlineTiers = AudioTierUploadInput(
                        normalUrl = inlineNormalUrl,
                        highUrl = inlineHighUrl,
                        losslessUrl = inlineLosslessUrl
                    )
                    GovernanceItemCard {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            GovernanceField(
                                value = inlineTrackTitle,
                                onValueChange = { inlineTrackTitle = it },
                                label = stringResource(R.string.gov_song_title_label)
                            )
                            ParticipatingArtistsPicker(
                                label = stringResource(R.string.gov_participating_artists_label),
                                allArtists = artistOptions,
                                selectedArtistIds = inlineTrackCredits.map { it.artistId },
                                allowReorderPrimary = true,
                                onSelectedArtistIdsChange = {},
                                selectedCredits = inlineTrackCredits,
                                onSelectedCreditsChange = { inlineTrackCredits = it },
                                onCreateArtistFromQuery = { typedName ->
                                    handleCreateArtistFromQuery(typedName) { created ->
                                        val role = if (inlineTrackCredits.none { it.role == SongArtistRole.MAIN }) {
                                            SongArtistRole.MAIN
                                        } else {
                                            SongArtistRole.FEATURED
                                        }
                                        if (inlineTrackCredits.none { it.artistId == created.id }) {
                                            inlineTrackCredits = inlineTrackCredits + SongArtistCredit(
                                                artistId = created.id,
                                                role = role,
                                                position = inlineTrackCredits.size + 1
                                            )
                                        }
                                    }
                                }
                            )
                            PickerLabelText(stringResource(R.string.gov_genre_picker_label))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(genreOptions, key = { "inline_${it.first}" }) { (gid, gname) ->
                                    GovernanceChip(
                                        label = gname,
                                        selected = inlineTrackGenreId == gid,
                                        onClick = { inlineTrackGenreId = gid }
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = { inlineTrackCoverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                enabled = !inlineUploadingMedia && !inlineUploadingVideo,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(stringResource(R.string.gov_pick_cover_btn), fontSize = 12.sp, color = GrandSoniqAccent)
                            }
                            ShortVideoCanvasPicker(
                                shortVideoUrl = inlineTrackVideoUrl,
                                durationMs = inlineTrackVideoDurationMs,
                                displayName = inlineTrackVideoName,
                                isUploading = inlineUploadingVideo,
                                onPickVideo = {
                                    inlineTrackVideoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                                },
                                onClearVideo = {
                                    inlineTrackVideoUrl = ""
                                    inlineTrackVideoName = ""
                                    inlineTrackVideoDurationMs = 0L
                                }
                            )
                            AudioTierUploadSlots(
                                normalUrl = inlineNormalUrl,
                                normalName = inlineNormalName,
                                highUrl = inlineHighUrl,
                                highName = inlineHighName,
                                losslessUrl = inlineLosslessUrl,
                                losslessName = inlineLosslessName,
                                isUploading = inlineUploadingMedia,
                                uploadingTier = inlineUploadingTier,
                                onPickTier = { tier ->
                                    inlineActiveAudioTier = tier
                                    inlineTrackAudioPicker.launch("audio/*")
                                },
                                onClearTier = { tier ->
                                    when (tier) {
                                        AudioQuality.NORMAL -> { inlineNormalUrl = ""; inlineNormalName = "" }
                                        AudioQuality.HIGH -> { inlineHighUrl = ""; inlineHighName = "" }
                                        AudioQuality.LOSSLESS -> { inlineLosslessUrl = ""; inlineLosslessName = "" }
                                    }
                                }
                            )
                            LyricsInputWithFileUpload(
                                lyrics = inlineTrackLyrics,
                                onLyricsChange = {
                                    inlineTrackLyrics = it
                                    if (it.isBlank()) inlineTrackLyricsFile = ""
                                },
                                loadedFileName = inlineTrackLyricsFile,
                                isReading = inlineReadingLyrics,
                                onPickLyricsFile = { inlineTrackLyricsPicker.launch(arrayOf("*/*")) }
                            )
                            PrimaryActionButton(
                                text = stringResource(R.string.gov_album_upload_add_btn),
                                enabled = selectedPub.status == PublisherStatus.ACTIVE &&
                                    inlineTrackTitle.isNotBlank() &&
                                    inlineTiers.hasAnyUrl &&
                                    !inlineUploadingMedia &&
                                    !inlineUploadingVideo,
                                onClick = {
                                    scope.launch {
                                        val creditsToSend = inlineTrackCredits.ifEmpty {
                                            albumArtistId.takeIf { it.isNotBlank() }?.let {
                                                listOf(SongArtistCredit(artistId = it, role = SongArtistRole.MAIN, position = 1))
                                            }.orEmpty()
                                        }
                                        val artistIdsToSend = creditsToSend.map { it.artistId }
                                        val primaryId = creditsToSend.firstOrNull { it.role == SongArtistRole.MAIN }?.artistId
                                            ?: artistIdsToSend.firstOrNull().orEmpty()
                                        val primaryArt = artistOptions.firstOrNull { it.id == primaryId } ?: publisherArtist
                                        val resolvedTrackCover = inlineTrackCoverUrl.trim()
                                            .ifBlank { coverUrl.trim() }
                                            .ifBlank {
                                                primaryArt?.avatarUrl?.trim()?.ifBlank { primaryArt.coverUrl.trim() }.orEmpty()
                                            }
                                        val resolvedTrackArtistName = creditsToSend
                                            .filter { it.role.isPerforming }
                                            .ifEmpty { creditsToSend }
                                            .mapNotNull { c -> artistOptions.firstOrNull { it.id == c.artistId }?.name }
                                            .joinToString(", ")
                                            .ifBlank { albumArtistName }
                                        onSubmitSong(
                                            selectedPub.publisherId,
                                            primaryId,
                                            inlineTrackTitle.trim(),
                                            inlineTrackGenreId,
                                            inlineTiers,
                                            resolvedTrackCover,
                                            inlineTrackLyrics,
                                            inlineDurationMs,
                                            artistIdsToSend,
                                            inlineTrackVideoUrl,
                                            creditsToSend
                                        ).onSuccess { newSongId ->
                                            val newSong = Song(
                                                id = newSongId,
                                                title = inlineTrackTitle.trim(),
                                                artistId = primaryId,
                                                artistName = resolvedTrackArtistName,
                                                publisherId = selectedPub.publisherId,
                                                coverUrl = resolvedTrackCover,
                                                duration = inlineDurationMs,
                                                moderationStatus = ModerationStatus.PENDING
                                            )
                                            createdAlbumSongs = (createdAlbumSongs + newSong).distinctBy { it.id }
                                            if (newSongId.isNotBlank() && newSongId !in albumSongIds) {
                                                albumSongIds = albumSongIds + newSongId
                                            }
                                            inlineTrackTitle = ""
                                            inlineTrackLyrics = ""
                                            inlineTrackLyricsFile = ""
                                            inlineTrackCoverUrl = ""
                                            inlineTrackVideoUrl = ""
                                            inlineTrackVideoName = ""
                                            inlineTrackVideoDurationMs = 0L
                                            inlineNormalUrl = ""
                                            inlineNormalName = ""
                                            inlineHighUrl = ""
                                            inlineHighName = ""
                                            inlineLosslessUrl = ""
                                            inlineLosslessName = ""
                                            inlineDurationMs = 0L
                                            showInlineTrackUploader = false
                                        }
                                    }
                                }
                            )
                        }
                    }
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
                        scope.launch {
                            onSubmitAlbum(selectedPub.publisherId, albumArtistId, albumTitle, coverUrl, albumSongIds)
                                .onSuccess {
                                    albumTitle = ""
                                    coverUrl = ""
                                    albumSongIds = emptyList()
                                    createdAlbumSongs = emptyList()
                                }
                        }
                    }
                )
            }
        }
        }

        if (showSubmissionsCard) {
        val pendingSubmissions = remember(submissions) {
            submissions.filter { it.moderationStatus == ModerationStatus.PENDING }
        }
        val approvedSubmissions = remember(submissions) {
            submissions.filter { it.moderationStatus == ModerationStatus.APPROVED }
        }
        val rejectedSubmissions = remember(submissions) {
            submissions.filter {
                it.moderationStatus == ModerationStatus.REJECTED || it.moderationStatus == ModerationStatus.REMOVED
            }
        }
        var selectedSubmissionTab by remember(selectedPub.publisherId) {
            mutableStateOf<ModerationStatus?>(null)
        }
        var submissionsPage by remember(selectedPub.publisherId) { mutableIntStateOf(0) }
        LaunchedEffect(selectedSubmissionTab) { submissionsPage = 0 }
        val visibleSubmissions = remember(
            submissions,
            pendingSubmissions,
            approvedSubmissions,
            rejectedSubmissions,
            selectedSubmissionTab
        ) {
            when (selectedSubmissionTab) {
                ModerationStatus.PENDING -> pendingSubmissions
                ModerationStatus.APPROVED -> approvedSubmissions
                ModerationStatus.REJECTED -> rejectedSubmissions
                else -> submissions
            }
        }
        val totalSubPages = ((visibleSubmissions.size + PUB_PAGE_SIZE - 1) / PUB_PAGE_SIZE).coerceAtLeast(1)
        val safeSubPage = submissionsPage.coerceIn(0, totalSubPages - 1)
        val pagedSubmissions = remember(visibleSubmissions, safeSubPage) {
            visibleSubmissions.drop(safeSubPage * PUB_PAGE_SIZE).take(PUB_PAGE_SIZE)
        }

        GovernanceSectionCard(title = stringResource(R.string.gov_submissions_header, submissions.size)) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GovernanceChip(
                    label = stringResource(R.string.gov_submissions_all_filter, submissions.size),
                    selected = selectedSubmissionTab == null,
                    onClick = { selectedSubmissionTab = null }
                )
                GovernanceChip(
                    label = stringResource(R.string.gov_submissions_pending_header, pendingSubmissions.size),
                    selected = selectedSubmissionTab == ModerationStatus.PENDING,
                    onClick = { selectedSubmissionTab = ModerationStatus.PENDING }
                )
                GovernanceChip(
                    label = stringResource(R.string.gov_submissions_approved_header, approvedSubmissions.size),
                    selected = selectedSubmissionTab == ModerationStatus.APPROVED,
                    onClick = { selectedSubmissionTab = ModerationStatus.APPROVED }
                )
                GovernanceChip(
                    label = stringResource(R.string.gov_submissions_rejected_header, rejectedSubmissions.size),
                    selected = selectedSubmissionTab == ModerationStatus.REJECTED,
                    onClick = { selectedSubmissionTab = ModerationStatus.REJECTED }
                )
            }
            if (visibleSubmissions.isEmpty()) {
                Text(
                    text = if (selectedSubmissionTab == ModerationStatus.PENDING) {
                        stringResource(R.string.gov_submissions_pending_empty)
                    } else {
                        stringResource(R.string.gov_queue_empty)
                    },
                    fontSize = 12.sp,
                    color = GrandSoniqTextMuted
                )
            }
            pagedSubmissions.forEach { sub ->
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
                        if (sub.artistName.isNotBlank()) {
                            Text(
                                text = sub.artistName,
                                fontSize = 11.sp,
                                color = GrandSoniqTextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (sub.moderationStatus != ModerationStatus.APPROVED && sub.reviewNote.isNotBlank()) {
                            Text(stringResource(R.string.gov_review_note_format, sub.reviewNote), fontSize = 11.sp, color = GrandSoniqError)
                        }
                    }
                }
            }
            GovernancePaginationBar(
                currentPage = safeSubPage,
                totalPages = totalSubPages,
                totalItems = visibleSubmissions.size,
                onPageChange = { submissionsPage = it }
            )
        }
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
                submissions = listOf(
                    CatalogSubmission(
                        id = "s_pub_1",
                        type = "song",
                        title = "Chúng Ta Của Tương Lai",
                        artistName = "Sơn Tùng M-TP",
                        moderationStatus = ModerationStatus.PENDING
                    ),
                    CatalogSubmission(
                        id = "s_pub_2",
                        type = "song",
                        title = "Đừng Làm Trái Tim Anh Đau",
                        artistName = "Sơn Tùng M-TP",
                        moderationStatus = ModerationStatus.APPROVED
                    ),
                    CatalogSubmission(
                        id = "s_pub_3",
                        type = "song",
                        title = "Bản Demo Thiếu Metadata",
                        artistName = "Sơn Tùng M-TP",
                        moderationStatus = ModerationStatus.REJECTED,
                        reviewNote = "Vui lòng bổ sung ảnh bìa chuẩn."
                    )
                ),
                catalogOptions = previewCatalogSample,
                onUploadImage = { _, _ -> Result.success("") },
                onUploadAudio = { Result.success(UploadedAudioMedia("", 210_000L, "demo.mp3")) },
                onSubmitSong = { _, _, _, _, _, _, _, _, _, _, _ -> Result.success("preview_song") },
                onSubmitAlbum = { _, _, _, _, _ -> Result.success("preview_album") },
                onUpdatePublisherName = { _, _ -> }
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF111514, name = "Publisher Governance - Album")
@Composable
private fun PublisherGovernanceAlbumPreview() {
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
                        status = PublisherStatus.ACTIVE
                    )
                ),
                submissions = emptyList(),
                catalogOptions = previewCatalogSample,
                onUploadImage = { _, _ -> Result.success("") },
                onUploadAudio = { Result.success(UploadedAudioMedia("", 210_000L, "demo.mp3")) },
                onSubmitSong = { _, _, _, _, _, _, _, _, _, _, _ -> Result.success("preview_song") },
                onSubmitAlbum = { _, _, _, _, _ -> Result.success("preview_album") },
                onUpdatePublisherName = { _, _ -> },
                initialSongMode = false
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF111514, name = "Publisher Governance - Suspended")
@Composable
private fun PublisherGovernanceSuspendedPreview() {
    val previewUser = User(
        uid = "pub_002",
        email = "suspended@grandsoniq.com",
        adminRoles = listOf(AdminRole.PUBLISHER),
        accountStatus = "active"
    )
    GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
        Column(modifier = Modifier.background(GrandSoniqBackground).padding(16.dp)) {
            PublisherGovernanceSection(
                user = previewUser,
                summaries = listOf(
                    PublisherAnalyticsSummary(
                        publisherId = "p2",
                        publisherName = "Indie Records",
                        status = PublisherStatus.SUSPENDED
                    )
                ),
                submissions = emptyList(),
                catalogOptions = previewCatalogSample,
                onUploadImage = { _, _ -> Result.success("") },
                onUploadAudio = { Result.success(UploadedAudioMedia("", 0L, "")) },
                onSubmitSong = { _, _, _, _, _, _, _, _, _, _, _ -> Result.success("") },
                onSubmitAlbum = { _, _, _, _, _ -> Result.success("") },
                onUpdatePublisherName = { _, _ -> }
            )
        }
    }
}
