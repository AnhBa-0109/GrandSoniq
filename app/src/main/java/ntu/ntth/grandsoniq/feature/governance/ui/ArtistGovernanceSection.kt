package ntu.ntth.grandsoniq.feature.governance.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import ntu.ntth.grandsoniq.core.model.ArtistAnalyticsSummary
import ntu.ntth.grandsoniq.core.model.AudioTierUploadInput
import ntu.ntth.grandsoniq.core.model.CatalogSubmission
import ntu.ntth.grandsoniq.core.model.ModerationStatus
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.model.SongArtistCredit
import ntu.ntth.grandsoniq.core.model.SongArtistRole
import ntu.ntth.grandsoniq.core.model.User
import ntu.ntth.grandsoniq.core.network.UploadedAudioMedia
import ntu.ntth.grandsoniq.core.network.UploadedVideoMedia
import ntu.ntth.grandsoniq.core.ui.GrandSoniqArtwork
import ntu.ntth.grandsoniq.core.ui.icons.GrandSoniqIcons
import ntu.ntth.grandsoniq.feature.auth.ui.resolvePermissionDeniedMessage
import ntu.ntth.grandsoniq.feature.governance.data.GovernanceCatalogOptions
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqBackground
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqError
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextMuted
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextPrimary
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ArtistGovernanceSection(
    user: User?,
    summaries: List<ArtistAnalyticsSummary>,
    submissions: List<CatalogSubmission>,
    catalogOptions: GovernanceCatalogOptions,
    onUploadImage: suspend (Uri, String) -> Result<String>,
    onUploadAudio: suspend (Uri) -> Result<UploadedAudioMedia>,
    onUploadShortVideo: suspend (Uri) -> Result<UploadedVideoMedia> = { Result.failure(UnsupportedOperationException()) },
    onReadLyrics: suspend (Uri) -> Result<String> = { Result.failure(UnsupportedOperationException()) },
    onUpdateProfile: (artistId: String, name: String, bio: String, avatarUrl: String, coverUrl: String) -> Unit,
    onSubmitSong: (artistId: String, title: String, genreId: String, audioTiers: AudioTierUploadInput, coverUrl: String, lyrics: String, albumId: String, durationMs: Long, participatingArtistIds: List<String>, shortVideoUrl: String, artistCredits: List<SongArtistCredit>) -> Unit,
    onUpdateSong: (songId: String, title: String, genreId: String, audioTiers: AudioTierUploadInput, coverUrl: String, lyrics: String, durationMs: Long?, participatingArtistIds: List<String>, shortVideoUrl: String, artistCredits: List<SongArtistCredit>) -> Unit,
    onSubmitAlbum: (artistId: String, title: String, coverUrl: String, songIds: List<String>) -> Unit,
    onSubmitAlbumSong: suspend (artistId: String, title: String, genreId: String, audioTiers: AudioTierUploadInput, coverUrl: String, lyrics: String, durationMs: Long, participatingArtistIds: List<String>, shortVideoUrl: String, artistCredits: List<SongArtistCredit>) -> Result<String> = { _, _, _, _, _, _, _, _, _, _ -> Result.failure(UnsupportedOperationException()) },
    onDeleteSong: (songId: String, title: String) -> Unit = { _, _ -> },
    initialSongMode: Boolean = true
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

    var artistNameInput by remember(selectedArtist.artistId, selectedArtist.artistName) {
        mutableStateOf(selectedArtist.artistName)
    }
    var bioInput by remember(selectedArtist.artistId, selectedArtist.bio) {
        mutableStateOf(selectedArtist.bio)
    }
    var avatarUrlInput by remember(selectedArtist.artistId, selectedArtist.avatarUrl) {
        mutableStateOf(selectedArtist.avatarUrl)
    }
    var coverUrlInput by remember(selectedArtist.artistId, selectedArtist.coverUrl) {
        mutableStateOf(selectedArtist.coverUrl)
    }

    var songMode by remember { mutableStateOf(initialSongMode) }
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
    var songArtistCredits by remember(selectedArtist.artistId) {
        mutableStateOf(
            listOf(SongArtistCredit(artistId = selectedArtist.artistId, role = SongArtistRole.MAIN, position = 1))
        )
    }
    var shortVideoUrl by remember { mutableStateOf("") }
    var shortVideoName by remember { mutableStateOf("") }
    var shortVideoDurationMs by remember { mutableLongStateOf(0L) }
    var isUploadingVideo by remember { mutableStateOf(false) }
    var normalAudioUrl by remember { mutableStateOf("") }
    var normalAudioName by remember { mutableStateOf("") }
    var highAudioUrl by remember { mutableStateOf("") }
    var highAudioName by remember { mutableStateOf("") }
    var losslessAudioUrl by remember { mutableStateOf("") }
    var losslessAudioName by remember { mutableStateOf("") }
    var activeAudioPickTier by remember { mutableStateOf(AudioQuality.HIGH) }
    var audioDurationMs by remember { mutableLongStateOf(0L) }
    var itemCoverUrl by remember { mutableStateOf("") }
    var isUploadingMedia by remember { mutableStateOf(false) }
    var uploadingTier by remember { mutableStateOf<AudioQuality?>(null) }
    var isReadingLyrics by remember { mutableStateOf(false) }
    var lyricsLoadedFileName by remember { mutableStateOf("") }
    var pendingDeleteSong by remember { mutableStateOf<Pair<String, String>?>(null) }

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
        val resolvedArtistName = artistNameInput.ifBlank { selectedArtist.artistName }
        GovernanceSectionCard(title = resolvedArtistName) {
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
                    Text(
                        text = resolvedArtistName,
                        color = GrandSoniqTextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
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
                name = resolvedArtistName,
                bio = bioInput,
                avatarUrl = avatarUrlInput.ifBlank { selectedArtist.avatarUrl },
                coverUrl = coverUrlInput.ifBlank { selectedArtist.coverUrl },
                isVerified = selectedArtist.isVerified
            )
            GovernanceField(
                value = artistNameInput,
                onValueChange = { artistNameInput = it },
                label = stringResource(R.string.gov_artist_name_label)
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
                enabled = !isUploadingMedia && artistNameInput.isNotBlank(),
                onClick = {
                    onUpdateProfile(
                        selectedArtist.artistId,
                        artistNameInput,
                        bioInput,
                        avatarUrlInput,
                        coverUrlInput
                    )
                }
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
                val previewSongArtistLabel = remember(selectedArtist.artistName, songArtistCredits, catalogOptions.artists) {
                    val performing = songArtistCredits.filter { it.role.isPerforming }.ifEmpty { songArtistCredits }
                    performing.mapNotNull { c ->
                        if (c.artistId == selectedArtist.artistId) selectedArtist.artistName
                        else catalogOptions.artists.firstOrNull { it.id == c.artistId }?.name
                    }.ifEmpty { listOf(selectedArtist.artistName) }.distinct().joinToString(", ")
                }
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
                    artistName = previewSongArtistLabel,
                    genreName = selectedGenreName,
                    albumName = selectedAlbumName,
                    coverUrl = itemCoverUrl,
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
                    label = stringResource(R.string.gov_participating_artists_optional_label),
                    allArtists = catalogOptions.artists,
                    selectedArtistIds = songArtistCredits.map { it.artistId }.filter { it != selectedArtist.artistId },
                    lockedPrimaryArtist = Artist(
                        id = selectedArtist.artistId,
                        name = selectedArtist.artistName,
                        avatarUrl = selectedArtist.avatarUrl,
                        isVerified = selectedArtist.isVerified
                    ),
                    allowReorderPrimary = false,
                    onSelectedArtistIdsChange = {},
                    selectedCredits = songArtistCredits,
                    onSelectedCreditsChange = { songArtistCredits = it }
                )
                Text(
                    text = stringResource(R.string.gov_auto_artist_note),
                    fontSize = 11.sp,
                    color = GrandSoniqTextMuted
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
                OutlinedButton(
                    onClick = { itemCoverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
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
                val canSubmitSong = songTitle.isNotBlank() && !isUploadingMedia && !isUploadingVideo && (editingSongId != null || currentAudioTiers.hasAnyUrl)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    PrimaryActionButton(
                        text = stringResource(if (editingSongId != null) R.string.gov_artist_edit_song_btn else R.string.gov_submit_song_btn),
                        enabled = canSubmitSong,
                        onClick = {
                            val activeEditId = editingSongId
                            val submitCredits = songArtistCredits.ifEmpty {
                                listOf(SongArtistCredit(artistId = selectedArtist.artistId, role = SongArtistRole.MAIN, position = 1))
                            }
                            val extraIds = submitCredits.map { it.artistId }.filter { it != selectedArtist.artistId }
                            if (activeEditId != null) {
                                onUpdateSong(
                                    activeEditId,
                                    songTitle,
                                    selectedGenreId,
                                    currentAudioTiers,
                                    itemCoverUrl,
                                    songLyrics,
                                    audioDurationMs.takeIf { it > 0L },
                                    extraIds,
                                    shortVideoUrl,
                                    submitCredits
                                )
                                editingSongId = null
                            } else {
                                onSubmitSong(
                                    selectedArtist.artistId,
                                    songTitle,
                                    selectedGenreId,
                                    currentAudioTiers,
                                    itemCoverUrl,
                                    songLyrics,
                                    selectedAlbumId,
                                    audioDurationMs,
                                    extraIds,
                                    shortVideoUrl,
                                    submitCredits
                                )
                            }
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
                            itemCoverUrl = ""
                            shortVideoUrl = ""
                            shortVideoName = ""
                            shortVideoDurationMs = 0L
                            selectedAlbumId = ""
                            songArtistCredits = listOf(
                                SongArtistCredit(artistId = selectedArtist.artistId, role = SongArtistRole.MAIN, position = 1)
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                    if (editingSongId != null) {
                        OutlinedButton(
                            onClick = {
                                editingSongId = null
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
                                itemCoverUrl = ""
                                shortVideoUrl = ""
                                shortVideoName = ""
                                shortVideoDurationMs = 0L
                                songArtistCredits = listOf(
                                    SongArtistCredit(artistId = selectedArtist.artistId, role = SongArtistRole.MAIN, position = 1)
                                )
                            },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(stringResource(R.string.gov_artist_cancel_edit), fontSize = 12.sp, color = GrandSoniqTextMuted)
                        }
                    }
                }
            } else {
                val audioPreviewState = rememberGovernanceAudioPreviewState()
                var createdAlbumSongs by remember(selectedArtist.artistId) { mutableStateOf<List<Song>>(emptyList()) }
                var showInlineTrackUploader by remember(selectedArtist.artistId) { mutableStateOf(false) }
                var inlineTrackTitle by remember { mutableStateOf("") }
                var inlineTrackGenreId by remember(genreOptions) { mutableStateOf(genreOptions.first().first) }
                var inlineTrackCoverUrl by remember { mutableStateOf("") }
                var inlineTrackLyrics by remember { mutableStateOf("") }
                var inlineTrackLyricsFile by remember { mutableStateOf("") }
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
                var inlineTrackCredits by remember(selectedArtist.artistId) {
                    mutableStateOf(
                        listOf(SongArtistCredit(artistId = selectedArtist.artistId, role = SongArtistRole.MAIN, position = 1))
                    )
                }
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
                                    AudioQuality.NORMAL -> { inlineNormalUrl = media.url; inlineNormalName = media.displayName }
                                    AudioQuality.HIGH -> { inlineHighUrl = media.url; inlineHighName = media.displayName }
                                    AudioQuality.LOSSLESS -> { inlineLosslessUrl = media.url; inlineLosslessName = media.displayName }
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

                val submittedArtistSongs = remember(submissions, selectedArtist.artistId) {
                    submissions.filter { it.type == "song" }.map { sub ->
                        Song(
                            id = sub.id,
                            title = sub.title,
                            artistId = sub.artistId.ifBlank { selectedArtist.artistId },
                            artistName = sub.artistName.ifBlank { selectedArtist.artistName },
                            coverUrl = sub.coverUrl,
                            audioUrl = sub.audioUrl,
                            audioUrls = sub.audioUrls,
                            duration = sub.durationMs,
                            moderationStatus = sub.moderationStatus
                        )
                    }
                }
                val artistOwnSongs = remember(catalogOptions.songs, submittedArtistSongs, createdAlbumSongs, selectedArtist.artistId) {
                    (createdAlbumSongs + submittedArtistSongs + catalogOptions.songs.filter {
                        it.artistId == selectedArtist.artistId || selectedArtist.artistId in it.artistIds
                    }).distinctBy { it.id }
                }
                val autoAlbumCover = remember(itemCoverUrl, albumSongIds, artistOwnSongs) {
                    itemCoverUrl.ifBlank {
                        albumSongIds.firstNotNullOfOrNull { sid ->
                            artistOwnSongs.firstOrNull { it.id == sid }?.coverUrl?.takeIf(String::isNotBlank)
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
                    onSelectedSongIdsChange = { albumSongIds = it },
                    allowReorder = true,
                    audioPreviewState = audioPreviewState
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
                                label = stringResource(R.string.gov_participating_artists_optional_label),
                                allArtists = catalogOptions.artists,
                                selectedArtistIds = inlineTrackCredits.map { it.artistId }.filter { it != selectedArtist.artistId },
                                lockedPrimaryArtist = Artist(
                                    id = selectedArtist.artistId,
                                    name = selectedArtist.artistName,
                                    avatarUrl = selectedArtist.avatarUrl,
                                    isVerified = selectedArtist.isVerified
                                ),
                                allowReorderPrimary = false,
                                onSelectedArtistIdsChange = {},
                                selectedCredits = inlineTrackCredits,
                                onSelectedCreditsChange = { inlineTrackCredits = it }
                            )
                            PickerLabelText(stringResource(R.string.gov_genre_picker_label))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(genreOptions, key = { "art_inline_${it.first}" }) { (gid, gname) ->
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
                                enabled = inlineTrackTitle.isNotBlank() &&
                                    inlineTiers.hasAnyUrl &&
                                    !inlineUploadingMedia &&
                                    !inlineUploadingVideo,
                                onClick = {
                                    scope.launch {
                                        val creditsToSend = inlineTrackCredits.ifEmpty {
                                            listOf(SongArtistCredit(artistId = selectedArtist.artistId, role = SongArtistRole.MAIN, position = 1))
                                        }
                                        val extraIds = creditsToSend.map { it.artistId }.filter { it != selectedArtist.artistId }
                                        val resolvedTrackCover = inlineTrackCoverUrl.trim()
                                            .ifBlank { itemCoverUrl.trim() }
                                            .ifBlank { selectedArtist.avatarUrl.ifBlank { selectedArtist.coverUrl } }
                                        onSubmitAlbumSong(
                                            selectedArtist.artistId,
                                            inlineTrackTitle.trim(),
                                            inlineTrackGenreId,
                                            inlineTiers,
                                            resolvedTrackCover,
                                            inlineTrackLyrics,
                                            inlineDurationMs,
                                            extraIds,
                                            inlineTrackVideoUrl,
                                            creditsToSend
                                        ).onSuccess { newSongId ->
                                            val newSong = Song(
                                                id = newSongId,
                                                title = inlineTrackTitle.trim(),
                                                artistId = selectedArtist.artistId,
                                                artistName = selectedArtist.artistName,
                                                coverUrl = resolvedTrackCover,
                                                duration = inlineDurationMs,
                                                moderationStatus = ModerationStatus.PENDING
                                            )
                                            createdAlbumSongs = (createdAlbumSongs + newSong).distinctBy { it.id }
                                            if (newSongId.isNotBlank() && newSongId !in albumSongIds) {
                                                albumSongIds = albumSongIds + newSongId
                                            }
                                            inlineTrackTitle = ""
                                            inlineTrackCoverUrl = ""
                                            inlineTrackLyrics = ""
                                            inlineTrackLyricsFile = ""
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
                                            inlineTrackCredits = listOf(
                                                SongArtistCredit(artistId = selectedArtist.artistId, role = SongArtistRole.MAIN, position = 1)
                                            )
                                            showInlineTrackUploader = false
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
                OutlinedButton(
                    onClick = { itemCoverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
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

        // 3b. Playlist đồng bộ của nghệ sĩ
        val artistPlaylists = remember(catalogOptions.playlists, user?.uid) {
            val uid = user?.uid.orEmpty()
            catalogOptions.playlists.filter { pl -> uid.isBlank() || pl.ownerId == uid }
        }
        if (artistPlaylists.isNotEmpty()) {
            GovernanceSectionCard(title = stringResource(R.string.profile_playlists_title)) {
                artistPlaylists.forEach { playlist ->
                    GovernanceItemCard {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            GrandSoniqArtwork(
                                url = playlist.coverUrl,
                                modifier = Modifier.size(42.dp),
                                shape = RoundedCornerShape(8.dp),
                                fallbackIcon = GrandSoniqIcons.QueueMusic
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = playlist.name,
                                    color = GrandSoniqTextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = stringResource(R.string.gov_editor_playlist_tracks_count, playlist.songIds.size),
                                    fontSize = 11.sp,
                                    color = GrandSoniqTextMuted
                                )
                            }
                        }
                    }
                }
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
                        GrandSoniqArtwork(
                            url = sub.coverUrl,
                            modifier = Modifier.size(44.dp),
                            shape = RoundedCornerShape(8.dp),
                            fallbackIcon = if (sub.type == "album") GrandSoniqIcons.Album else GrandSoniqIcons.MusicNote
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
                            if (sub.moderationStatus != ModerationStatus.REMOVED) {
                                val matchedSong = catalogOptions.songs.firstOrNull { it.id == sub.id }
                                IconButton(onClick = {
                                    songMode = true
                                    editingSongId = sub.id
                                    songTitle = matchedSong?.title ?: sub.title
                                    selectedGenreId = matchedSong?.genreID?.takeIf { it.isNotBlank() } ?: genreOptions.first().first
                                    itemCoverUrl = matchedSong?.coverUrl.orEmpty()
                                    shortVideoUrl = matchedSong?.shortVideoUrl.orEmpty()
                                    shortVideoName = if (shortVideoUrl.isNotBlank()) "Canvas" else ""
                                    shortVideoDurationMs = 0L
                                    songLyrics = matchedSong?.lyrics.orEmpty()
                                    lyricsLoadedFileName = ""
                                    val prefillNormal = matchedSong?.audioUrls?.normal.orEmpty()
                                    val prefillHigh = matchedSong?.audioUrls?.high.orEmpty().ifBlank {
                                        if (prefillNormal.isBlank() && matchedSong?.audioUrls?.lossless.isNullOrBlank()) {
                                            matchedSong?.audioUrl.orEmpty()
                                        } else ""
                                    }
                                    val prefillLossless = matchedSong?.audioUrls?.lossless.orEmpty()
                                    normalAudioUrl = prefillNormal
                                    normalAudioName = if (prefillNormal.isNotBlank()) "128k" else ""
                                    highAudioUrl = prefillHigh
                                    highAudioName = if (prefillHigh.isNotBlank()) "320k" else ""
                                    losslessAudioUrl = prefillLossless
                                    losslessAudioName = if (prefillLossless.isNotBlank()) "Lossless" else ""
                                    audioDurationMs = matchedSong?.duration ?: 0L
                                    val existingCredits = matchedSong?.resolvedArtistCredits().orEmpty()
                                    songArtistCredits = buildList {
                                        if (existingCredits.none { it.artistId == selectedArtist.artistId }) {
                                            add(SongArtistCredit(artistId = selectedArtist.artistId, role = SongArtistRole.MAIN, position = 1))
                                        }
                                        addAll(existingCredits)
                                    }
                                }) {
                                    Icon(
                                        imageVector = GrandSoniqIcons.Edit,
                                        contentDescription = stringResource(R.string.gov_edit_item),
                                        tint = GrandSoniqAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            IconButton(onClick = { pendingDeleteSong = sub.id to sub.title }) {
                                Icon(
                                    imageVector = GrandSoniqIcons.Delete,
                                    contentDescription = stringResource(R.string.gov_pub_delete_song_btn),
                                    tint = GrandSoniqError,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDeleteSong?.let { (deleteSongId, deleteSongTitle) ->
        AlertDialog(
            onDismissRequest = { pendingDeleteSong = null },
            title = {
                Text(
                    text = stringResource(R.string.gov_pub_delete_song_confirm_title, deleteSongTitle),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(text = stringResource(R.string.gov_pub_delete_song_confirm_body, deleteSongTitle))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDeleteSong = null
                        if (editingSongId == deleteSongId) {
                            editingSongId = null
                            songTitle = ""
                        }
                        onDeleteSong(deleteSongId, deleteSongTitle)
                    }
                ) {
                    Text(
                        text = stringResource(R.string.gov_pub_delete_song_btn),
                        color = GrandSoniqError,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteSong = null }) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
            containerColor = ntu.ntth.grandsoniq.ui.theme.GrandSoniqPanel,
            titleContentColor = GrandSoniqTextPrimary,
            textContentColor = GrandSoniqTextMuted
        )
    }
}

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
                onUpdateProfile = { _, _, _, _, _ -> },
                onSubmitSong = { _, _, _, _, _, _, _, _, _, _, _ -> },
                onUpdateSong = { _, _, _, _, _, _, _, _, _, _ -> },
                onSubmitAlbum = { _, _, _, _ -> }
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF111514, name = "Artist Governance - Album")
@Composable
private fun ArtistGovernanceAlbumPreview() {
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
                        isVerified = true
                    )
                ),
                submissions = emptyList(),
                catalogOptions = previewCatalogSample,
                onUploadImage = { _, _ -> Result.success("") },
                onUploadAudio = { Result.success(UploadedAudioMedia("", 210_000L, "demo.mp3")) },
                onUpdateProfile = { _, _, _, _, _ -> },
                onSubmitSong = { _, _, _, _, _, _, _, _, _, _, _ -> },
                onUpdateSong = { _, _, _, _, _, _, _, _, _, _ -> },
                onSubmitAlbum = { _, _, _, _ -> },
                initialSongMode = false
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF111514, name = "Artist Governance - Empty")
@Composable
private fun ArtistGovernanceEmptyPreview() {
    val previewUser = User(
        uid = "artist_002",
        email = "newartist@grandsoniq.com",
        adminRoles = listOf(AdminRole.ARTIST),
        managedArtistIds = emptyList(),
        accountStatus = "active"
    )
    GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
        Column(modifier = Modifier.background(GrandSoniqBackground).padding(16.dp)) {
            ArtistGovernanceSection(
                user = previewUser,
                summaries = emptyList(),
                submissions = emptyList(),
                catalogOptions = previewCatalogSample,
                onUploadImage = { _, _ -> Result.success("") },
                onUploadAudio = { Result.success(UploadedAudioMedia("", 0L, "")) },
                onUpdateProfile = { _, _, _, _, _ -> },
                onSubmitSong = { _, _, _, _, _, _, _, _, _, _, _ -> },
                onUpdateSong = { _, _, _, _, _, _, _, _, _, _ -> },
                onSubmitAlbum = { _, _, _, _ -> }
            )
        }
    }
}
