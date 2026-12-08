package ntu.ntth.grandsoniq.feature.discover.ui

import android.content.ClipData
import android.content.Intent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.ui.ErrorStateView
import ntu.ntth.grandsoniq.core.ui.FeedbackType
import ntu.ntth.grandsoniq.core.ui.GrandSoniqArtwork
import ntu.ntth.grandsoniq.core.ui.GrandSoniqSnackbarHost
import ntu.ntth.grandsoniq.core.ui.showFeedback
import ntu.ntth.grandsoniq.feature.discover.data.DnaRankedArtist
import ntu.ntth.grandsoniq.feature.discover.data.DnaRankedGenre
import ntu.ntth.grandsoniq.feature.discover.data.DnaRankedSong
import ntu.ntth.grandsoniq.feature.discover.data.WeeklyMusicDna
import ntu.ntth.grandsoniq.feature.discover.viewmodel.MusicDnaViewModel
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqBackground
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqOnAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextMuted
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextPrimary
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTheme
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

private enum class WrappedStorySlide {
    OVERVIEW,
    TOP_ARTISTS,
    TOP_SONGS,
    TOP_GENRES,
    SUMMARY
}

private data class SlideColorTheme(
    val primary: Color,
    val secondary: Color,
    val tertiary: Color,
    val baseTop: Color,
    val baseBottom: Color
)

private fun WrappedStorySlide.theme(): SlideColorTheme = when (this) {
    WrappedStorySlide.OVERVIEW -> SlideColorTheme(
        primary = Color(0xFFD5F47A),
        secondary = Color(0xFF00F5A0),
        tertiary = Color(0xFF00D9F5),
        baseTop = Color(0xFF152B24),
        baseBottom = Color(0xFF0E1412)
    )
    WrappedStorySlide.TOP_ARTISTS -> SlideColorTheme(
        primary = Color(0xFFFF4D9D),
        secondary = Color(0xFF9B5DE5),
        tertiary = Color(0xFF00BBF9),
        baseTop = Color(0xFF2B1333),
        baseBottom = Color(0xFF110E18)
    )
    WrappedStorySlide.TOP_SONGS -> SlideColorTheme(
        primary = Color(0xFFFF7A59),
        secondary = Color(0xFFFFC857),
        tertiary = Color(0xFFFF3CAC),
        baseTop = Color(0xFF331B16),
        baseBottom = Color(0xFF141010)
    )
    WrappedStorySlide.TOP_GENRES -> SlideColorTheme(
        primary = Color(0xFF00F5D4),
        secondary = Color(0xFF5E60CE),
        tertiary = Color(0xFFD5F47A),
        baseTop = Color(0xFF112635),
        baseBottom = Color(0xFF0E121A)
    )
    WrappedStorySlide.SUMMARY -> SlideColorTheme(
        primary = Color(0xFFF49C84),
        secondary = Color(0xFFFF3CAC),
        tertiary = Color(0xFF00F5A0),
        baseTop = Color(0xFF261729),
        baseBottom = Color(0xFF141414)
    )
}

