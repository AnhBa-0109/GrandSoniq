package ntu.ntth.grandsoniq.feature.settings.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.common.DateTimeUtils
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.ui.GrandSoniqArtwork
import ntu.ntth.grandsoniq.core.ui.GrandSoniqSnackbarHost
import ntu.ntth.grandsoniq.core.ui.icons.GrandSoniqIcons
import ntu.ntth.grandsoniq.core.ui.showFeedback
import ntu.ntth.grandsoniq.feature.settings.viewmodel.WidgetManagerUiEvent
import ntu.ntth.grandsoniq.feature.settings.viewmodel.WidgetManagerUiState
import ntu.ntth.grandsoniq.feature.settings.viewmodel.WidgetManagerViewModel
import ntu.ntth.grandsoniq.integration.widget.GrandSoniqWidgetType
import ntu.ntth.grandsoniq.integration.widget.WidgetAccentColor
import ntu.ntth.grandsoniq.integration.widget.WidgetBackgroundPermissionHelper
import ntu.ntth.grandsoniq.integration.widget.WidgetBlurMode
import ntu.ntth.grandsoniq.integration.widget.WidgetCornerStyle
import ntu.ntth.grandsoniq.integration.widget.WidgetCustomizationConfig
import ntu.ntth.grandsoniq.integration.widget.WidgetLayoutStyle
import ntu.ntth.grandsoniq.integration.widget.WidgetPlaybackState
import ntu.ntth.grandsoniq.integration.widget.WidgetPreviewPalette
import ntu.ntth.grandsoniq.integration.widget.WidgetThemeMode
import ntu.ntth.grandsoniq.integration.widget.isPinWidgetSupported
import ntu.ntth.grandsoniq.integration.widget.requestPinWidget
import ntu.ntth.grandsoniq.integration.widget.toPreviewPalette
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqBackground
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqDivider
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqElevated
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqOnAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqPanel
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextMuted
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextPrimary
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTheme
import kotlin.math.roundToInt

@Composable
fun WidgetManagerRoute(
    onBack: () -> Unit,
    viewModel: WidgetManagerViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val pinRequestedMsg = stringResource(R.string.widget_manager_pin_requested)
    val pinUnsupportedMsg = stringResource(R.string.widget_manager_pin_unsupported)
    val bgSettingsFailedMsg = stringResource(R.string.widget_bg_permission_settings_failed)

    var isBackgroundReady by remember {
        mutableStateOf(WidgetBackgroundPermissionHelper.isBackgroundWidgetPlaybackReady(context))
    }
    var pendingActionAfterBgPrompt by remember { mutableStateOf<(() -> Unit)?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        if (!WidgetBackgroundPermissionHelper.isIgnoringBatteryOptimizations(context)) {
            val opened = WidgetBackgroundPermissionHelper.launchIgnoreBatteryOptimizationRequest(context)
            if (!opened) {
                coroutineScope.launch { snackbarHostState.showFeedback(bgSettingsFailedMsg) }
            }
        }
        isBackgroundReady = WidgetBackgroundPermissionHelper.isBackgroundWidgetPlaybackReady(context)
    }

    val requestBackgroundPlaybackPermission: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !WidgetBackgroundPermissionHelper.hasPostNotificationsPermission(context)
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else if (!WidgetBackgroundPermissionHelper.isIgnoringBatteryOptimizations(context)) {
            val opened = WidgetBackgroundPermissionHelper.launchIgnoreBatteryOptimizationRequest(context)
            if (!opened) {
                coroutineScope.launch { snackbarHostState.showFeedback(bgSettingsFailedMsg) }
            }
        }
        isBackgroundReady = WidgetBackgroundPermissionHelper.isBackgroundWidgetPlaybackReady(context)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPlacedCounts()
                isBackgroundReady = WidgetBackgroundPermissionHelper.isBackgroundWidgetPlaybackReady(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is WidgetManagerUiEvent.ShowMessage -> snackbarHostState.showFeedback(event.message)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(GrandSoniqBackground)
    ) {
        WidgetManagerScreen(
            state = state,
            onBack = onBack,
            onSelectWidget = viewModel::selectWidget,
            onToggleWidgetEnabled = viewModel::toggleWidgetEnabled,
            onSelectWidgetStyle = viewModel::selectWidgetStyle,
            onSelectThemeMode = viewModel::selectThemeMode,
            onSelectAccentColor = viewModel::selectAccentColor,
            onSelectCornerStyle = viewModel::selectCornerStyle,
            onSelectBlurMode = viewModel::selectBlurMode,
            onSurfaceAlphaChange = viewModel::setSurfaceAlphaPercent,
            onUpdateContentOption = viewModel::updateContentOption,
            onToggleHideFriendsLockScreen = viewModel::setHideFriendsOnLockScreen,
            onPinWidget = { type ->
                val doPin = {
                    viewModel.prepareForPin()
                    val chosenStyle = state.draftConfig.styleFor(type)
                    val msg = if (context.isPinWidgetSupported() && context.requestPinWidget(type, chosenStyle)) {
                        pinRequestedMsg
                    } else {
                        pinUnsupportedMsg
                    }
                    coroutineScope.launch { snackbarHostState.showFeedback(msg) }
                    Unit
                }
                if (!WidgetBackgroundPermissionHelper.isBackgroundWidgetPlaybackReady(context)) {
                    pendingActionAfterBgPrompt = doPin
                } else {
                    doPin()
                }
            },
            onSave = {
                if (!WidgetBackgroundPermissionHelper.isBackgroundWidgetPlaybackReady(context)) {
                    pendingActionAfterBgPrompt = { viewModel.saveAndSync() }
                } else {
                    viewModel.saveAndSync()
                }
            },
            onReset = viewModel::resetDefaults,
            isBackgroundPlaybackAllowed = isBackgroundReady,
            onRequestBackgroundPlayback = requestBackgroundPlaybackPermission
        )

        pendingActionAfterBgPrompt?.let { pending ->
            AlertDialog(
                onDismissRequest = { pendingActionAfterBgPrompt = null },
                containerColor = GrandSoniqPanel,
                title = {
                    Text(
                        text = stringResource(R.string.widget_bg_permission_dialog_title),
                        color = GrandSoniqTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Text(
                        text = stringResource(R.string.widget_bg_permission_dialog_body),
                        color = GrandSoniqTextMuted,
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            pendingActionAfterBgPrompt = null
                            requestBackgroundPlaybackPermission()
                            pending()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GrandSoniqAccent,
                            contentColor = GrandSoniqOnAccent
                        )
                    ) {
                        Text(
                            text = stringResource(R.string.widget_bg_permission_dialog_allow),
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            pendingActionAfterBgPrompt = null
                            pending()
                        }
                    ) {
                        Text(
                            text = stringResource(R.string.widget_bg_permission_dialog_later),
                            color = GrandSoniqTextMuted
                        )
                    }
                }
            )
        }

        GrandSoniqSnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 84.dp)
        )
    }
}

