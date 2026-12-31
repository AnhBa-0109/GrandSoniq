package ntu.ntth.grandsoniq.feature.discover.ui

import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import java.util.Locale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.model.HomeBanner
import ntu.ntth.grandsoniq.core.network.FirestoreSchema
import ntu.ntth.grandsoniq.core.network.toHomeBannerSafe
import ntu.ntth.grandsoniq.core.ui.DynamicFluidBannerSurface
import ntu.ntth.grandsoniq.core.ui.icons.GrandSoniqIcons
import ntu.ntth.grandsoniq.feature.discover.data.BannerAttachmentContentState
import ntu.ntth.grandsoniq.feature.discover.data.BannerAttachmentLoader
import ntu.ntth.grandsoniq.feature.governance.ui.SubmissionAudioPreviewBar
import ntu.ntth.grandsoniq.feature.governance.ui.rememberGovernanceAudioPreviewState
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqBackground
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqDivider
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqPanel
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextMuted
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextPrimary
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTheme

@Composable
internal fun BannerDetailRoute(
    bannerId: String,
    cachedBanners: List<HomeBanner>,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var banner by remember(bannerId, cachedBanners) {
        mutableStateOf(cachedBanners.firstOrNull { it.id == bannerId })
    }
    var isLoading by remember(bannerId) { mutableStateOf(banner == null) }
    var loadError by remember(bannerId) { mutableStateOf(false) }
    var attachmentState by remember(bannerId) {
        mutableStateOf<BannerAttachmentContentState>(BannerAttachmentContentState.None)
    }

    LaunchedEffect(bannerId) {
        if (banner == null && bannerId.isNotBlank()) {
            isLoading = true
            runCatching {
                FirebaseFirestore.getInstance()
                    .collection(FirestoreSchema.Collections.HOME_BANNERS)
                    .document(bannerId)
                    .get()
                    .await()
                    .toHomeBannerSafe()
            }.onSuccess { loaded ->
                banner = loaded
                loadError = loaded == null
            }.onFailure {
                loadError = true
            }
            isLoading = false
        }
    }

    val currentBanner = banner
    LaunchedEffect(
        currentBanner?.attachmentUrl,
        currentBanner?.attachmentName,
        currentBanner?.attachmentMimeType
    ) {
        val attachmentUrl = currentBanner?.attachmentUrl.orEmpty()
        if (attachmentUrl.isBlank()) {
            attachmentState = BannerAttachmentContentState.None
        } else {
            attachmentState = BannerAttachmentContentState.Loading
            attachmentState = BannerAttachmentLoader.load(
                context = context,
                url = attachmentUrl,
                fileName = currentBanner?.attachmentName.orEmpty(),
                mimeType = currentBanner?.attachmentMimeType.orEmpty()
            )
        }
    }

    BannerDetailContent(
        banner = currentBanner,
        isLoading = isLoading,
        loadError = loadError,
        attachmentState = attachmentState,
        onBack = onBack
    )
}