@Composable
internal fun MusicDnaStoryRoute(
    onBack: () -> Unit,
    onOpenArtist: (String) -> Unit,
    onPlaySong: (Song, List<Song>) -> Unit,
    onExploreMusic: () -> Unit,
    viewModel: MusicDnaViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var isSharingImage by remember { mutableStateOf(false) }

    if (state.isLoading) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(GrandSoniqBackground),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = GrandSoniqAccent)
        }
        return
    }

    if (state.errorMessage != null && !state.dna.hasData) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(GrandSoniqBackground)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
            ) {
                Icon(Icons.Filled.Close, contentDescription = "Đóng", tint = GrandSoniqTextPrimary)
            }
            ErrorStateView(
                message = state.errorMessage.orEmpty(),
                onRetry = viewModel::refresh,
                modifier = Modifier.align(Alignment.Center)
            )
        }
        return
    }

    Box(modifier = Modifier.fillMaxSize()) {
        MusicDnaStoryScreen(
            dna = state.dna,
            isSharingImage = isSharingImage,
            onBack = onBack,
            onOpenArtist = onOpenArtist,
            onPlaySong = onPlaySong,
            onExploreMusic = onExploreMusic,
            onShareCardImage = {
                if (isSharingImage) return@MusicDnaStoryScreen
                scope.launch {
                    isSharingImage = true
                    MusicDnaShareCardRenderer.renderToShareUri(context, state.dna)
                        .onSuccess { imageUri ->
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "image/png"
                                putExtra(Intent.EXTRA_STREAM, imageUri)
                                putExtra(
                                    Intent.EXTRA_TEXT,
                                    "Music DNA tuần của mình trên GrandSoniq"
                                )
                                clipData = ClipData.newUri(
                                    context.contentResolver,
                                    "GrandSoniq Music DNA",
                                    imageUri
                                )
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(
                                Intent.createChooser(shareIntent, "Chia sẻ thẻ Music DNA")
                            )
                        }
                        .onFailure { err ->
                            snackbarHostState.showFeedback(
                                message = err.localizedMessage ?: "Không thể tạo ảnh Music DNA",
                                type = FeedbackType.ERROR
                            )
                        }
                    isSharingImage = false
                }
            }
        )

        GrandSoniqSnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 16.dp)
        )
    }
}

