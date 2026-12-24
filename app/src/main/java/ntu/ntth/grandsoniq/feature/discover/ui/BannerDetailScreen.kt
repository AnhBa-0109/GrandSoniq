package ntu.ntth.grandsoniq.feature.discover.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.model.HomeBanner
import ntu.ntth.grandsoniq.core.network.FirestoreSchema
import ntu.ntth.grandsoniq.core.network.toHomeBannerSafe
import ntu.ntth.grandsoniq.core.ui.DynamicFluidBannerSurface
import ntu.ntth.grandsoniq.core.ui.icons.GrandSoniqIcons
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqBackground
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqDivider
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqOnAccent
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

    BannerDetailContent(
        banner = banner,
        isLoading = isLoading,
        loadError = loadError,
        onBack = onBack,
        onOpenAttachment = { url ->
            runCatching {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse(url))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }
    )
}

@Composable
internal fun BannerDetailContent(
    banner: HomeBanner?,
    isLoading: Boolean,
    loadError: Boolean,
    onBack: () -> Unit,
    onOpenAttachment: (String) -> Unit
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
                    if (banner.imageUrl.isNotBlank()) {
                        AsyncImage(
                            model = banner.imageUrl,
                            contentDescription = banner.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(210.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(GrandSoniqPanel)
                                .border(1.dp, GrandSoniqDivider, RoundedCornerShape(18.dp))
                        )
                    } else {
                        DynamicFluidBannerSurface(
                            seed = banner.id.ifBlank { banner.title },
                            title = "",
                            compact = false,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(210.dp)
                                .clip(RoundedCornerShape(18.dp))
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
                        val isImageAttachment = banner.attachmentMimeType.startsWith("image/") ||
                            banner.attachmentUrl.lowercase().let {
                                it.endsWith(".jpg") || it.endsWith(".jpeg") || it.endsWith(".png") || it.endsWith(".webp")
                            }
                        if (isImageAttachment) {
                            AsyncImage(
                                model = banner.attachmentUrl,
                                contentDescription = banner.attachmentName.ifBlank { banner.title },
                                contentScale = ContentScale.FillWidth,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(GrandSoniqPanel)
                                    .border(1.dp, GrandSoniqDivider, RoundedCornerShape(14.dp))
                            )
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(GrandSoniqPanel)
                                .border(1.dp, GrandSoniqDivider, RoundedCornerShape(14.dp))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.gov_banner_attachment_ready,
                                    banner.attachmentName.ifBlank { banner.title }
                                ),
                                color = GrandSoniqTextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Button(
                                onClick = { onOpenAttachment(banner.attachmentUrl) },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = GrandSoniqAccent,
                                    contentColor = GrandSoniqOnAccent
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = stringResource(R.string.gov_banner_open_attachment_btn),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                }
            }
        }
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
                detailContent = "Trong tuần này, GrandSoniq giới thiệu chương trình trải nghiệm đặc biệt dành cho thành viên mới.\n\n• Chất lượng âm thanh Lossless sống động\n• Gợi ý nhạc thông minh theo gu nghe hằng ngày\n• Khám phá sớm các sản phẩm mới từ nghệ sĩ bạn theo dõi.",
                targetType = HomeBanner.TARGET_NEWS,
                attachmentUrl = "https://example.com/thong-tin-su-kien.pdf",
                attachmentName = "thong-tin-su-kien.pdf",
                attachmentMimeType = "application/pdf"
            ),
            isLoading = false,
            loadError = false,
            onBack = {},
            onOpenAttachment = {}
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
            onBack = {},
            onOpenAttachment = {}
        )
    }
}
