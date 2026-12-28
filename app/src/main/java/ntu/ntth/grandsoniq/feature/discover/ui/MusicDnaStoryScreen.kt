package ntu.ntth.grandsoniq.feature.discover.ui

import android.content.ClipData
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.ui.ErrorStateView
import ntu.ntth.grandsoniq.core.ui.FeedbackType
import ntu.ntth.grandsoniq.core.ui.GrandSoniqArtwork
import ntu.ntth.grandsoniq.core.ui.GrandSoniqSnackbarHost
import ntu.ntth.grandsoniq.core.ui.showFeedback
import ntu.ntth.grandsoniq.feature.discover.data.DnaListenerPersona
import ntu.ntth.grandsoniq.feature.discover.data.DnaPeakHourBucket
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
import ntu.ntth.grandsoniq.core.ui.icons.GrandSoniqIcons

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
    val resources = LocalResources.current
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
                Icon(
                    GrandSoniqIcons.Close,
                    contentDescription = stringResource(R.string.common_close),
                    tint = GrandSoniqTextPrimary
                )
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
                                    resources.getString(R.string.dna_share_text)
                                )
                                clipData = ClipData.newUri(
                                    context.contentResolver,
                                    "GrandSoniq Music DNA",
                                    imageUri
                                )
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(
                                Intent.createChooser(
                                    shareIntent,
                                    resources.getString(R.string.dna_share_chooser)
                                )
                            )
                        }
                        .onFailure { err ->
                            snackbarHostState.showFeedback(
                                message = err.localizedMessage
                                    ?: resources.getString(R.string.dna_share_failed),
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
    val hasTopArtistChorusPreview = remember(dna.topArtist) {
        dna.topArtist?.topSong?.let { resolveSongPreviewUrl(it).isNotBlank() } == true
    }

    LaunchedEffect(pagerState.currentPage, slides.size, isHoldingStory, isSharingImage, hasTopArtistChorusPreview) {
        if (!dna.hasData || slides.size <= 1) {
            slideProgress.snapTo(1f)
            return@LaunchedEffect
        }
        if (isHoldingStory || isSharingImage) return@LaunchedEffect
        val slideDurationMs = if (currentSlide == WrappedStorySlide.TOP_ARTISTS && hasTopArtistChorusPreview) {
            CHORUS_PREVIEW_DURATION_MS.toInt()
        } else {
            6_500
        }
        slideProgress.snapTo(0f)
        slideProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = slideDurationMs, easing = LinearEasing)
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
                                imageVector = GrandSoniqIcons.Sparkle,
                                contentDescription = null,
                                tint = currentTheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Column {
                            Text(
                                text = stringResource(R.string.dna_header_title),
                                color = GrandSoniqTextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            if (dna.weekRangeLabel.isNotBlank()) {
                                Text(
                                    text = stringResource(R.string.dna_week_label, dna.weekRangeLabel),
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
                                        imageVector = GrandSoniqIcons.Share,
                                        contentDescription = stringResource(R.string.dna_share_btn_desc),
                                        tint = currentTheme.primary
                                    )
                                }
                            }
                        }
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = GrandSoniqIcons.Close,
                                contentDescription = stringResource(R.string.common_close),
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
                                isActive = isVisible,
                                onExploreMusic = onExploreMusic
                            )
                            WrappedStorySlide.TOP_ARTISTS -> TopArtistsStorySlide(
                                dna = dna,
                                theme = slideTheme,
                                isActive = isVisible,
                                onOpenArtist = onOpenArtist,
                                onPlaySong = onPlaySong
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
                        text = stringResource(R.string.dna_swipe_hint),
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
    isActive: Boolean = true,
    onExploreMusic: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Text(
            text = if (dna.userDisplayName.isNotBlank()) {
                stringResource(R.string.dna_user_week_title, dna.userDisplayName)
            } else {
                stringResource(R.string.dna_your_week_title)
            },
            color = theme.primary,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.3.sp
        )

        if (!dna.hasData) {
            DnaOverviewMotionHero(
                theme = theme,
                bigValueText = "0",
                unitLabel = stringResource(R.string.dna_empty_title),
                compact = true
            )
            Text(
                text = stringResource(R.string.dna_empty_desc),
                color = GrandSoniqTextMuted,
                fontSize = 14.sp,
                lineHeight = 20.sp
            )
            if (dna.selectedFavoriteArtistsCount > 0 || dna.favoriteSongsCount > 0) {
                Surface(
                    color = Color.White.copy(alpha = 0.08f),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.dna_saved_taste_title),
                            color = theme.primary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        if (dna.selectedFavoriteArtistsCount > 0) {
                            Text(
                                text = stringResource(
                                    R.string.dna_saved_artists_count,
                                    dna.selectedFavoriteArtistsCount
                                ),
                                color = GrandSoniqTextPrimary,
                                fontSize = 13.sp
                            )
                        }
                        if (dna.favoriteSongsCount > 0) {
                            Text(
                                text = stringResource(
                                    R.string.dna_saved_fav_songs_count,
                                    dna.favoriteSongsCount
                                ),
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
                Text(stringResource(R.string.dna_explore_now), fontWeight = FontWeight.Bold)
            }
        } else {
            val heroTarget = when {
                dna.totalMinutes > 0L -> dna.totalMinutes
                dna.totalSeconds > 0L -> dna.totalSeconds
                else -> dna.totalPlays.toLong()
            }
            val heroProgress = remember { Animatable(0f) }
            val heroBounce = remember { Animatable(0.92f) }
            LaunchedEffect(isActive, heroTarget) {
                if (isActive) {
                    heroProgress.snapTo(0f)
                    heroBounce.snapTo(0.92f)
                    launch {
                        heroProgress.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(durationMillis = 1_450, easing = FastOutSlowInEasing)
                        )
                    }
                    heroBounce.animateTo(
                        targetValue = 1f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessLow
                        )
                    )
                }
            }
            val animatedHeroNumber = (heroTarget * heroProgress.value).toLong()
            val formattedHero = formatCount(animatedHeroNumber)
            val heroText = when {
                dna.totalMinutes > 0L -> stringResource(R.string.dna_hero_minutes, formattedHero)
                dna.totalSeconds > 0L -> stringResource(R.string.dna_hero_seconds, animatedHeroNumber)
                else -> stringResource(R.string.dna_hero_plays, animatedHeroNumber)
            }
            val animatedPlays = (dna.totalPlays * heroProgress.value).toInt()
            val animatedSongs = (dna.uniqueSongsCount * heroProgress.value).toInt()
            val animatedArtists = (dna.uniqueArtistsCount * heroProgress.value).toInt()
            val animatedFavorites = (dna.favoriteSongsCount * heroProgress.value).toInt()

            Text(
                text = stringResource(R.string.dna_immersed_title),
                color = GrandSoniqTextPrimary,
                fontSize = 26.sp,
                lineHeight = 32.sp,
                fontWeight = FontWeight.ExtraBold
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        scaleX = heroBounce.value
                        scaleY = heroBounce.value
                    }
            ) {
                DnaOverviewMotionHero(
                    theme = theme,
                    bigValueText = heroText,
                    unitLabel = dna.weekRangeLabel.takeIf { it.isNotBlank() }
                        ?.let { stringResource(R.string.dna_week_label, it) }
                        .orEmpty()
                )
            }

            val peakHourLabel = when (dna.peakHourBucketType) {
                DnaPeakHourBucket.MORNING -> stringResource(R.string.dna_hour_morning)
                DnaPeakHourBucket.AFTERNOON -> stringResource(R.string.dna_hour_afternoon)
                DnaPeakHourBucket.EVENING -> stringResource(R.string.dna_hour_evening)
                DnaPeakHourBucket.NIGHT -> stringResource(R.string.dna_hour_night)
                DnaPeakHourBucket.NONE -> dna.peakHourBucket
            }

            // Lưới thống kê chữ + số động thuần túy (không dùng icon)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DnaNumericStatTile(
                        accent = theme.primary,
                        bigNumber = formatCount(animatedPlays.toLong()),
                        label = stringResource(R.string.dna_stat_total_plays),
                        caption = stringResource(
                            R.string.dna_stat_plays_songs,
                            animatedPlays,
                            animatedSongs
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    DnaNumericStatTile(
                        accent = theme.secondary,
                        bigNumber = formatCount(animatedArtists.toLong()),
                        label = stringResource(R.string.dna_stat_diversity),
                        caption = stringResource(R.string.dna_stat_unique_artists, animatedArtists),
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (peakHourLabel.isNotBlank()) {
                        DnaTextHighlightTile(
                            accent = theme.tertiary,
                            label = stringResource(R.string.dna_stat_peak_hour),
                            value = peakHourLabel,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (dna.favoriteSongsCount > 0) {
                        DnaNumericStatTile(
                            accent = Color(0xFFFF4D9D),
                            bigNumber = formatCount(animatedFavorites.toLong()),
                            label = stringResource(R.string.dna_stat_fav_songs),
                            caption = stringResource(R.string.dna_stat_songs_value, animatedFavorites),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DnaOverviewMotionHero(
    theme: SlideColorTheme,
    bigValueText: String,
    unitLabel: String,
    compact: Boolean = false
) {
    val infinite = rememberInfiniteTransition(label = "dna_overview_motion")
    val spinAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 14_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "spin_angle"
    )
    val pulse by infinite.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1_600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )
    val wavePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2_400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )

    val cardHeight = if (compact) 170.dp else 218.dp
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(cardHeight)
            .clip(RoundedCornerShape(28.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        theme.primary.copy(alpha = 0.14f),
                        Color(0xFF0E1816).copy(alpha = 0.85f),
                        theme.tertiary.copy(alpha = 0.12f)
                    )
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    listOf(
                        theme.primary.copy(alpha = 0.45f),
                        theme.secondary.copy(alpha = 0.25f),
                        theme.tertiary.copy(alpha = 0.45f)
                    )
                ),
                shape = RoundedCornerShape(28.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val baseR = (minOf(size.width, size.height) * 0.42f) * pulse

            // Quầng sáng nhịp thở trung tâm
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        theme.primary.copy(alpha = 0.26f),
                        theme.secondary.copy(alpha = 0.10f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = baseR * 1.45f
                ),
                radius = baseR * 1.45f,
                center = center
            )

            // Các cung quỹ đạo xoay ngược chiều tạo hiệu ứng động sống động
            val arcR1 = minOf(size.width, size.height) * 0.38f
            drawArc(
                color = theme.primary.copy(alpha = 0.55f),
                startAngle = spinAngle,
                sweepAngle = 110f,
                useCenter = false,
                topLeft = Offset(center.x - arcR1, center.y - arcR1),
                size = Size(arcR1 * 2f, arcR1 * 2f),
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            )
            drawArc(
                color = theme.secondary.copy(alpha = 0.45f),
                startAngle = spinAngle + 180f,
                sweepAngle = 95f,
                useCenter = false,
                topLeft = Offset(center.x - arcR1, center.y - arcR1),
                size = Size(arcR1 * 2f, arcR1 * 2f),
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            )
            val arcR2 = minOf(size.width, size.height) * 0.46f
            drawArc(
                color = theme.tertiary.copy(alpha = 0.38f),
                startAngle = -spinAngle * 0.7f,
                sweepAngle = 70f,
                useCenter = false,
                topLeft = Offset(center.x - arcR2, center.y - arcR2),
                size = Size(arcR2 * 2f, arcR2 * 2f),
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
            )

            // Các hạt ánh sáng bay vòng quanh
            val orbColors = listOf(theme.primary, theme.secondary, theme.tertiary, Color(0xFFFF4D9D))
            for (i in 0 until 6) {
                val angle = Math.toRadians((spinAngle * 0.9f + i * 60f).toDouble())
                val orbitR = if (i % 2 == 0) arcR2 * 1.08f else arcR1 * 1.18f
                val ox = center.x + (cos(angle) * orbitR).toFloat()
                val oy = center.y + (sin(angle) * orbitR * 0.78f).toFloat()
                val dotR = (3.5f + (sin(wavePhase + i) * 1.5f)).dp.toPx()
                drawCircle(
                    color = orbColors[i % orbColors.size].copy(alpha = 0.85f),
                    radius = dotR,
                    center = Offset(ox, oy)
                )
            }

            // Sóng nhịp điệu ở cạnh dưới card
            val barCount = 15
            val totalBarsW = size.width * 0.56f
            val startX = (size.width - totalBarsW) / 2f
            val gap = totalBarsW / (barCount - 1).coerceAtLeast(1)
            val baseBottom = size.height - 16.dp.toPx()
            for (i in 0 until barCount) {
                val amp = (0.35f + 0.65f * ((sin(wavePhase + i * 0.65f) + 1f) * 0.5f))
                val barH = (6.dp.toPx() + 14.dp.toPx() * amp)
                val x = startX + i * gap
                drawLine(
                    color = theme.primary.copy(alpha = 0.35f + 0.45f * amp),
                    start = Offset(x, baseBottom),
                    end = Offset(x, baseBottom - barH),
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 24.dp)
        ) {
            Text(
                text = bigValueText,
                color = theme.primary,
                fontSize = if (compact) 24.sp else 40.sp,
                lineHeight = if (compact) 30.sp else 44.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center
            )
            if (unitLabel.isNotBlank()) {
                Text(
                    text = unitLabel,
                    color = GrandSoniqTextPrimary.copy(alpha = 0.82f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.5.sp
                )
            }
        }
    }
}

@Composable
private fun DnaNumericStatTile(
    accent: Color,
    bigNumber: String,
    label: String,
    caption: String,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        accent.copy(alpha = 0.16f),
                        Color.White.copy(alpha = 0.05f)
                    )
                )
            )
            .border(1.dp, accent.copy(alpha = 0.32f), shape)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = bigNumber,
            color = accent,
            fontSize = 30.sp,
            lineHeight = 32.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1
        )
        Text(
            text = label,
            color = GrandSoniqTextPrimary,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = caption,
            color = GrandSoniqTextMuted,
            fontSize = 11.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DnaTextHighlightTile(
    accent: Color,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        accent.copy(alpha = 0.16f),
                        Color.White.copy(alpha = 0.05f)
                    )
                )
            )
            .border(1.dp, accent.copy(alpha = 0.32f), shape)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = label,
            color = GrandSoniqTextMuted,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            color = accent,
            fontSize = 16.sp,
            lineHeight = 20.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TopArtistsStorySlide(
    dna: WeeklyMusicDna,
    theme: SlideColorTheme,
    isActive: Boolean = false,
    onOpenArtist: (String) -> Unit,
    onPlaySong: (Song, List<Song>) -> Unit = { _, _ -> }
) {
    val lead = dna.topArtist ?: return
    val topSong = remember(lead, dna.topSongs) {
        lead.topSong ?: dna.topSongs.firstOrNull { entry ->
            val song = entry.song
            (lead.artistId.isNotBlank() && (song.artistId == lead.artistId || lead.artistId in song.resolvedArtistIds())) ||
                (lead.artistName.isNotBlank() && song.artistName.contains(lead.artistName, ignoreCase = true))
        }?.song
    }
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = stringResource(R.string.dna_top_artist_lead),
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
            ntu.ntth.grandsoniq.core.ui.ArtistInitialAvatar(
                name = lead.artistName,
                avatarUrl = lead.avatarUrl,
                size = 136.dp,
                modifier = Modifier.border(3.dp, theme.primary, CircleShape)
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

            if (topSong != null && resolveSongPreviewUrl(topSong).isNotBlank()) {
                ArtistChorusPreviewPill(
                    song = topSong,
                    accent = theme.primary,
                    isSlideActive = isActive,
                    onOpenFullSong = { onPlaySong(topSong, listOf(topSong)) }
                )
            }
        }

        if (dna.topArtists.size > 1) {
            Text(
                text = stringResource(R.string.dna_top_artist_chart),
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
                        ntu.ntth.grandsoniq.core.ui.ArtistInitialAvatar(
                            name = artist.artistName,
                            avatarUrl = artist.avatarUrl,
                            size = 44.dp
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
            text = stringResource(R.string.dna_top_song_lead),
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
                fallbackIcon = GrandSoniqIcons.MusicNote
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
            val leadStats = formatStatsLine(lead.playCount, lead.listenedMinutes)
            val favTag = if (lead.isFavorite) stringResource(R.string.dna_favorite_tag) else ""
            Text(
                text = leadStats + favTag,
                color = theme.secondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }

        if (dna.topSongs.size > 1) {
            Text(
                text = stringResource(R.string.dna_top_songs_chart),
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
                            fallbackIcon = GrandSoniqIcons.MusicNote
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
                            imageVector = GrandSoniqIcons.Play,
                            contentDescription = stringResource(R.string.common_play),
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
            text = stringResource(R.string.dna_top_genres_title),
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
        val personaText = when (val p = dna.listenerPersonaType) {
            DnaListenerPersona.Insufficient -> stringResource(R.string.dna_persona_insufficient)
            DnaListenerPersona.NightOwl -> stringResource(R.string.dna_persona_night_owl)
            DnaListenerPersona.Explorer -> stringResource(R.string.dna_persona_explorer)
            is DnaListenerPersona.GenreFan -> stringResource(R.string.dna_persona_genre, p.genre)
            DnaListenerPersona.Emotional -> dna.listenerPersona.ifBlank {
                stringResource(R.string.dna_persona_emotional)
            }
        }
        if (personaText.isNotBlank()) {
            Surface(
                color = theme.primary.copy(alpha = 0.2f),
                shape = RoundedCornerShape(50)
            ) {
                Text(
                    text = personaText,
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
                            text = stringResource(R.string.dna_genre_stat, genre.percentage, genre.playCount),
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
        // Thẻ xem trước Spotify Wrapped: giữ nguyên vòng màu đồng tâm, hòa đen mờ chuyển mượt đều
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
                    .height(312.dp)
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
                // Phủ lớp đen mờ nhẹ đều toàn bộ vùng vòng màu để không bị loang lổ/chói lệch
                drawRect(color = Color.Black.copy(alpha = 0.18f))
                // Chuyển sắc mượt nhiều mốc về đúng nền cardBg (không có nếp gãy hay vệt đen không đều)
                drawRect(
                    brush = Brush.verticalGradient(
                        0.00f to cardBg.copy(alpha = 0.00f),
                        0.28f to cardBg.copy(alpha = 0.06f),
                        0.48f to cardBg.copy(alpha = 0.20f),
                        0.64f to cardBg.copy(alpha = 0.44f),
                        0.78f to cardBg.copy(alpha = 0.72f),
                        0.90f to cardBg.copy(alpha = 0.92f),
                        1.00f to cardBg,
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
                        fallbackIcon = GrandSoniqIcons.MusicNote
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
                            text = stringResource(R.string.dna_card_top_artists),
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
                            text = stringResource(R.string.dna_card_top_songs),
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
                            text = stringResource(R.string.dna_card_minutes),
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
                            text = stringResource(R.string.dna_card_top_genre),
                            color = softLabel,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = dna.topGenre?.genre?.ifBlank {
                                stringResource(R.string.dna_multi_genre)
                            } ?: stringResource(R.string.dna_multi_genre),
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
                            imageVector = GrandSoniqIcons.AudioWave,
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
                Text(
                    stringResource(R.string.dna_creating_image),
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            } else {
                Icon(GrandSoniqIcons.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    stringResource(R.string.dna_share_cta),
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            }
        }
    }
}
private const val CHORUS_PREVIEW_DURATION_MS = 18_000L
private val LRC_LINE_REGEX = Regex("""\[(\d{1,2}):(\d{2})(?:[.,](\d{1,3}))?]\s*(.+)""")

private fun resolveSongPreviewUrl(song: Song): String =
    song.audioUrls.high
        .ifBlank { song.audioUrls.normal }
        .ifBlank { song.audioUrls.lossless }
        .ifBlank { song.audioUrl }
        .trim()

/**
 * Ước lượng điểm bắt đầu điệp khúc: ưu tiên dòng lời LRC lặp lại sớm nhất sau giây 15;
 * nếu bài hát chưa có lời đồng bộ, lấy mốc ~30% thời lượng (đảm bảo còn đủ 18s để phát).
 */
private fun detectChorusStartMs(song: Song): Long {
    val lyrics = song.lyrics
    if (lyrics.isNotBlank()) {
        val seenTimestamps = mutableMapOf<String, Long>()
        var earliestRepeatedMs: Long? = null
        lyrics.lineSequence().forEach { rawLine ->
            val match = LRC_LINE_REGEX.find(rawLine.trim()) ?: return@forEach
            val min = match.groupValues[1].toLongOrNull() ?: return@forEach
            val sec = match.groupValues[2].toLongOrNull() ?: return@forEach
            val fracRaw = match.groupValues[3]
            val millis = when (fracRaw.length) {
                0 -> 0L
                1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
                2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
                else -> fracRaw.take(3).toLongOrNull() ?: 0L
            }
            val ts = min * 60_000L + sec * 1_000L + millis
            val normalizedText = match.groupValues[4]
                .trim()
                .lowercase()
                .replace(Regex("[^\\p{L}\\p{N}\\s]+"), "")
                .trim()
            if (normalizedText.length < 8) return@forEach
            val firstTs = seenTimestamps[normalizedText]
            if (firstTs == null) {
                seenTimestamps[normalizedText] = ts
            } else if (ts >= 15_000L && (earliestRepeatedMs == null || ts < earliestRepeatedMs!!)) {
                earliestRepeatedMs = ts
            }
        }
        earliestRepeatedMs?.let { return it }
    }
    val duration = song.duration.coerceAtLeast(0L)
    return when {
        duration >= 60_000L -> {
            val maxStart = (duration - CHORUS_PREVIEW_DURATION_MS - 3_000L).coerceAtLeast(0L)
            (duration * 0.30f).toLong().coerceIn(30_000L.coerceAtMost(maxStart), maxStart)
        }
        duration >= 25_000L -> (duration * 0.25f).toLong()
        else -> 0L
    }
}

@Composable
private fun ArtistChorusPreviewPill(
    song: Song,
    accent: Color,
    isSlideActive: Boolean,
    onOpenFullSong: () -> Unit
) {
    val previewUrl = remember(song.id, song.audioUrl, song.audioUrls) { resolveSongPreviewUrl(song) }
    val chorusStartMs = remember(song.id, song.lyrics, song.duration) { detectChorusStartMs(song) }
    val lifecycleOwner = LocalLifecycleOwner.current

    var userPaused by remember(song.id) { mutableStateOf(false) }
    var replayNonce by remember(song.id) { mutableIntStateOf(0) }
    var isPlaying by remember(song.id) { mutableStateOf(false) }
    var isPrepared by remember(song.id) { mutableStateOf(false) }
    var isEnded by remember(song.id) { mutableStateOf(false) }
    var isFailed by remember(song.id) { mutableStateOf(false) }
    var progress by remember(song.id) { mutableFloatStateOf(0f) }

    val activePlayerRef = remember { mutableStateOf<MediaPlayer?>(null) }

    DisposableEffect(previewUrl, isSlideActive, replayNonce) {
        if (!isSlideActive || previewUrl.isBlank()) {
            runCatching {
                activePlayerRef.value?.stop()
                activePlayerRef.value?.release()
            }
            activePlayerRef.value = null
            isPlaying = false
            isPrepared = false
            return@DisposableEffect onDispose {}
        }

        isFailed = false
        isEnded = false
        isPrepared = false
        progress = 0f

        val player = MediaPlayer().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build()
            )
            setOnPreparedListener { mp ->
                isPrepared = true
                val seekTarget = chorusStartMs
                    .coerceAtMost((mp.duration - 2_000).coerceAtLeast(0).toLong())
                if (seekTarget > 0L) {
                    runCatching { mp.seekTo(seekTarget.toInt()) }
                }
                if (!userPaused) {
                    mp.setVolume(0.05f, 0.05f)
                    runCatching { mp.start() }
                    isPlaying = true
                }
            }
            setOnCompletionListener {
                isPlaying = false
                isEnded = true
                progress = 1f
            }
            setOnErrorListener { _, _, _ ->
                isPlaying = false
                isFailed = true
                true
            }
        }
        activePlayerRef.value = player

        val started = runCatching {
            player.setDataSource(previewUrl)
            player.prepareAsync()
        }.isSuccess
        if (!started) {
            isFailed = true
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    runCatching {
                        if (player.isPlaying) {
                            player.pause()
                            isPlaying = false
                        }
                    }
                }
                Lifecycle.Event.ON_RESUME -> {
                    if (isSlideActive && isPrepared && !userPaused && !isEnded && !isFailed) {
                        runCatching {
                            player.start()
                            isPlaying = true
                        }
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            runCatching {
                player.stop()
                player.release()
            }
            if (activePlayerRef.value === player) activePlayerRef.value = null
            isPlaying = false
            isPrepared = false
        }
    }

    LaunchedEffect(isPlaying, isPrepared, chorusStartMs) {
        val mp = activePlayerRef.value ?: return@LaunchedEffect
        if (!isPlaying || !isPrepared) return@LaunchedEffect
        var elapsed = 0L
        while (isActive && isPlaying) {
            val currentPos = runCatching { mp.currentPosition.toLong() }.getOrDefault(chorusStartMs)
            elapsed = (currentPos - chorusStartMs).coerceAtLeast(0L)
            val frac = (elapsed.toFloat() / CHORUS_PREVIEW_DURATION_MS.toFloat()).coerceIn(0f, 1f)
            progress = frac

            // Fade-in 0.8s đầu và fade-out 1.2s cuối để đoạn điệp khúc nghe mượt
            val vol = when {
                elapsed < 800L -> (elapsed / 800f).coerceIn(0.05f, 1f)
                elapsed > CHORUS_PREVIEW_DURATION_MS - 1_200L ->
                    ((CHORUS_PREVIEW_DURATION_MS - elapsed) / 1_200f).coerceIn(0f, 1f)
                else -> 1f
            }
            runCatching { mp.setVolume(vol, vol) }

            if (elapsed >= CHORUS_PREVIEW_DURATION_MS) {
                runCatching { mp.pause() }
                isPlaying = false
                isEnded = true
                progress = 1f
                break
            }
            delay(100L)
        }
    }

    if (isFailed) return

    val eqTransition = rememberInfiniteTransition(label = "chorus_eq")
    val eqBeat by eqTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 480, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "eq_beat"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color.Black.copy(alpha = 0.34f))
            .border(1.dp, accent.copy(alpha = 0.32f), RoundedCornerShape(16.dp))
            .clickable { onOpenFullSong() }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            GrandSoniqArtwork(
                url = song.coverUrl,
                modifier = Modifier.size(40.dp),
                shape = RoundedCornerShape(8.dp),
                fallbackIcon = GrandSoniqIcons.MusicNote
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.dna_chorus_preview_label),
                    color = accent,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = song.title,
                    color = GrandSoniqTextPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (isPlaying) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.Bottom,
                    modifier = Modifier.height(14.dp)
                ) {
                    val heights = listOf(eqBeat, (1.25f - eqBeat).coerceIn(0.25f, 1f), (eqBeat * 0.85f).coerceIn(0.3f, 1f))
                    heights.forEach { frac ->
                        Box(
                            modifier = Modifier
                                .width(2.5.dp)
                                .fillMaxHeight(frac)
                                .clip(RoundedCornerShape(2.dp))
                                .background(accent)
                        )
                    }
                }
            }
            IconButton(
                onClick = {
                    if (isEnded) {
                        userPaused = false
                        isEnded = false
                        replayNonce += 1
                    } else if (isPlaying) {
                        userPaused = true
                        runCatching { activePlayerRef.value?.pause() }
                        isPlaying = false
                    } else {
                        userPaused = false
                        if (isPrepared) {
                            runCatching {
                                activePlayerRef.value?.start()
                                isPlaying = true
                            }
                        } else {
                            replayNonce += 1
                        }
                    }
                },
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.2f))
            ) {
                Icon(
                    imageVector = when {
                        isEnded -> GrandSoniqIcons.Refresh
                        isPlaying -> GrandSoniqIcons.Pause
                        else -> GrandSoniqIcons.Play
                    },
                    contentDescription = stringResource(
                        when {
                            isEnded -> R.string.dna_chorus_preview_replay
                            isPlaying -> R.string.dna_chorus_preview_pause
                            else -> R.string.dna_chorus_preview_play
                        }
                    ),
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .clip(RoundedCornerShape(50))
                .background(Color.White.copy(alpha = 0.16f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress.coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .background(accent)
            )
        }
    }
}

@Composable
private fun formatCount(value: Long): String {
    val locale = LocalConfiguration.current.locales[0] ?: Locale.ROOT
    return NumberFormat.getNumberInstance(locale).format(value)
}

@Composable
private fun formatStatsLine(plays: Int, minutes: Long): String {
    val parts = buildList {
        if (plays > 0) add(stringResource(R.string.dna_stats_plays_only, plays))
        if (minutes > 0L) add(stringResource(R.string.album_minutes_count, minutes))
    }
    return if (parts.isEmpty()) {
        stringResource(R.string.dna_stats_added_fav)
    } else {
        parts.joinToString(" · ")
    }
}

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
    peakHourBucketType = DnaPeakHourBucket.EVENING,
    listenerPersona = "Tín đồ V-Pop",
    listenerPersonaType = DnaListenerPersona.GenreFan("V-Pop"),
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