@Composable
internal fun MusicDnaStoryScreen(
    dna: WeeklyMusicDna,
    isSharingImage: Boolean = false,
    initialPage: Int = 0,
    onBack: () -> Unit,
    onOpenArtist: (String) -> Unit,
    onPlaySong: (Song, List<Song>) -> Unit,
    onExploreMusic: () -> Unit,
    onShareCardImage: () -> Unit
) {
    val slides = remember(dna) {
        if (!dna.hasData) {
            listOf(WrappedStorySlide.OVERVIEW)
        } else {
            buildList {
                add(WrappedStorySlide.OVERVIEW)
                if (dna.topArtists.isNotEmpty()) add(WrappedStorySlide.TOP_ARTISTS)
                if (dna.topSongs.isNotEmpty()) add(WrappedStorySlide.TOP_SONGS)
                if (dna.topGenres.isNotEmpty()) add(WrappedStorySlide.TOP_GENRES)
                add(WrappedStorySlide.SUMMARY)
            }
        }
    }

    val pagerState = rememberPagerState(
        initialPage = initialPage.coerceIn(0, (slides.size - 1).coerceAtLeast(0)),
        pageCount = { slides.size }
    )
    val scope = rememberCoroutineScope()
    val slideProgress = remember { Animatable(0f) }
    var isHoldingStory by remember { mutableStateOf(false) }

    val currentSlide = slides.getOrElse(pagerState.currentPage) { WrappedStorySlide.OVERVIEW }
    val currentTheme = remember(currentSlide) { currentSlide.theme() }

    LaunchedEffect(pagerState.currentPage, slides.size, isHoldingStory, isSharingImage) {
        if (!dna.hasData || slides.size <= 1) {
            slideProgress.snapTo(1f)
            return@LaunchedEffect
        }
        if (isHoldingStory || isSharingImage) return@LaunchedEffect
        slideProgress.snapTo(0f)
        slideProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 6_500, easing = LinearEasing)
        )
        if (!isHoldingStory && !isSharingImage && pagerState.currentPage < slides.lastIndex) {
            pagerState.animateScrollToPage(pagerState.currentPage + 1)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(currentTheme.baseTop, currentTheme.baseBottom))
            )
            .pointerInput(slides.size) {
                detectTapGestures(
                    onPress = {
                        isHoldingStory = true
                        tryAwaitRelease()
                        isHoldingStory = false
                    },
                    onTap = { offset ->
                        val width = size.width.toFloat()
                        if (width <= 0f) return@detectTapGestures
                        if (offset.x < width * 0.24f && pagerState.currentPage > 0) {
                            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                        } else if (offset.x > width * 0.76f && pagerState.currentPage < slides.lastIndex) {
                            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                        }
                    }
                )
            }
    ) {
        VibrantAuroraBackdrop(theme = currentTheme)

        Column(modifier = Modifier.fillMaxSize()) {
            // Thanh tiến trình Story + Header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    slides.forEachIndexed { index, _ ->
                        val fill = when {
                            index < pagerState.currentPage -> 1f
                            index == pagerState.currentPage -> slideProgress.value
                            else -> 0f
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(3.5.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.25f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(fill.coerceIn(0f, 1f))
                                    .fillMaxHeight()
                                    .background(currentTheme.primary)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(currentTheme.primary.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = currentTheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "GrandSoniq Music DNA",
                                color = GrandSoniqTextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            if (dna.weekRangeLabel.isNotBlank()) {
                                Text(
                                    text = "Tuần ${dna.weekRangeLabel}",
                                    color = GrandSoniqTextMuted,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (dna.hasData) {
                            IconButton(
                                onClick = onShareCardImage,
                                enabled = !isSharingImage
                            ) {
                                if (isSharingImage) {
                                    CircularProgressIndicator(
                                        color = currentTheme.primary,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(18.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Outlined.Share,
                                        contentDescription = "Chia sẻ ảnh Music DNA",
                                        tint = currentTheme.primary
                                    )
                                }
                            }
                        }
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Đóng",
                                tint = GrandSoniqTextPrimary
                            )
                        }
                    }
                }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { pageIndex ->
                val slide = slides[pageIndex]
                val slideTheme = slide.theme()
                val isVisible = pagerState.currentPage == pageIndex
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 8.dp)
                ) {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = isVisible,
                        enter = fadeIn(tween(380)) + slideInVertically(
                            animationSpec = tween(420, easing = FastOutSlowInEasing),
                            initialOffsetY = { it / 8 }
                        )
                    ) {
                        when (slide) {
                            WrappedStorySlide.OVERVIEW -> OverviewStorySlide(
                                dna = dna,
                                theme = slideTheme,
                                onExploreMusic = onExploreMusic
                            )
                            WrappedStorySlide.TOP_ARTISTS -> TopArtistsStorySlide(
                                dna = dna,
                                theme = slideTheme,
                                onOpenArtist = onOpenArtist
                            )
                            WrappedStorySlide.TOP_SONGS -> TopSongsStorySlide(
                                dna = dna,
                                theme = slideTheme,
                                onPlaySong = onPlaySong
                            )
                            WrappedStorySlide.TOP_GENRES -> TopGenresStorySlide(
                                dna = dna,
                                theme = slideTheme
                            )
                            WrappedStorySlide.SUMMARY -> SummaryStorySlide(
                                dna = dna,
                                isSharingImage = isSharingImage,
                                onShareCardImage = onShareCardImage
                            )
                        }
                    }
                }
            }

            if (slides.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Vuốt ngang hoặc chạm cạnh để chuyển trang",
                        color = GrandSoniqTextMuted,
                        fontSize = 11.sp
                    )
                    Text(
                        text = "${pagerState.currentPage + 1}/${slides.size}",
                        color = currentTheme.primary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun VibrantAuroraBackdrop(theme: SlideColorTheme) {
    val transition = rememberInfiniteTransition(label = "dna_aurora")
    val drift by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "aurora_drift"
    )

    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val shiftX = cos(drift) * w * 0.08f
        val shiftY = sin(drift) * h * 0.05f

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    theme.primary.copy(alpha = 0.42f),
                    theme.primary.copy(alpha = 0f)
                ),
                center = Offset(w * 0.18f + shiftX, h * 0.18f + shiftY),
                radius = w * 0.68f
            ),
            radius = w * 0.68f,
            center = Offset(w * 0.18f + shiftX, h * 0.18f + shiftY)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    theme.secondary.copy(alpha = 0.40f),
                    theme.secondary.copy(alpha = 0f)
                ),
                center = Offset(w * 0.85f - shiftX, h * 0.36f - shiftY),
                radius = w * 0.72f
            ),
            radius = w * 0.72f,
            center = Offset(w * 0.85f - shiftX, h * 0.36f - shiftY)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    theme.tertiary.copy(alpha = 0.32f),
                    theme.tertiary.copy(alpha = 0f)
                ),
                center = Offset(w * 0.45f + shiftX * 0.5f, h * 0.78f + shiftY),
                radius = w * 0.74f
            ),
            radius = w * 0.74f,
            center = Offset(w * 0.45f + shiftX * 0.5f, h * 0.78f + shiftY)
        )
    }
}