@Composable
fun WidgetManagerScreen(
    state: WidgetManagerUiState,
    onBack: () -> Unit,
    onSelectWidget: (GrandSoniqWidgetType) -> Unit,
    onToggleWidgetEnabled: (GrandSoniqWidgetType, Boolean) -> Unit,
    onSelectWidgetStyle: (GrandSoniqWidgetType, WidgetLayoutStyle) -> Unit,
    onSelectThemeMode: (WidgetThemeMode) -> Unit,
    onSelectAccentColor: (WidgetAccentColor) -> Unit,
    onSelectCornerStyle: (WidgetCornerStyle) -> Unit,
    onSelectBlurMode: (WidgetBlurMode) -> Unit,
    onSurfaceAlphaChange: (Int) -> Unit,
    onUpdateContentOption: ((WidgetCustomizationConfig) -> WidgetCustomizationConfig) -> Unit,
    onToggleHideFriendsLockScreen: (Boolean) -> Unit,
    onPinWidget: (GrandSoniqWidgetType) -> Unit,
    onSave: () -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier,
    isBackgroundPlaybackAllowed: Boolean = true,
    onRequestBackgroundPlayback: () -> Unit = {}
) {
    val selectedType = state.selectedWidget
    val config = state.draftConfig
    val isSelectedEnabled = config.isWidgetEnabled(selectedType)
    val placedCount = state.placedCounts[selectedType] ?: 0
    val palette = config.toPreviewPalette(isSystemInDarkTheme())

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(GrandSoniqBackground)
    ) {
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
                    text = stringResource(R.string.widget_manager_title),
                    color = GrandSoniqTextPrimary,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stringResource(R.string.widget_manager_subtitle),
                    color = GrandSoniqTextMuted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            TextButton(onClick = onReset) {
                Text(
                    text = stringResource(R.string.widget_manager_reset),
                    color = GrandSoniqTextMuted,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(GrandSoniqWidgetType.entries) { type ->
                val selected = type == selectedType
                val enabled = config.isWidgetEnabled(type)
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (selected) GrandSoniqAccent else GrandSoniqPanel)
                        .border(
                            1.dp,
                            if (selected) GrandSoniqAccent else GrandSoniqDivider,
                            RoundedCornerShape(50)
                        )
                        .clickable { onSelectWidget(type) }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Text(
                        text = stringResource(type.titleRes),
                        color = if (selected) GrandSoniqOnAccent else GrandSoniqTextPrimary,
                        fontSize = 13.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    )
                    if (!enabled) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(
                                    if (selected) GrandSoniqOnAccent.copy(alpha = 0.55f)
                                    else GrandSoniqTextMuted.copy(alpha = 0.65f)
                                )
                        )
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                WidgetLivePreviewStage(
                    type = selectedType,
                    config = config,
                    liveState = state.liveWidgetState,
                    palette = palette,
                    placedCount = placedCount,
                    onSelectStyle = { style -> onSelectWidgetStyle(selectedType, style) },
                    onPinClick = { onPinWidget(selectedType) }
                )
            }

            item {
                WidgetBackgroundPermissionCard(
                    isAllowed = isBackgroundPlaybackAllowed,
                    onRequestPermission = onRequestBackgroundPlayback
                )
            }

            item {
                WidgetSectionCard(title = stringResource(R.string.widget_manager_content_section)) {
                    WidgetSwitchRow(
                        icon = widgetTypeIcon(selectedType),
                        title = stringResource(R.string.widget_manager_enabled_title),
                        subtitle = stringResource(R.string.widget_manager_enabled_subtitle),
                        checked = isSelectedEnabled,
                        onCheckedChange = { onToggleWidgetEnabled(selectedType, it) }
                    )
                    when (selectedType) {
                        GrandSoniqWidgetType.NOW_PLAYING -> {
                            WidgetSectionDivider()
                            WidgetSwitchRow(
                                icon = GrandSoniqIcons.Album,
                                title = stringResource(R.string.widget_opt_artwork_title),
                                subtitle = stringResource(R.string.widget_opt_artwork_subtitle),
                                checked = config.showArtwork,
                                onCheckedChange = { checked ->
                                    onUpdateContentOption { it.copy(showArtwork = checked) }
                                }
                            )
                            WidgetSectionDivider()
                            WidgetSwitchRow(
                                icon = GrandSoniqIcons.Equalizer,
                                title = stringResource(R.string.widget_opt_status_title),
                                subtitle = stringResource(R.string.widget_opt_status_subtitle),
                                checked = config.showStatusLabel,
                                onCheckedChange = { checked ->
                                    onUpdateContentOption { it.copy(showStatusLabel = checked) }
                                }
                            )
                            WidgetSectionDivider()
                            WidgetSwitchRow(
                                icon = GrandSoniqIcons.FavoriteFilled,
                                title = stringResource(R.string.widget_opt_favorite_title),
                                subtitle = stringResource(R.string.widget_opt_favorite_subtitle),
                                checked = config.showFavoriteButton,
                                onCheckedChange = { checked ->
                                    onUpdateContentOption { it.copy(showFavoriteButton = checked) }
                                }
                            )
                            WidgetSectionDivider()
                            WidgetSwitchRow(
                                icon = GrandSoniqIcons.QueueMusic,
                                title = stringResource(R.string.widget_opt_upcoming_title),
                                subtitle = stringResource(R.string.widget_opt_upcoming_subtitle),
                                checked = config.showUpcomingQueue,
                                onCheckedChange = { checked ->
                                    onUpdateContentOption { it.copy(showUpcomingQueue = checked) }
                                }
                            )
                        }

                        GrandSoniqWidgetType.LYRICS -> {
                            WidgetSectionDivider()
                            WidgetSwitchRow(
                                icon = GrandSoniqIcons.MusicNote,
                                title = stringResource(R.string.widget_opt_lyrics_header_title),
                                subtitle = stringResource(R.string.widget_opt_lyrics_header_subtitle),
                                checked = config.showLyricsSongHeader,
                                onCheckedChange = { checked ->
                                    onUpdateContentOption { it.copy(showLyricsSongHeader = checked) }
                                }
                            )
                            WidgetSectionDivider()
                            WidgetSwitchRow(
                                icon = GrandSoniqIcons.Lyrics,
                                title = stringResource(R.string.widget_opt_lyrics_next_title),
                                subtitle = stringResource(R.string.widget_opt_lyrics_next_subtitle),
                                checked = config.showNextLyricLine,
                                onCheckedChange = { checked ->
                                    onUpdateContentOption { it.copy(showNextLyricLine = checked) }
                                }
                            )
                        }

                        GrandSoniqWidgetType.QUICK_ACCESS -> {
                            WidgetSectionDivider()
                            WidgetSwitchRow(
                                icon = GrandSoniqIcons.LibraryMusic,
                                title = stringResource(R.string.widget_opt_quick_counts_title),
                                subtitle = stringResource(R.string.widget_opt_quick_counts_subtitle),
                                checked = config.showQuickAccessSongCounts,
                                onCheckedChange = { checked ->
                                    onUpdateContentOption { it.copy(showQuickAccessSongCounts = checked) }
                                }
                            )
                        }

                        GrandSoniqWidgetType.MUSIC_DNA -> {
                            WidgetSectionDivider()
                            WidgetSwitchRow(
                                icon = GrandSoniqIcons.Share,
                                title = stringResource(R.string.widget_opt_dna_share_title),
                                subtitle = stringResource(R.string.widget_opt_dna_share_subtitle),
                                checked = config.showDnaShareButton,
                                onCheckedChange = { checked ->
                                    onUpdateContentOption { it.copy(showDnaShareButton = checked) }
                                }
                            )
                        }

                        GrandSoniqWidgetType.RECOGNIZE -> {
                            WidgetSectionDivider()
                            WidgetSwitchRow(
                                icon = GrandSoniqIcons.MicFilled,
                                title = stringResource(R.string.widget_opt_recognize_last_title),
                                subtitle = stringResource(R.string.widget_opt_recognize_last_subtitle),
                                checked = config.showLastRecognizedSong,
                                onCheckedChange = { checked ->
                                    onUpdateContentOption { it.copy(showLastRecognizedSong = checked) }
                                }
                            )
                        }

                        GrandSoniqWidgetType.FRIENDS_LISTENING -> {
                            WidgetSectionDivider()
                            WidgetSwitchRow(
                                icon = GrandSoniqIcons.Lock,
                                title = stringResource(R.string.widget_opt_friends_lock_title),
                                subtitle = stringResource(R.string.widget_opt_friends_lock_subtitle),
                                checked = state.draftHideFriendsOnLockScreen,
                                onCheckedChange = onToggleHideFriendsLockScreen
                            )
                        }
                    }
                }
            }

            item {
                WidgetSectionCard(title = stringResource(R.string.widget_manager_appearance_section)) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = stringResource(R.string.widget_theme_label),
                                color = GrandSoniqTextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                WidgetThemeMode.entries.forEach { mode ->
                                    val selected = config.themeMode == mode
                                    WidgetChoicePill(
                                        label = stringResource(themeModeLabelRes(mode)),
                                        selected = selected,
                                        onClick = { onSelectThemeMode(mode) }
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = GrandSoniqDivider)

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = stringResource(R.string.widget_accent_label),
                                color = GrandSoniqTextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                WidgetAccentColor.entries.forEach { accent ->
                                    val selected = config.accentColor == accent
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(accent.fillColor)
                                            .border(
                                                width = if (selected) 2.5.dp else 1.dp,
                                                color = if (selected) GrandSoniqTextPrimary else GrandSoniqDivider,
                                                shape = CircleShape
                                            )
                                            .clickable { onSelectAccentColor(accent) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (selected) {
                                            Icon(
                                                imageVector = GrandSoniqIcons.Check,
                                                contentDescription = null,
                                                tint = accent.onAccentColor,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = GrandSoniqDivider)

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = stringResource(R.string.widget_corner_label),
                                color = GrandSoniqTextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                WidgetCornerStyle.entries.forEach { corner ->
                                    WidgetChoicePill(
                                        label = stringResource(cornerStyleLabelRes(corner)),
                                        selected = config.cornerStyle == corner,
                                        onClick = { onSelectCornerStyle(corner) }
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = GrandSoniqDivider)

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = stringResource(R.string.widget_blur_label),
                                color = GrandSoniqTextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                WidgetBlurMode.entries.forEach { mode ->
                                    WidgetChoicePill(
                                        label = stringResource(blurModeLabelRes(mode)),
                                        selected = config.blurMode == mode,
                                        onClick = { onSelectBlurMode(mode) }
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = GrandSoniqDivider)

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.widget_opacity_label),
                                    color = GrandSoniqTextPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = stringResource(
                                        R.string.widget_opacity_value,
                                        config.normalizedAlphaPercent
                                    ),
                                    color = GrandSoniqAccent,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Slider(
                                value = config.normalizedAlphaPercent.toFloat(),
                                onValueChange = { onSurfaceAlphaChange(it.roundToInt()) },
                                valueRange = WidgetCustomizationConfig.MIN_ALPHA_PERCENT.toFloat()..
                                    WidgetCustomizationConfig.MAX_ALPHA_PERCENT.toFloat(),
                                colors = SliderDefaults.colors(
                                    thumbColor = GrandSoniqAccent,
                                    activeTrackColor = GrandSoniqAccent,
                                    inactiveTrackColor = GrandSoniqElevated
                                )
                            )
                            Text(
                                text = stringResource(R.string.widget_opacity_hint),
                                color = GrandSoniqTextMuted,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        }

        Surface(
            color = GrandSoniqPanel,
            tonalElevation = 4.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(width = 1.dp, color = GrandSoniqDivider)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (state.hasUnsavedChanges) {
                    Text(
                        text = stringResource(R.string.widget_manager_unsaved_hint),
                        color = GrandSoniqAccent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
                Button(
                    onClick = onSave,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (state.hasUnsavedChanges) GrandSoniqAccent else GrandSoniqElevated,
                        contentColor = if (state.hasUnsavedChanges) GrandSoniqOnAccent else GrandSoniqTextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.widget_manager_save),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun WidgetBackgroundPermissionCard(
    isAllowed: Boolean,
    onRequestPermission: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(GrandSoniqPanel)
            .border(
                1.dp,
                if (isAllowed) GrandSoniqAccent.copy(alpha = 0.45f) else GrandSoniqDivider,
                RoundedCornerShape(16.dp)
            )
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = if (isAllowed) GrandSoniqIcons.CheckCircle else GrandSoniqIcons.Notifications,
            contentDescription = null,
            tint = GrandSoniqAccent,
            modifier = Modifier.size(24.dp)
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = stringResource(R.string.widget_bg_permission_title),
                color = GrandSoniqTextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = stringResource(
                    if (isAllowed) R.string.widget_bg_permission_ready
                    else R.string.widget_bg_permission_desc
                ),
                color = if (isAllowed) GrandSoniqAccent else GrandSoniqTextMuted,
                fontSize = 12.sp,
                lineHeight = 17.sp
            )
        }
        if (!isAllowed) {
            Button(
                onClick = onRequestPermission,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = GrandSoniqAccent,
                    contentColor = GrandSoniqOnAccent
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = stringResource(R.string.widget_bg_permission_grant_btn),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WidgetLivePreviewStage(
    type: GrandSoniqWidgetType,
    config: WidgetCustomizationConfig,
    liveState: WidgetPlaybackState,
    palette: WidgetPreviewPalette,
    placedCount: Int,
    onSelectStyle: (WidgetLayoutStyle) -> Unit,
    onPinClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(GrandSoniqPanel)
            .border(1.dp, GrandSoniqDivider, RoundedCornerShape(20.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.widget_manager_preview_label),
                color = GrandSoniqAccent,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp
            )
            Text(
                text = if (placedCount > 0) {
                    stringResource(R.string.widget_manager_active_count, placedCount)
                } else {
                    stringResource(R.string.widget_manager_not_placed)
                },
                color = if (placedCount > 0) GrandSoniqAccent else GrandSoniqTextMuted,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
        }

        val wallpaperBlurDp = when (config.blurMode) {
            WidgetBlurMode.NONE -> 0.dp
            WidgetBlurMode.SOFT -> 10.dp
            WidgetBlurMode.STRONG -> 22.dp
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            Color(0xFF1F3A2E),
                            Color(0xFF141B29),
                            Color(0xFF282038)
                        )
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .then(if (wallpaperBlurDp > 0.dp) Modifier.blur(wallpaperBlurDp) else Modifier)
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 16.dp, top = 8.dp)
                        .size(96.dp)
                        .clip(CircleShape)
                        .background(palette.accentFill.copy(alpha = 0.28f))
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 20.dp, bottom = 6.dp)
                        .size(110.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF38BDF8).copy(alpha = 0.22f))
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                WidgetCardPreview(
                    type = type,
                    config = config,
                    liveState = liveState,
                    palette = palette
                )
            }
        }

        Text(
            text = stringResource(type.descriptionRes),
            color = GrandSoniqTextMuted,
            fontSize = 12.sp
        )

        if (type.supportedStyles.size > 1) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.widget_manager_style_section),
                    color = GrandSoniqTextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val activeStyle = config.styleFor(type)
                    type.supportedStyles.forEach { style ->
                        WidgetChoicePill(
                            label = stringResource(styleLabelRes(type, style)),
                            selected = activeStyle == style,
                            onClick = { onSelectStyle(style) }
                        )
                    }
                }
            }
        }

        OutlinedButton(
            onClick = onPinClick,
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = GrandSoniqAccent),
            border = androidx.compose.foundation.BorderStroke(1.dp, GrandSoniqAccent.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector = GrandSoniqIcons.Add,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.widget_manager_pin_button),
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun WidgetCardPreview(
    type: GrandSoniqWidgetType,
    config: WidgetCustomizationConfig,
    liveState: WidgetPlaybackState,
    palette: WidgetPreviewPalette
) {
    if (!config.isWidgetEnabled(type)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(palette.cornerRadius))
                .background(palette.surface)
                .border(1.dp, palette.surfaceStroke, RoundedCornerShape(palette.cornerRadius))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = stringResource(type.titleRes),
                color = palette.textMuted,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = stringResource(R.string.widget_disabled_card_message),
                color = palette.textPrimary,
                fontSize = 13.sp
            )
            Text(
                text = stringResource(R.string.widget_disabled_card_action),
                color = palette.accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }
        return
    }

    val sampleTitle = liveState.song?.title?.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.widget_sample_song_title)
    val sampleArtist = liveState.song?.artistName?.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.widget_sample_song_artist)
    val style = config.styleFor(type)

    when (type) {
        GrandSoniqWidgetType.NOW_PLAYING -> NowPlayingWidgetPreview(
            config = config,
            liveState = liveState,
            palette = palette,
            style = style,
            title = sampleTitle,
            artist = sampleArtist
        )

        GrandSoniqWidgetType.QUICK_ACCESS -> QuickAccessWidgetPreview(
            config = config,
            liveState = liveState,
            palette = palette,
            expanded = style == WidgetLayoutStyle.LARGE
        )

        GrandSoniqWidgetType.LYRICS -> LyricsWidgetPreview(
            config = config,
            liveState = liveState,
            palette = palette,
            title = sampleTitle,
            artist = sampleArtist
        )

        GrandSoniqWidgetType.RECOGNIZE -> RecognizeWidgetPreview(
            config = config,
            palette = palette,
            compact = style == WidgetLayoutStyle.COMPACT,
            sampleTitle = sampleTitle,
            sampleArtist = sampleArtist
        )

        GrandSoniqWidgetType.MUSIC_DNA -> MusicDnaWidgetPreview(
            config = config,
            liveState = liveState,
            palette = palette,
            compact = style == WidgetLayoutStyle.COMPACT
        )

        GrandSoniqWidgetType.FRIENDS_LISTENING -> FriendsWidgetPreview(
            palette = palette
        )
    }
}