@Composable
internal fun BannerDetailContent(
    banner: HomeBanner?,
    isLoading: Boolean,
    loadError: Boolean,
    onBack: () -> Unit,
    attachmentState: BannerAttachmentContentState = BannerAttachmentContentState.None
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(GrandSoniqBackground)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = GrandSoniqIcons.Back,
                    contentDescription = stringResource(R.string.common_back),
                    tint = GrandSoniqTextPrimary
                )
            }
            Text(
                text = banner?.title?.ifBlank { stringResource(R.string.gov_banner_detail_title) }
                    ?: stringResource(R.string.gov_banner_detail_title),
                color = GrandSoniqTextPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }

        when {
            isLoading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = GrandSoniqAccent, modifier = Modifier.size(32.dp))
                }
            }
            banner == null || loadError -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = stringResource(R.string.home_banner_target_unavailable),
                        color = GrandSoniqTextMuted,
                        fontSize = 14.sp
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(onClick = onBack, shape = RoundedCornerShape(12.dp)) {
                        Text(stringResource(R.string.common_back), color = GrandSoniqTextPrimary)
                    }
                }
            }
            else -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .clip(RoundedCornerShape(26.dp))
                            .background(GrandSoniqPanel)
                            .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(26.dp))
                    ) {
                        if (banner.imageUrl.isNotBlank()) {
                            AsyncImage(
                                model = banner.imageUrl,
                                contentDescription = banner.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            DynamicFluidBannerSurface(
                                seed = banner.id.ifBlank { banner.title },
                                title = "",
                                compact = false,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        val currentLocale = LocalConfiguration.current.locales[0] ?: Locale.ROOT
                        val hasHeroImage = banner.imageUrl.isNotBlank()
                        Text(
                            text = stringResource(R.string.home_banner_badge_news).uppercase(currentLocale),
                            color = if (hasHeroImage) Color.White else Color(0xFF141414),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.8.sp,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(12.dp)
                                .clip(CircleShape)
                                .background(
                                    if (hasHeroImage) Color.Black.copy(alpha = 0.48f)
                                    else Color.Black.copy(alpha = 0.12f)
                                )
                                .border(
                                    1.dp,
                                    if (hasHeroImage) Color.White.copy(alpha = 0.22f)
                                    else Color.Black.copy(alpha = 0.16f),
                                    CircleShape
                                )
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }

                    Text(
                        text = banner.title,
                        color = GrandSoniqTextPrimary,
                        fontSize = 24.sp,
                        lineHeight = 30.sp,
                        fontWeight = FontWeight.ExtraBold
                    )

                    if (banner.subtitle.isNotBlank()) {
                        Text(
                            text = banner.subtitle,
                            color = GrandSoniqTextMuted,
                            fontSize = 15.sp,
                            lineHeight = 22.sp
                        )
                    }

                    HorizontalDivider(color = GrandSoniqDivider)

                    val bodyText = banner.detailContent.ifBlank { banner.subtitle }
                    if (bodyText.isNotBlank()) {
                        Text(
                            text = bodyText,
                            color = GrandSoniqTextPrimary.copy(alpha = 0.92f),
                            fontSize = 15.sp,
                            lineHeight = 24.sp
                        )
                    }

                    if (banner.attachmentUrl.isNotBlank()) {
                        BannerInlineAttachmentPresenter(
                            state = attachmentState,
                            fallbackTitle = banner.attachmentName.ifBlank { banner.title }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BannerInlineAttachmentPresenter(
    state: BannerAttachmentContentState,
    fallbackTitle: String
) {
    when (state) {
        BannerAttachmentContentState.None -> Unit
        BannerAttachmentContentState.Loading -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(GrandSoniqPanel)
                    .border(1.dp, GrandSoniqDivider, RoundedCornerShape(14.dp))
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CircularProgressIndicator(
                    color = GrandSoniqAccent,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = stringResource(R.string.gov_banner_attachment_loading),
                    color = GrandSoniqTextMuted,
                    fontSize = 13.sp
                )
            }
        }
        is BannerAttachmentContentState.Image -> {
            AsyncImage(
                model = state.url,
                contentDescription = fallbackTitle,
                contentScale = ContentScale.FillWidth,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(GrandSoniqPanel)
                    .border(1.dp, GrandSoniqDivider, RoundedCornerShape(14.dp))
            )
        }
        is BannerAttachmentContentState.TextDocument -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(GrandSoniqPanel)
                    .border(1.dp, GrandSoniqDivider, RoundedCornerShape(14.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = state.text,
                    color = GrandSoniqTextPrimary.copy(alpha = 0.94f),
                    fontSize = 14.sp,
                    lineHeight = 23.sp
                )
                if (state.isTruncated) {
                    Text(
                        text = stringResource(R.string.gov_banner_attachment_truncated),
                        color = GrandSoniqTextMuted,
                        fontSize = 12.sp
                    )
                }
            }
        }
        is BannerAttachmentContentState.PdfPages -> {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                state.pages.forEachIndexed { index, bitmap ->
                    val ratio = (bitmap.width.toFloat() / bitmap.height.coerceAtLeast(1).toFloat())
                        .coerceIn(0.4f, 2.5f)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White)
                            .border(1.dp, GrandSoniqDivider, RoundedCornerShape(14.dp))
                    ) {
                        Image(
                            bitmap = bitmap,
                            contentDescription = stringResource(
                                R.string.gov_banner_attachment_page_label,
                                index + 1,
                                state.totalPages
                            ),
                            contentScale = ContentScale.FillWidth,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(ratio)
                        )
                    }
                    if (state.totalPages > 1) {
                        Text(
                            text = stringResource(
                                R.string.gov_banner_attachment_page_label,
                                index + 1,
                                state.totalPages
                            ),
                            color = GrandSoniqTextMuted,
                            fontSize = 11.sp,
                            modifier = Modifier.align(Alignment.End)
                        )
                    }
                }
                if (state.pages.size < state.totalPages) {
                    Text(
                        text = stringResource(
                            R.string.gov_banner_attachment_pdf_truncated,
                            state.pages.size,
                            state.totalPages
                        ),
                        color = GrandSoniqTextMuted,
                        fontSize = 12.sp
                    )
                }
            }
        }
        is BannerAttachmentContentState.Audio -> {
            val audioState = rememberGovernanceAudioPreviewState(isVisible = true)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(GrandSoniqPanel)
                    .border(1.dp, GrandSoniqDivider, RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (state.fileName.isNotBlank()) {
                    Text(
                        text = state.fileName,
                        color = GrandSoniqTextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val audioKey = "banner_audio_${state.url.hashCode()}"
                val isActive = audioState.activeAudioKey == audioKey
                SubmissionAudioPreviewBar(
                    audioUrl = state.url,
                    durationMs = if (isActive) audioState.audioTotalMs else 0L,
                    positionMs = if (isActive) audioState.audioPosMs else 0L,
                    isActive = isActive,
                    isPlaying = isActive && audioState.isAudioPlaying,
                    isPreparing = isActive && audioState.isAudioPreparing,
                    hasError = audioState.audioPreviewFailedKey == audioKey,
                    onTogglePlay = { audioState.toggle(audioKey, state.url) },
                    onSeekTo = { target -> audioState.seekTo(target) }
                )
            }
        }
        is BannerAttachmentContentState.Video -> {
            BannerInlineVideoCard(url = state.url, fileName = state.fileName)
        }
        is BannerAttachmentContentState.StructuredDocument -> {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                state.sections.forEach { section ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(GrandSoniqPanel)
                            .border(1.dp, GrandSoniqDivider, RoundedCornerShape(14.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = section.title,
                            color = GrandSoniqAccent,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        HorizontalDivider(color = GrandSoniqDivider)
                        if (section.isTabular) {
                            Text(
                                text = section.content,
                                color = GrandSoniqTextPrimary.copy(alpha = 0.92f),
                                fontSize = 12.sp,
                                lineHeight = 20.sp,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                            )
                        } else {
                            Text(
                                text = section.content,
                                color = GrandSoniqTextPrimary.copy(alpha = 0.94f),
                                fontSize = 14.sp,
                                lineHeight = 22.sp
                            )
                        }
                    }
                }
                if (state.isTruncated) {
                    Text(
                        text = stringResource(R.string.gov_banner_attachment_truncated),
                        color = GrandSoniqTextMuted,
                        fontSize = 12.sp
                    )
                }
            }
        }
        is BannerAttachmentContentState.BinaryInfo -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(GrandSoniqPanel)
                    .border(1.dp, GrandSoniqDivider, RoundedCornerShape(14.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = state.fileName.ifBlank { fallbackTitle },
                    color = GrandSoniqTextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(
                        R.string.gov_banner_attachment_binary_meta,
                        state.mimeType.ifBlank { "binary" },
                        BannerAttachmentLoader.formatBytes(state.sizeBytes)
                    ),
                    color = GrandSoniqTextMuted,
                    fontSize = 12.sp
                )
                Text(
                    text = stringResource(R.string.gov_banner_attachment_unsupported),
                    color = GrandSoniqTextMuted,
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                )
            }
        }
        is BannerAttachmentContentState.BlockedByHost -> {
            Text(
                text = stringResource(R.string.gov_banner_attachment_blocked_host, state.statusCode),
                color = GrandSoniqTextMuted,
                fontSize = 13.sp,
                lineHeight = 20.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(GrandSoniqPanel)
                    .border(1.dp, GrandSoniqDivider, RoundedCornerShape(14.dp))
                    .padding(14.dp)
            )
        }
        BannerAttachmentContentState.Error -> {
            Text(
                text = stringResource(R.string.gov_banner_attachment_error),
                color = GrandSoniqTextMuted,
                fontSize = 13.sp,
                lineHeight = 20.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(GrandSoniqPanel)
                    .border(1.dp, GrandSoniqDivider, RoundedCornerShape(14.dp))
                    .padding(14.dp)
            )
        }
    }
}

@Composable
private fun BannerInlineVideoCard(url: String, fileName: String) {
    var videoViewRef by remember { mutableStateOf<VideoView?>(null) }
    DisposableEffect(url) {
        onDispose {
            runCatching { videoViewRef?.stopPlayback() }
            videoViewRef = null
        }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(GrandSoniqPanel)
            .border(1.dp, GrandSoniqDivider, RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (fileName.isNotBlank()) {
            Text(
                text = fileName,
                color = GrandSoniqTextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        AndroidView(
            factory = { ctx ->
                VideoView(ctx).apply {
                    val controller = MediaController(ctx)
                    controller.setAnchorView(this)
                    setMediaController(controller)
                    setVideoURI(Uri.parse(url))
                    setOnPreparedListener { mp ->
                        mp.isLooping = false
                        seekTo(1)
                    }
                    videoViewRef = this
                }
            },
            update = { view ->
                videoViewRef = view
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color.Black)
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF111514, name = "Banner Detail - Dynamic Art")
@Composable
private fun BannerDetailDynamicArtPreview() {
    GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
        BannerDetailContent(
            banner = HomeBanner(
                id = "seed_mango",
                title = "Cơ hội cuối: Nhận ưu đãi GrandSoniq",
                subtitle = "Trải nghiệm hiệu ứng chuyển bài mượt mà và danh sách phát được tuyển chọn riêng cho bạn.",
                detailContent = "Trong tuần này, GrandSoniq giới thiệu chương trình trải nghiệm đặc biệt dành cho thành viên mới.",
                targetType = HomeBanner.TARGET_NEWS,
                attachmentUrl = "https://example.com/thong-tin-su-kien.docx",
                attachmentName = "thong-tin-su-kien.docx",
                attachmentMimeType = "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            ),
            isLoading = false,
            loadError = false,
            attachmentState = BannerAttachmentContentState.TextDocument(
                text = "Nội dung chi tiết trích xuất từ tài liệu:\n\n• Chất lượng âm thanh Lossless sống động\n• Gợi ý nhạc thông minh theo gu nghe hằng ngày\n• Khám phá sớm các sản phẩm mới từ nghệ sĩ bạn theo dõi."
            ),
            onBack = {}
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF111514, name = "Banner Detail - Unavailable")
@Composable
private fun BannerDetailUnavailablePreview() {
    GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
        BannerDetailContent(
            banner = null,
            isLoading = false,
            loadError = true,
            onBack = {}
        )
    }
}
