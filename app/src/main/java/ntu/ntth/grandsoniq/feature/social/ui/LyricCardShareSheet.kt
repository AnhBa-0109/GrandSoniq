package ntu.ntth.grandsoniq.feature.social.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Message
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.common.GrandSoniqQrCode
import ntu.ntth.grandsoniq.core.common.GrandSoniqShareLinks
import ntu.ntth.grandsoniq.core.ui.GrandSoniqArtwork
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTheme

private val SheetSurfaceDark = Color(0xFF1C1C1E)
private val SheetElevatedDark = Color(0xFF2B2B2E)
private val SheetCardTextPrimary = Color(0xFFFFFFFF)
private val SheetCardTextSecondary = Color(0xFFD2D3DB)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LyricCardShareSheet(
    songId: String,
    songTitle: String,
    artistName: String,
    coverUrl: String = "",
    albumPrimaryColor: Color = Color(0xFF6B66BA),
    allLyricLines: List<String>,
    activeLyricIndex: Int = -1,
    initialMode: LyricCardMode = LyricCardMode.SONG,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val templates = remember { LyricCardTemplate.entries }
    val pagerState = rememberPagerState(pageCount = { templates.size })
    val stylePresets = remember(albumPrimaryColor) {
        LyricCardShareRenderer.buildPresets(albumPrimaryColor)
    }

    var selectedMode by remember(songId, initialMode) {
        mutableStateOf(initialMode)
    }
    var selectedPresetIndex by remember(songId) { mutableIntStateOf(0) }
    var customBackgroundUri by remember(songId) { mutableStateOf<Uri?>(null) }
    var selectedIndices by remember(songId, allLyricLines, activeLyricIndex) {
        mutableStateOf(LyricCardShareRenderer.suggestInitialSelection(allLyricLines, activeLyricIndex))
    }
    var showLyricPicker by remember(songId) { mutableStateOf(false) }
    var isProcessingAction by remember { mutableStateOf(false) }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { pickedUri ->
        if (pickedUri != null) {
            customBackgroundUri = pickedUri
        }
    }

    val activePreset = stylePresets.getOrElse(selectedPresetIndex) { stylePresets.first() }
    val activeTemplate = templates.getOrElse(pagerState.currentPage) { LyricCardTemplate.CLASSIC }
    val selectedLyrics = remember(selectedIndices, allLyricLines) {
        selectedIndices.sorted().mapNotNull { allLyricLines.getOrNull(it) }
    }
    val effectiveArtist = artistName.ifBlank { stringResource(R.string.common_artist) }

    fun buildRequest(): LyricCardRenderRequest = LyricCardRenderRequest(
        songId = songId,
        songTitle = songTitle,
        artistName = effectiveArtist,
        coverUrl = coverUrl,
        lyricLines = selectedLyrics,
        mode = if (selectedMode == LyricCardMode.LYRICS && allLyricLines.isNotEmpty()) {
            LyricCardMode.LYRICS
        } else {
            LyricCardMode.SONG
        },
        template = activeTemplate,
        stylePreset = activePreset,
        customBackgroundUri = customBackgroundUri
    )

    fun buildCaption(): String = LyricCardShareRenderer.buildCaptionText(
        context = context,
        songId = songId,
        songTitle = songTitle,
        artistName = effectiveArtist,
        selectedLyrics = selectedLyrics,
        mode = selectedMode
    )

    fun launchWithRenderedImage(onReady: (Uri) -> Unit) {
        if (isProcessingAction) return
        isProcessingAction = true
        scope.launch {
            LyricCardShareRenderer.renderToShareUri(context, buildRequest())
                .onSuccess { uri ->
                    isProcessingAction = false
                    onReady(uri)
                }
                .onFailure {
                    isProcessingAction = false
                    Toast.makeText(
                        context,
                        resources.getString(R.string.lyric_share_render_failed),
                        Toast.LENGTH_SHORT
                    ).show()
                }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SheetSurfaceDark,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = {
            BottomSheetDefaults.DragHandle(color = Color(0xFF5C5C62))
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 18.dp)
                .testTag("lyric_card_share_sheet"),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 1. Carousel xem trước Lyric Card theo phong cách Spotify
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val cardWidth = minOf(228.dp, maxWidth * 0.60f)
                val sidePadding = ((maxWidth - cardWidth) / 2f).coerceAtLeast(24.dp)

                HorizontalPager(
                    state = pagerState,
                    contentPadding = PaddingValues(horizontal = sidePadding),
                    pageSpacing = 14.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("lyric_card_carousel")
                ) { pageIndex ->
                    val template = templates[pageIndex]
                    LyricCardPreviewSurface(
                        songId = songId,
                        songTitle = songTitle,
                        artistName = effectiveArtist,
                        coverUrl = coverUrl,
                        lyricLines = selectedLyrics,
                        mode = selectedMode,
                        template = template,
                        stylePreset = activePreset,
                        customBackgroundUri = customBackgroundUri,
                        hasSongLyrics = allLyricLines.isNotEmpty(),
                        modifier = Modifier
                            .width(cardWidth)
                            .aspectRatio(0.62f)
                            .clickable(enabled = selectedMode == LyricCardMode.LYRICS && allLyricLines.isNotEmpty()) {
                                showLyricPicker = !showLyricPicker
                            }
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Chấm chỉ báo template + tên mẫu đang chọn
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                templates.forEachIndexed { index, template ->
                    val selected = index == pagerState.currentPage
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable {
                                scope.launch { pagerState.animateScrollToPage(index) }
                            }
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(if (selected) 7.dp else 5.dp)
                                .clip(CircleShape)
                                .background(if (selected) Color.White else Color(0xFF5D5D64))
                        )
                        if (selected) {
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = stringResource(template.labelRes),
                                color = Color(0xFFB8B8BF),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // 2. Nút chuyển 2 chế độ: Bài hát / Lời bài hát
            Row(
                modifier = Modifier
                    .widthIn(max = 310.dp)
                    .fillMaxWidth(0.76f)
                    .clip(RoundedCornerShape(50))
                    .background(SheetElevatedDark)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                ModeSegmentButton(
                    label = stringResource(R.string.lyric_share_mode_song),
                    selected = selectedMode == LyricCardMode.SONG,
                    onClick = {
                        selectedMode = LyricCardMode.SONG
                        showLyricPicker = false
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("lyric_share_tab_song")
                )
                ModeSegmentButton(
                    label = stringResource(R.string.lyric_share_mode_lyrics),
                    selected = selectedMode == LyricCardMode.LYRICS,
                    onClick = {
                        selectedMode = LyricCardMode.LYRICS
                        if (allLyricLines.isNotEmpty() && selectedIndices.isEmpty()) {
                            selectedIndices = LyricCardShareRenderer.suggestInitialSelection(
                                allLyricLines,
                                activeLyricIndex
                            )
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("lyric_share_tab_lyrics")
                )
            }

            // 2b. Khu vực chọn lời bài hát (khi ở chế độ Lời bài hát)
            AnimatedVisibility(visible = selectedMode == LyricCardMode.LYRICS) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (allLyricLines.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(SheetElevatedDark)
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.lyric_share_no_lyrics),
                                color = SheetCardTextSecondary,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center
                            )
                            TextButton(
                                onClick = { selectedMode = LyricCardMode.SONG }
                            ) {
                                Text(
                                    text = stringResource(R.string.lyric_share_switch_to_song),
                                    color = GrandSoniqAccent,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    } else {
                        OutlinedButton(
                            onClick = { showLyricPicker = !showLyricPicker },
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, Color(0xFF424247)),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FormatQuote,
                                contentDescription = null,
                                tint = GrandSoniqAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.lyric_share_pick_lyrics_btn, selectedIndices.size),
                                color = SheetCardTextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        AnimatedVisibility(visible = showLyricPicker) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color(0xFF242427))
                                    .border(1.dp, Color(0xFF35353A), RoundedCornerShape(16.dp))
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = stringResource(R.string.lyric_share_pick_lyrics, selectedIndices.size),
                                        color = SheetCardTextSecondary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = stringResource(R.string.lyric_share_pick_lyrics_done),
                                        color = GrandSoniqAccent,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { showLyricPicker = false }
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                LazyColumn(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 176.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    items(allLyricLines.indices.toList(), key = { it }) { idx ->
                                        val isSelected = idx in selectedIndices
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(
                                                    if (isSelected) GrandSoniqAccent.copy(alpha = 0.18f)
                                                    else Color(0xFF2E2E32)
                                                )
                                                .clickable {
                                                    selectedIndices = when {
                                                        isSelected && selectedIndices.size > 1 -> selectedIndices - idx
                                                        !isSelected && selectedIndices.size < 4 -> selectedIndices + idx
                                                        else -> selectedIndices
                                                    }
                                                }
                                                .padding(horizontal = 12.dp, vertical = 9.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = allLyricLines[idx],
                                                color = if (isSelected) GrandSoniqAccent else SheetCardTextPrimary,
                                                fontSize = 13.sp,
                                                lineHeight = 18.sp,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (isSelected) {
                                                Spacer(Modifier.width(8.dp))
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = null,
                                                    tint = GrandSoniqAccent,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // 3. Hàng chọn màu nền + nút chọn ảnh nền tùy chỉnh
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                stylePresets.forEachIndexed { index, preset ->
                    val isSelected = customBackgroundUri == null && selectedPresetIndex == index
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .then(
                                if (isSelected) {
                                    Modifier
                                        .border(2.dp, Color.White, CircleShape)
                                        .padding(3.dp)
                                } else {
                                    Modifier.border(1.dp, Color(0xFF434348), CircleShape)
                                }
                            )
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(listOf(preset.startColor, preset.endColor))
                            )
                            .clickable {
                                customBackgroundUri = null
                                selectedPresetIndex = index
                            }
                    )
                }

                // Nút chọn ảnh nền tùy chỉnh từ thiết bị
                val hasCustomBg = customBackgroundUri != null
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(SheetElevatedDark)
                        .border(
                            width = if (hasCustomBg) 2.dp else 1.dp,
                            color = if (hasCustomBg) Color.White else Color(0xFF5C5C62),
                            shape = CircleShape
                        )
                        .clickable {
                            imagePickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AddPhotoAlternate,
                        contentDescription = stringResource(R.string.lyric_share_custom_bg_desc),
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            AnimatedVisibility(visible = customBackgroundUri != null) {
                Row(
                    modifier = Modifier.padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = { customBackgroundUri = null },
                        shape = RoundedCornerShape(50),
                        color = SheetElevatedDark
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = null,
                                tint = SheetCardTextSecondary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = stringResource(R.string.lyric_share_clear_bg),
                                color = SheetCardTextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }

            if (isProcessingAction) {
                Row(
                    modifier = Modifier.padding(top = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(
                        color = GrandSoniqAccent,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = stringResource(R.string.lyric_share_preparing),
                        color = SheetCardTextSecondary,
                        fontSize = 12.sp
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            HorizontalDivider(color = Color(0xFF2D2D31))
            Spacer(Modifier.height(16.dp))

            // 4. Thanh chia sẻ dưới cùng: Sao chép liên kết, Lưu ảnh, Tin (Stories), SMS, TikTok, Khác
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally)
            ) {
                ShareDestinationButton(
                    label = stringResource(R.string.lyric_share_action_copy_link),
                    icon = Icons.Rounded.Link,
                    containerBrush = Brush.linearGradient(listOf(SheetElevatedDark, SheetElevatedDark)),
                    enabled = !isProcessingAction,
                    onClick = {
                        val url = GrandSoniqShareLinks.songUrl(songId)
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText("GrandSoniq Song Link", url))
                        Toast.makeText(
                            context,
                            resources.getString(R.string.lyric_share_link_copied),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                )

                ShareDestinationButton(
                    label = stringResource(R.string.lyric_share_action_save),
                    icon = Icons.Rounded.Download,
                    containerBrush = Brush.linearGradient(listOf(SheetElevatedDark, SheetElevatedDark)),
                    enabled = !isProcessingAction,
                    onClick = {
                        if (isProcessingAction) return@ShareDestinationButton
                        isProcessingAction = true
                        scope.launch {
                            LyricCardShareRenderer.saveToGallery(context, buildRequest())
                                .onSuccess {
                                    isProcessingAction = false
                                    Toast.makeText(
                                        context,
                                        resources.getString(R.string.lyric_share_saved_gallery),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                                .onFailure {
                                    isProcessingAction = false
                                    Toast.makeText(
                                        context,
                                        resources.getString(R.string.lyric_share_save_failed),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                        }
                    }
                )

                ShareDestinationButton(
                    label = stringResource(R.string.lyric_share_action_stories),
                    icon = Icons.Rounded.AutoAwesome,
                    containerBrush = Brush.linearGradient(
                        listOf(
                            Color(0xFFF58529),
                            Color(0xFFDD2A7B),
                            Color(0xFF8134AF),
                            Color(0xFF515BD4)
                        )
                    ),
                    enabled = !isProcessingAction,
                    onClick = {
                        launchWithRenderedImage { imageUri ->
                            val outcome = LyricCardShareRenderer.shareToInstagramStories(
                                context = context,
                                imageUri = imageUri,
                                stylePreset = activePreset,
                                captionText = buildCaption(),
                                chooserTitle = resources.getString(R.string.social_lyric_card_chooser)
                            )
                            if (outcome is TargetedShareOutcome.OpenedFallbackChooser) {
                                Toast.makeText(
                                    context,
                                    resources.getString(
                                        R.string.lyric_share_app_not_installed_fallback,
                                        outcome.appLabel
                                    ),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    }
                )

                ShareDestinationButton(
                    label = stringResource(R.string.lyric_share_action_sms),
                    icon = Icons.AutoMirrored.Rounded.Message,
                    containerBrush = Brush.linearGradient(listOf(Color(0xFF33363B), Color(0xFF27292D))),
                    enabled = !isProcessingAction,
                    onClick = {
                        LyricCardShareRenderer.shareViaSms(
                            context = context,
                            shareText = buildCaption(),
                            fallbackChooserTitle = resources.getString(R.string.lyric_share_sms_chooser)
                        )
                    }
                )

                ShareDestinationButton(
                    label = stringResource(R.string.lyric_share_action_tiktok),
                    icon = Icons.Rounded.MusicNote,
                    containerBrush = Brush.linearGradient(listOf(Color(0xFF141416), Color(0xFF0A0A0C))),
                    borderBrush = Brush.linearGradient(listOf(Color(0xFF25F4EE), Color(0xFFFE2C55))),
                    enabled = !isProcessingAction,
                    onClick = {
                        launchWithRenderedImage { imageUri ->
                            val outcome = LyricCardShareRenderer.shareToTikTok(
                                context = context,
                                imageUri = imageUri,
                                captionText = buildCaption(),
                                chooserTitle = resources.getString(R.string.social_lyric_card_chooser)
                            )
                            if (outcome is TargetedShareOutcome.OpenedFallbackChooser) {
                                Toast.makeText(
                                    context,
                                    resources.getString(
                                        R.string.lyric_share_app_not_installed_fallback,
                                        outcome.appLabel
                                    ),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    }
                )

                ShareDestinationButton(
                    label = stringResource(R.string.lyric_share_action_more),
                    icon = Icons.Rounded.Share,
                    containerBrush = Brush.linearGradient(listOf(SheetElevatedDark, SheetElevatedDark)),
                    enabled = !isProcessingAction,
                    onClick = {
                        launchWithRenderedImage { imageUri ->
                            LyricCardShareRenderer.openSystemImageShare(
                                context = context,
                                imageUri = imageUri,
                                captionText = buildCaption(),
                                chooserTitle = resources.getString(R.string.social_lyric_card_chooser)
                            )
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun ModeSegmentButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) Color.White else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) Color(0xFF121212) else Color(0xFFD4D4DA),
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ShareDestinationButton(
    label: String,
    icon: ImageVector,
    containerBrush: Brush,
    borderBrush: Brush? = null,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .width(62.dp)
            .alpha(if (enabled) 1f else 0.55f)
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 2.dp)
    ) {
        Box(
            modifier = Modifier
                .size(50.dp)
                .clip(CircleShape)
                .background(containerBrush)
                .then(
                    if (borderBrush != null) Modifier.border(1.5.dp, borderBrush, CircleShape)
                    else Modifier
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label.replace("\n", " "),
                tint = Color.White,
                modifier = Modifier.size(22.dp)
            )
        }
        Text(
            text = label,
            color = Color(0xFFDADAE0),
            fontSize = 11.sp,
            lineHeight = 14.sp,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun LyricCardPreviewSurface(
    songId: String,
    songTitle: String,
    artistName: String,
    coverUrl: String,
    lyricLines: List<String>,
    mode: LyricCardMode,
    template: LyricCardTemplate,
    stylePreset: LyricCardStylePreset,
    customBackgroundUri: Uri?,
    hasSongLyrics: Boolean,
    modifier: Modifier = Modifier
) {
    val cardShape = RoundedCornerShape(18.dp)
    val effectiveTitle = songTitle.ifBlank { stringResource(R.string.share_song_fallback) }
    val showLyricsContent = mode == LyricCardMode.LYRICS && hasSongLyrics

    Box(
        modifier = modifier
            .clip(cardShape)
            .then(
                if (template == LyricCardTemplate.GLASS) {
                    Modifier.border(1.dp, Color.White.copy(alpha = 0.28f), cardShape)
                } else {
                    Modifier
                }
            )
    ) {
        when {
            customBackgroundUri != null -> {
                AsyncImage(
                    model = customBackgroundUri,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.42f))
                )
            }
            template == LyricCardTemplate.GLASS -> {
                if (coverUrl.isNotBlank()) {
                    AsyncImage(
                        model = coverUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .blur(20.dp)
                    )
                } else {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(listOf(stylePreset.startColor, stylePreset.endColor))
                            )
                    )
                }
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.46f))
                )
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color.White.copy(alpha = 0.09f))
                )
            }
            template == LyricCardTemplate.EDITORIAL -> {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    stylePreset.startColor,
                                    lerp(stylePreset.endColor, Color.Black, 0.28f)
                                )
                            )
                        )
                )
            }
            else -> {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(listOf(stylePreset.startColor, stylePreset.endColor))
                        )
                )
            }
        }

        if (template == LyricCardTemplate.CLASSIC) {
            val innerSurface = if (customBackgroundUri != null) {
                Color(0xFF121419).copy(alpha = 0.74f)
            } else {
                stylePreset.cardSurfaceColor
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp, vertical = 22.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(innerSurface)
                    .padding(14.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                if (!showLyricsContent) {
                    GrandSoniqArtwork(
                        url = coverUrl,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f),
                        shape = RoundedCornerShape(10.dp),
                        fallbackIcon = Icons.Rounded.MusicNote,
                        iconSizeFraction = 0.38f
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = effectiveTitle,
                            color = SheetCardTextPrimary,
                            fontSize = 13.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = artistName,
                            color = SheetCardTextSecondary,
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    CardMiniHeader(
                        coverUrl = coverUrl,
                        songTitle = effectiveTitle,
                        artistName = artistName
                    )
                    val quote = lyricLines.joinToString("\n")
                        .ifBlank { stringResource(R.string.social_lyric_card_placeholder) }
                    val lyricFontSize = when {
                        quote.length > 130 -> 12.sp
                        quote.length > 85 -> 13.5.sp
                        lyricLines.size >= 4 -> 14.sp
                        else -> 16.sp
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = quote,
                            color = SheetCardTextPrimary,
                            fontSize = lyricFontSize,
                            lineHeight = lyricFontSize * 1.25f,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 7,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                LyricCardFooterRow(songId = songId)
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                if (template == LyricCardTemplate.EDITORIAL) {
                    Box(
                        Modifier
                            .width(34.dp)
                            .height(3.dp)
                            .clip(CircleShape)
                            .background(GrandSoniqAccent)
                    )
                } else {
                    Spacer(Modifier.height(2.dp))
                }

                if (!showLyricsContent) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        GrandSoniqArtwork(
                            url = coverUrl,
                            modifier = Modifier
                                .fillMaxWidth(0.86f)
                                .aspectRatio(1f),
                            shape = RoundedCornerShape(14.dp),
                            fallbackIcon = Icons.Rounded.MusicNote,
                            iconSizeFraction = 0.36f
                        )
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = effectiveTitle,
                                color = SheetCardTextPrimary,
                                fontSize = 14.sp,
                                lineHeight = 18.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = artistName,
                                color = SheetCardTextSecondary,
                                fontSize = 11.sp,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                } else {
                    CardMiniHeader(
                        coverUrl = coverUrl,
                        songTitle = effectiveTitle,
                        artistName = artistName
                    )
                    val quote = lyricLines.joinToString("\n")
                        .ifBlank { stringResource(R.string.social_lyric_card_placeholder) }
                    val lyricFontSize = when {
                        quote.length > 130 -> 13.sp
                        quote.length > 85 -> 14.5.sp
                        else -> 17.sp
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = quote,
                            color = SheetCardTextPrimary,
                            fontSize = lyricFontSize,
                            lineHeight = lyricFontSize * 1.24f,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 7,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                LyricCardFooterRow(songId = songId)
            }
        }
    }
}

@Composable
private fun CardMiniHeader(
    coverUrl: String,
    songTitle: String,
    artistName: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        GrandSoniqArtwork(
            url = coverUrl,
            modifier = Modifier.size(30.dp),
            shape = RoundedCornerShape(6.dp),
            fallbackIcon = Icons.Rounded.MusicNote,
            iconSizeFraction = 0.5f
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = songTitle,
                color = SheetCardTextPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = artistName,
                color = SheetCardTextSecondary,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LyricCardFooterRow(songId: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        GrandSoniqCardBrandMark()
        GrandSoniqQrBadge(songId = songId)
    }
}

@Composable
private fun GrandSoniqQrBadge(
    songId: String,
    modifier: Modifier = Modifier
) {
    val qrMatrix = remember(songId) {
        runCatching {
            GrandSoniqQrCode.encode(GrandSoniqShareLinks.songUrl(songId))
        }.getOrNull()
    } ?: return

    Box(
        modifier = modifier
            .size(32.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(Color.White)
            .padding(3.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val moduleCount = qrMatrix.size
            val cellWidth = size.width / moduleCount
            val cellHeight = size.height / moduleCount
            val darkColor = Color(0xFF121214)
            for (row in 0 until moduleCount) {
                val top = row * cellHeight
                val bottom = if (row == moduleCount - 1) size.height else (row + 1) * cellHeight + 0.35f
                for (col in 0 until moduleCount) {
                    if (qrMatrix[row, col]) {
                        val left = col * cellWidth
                        val right = if (col == moduleCount - 1) size.width else (col + 1) * cellWidth + 0.35f
                        drawRect(
                            color = darkColor,
                            topLeft = Offset(left, top),
                            size = Size(right - left, bottom - top)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GrandSoniqCardBrandMark() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Image(
            painter = painterResource(id = R.drawable.logo),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(16.dp)
                .clip(RoundedCornerShape(4.dp))
        )
        Text(
            text = stringResource(R.string.app_name),
            color = SheetCardTextPrimary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF1C1C1E)
@Composable
private fun LyricCardPreviewSongTemplate() {
    GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
        LyricCardPreviewSurface(
            songId = "preview-song-1",
            songTitle = "Mất Kết Nối",
            artistName = "Dương Domic",
            coverUrl = "",
            lyricLines = listOf("Anh ngồi xóa đi biệt danh ta đã đặt tên"),
            mode = LyricCardMode.SONG,
            template = LyricCardTemplate.CLASSIC,
            stylePreset = LyricCardShareRenderer.buildPresets(Color(0xFF6B66BA)).first(),
            customBackgroundUri = null,
            hasSongLyrics = true,
            modifier = Modifier
                .padding(16.dp)
                .width(220.dp)
                .aspectRatio(0.62f)
        )
    }
}