@Composable
private fun OverviewStorySlide(
    dna: WeeklyMusicDna,
    theme: SlideColorTheme,
    onExploreMusic: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Text(
            text = if (dna.userDisplayName.isNotBlank()) {
                "Tuần âm nhạc của ${dna.userDisplayName}"
            } else {
                "Tuần âm nhạc của bạn"
            },
            color = theme.primary,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )

        if (!dna.hasData) {
            Text(
                text = "Chưa có dữ liệu nghe nhạc trong tuần này",
                color = GrandSoniqTextPrimary,
                fontSize = 28.sp,
                lineHeight = 34.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Hãy phát những bài hát bạn yêu thích để GrandSoniq tổng hợp thời lượng nghe, nghệ sĩ nổi bật và gu thể loại thực tế của bạn theo từng tuần.",
                color = GrandSoniqTextMuted,
                fontSize = 14.sp,
                lineHeight = 20.sp
            )
            if (dna.selectedFavoriteArtistsCount > 0 || dna.favoriteSongsCount > 0) {
                Surface(
                    color = Color.White.copy(alpha = 0.08f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Hồ sơ gu nhạc đã lưu",
                            color = theme.primary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        if (dna.selectedFavoriteArtistsCount > 0) {
                            Text(
                                text = "• ${dna.selectedFavoriteArtistsCount} nghệ sĩ yêu thích đã chọn",
                                color = GrandSoniqTextPrimary,
                                fontSize = 13.sp
                            )
                        }
                        if (dna.favoriteSongsCount > 0) {
                            Text(
                                text = "• ${dna.favoriteSongsCount} bài hát đã thả tim",
                                color = GrandSoniqTextPrimary,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }
            Button(
                onClick = onExploreMusic,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = theme.primary,
                    contentColor = GrandSoniqOnAccent
                ),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp)
            ) {
                Text("Khám phá âm nhạc ngay", fontWeight = FontWeight.Bold)
            }
        } else {
            val timeHero = when {
                dna.totalMinutes > 0L -> "${formatCount(dna.totalMinutes)} phút"
                dna.totalSeconds > 0L -> "${dna.totalSeconds} giây"
                else -> "${dna.totalPlays} lượt phát"
            }
            Text(
                text = "Bạn đã đắm chìm trong âm nhạc",
                color = GrandSoniqTextPrimary,
                fontSize = 27.sp,
                lineHeight = 33.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = timeHero,
                color = theme.primary,
                fontSize = 48.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                DnaStatCard(
                    icon = Icons.Rounded.Headphones,
                    accent = theme.primary,
                    label = "Tổng lượt phát tuần",
                    value = "${dna.totalPlays} lượt nghe · ${dna.uniqueSongsCount} bài hát"
                )
                DnaStatCard(
                    icon = Icons.Rounded.Person,
                    accent = theme.secondary,
                    label = "Độ đa dạng nghệ sĩ",
                    value = "${dna.uniqueArtistsCount} nghệ sĩ khác nhau"
                )
                if (dna.peakHourBucket.isNotBlank()) {
                    DnaStatCard(
                        icon = Icons.Rounded.Schedule,
                        accent = theme.tertiary,
                        label = "Khung giờ nghe nhiều nhất",
                        value = dna.peakHourBucket
                    )
                }
                if (dna.favoriteSongsCount > 0) {
                    DnaStatCard(
                        icon = Icons.Filled.Favorite,
                        accent = Color(0xFFFF4D9D),
                        label = "Kho bài hát yêu thích",
                        value = "${dna.favoriteSongsCount} bài hát"
                    )
                }
            }
        }
    }
}

@Composable
private fun TopArtistsStorySlide(
    dna: WeeklyMusicDna,
    theme: SlideColorTheme,
    onOpenArtist: (String) -> Unit
) {
    val lead = dna.topArtist ?: return
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Nghệ sĩ đồng hành nhiều nhất",
            color = theme.primary,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(
                    Brush.linearGradient(
                        listOf(
                            theme.primary.copy(alpha = 0.25f),
                            theme.secondary.copy(alpha = 0.22f),
                            Color(0xFF191922)
                        )
                    )
                )
                .border(1.dp, theme.primary.copy(alpha = 0.45f), RoundedCornerShape(22.dp))
                .clickable(enabled = lead.artistId.isNotBlank()) { onOpenArtist(lead.artistId) }
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GrandSoniqArtwork(
                url = lead.avatarUrl,
                modifier = Modifier
                    .size(136.dp)
                    .border(3.dp, theme.primary, CircleShape),
                shape = CircleShape,
                fallbackIcon = Icons.Rounded.Person,
                iconSizeFraction = 0.45f
            )
            Text(
                text = "#1 ${lead.artistName}",
                color = GrandSoniqTextPrimary,
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center
            )
            Text(
                text = formatStatsLine(lead.playCount, lead.listenedMinutes),
                color = theme.primary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        }

        if (dna.topArtists.size > 1) {
            Text(
                text = "Bảng xếp hạng nghệ sĩ tuần",
                color = GrandSoniqTextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                dna.topArtists.drop(1).forEachIndexed { idx, artist ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.08f))
                            .clickable(enabled = artist.artistId.isNotBlank()) {
                                onOpenArtist(artist.artistId)
                            }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "#${idx + 2}",
                            color = theme.primary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.width(26.dp)
                        )
                        GrandSoniqArtwork(
                            url = artist.avatarUrl,
                            modifier = Modifier.size(44.dp),
                            shape = CircleShape,
                            fallbackIcon = Icons.Rounded.Person
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = artist.artistName,
                                color = GrandSoniqTextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = formatStatsLine(artist.playCount, artist.listenedMinutes),
                                color = GrandSoniqTextMuted,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TopSongsStorySlide(
    dna: WeeklyMusicDna,
    theme: SlideColorTheme,
    onPlaySong: (Song, List<Song>) -> Unit
) {
    val lead = dna.topSong ?: return
    val queue = remember(dna.topSongs) { dna.topSongs.map { it.song } }
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Bài hát nổi bật tuần này",
            color = theme.primary,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(
                    Brush.linearGradient(
                        listOf(
                            theme.primary.copy(alpha = 0.25f),
                            theme.tertiary.copy(alpha = 0.22f),
                            Color(0xFF1E1718)
                        )
                    )
                )
                .border(1.dp, theme.secondary.copy(alpha = 0.45f), RoundedCornerShape(22.dp))
                .clickable { onPlaySong(lead.song, queue) }
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            GrandSoniqArtwork(
                url = lead.song.coverUrl,
                modifier = Modifier.size(144.dp),
                shape = RoundedCornerShape(14.dp),
                fallbackIcon = Icons.Rounded.MusicNote
            )
            Text(
                text = lead.song.title,
                color = GrandSoniqTextPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = lead.song.artistName,
                color = GrandSoniqTextMuted,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = buildString {
                    append(formatStatsLine(lead.playCount, lead.listenedMinutes))
                    if (lead.isFavorite) append(" · Yêu thích")
                },
                color = theme.secondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }

        if (dna.topSongs.size > 1) {
            Text(
                text = "Top ca khúc được nghe nhiều",
                color = GrandSoniqTextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                dna.topSongs.drop(1).forEachIndexed { idx, entry ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.08f))
                            .clickable { onPlaySong(entry.song, queue) }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "#${idx + 2}",
                            color = theme.primary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.width(26.dp)
                        )
                        GrandSoniqArtwork(
                            url = entry.song.coverUrl,
                            modifier = Modifier.size(44.dp),
                            shape = RoundedCornerShape(8.dp),
                            fallbackIcon = Icons.Rounded.MusicNote
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = entry.song.title,
                                color = GrandSoniqTextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${entry.song.artistName} · ${formatStatsLine(entry.playCount, entry.listenedMinutes)}",
                                color = GrandSoniqTextMuted,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = "Phát",
                            tint = theme.secondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TopGenresStorySlide(
    dna: WeeklyMusicDna,
    theme: SlideColorTheme
) {
    val leadGenre = dna.topGenre ?: return
    val genreColors = remember {
        listOf(
            Color(0xFF00F5D4),
            Color(0xFFFF4D9D),
            Color(0xFFFFC857),
            Color(0xFFD5F47A)
        )
    }
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Text(
            text = "Thể loại định hình tuần này",
            color = theme.primary,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = leadGenre.genre,
            color = GrandSoniqTextPrimary,
            fontSize = 38.sp,
            fontWeight = FontWeight.ExtraBold
        )
        if (dna.listenerPersona.isNotBlank()) {
            Surface(
                color = theme.primary.copy(alpha = 0.2f),
                shape = RoundedCornerShape(50)
            ) {
                Text(
                    text = dna.listenerPersona,
                    color = theme.primary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            dna.topGenres.forEachIndexed { index, genre ->
                val barColor = genreColors[index % genreColors.size]
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = genre.genre,
                            color = GrandSoniqTextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${genre.percentage}% · ${genre.playCount} lượt",
                            color = barColor,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(9.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.14f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth((genre.percentage / 100f).coerceIn(0.06f, 1f))
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(50))
                                .background(barColor)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryStorySlide(
    dna: WeeklyMusicDna,
    isSharingImage: Boolean,
    onShareCardImage: () -> Unit
) {
    val heroImageUrl = dna.topArtist?.avatarUrl?.takeIf { it.isNotBlank() }
        ?: dna.topSong?.song?.coverUrl.orEmpty()
    val peachAccent = Color(0xFFF49C84)
    val softLabel = Color(0xFFE1D9D5)
    val cardBg = Color(0xFF1B1B1B)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Thẻ xem trước liền mạch giống ảnh chia sẻ Spotify Wrapped (không bị vệt đen ngăn cách)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(cardBg)
                .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(22.dp))
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(290.dp)
                    .align(Alignment.TopCenter)
            ) {
                val w = size.width
                val h = size.height
                val artCenterY = 112.dp.toPx()
                drawRect(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            Color(0xFFFF3CAC),
                            Color(0xFFFF9A3C),
                            Color(0xFFD5F47A),
                            Color(0xFF00F5A0),
                            Color(0xFF00D9F5),
                            Color(0xFF784BA0),
                            Color(0xFFFF3CAC)
                        ),
                        center = Offset(w * 0.5f, artCenterY)
                    )
                )
                listOf(
                    Color(0x95D5F47A) to 86.dp.toPx(),
                    Color(0x9000F5A0) to 116.dp.toPx(),
                    Color(0x88FF3CAC) to 146.dp.toPx(),
                    Color(0x882B86C5) to 176.dp.toPx()
                ).forEach { (col, radius) ->
                    drawCircle(
                        color = col,
                        radius = radius,
                        center = Offset(w * 0.5f, artCenterY),
                        style = Stroke(width = 11.dp.toPx())
                    )
                }
                // Pha alpha từ chính màu nền cardBg (0f -> 1f) để hòa mượt, không tạo vệt đen
                drawRect(
                    brush = Brush.verticalGradient(
                        0.0f to cardBg.copy(alpha = 0f),
                        0.42f to cardBg.copy(alpha = 0f),
                        0.76f to cardBg.copy(alpha = 0.68f),
                        1.0f to cardBg,
                        startY = 0f,
                        endY = h
                    )
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 28.dp, bottom = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    GrandSoniqArtwork(
                        url = heroImageUrl,
                        modifier = Modifier
                            .size(164.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.5.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(12.dp)),
                        shape = RoundedCornerShape(12.dp),
                        fallbackIcon = Icons.Rounded.MusicNote
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                // 2 cột Top Nghệ sĩ & Top Bài hát
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = "Nghệ sĩ nghe nhiều nhất",
                            color = softLabel,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                        dna.topArtists.take(5).forEachIndexed { idx, artist ->
                            Text(
                                text = "${idx + 1}  ${artist.artistName}",
                                color = peachAccent,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = "Bài hát nghe nhiều nhất",
                            color = softLabel,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                        dna.topSongs.take(5).forEachIndexed { idx, entry ->
                            Text(
                                text = "${idx + 1}  ${entry.song.title}",
                                color = peachAccent,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // 2 cột dưới: Số phút đã nghe & Thể loại nghe nhiều nhất
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Số phút đã nghe",
                            color = softLabel,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                        val minutesDisplay = when {
                            dna.totalMinutes > 0L -> formatCount(dna.totalMinutes)
                            dna.totalSeconds > 0L -> "< 1"
                            else -> formatCount(dna.totalPlays.toLong())
                        }
                        Text(
                            text = minutesDisplay,
                            color = peachAccent,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Thể loại nghe nhiều nhất",
                            color = softLabel,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = dna.topGenre?.genre?.ifBlank { "Đa thể loại" } ?: "Đa thể loại",
                            color = peachAccent,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Footer GrandSoniq
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(GrandSoniqAccent),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = cardBg,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = if (dna.weekRangeLabel.isNotBlank()) {
                            "GRANDSONIQ · MUSIC DNA (${dna.weekRangeLabel})"
                        } else {
                            "GRANDSONIQ · MUSIC DNA"
                        },
                        color = peachAccent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp
                    )
                }
            }
            }
        }

        Button(
            onClick = onShareCardImage,
            enabled = !isSharingImage,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.buttonColors(
                containerColor = GrandSoniqAccent,
                contentColor = GrandSoniqOnAccent
            ),
            contentPadding = PaddingValues(vertical = 14.dp)
        ) {
            if (isSharingImage) {
                CircularProgressIndicator(
                    color = GrandSoniqOnAccent,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text("Đang tạo ảnh Music DNA...", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            } else {
                Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Chia sẻ Music DNA", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
        }
    }
}
@Composable
private fun DnaStatCard(
    icon: ImageVector,
    accent: Color,
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null
) {
    val cardShape = RoundedCornerShape(18.dp)
    val badgeShape = RoundedCornerShape(12.dp)

    val cardBackground = Brush.horizontalGradient(
        colors = listOf(
            accent.copy(alpha = 0.12f),
            Color.White.copy(alpha = 0.06f)
        )
    )

    val cardBorder = Brush.horizontalGradient(
        colors = listOf(
            accent.copy(alpha = 0.40f),
            Color.White.copy(alpha = 0.10f)
        )
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(cardBackground)
            .border(width = 1.dp, brush = cardBorder, shape = cardShape)
            .then(
                if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Icon container nổi khối
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(badgeShape)
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            accent.copy(alpha = 0.28f),
                            accent.copy(alpha = 0.12f)
                        )
                    )
                )
                .border(
                    width = 1.dp,
                    color = accent.copy(alpha = 0.35f),
                    shape = badgeShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accent,
                modifier = Modifier.size(20.dp)
            )
        }

        // Nội dung chính
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                color = GrandSoniqTextMuted,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.2.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                color = GrandSoniqTextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = accent.copy(alpha = 0.9f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Mũi tên chỉ hiển thị khi card có thể bấm vào
        if (onClick != null) {
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = GrandSoniqTextMuted.copy(alpha = 0.7f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

private fun formatCount(value: Long): String =
    NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN")).format(value)

private fun formatStatsLine(plays: Int, minutes: Long): String = buildString {
    if (plays > 0) append("$plays lượt nghe")
    if (minutes > 0L) {
        if (isNotEmpty()) append(" · ")
        append("$minutes phút")
    }
}.ifBlank { "Đã thêm vào yêu thích" }

private fun samplePreviewDna(): WeeklyMusicDna = WeeklyMusicDna(
    userDisplayName = "Minh Anh",
    weekRangeLabel = "01/12 – 08/12",
    totalListenedMs = 4_320L * 60_000L,
    totalPlays = 128,
    uniqueSongsCount = 46,
    uniqueArtistsCount = 14,
    favoriteSongsCount = 19,
    selectedFavoriteArtistsCount = 5,
    peakHourBucket = "Buổi tối (18h–22h)",
    listenerPersona = "Tín đồ V-Pop",
    topArtists = listOf(
        DnaRankedArtist("a1", "H2O Remix", "", 42, 1_450L * 60_000L),
        DnaRankedArtist("a2", "Thazh", "", 28, 920L * 60_000L),
        DnaRankedArtist("a3", "Inso", "", 19, 640L * 60_000L),
        DnaRankedArtist("a4", "HIEUTHUHAI", "", 15, 510L * 60_000L),
        DnaRankedArtist("a5", "Minh Vương M4U", "", 11, 380L * 60_000L)
    ),
    topSongs = listOf(
        DnaRankedSong(Song(id = "s1", title = "Mở Lòng Vì Ai", artistName = "H2O Remix", genre = "V-Pop"), 24, 960L * 60_000L, true),
        DnaRankedSong(Song(id = "s2", title = "Lỡ Một Lời Thương", artistName = "Thazh", genre = "V-Pop"), 18, 720L * 60_000L, true),
        DnaRankedSong(Song(id = "s3", title = "Người Im Lặng Gặp...", artistName = "Inso", genre = "Ballad"), 15, 540L * 60_000L, false),
        DnaRankedSong(Song(id = "s4", title = "Đơn Phương Mình...", artistName = "HIEUTHUHAI", genre = "Rap Việt"), 12, 420L * 60_000L, false),
        DnaRankedSong(Song(id = "s5", title = "Và Thế Giới Đã Mất...", artistName = "Minh Vương M4U", genre = "V-Pop"), 9, 310L * 60_000L, false)
    ),
    topGenres = listOf(
        DnaRankedGenre("V-Pop", 72, 2_580L * 60_000L, 58),
        DnaRankedGenre("Ballad", 26, 980L * 60_000L, 22),
        DnaRankedGenre("Rap Việt", 18, 490L * 60_000L, 13),
        DnaRankedGenre("Indie", 12, 270L * 60_000L, 7)
    )
)

@Preview(name = "Music DNA - Tổng quan", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun MusicDnaStoryOverviewPreview() {
    GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
        MusicDnaStoryScreen(
            dna = samplePreviewDna(),
            initialPage = 0,
            onBack = {},
            onOpenArtist = {},
            onPlaySong = { _, _ -> },
            onExploreMusic = {},
            onShareCardImage = {}
        )
    }
}

@Preview(name = "Music DNA - Thẻ tổng kết", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun MusicDnaSummaryCardPreview() {
    GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
        MusicDnaStoryScreen(
            dna = samplePreviewDna(),
            initialPage = 4,
            onBack = {},
            onOpenArtist = {},
            onPlaySong = { _, _ -> },
            onExploreMusic = {},
            onShareCardImage = {}
        )
    }
}

@Preview(name = "Music DNA - Chưa có dữ liệu", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun MusicDnaStoryEmptyPreview() {
    GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
        MusicDnaStoryScreen(
            dna = WeeklyMusicDna(
                userDisplayName = "Minh Anh",
                weekRangeLabel = "01/12 – 08/12",
                selectedFavoriteArtistsCount = 3,
                favoriteSongsCount = 5
            ),
            onBack = {},
            onOpenArtist = {},
            onPlaySong = { _, _ -> },
            onExploreMusic = {},
            onShareCardImage = {}
        )
    }
}