@Composable
private fun NowPlayingWidgetPreview(
    config: WidgetCustomizationConfig,
    liveState: WidgetPlaybackState,
    palette: WidgetPreviewPalette,
    style: WidgetLayoutStyle,
    title: String,
    artist: String
) {
    val shape = RoundedCornerShape(palette.cornerRadius)
    val isCompact = style == WidgetLayoutStyle.COMPACT
    val isLarge = style == WidgetLayoutStyle.LARGE
    val isPlaying = liveState.song != null && liveState.isPlaying
    val isFav = if (liveState.song != null) liveState.isFavorite else true
    val coverUrl = liveState.song?.coverUrl.orEmpty()

    if (isCompact) {
        Column(
            modifier = Modifier
                .widthIn(max = 190.dp)
                .fillMaxWidth()
                .clip(shape)
                .background(palette.surface)
                .border(1.dp, palette.surfaceStroke, shape)
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (config.showArtwork) {
                    GrandSoniqArtwork(
                        url = coverUrl,
                        modifier = Modifier.size(40.dp),
                        shape = RoundedCornerShape(10.dp),
                        fallbackIcon = GrandSoniqIcons.MusicNote
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        color = palette.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = artist,
                        color = palette.textMuted,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (config.showFavoriteButton) {
                    PreviewCircleIcon(
                        icon = if (isFav) GrandSoniqIcons.FavoriteFilled else GrandSoniqIcons.FavoriteOutline,
                        bgColor = palette.control,
                        tint = if (isFav) palette.accent else palette.textPrimary,
                        sizeDp = 28
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PreviewCircleIcon(GrandSoniqIcons.SkipPrevious, palette.control, palette.textPrimary, 32)
                PreviewCircleIcon(
                    if (isPlaying) GrandSoniqIcons.Pause else GrandSoniqIcons.Play,
                    palette.accentFill,
                    palette.onAccent,
                    36
                )
                PreviewCircleIcon(GrandSoniqIcons.SkipNext, palette.control, palette.textPrimary, 32)
            }
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.surface)
            .border(1.dp, palette.surfaceStroke, shape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (config.showArtwork) {
                GrandSoniqArtwork(
                    url = coverUrl,
                    modifier = Modifier.size(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    fallbackIcon = GrandSoniqIcons.MusicNote
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                if (config.showStatusLabel) {
                    Text(
                        text = stringResource(
                            if (isPlaying) R.string.widget_status_playing else R.string.widget_status_paused
                        ),
                        color = palette.accent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = title,
                    color = palette.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = artist,
                    color = palette.textMuted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (config.showFavoriteButton) {
                PreviewCircleIcon(
                    icon = if (isFav) GrandSoniqIcons.FavoriteFilled else GrandSoniqIcons.FavoriteOutline,
                    bgColor = palette.control,
                    tint = if (isFav) palette.accent else palette.textPrimary,
                    sizeDp = 32
                )
            }
            if (!isLarge) {
                PreviewCircleIcon(GrandSoniqIcons.SkipPrevious, palette.control, palette.textPrimary, 32)
                PreviewCircleIcon(
                    if (isPlaying) GrandSoniqIcons.Pause else GrandSoniqIcons.Play,
                    palette.accentFill,
                    palette.onAccent,
                    38
                )
                PreviewCircleIcon(GrandSoniqIcons.SkipNext, palette.control, palette.textPrimary, 32)
            }
        }

        if (isLarge) {
            val progress = if (liveState.song != null) liveState.progress.coerceIn(0.05f, 1f) else 0.42f
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(palette.divider)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(palette.accent)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = DateTimeUtils.formatTrackDuration(
                        if (liveState.song != null) liveState.currentPositionMs else 94_000L
                    ),
                    color = palette.textMuted,
                    fontSize = 10.sp
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PreviewCircleIcon(GrandSoniqIcons.SkipPrevious, palette.control, palette.textPrimary, 32)
                    PreviewCircleIcon(
                        if (isPlaying) GrandSoniqIcons.Pause else GrandSoniqIcons.Play,
                        palette.accentFill,
                        palette.onAccent,
                        38
                    )
                    PreviewCircleIcon(GrandSoniqIcons.SkipNext, palette.control, palette.textPrimary, 32)
                }
                Text(
                    text = DateTimeUtils.formatTrackDuration(
                        if (liveState.song != null && liveState.durationMs > 0L) liveState.durationMs else 225_000L
                    ),
                    color = palette.textMuted,
                    fontSize = 10.sp
                )
            }
            if (config.showUpcomingQueue) {
                Text(
                    text = stringResource(R.string.widget_up_next),
                    color = palette.accent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                val previewQueue = liveState.queue
                    .drop((liveState.currentIndex + 1).coerceAtLeast(0))
                    .take(2)
                    .ifEmpty {
                        listOf(
                            Song(id = "p1", title = "Phố vắng", artistName = "An Nhiên"),
                            Song(id = "p2", title = "Đêm bình yên", artistName = "An Nhiên")
                        )
                    }
                previewQueue.forEachIndexed { idx, upcoming ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.tile)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${idx + 1}.",
                            color = palette.accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = upcoming.title,
                            color = palette.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = upcoming.artistName,
                            color = palette.textMuted,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickAccessWidgetPreview(
    config: WidgetCustomizationConfig,
    liveState: WidgetPlaybackState,
    palette: WidgetPreviewPalette,
    expanded: Boolean
) {
    val shape = RoundedCornerShape(palette.cornerRadius)
    val baseTiles = listOf(
        stringResource(R.string.widget_quick_favorites) to liveState.favoriteSongs.size.coerceAtLeast(12),
        stringResource(R.string.widget_quick_recents) to liveState.recentSongs.size.coerceAtLeast(18),
        stringResource(R.string.widget_quick_daily_mix) to liveState.dailyMixSongs.size.coerceAtLeast(15),
        (liveState.pinnedPlaylist?.name ?: stringResource(R.string.widget_quick_pinned_playlist)) to
            (liveState.pinnedPlaylist?.songCount ?: 9)
    )
    val tiles = if (expanded) {
        baseTiles + listOf("Chill Night" to 14, "Focus Flow" to 11)
    } else {
        baseTiles
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.surface)
            .border(1.dp, palette.surfaceStroke, shape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = stringResource(R.string.widget_quick_title),
            color = palette.accent,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
        tiles.chunked(2).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                row.forEach { (title, count) ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.tile)
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = title,
                            color = palette.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (config.showQuickAccessSongCounts) {
                            Text(
                                text = stringResource(R.string.widget_song_count_format, count),
                                color = palette.accent,
                                fontSize = 10.sp,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LyricsWidgetPreview(
    config: WidgetCustomizationConfig,
    liveState: WidgetPlaybackState,
    palette: WidgetPreviewPalette,
    title: String,
    artist: String
) {
    val shape = RoundedCornerShape(palette.cornerRadius)
    val curLyric = liveState.currentLyricLine.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.widget_sample_lyric_current)
    val nextLyric = liveState.nextLyricLine.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.widget_sample_lyric_next)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.surface)
            .border(1.dp, palette.surfaceStroke, shape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.widget_lyrics_badge),
                color = palette.accent,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
            if (config.showLyricsSongHeader) {
                Text(
                    text = "$title · $artist",
                    color = palette.textMuted,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Text(
            text = curLyric,
            color = palette.textPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 2
        )
        if (config.showNextLyricLine) {
            Text(
                text = nextLyric,
                color = palette.textMuted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun RecognizeWidgetPreview(
    config: WidgetCustomizationConfig,
    palette: WidgetPreviewPalette,
    compact: Boolean,
    sampleTitle: String,
    sampleArtist: String
) {
    val shape = RoundedCornerShape(palette.cornerRadius)
    if (compact) {
        Column(
            modifier = Modifier
                .widthIn(min = 92.dp, max = 110.dp)
                .clip(shape)
                .background(palette.surface)
                .border(1.dp, palette.surfaceStroke, shape)
                .padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            PreviewCircleIcon(GrandSoniqIcons.MicFilled, palette.accentFill, palette.onAccent, 36)
            Text(
                text = if (config.showLastRecognizedSong) sampleTitle
                else stringResource(R.string.widget_recognize_idle_title),
                color = palette.textMuted,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(palette.surface)
                .border(1.dp, palette.surfaceStroke, shape)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PreviewCircleIcon(GrandSoniqIcons.MicFilled, palette.accentFill, palette.onAccent, 40)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.widget_recognize_title),
                    color = palette.textPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (config.showLastRecognizedSong) "$sampleTitle · $sampleArtist"
                    else stringResource(R.string.widget_recognize_idle_subtitle),
                    color = palette.accent,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun MusicDnaWidgetPreview(
    config: WidgetCustomizationConfig,
    liveState: WidgetPlaybackState,
    palette: WidgetPreviewPalette,
    compact: Boolean
) {
    val shape = RoundedCornerShape(palette.cornerRadius)
    val topArtist = liveState.dnaTopArtist.ifBlank { stringResource(R.string.widget_sample_song_artist) }
    val minutes = stringResource(
        R.string.widget_dna_minutes_value,
        liveState.dnaMinutes.takeIf { it > 0L }?.toInt() ?: 145
    )
    val topGenre = liveState.dnaTopGenre.ifBlank { "Indie Pop" }

    Column(
        modifier = Modifier
            .then(if (compact) Modifier.widthIn(max = 190.dp) else Modifier)
            .fillMaxWidth()
            .clip(shape)
            .background(palette.surface)
            .border(1.dp, palette.surfaceStroke, shape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.widget_dna_title),
                color = palette.accent,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
            if (!compact && config.showDnaShareButton) {
                Text(
                    text = stringResource(R.string.widget_dna_share_button),
                    color = palette.textPrimary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.tile)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
        if (compact) {
            Text(
                text = "${stringResource(R.string.widget_dna_top_artist)}: $topArtist",
                color = palette.textPrimary,
                fontSize = 11.sp,
                maxLines = 1
            )
            Text(
                text = "${stringResource(R.string.widget_dna_minutes)}: $minutes",
                color = palette.textMuted,
                fontSize = 11.sp,
                maxLines = 1
            )
            Text(
                text = "${stringResource(R.string.widget_dna_top_genre)}: $topGenre",
                color = palette.textMuted,
                fontSize = 11.sp,
                maxLines = 1
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    stringResource(R.string.widget_dna_top_artist) to topArtist,
                    stringResource(R.string.widget_dna_minutes) to minutes,
                    stringResource(R.string.widget_dna_top_genre) to topGenre
                ).forEach { (label, value) ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.tile)
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Text(label, color = palette.textMuted, fontSize = 10.sp, maxLines = 1)
                        Text(
                            value,
                            color = palette.textPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FriendsWidgetPreview(
    palette: WidgetPreviewPalette
) {
    val shape = RoundedCornerShape(palette.cornerRadius)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.surface)
            .border(1.dp, palette.surfaceStroke, shape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.widget_friends_title),
                color = palette.accent,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = stringResource(R.string.widget_friends_active_count, 2),
                color = palette.accent,
                fontSize = 10.sp
            )
        }
        listOf(
            stringResource(R.string.widget_sample_friend_1_name) to
                "${stringResource(R.string.widget_sample_song_title)} · ${stringResource(R.string.widget_sample_song_artist)}",
            stringResource(R.string.widget_sample_friend_2_name) to "Chill Vibes"
        ).forEach { (friendName, trackInfo) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.tile)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = friendName,
                    color = palette.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = trackInfo,
                    color = palette.accent,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun PreviewCircleIcon(
    icon: ImageVector,
    bgColor: Color,
    tint: Color,
    sizeDp: Int
) {
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(bgColor),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size((sizeDp * 0.52f).dp)
        )
    }
}

@Composable
private fun WidgetSectionCard(
    title: String,
    content: @Composable () -> Unit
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
        ) {
            content()
        }
    }
}

@Composable
private fun WidgetSectionDivider() {
    HorizontalDivider(
        color = GrandSoniqDivider,
        modifier = Modifier.padding(horizontal = 14.dp)
    )
}

@Composable
private fun WidgetSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (checked) GrandSoniqAccent else GrandSoniqTextPrimary,
            modifier = Modifier.size(22.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = GrandSoniqTextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                color = GrandSoniqTextMuted,
                fontSize = 12.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = GrandSoniqBackground,
                checkedTrackColor = GrandSoniqAccent,
                uncheckedThumbColor = GrandSoniqTextMuted,
                uncheckedTrackColor = GrandSoniqElevated
            )
        )
    }
}

@Composable
private fun WidgetChoicePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) GrandSoniqAccent else GrandSoniqElevated)
            .border(
                1.dp,
                if (selected) GrandSoniqAccent else GrandSoniqDivider,
                RoundedCornerShape(50)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) GrandSoniqOnAccent else GrandSoniqTextPrimary,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        )
    }
}

private fun widgetTypeIcon(type: GrandSoniqWidgetType): ImageVector = when (type) {
    GrandSoniqWidgetType.NOW_PLAYING -> GrandSoniqIcons.Play
    GrandSoniqWidgetType.QUICK_ACCESS -> GrandSoniqIcons.LibraryMusic
    GrandSoniqWidgetType.LYRICS -> GrandSoniqIcons.Lyrics
    GrandSoniqWidgetType.RECOGNIZE -> GrandSoniqIcons.MicFilled
    GrandSoniqWidgetType.MUSIC_DNA -> GrandSoniqIcons.Equalizer
    GrandSoniqWidgetType.FRIENDS_LISTENING -> GrandSoniqIcons.Friends
}

private fun themeModeLabelRes(mode: WidgetThemeMode): Int = when (mode) {
    WidgetThemeMode.SYSTEM -> R.string.widget_theme_system
    WidgetThemeMode.DARK -> R.string.widget_theme_dark
    WidgetThemeMode.LIGHT -> R.string.widget_theme_light
    WidgetThemeMode.AMOLED -> R.string.widget_theme_amoled
}

private fun cornerStyleLabelRes(corner: WidgetCornerStyle): Int = when (corner) {
    WidgetCornerStyle.SOFT -> R.string.widget_corner_soft
    WidgetCornerStyle.MEDIUM -> R.string.widget_corner_medium
    WidgetCornerStyle.SHARP -> R.string.widget_corner_sharp
}

private fun blurModeLabelRes(blurMode: WidgetBlurMode): Int = when (blurMode) {
    WidgetBlurMode.NONE -> R.string.widget_blur_none
    WidgetBlurMode.SOFT -> R.string.widget_blur_soft
    WidgetBlurMode.STRONG -> R.string.widget_blur_strong
}

private fun styleLabelRes(type: GrandSoniqWidgetType, style: WidgetLayoutStyle): Int = when (style) {
    WidgetLayoutStyle.AUTO -> R.string.widget_style_auto
    WidgetLayoutStyle.COMPACT -> when (type) {
        GrandSoniqWidgetType.RECOGNIZE -> R.string.widget_style_compact_1x1
        GrandSoniqWidgetType.QUICK_ACCESS -> R.string.widget_style_compact_4x2
        else -> R.string.widget_style_compact_2x2
    }
    WidgetLayoutStyle.MEDIUM -> when (type) {
        GrandSoniqWidgetType.RECOGNIZE -> R.string.widget_style_medium_2x1
        else -> R.string.widget_style_medium_4x2
    }
    WidgetLayoutStyle.LARGE -> when (type) {
        GrandSoniqWidgetType.NOW_PLAYING, GrandSoniqWidgetType.QUICK_ACCESS -> R.string.widget_style_large_4x4
        GrandSoniqWidgetType.RECOGNIZE -> R.string.widget_style_medium_2x1
        else -> R.string.widget_style_medium_4x2
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF101311, heightDp = 820, locale = "vi")
@Composable
private fun WidgetManagerScreenPreview() {
    GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
        val sampleConfig = WidgetCustomizationConfig(
            layoutStyles = mapOf(GrandSoniqWidgetType.NOW_PLAYING to WidgetLayoutStyle.LARGE)
        )
        WidgetManagerScreen(
            state = WidgetManagerUiState(
                selectedWidget = GrandSoniqWidgetType.NOW_PLAYING,
                savedConfig = WidgetCustomizationConfig(),
                draftConfig = sampleConfig,
                placedCounts = mapOf(GrandSoniqWidgetType.NOW_PLAYING to 1)
            ),
            onBack = {},
            onSelectWidget = {},
            onToggleWidgetEnabled = { _, _ -> },
            onSelectWidgetStyle = { _, _ -> },
            onSelectThemeMode = {},
            onSelectAccentColor = {},
            onSelectCornerStyle = {},
            onSelectBlurMode = {},
            onSurfaceAlphaChange = {},
            onUpdateContentOption = {},
            onToggleHideFriendsLockScreen = {},
            onPinWidget = {},
            onSave = {},
            onReset = {}
        )
    }
}
