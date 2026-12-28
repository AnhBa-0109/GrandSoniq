package ntu.ntth.grandsoniq.feature.settings.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.audio.AudioQuality
import ntu.ntth.grandsoniq.core.locale.AppLanguage
import ntu.ntth.grandsoniq.core.ui.GrandSoniqSnackbarHost
import ntu.ntth.grandsoniq.core.ui.showFeedback
import ntu.ntth.grandsoniq.feature.settings.viewmodel.SettingsUiEvent
import ntu.ntth.grandsoniq.feature.settings.viewmodel.SettingsUiState
import ntu.ntth.grandsoniq.feature.settings.viewmodel.SettingsViewModel
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqBackground
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqDivider
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqElevated
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqError
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqOnAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqPanel
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextMuted
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextPrimary
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTheme
import kotlin.math.roundToInt
import ntu.ntth.grandsoniq.core.ui.icons.GrandSoniqIcons

@Composable
fun SettingsRoute(
    onBack: () -> Unit,
    onOpenAuth: () -> Unit,
    onOpenPersonalInfo: () -> Unit = {},
    onOpenPersonalData: () -> Unit = {},
    onOpenDevices: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }
    val ensurePostNotificationPermission: (Boolean) -> Unit = { enabling ->
        if (enabling && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is SettingsUiEvent.ShowMessage -> snackbarHostState.showFeedback(event.message)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(GrandSoniqBackground)
    ) {
        SettingsScreen(
            state = state,
            onBack = onBack,
            onOpenLanguageDialog = { viewModel.setLanguageDialogVisible(true) },
            onDismissLanguageDialog = { viewModel.setLanguageDialogVisible(false) },
            onSelectLanguage = viewModel::selectLanguage,
            onOpenQualityDialog = { viewModel.setQualityDialogVisible(true) },
            onDismissQualityDialog = { viewModel.setQualityDialogVisible(false) },
            onSelectQuality = viewModel::setAudioQuality,
            onOpenDownloadQualityDialog = { viewModel.setDownloadQualityDialogVisible(true) },
            onDismissDownloadQualityDialog = { viewModel.setDownloadQualityDialogVisible(false) },
            onSelectDownloadQuality = viewModel::setDownloadAudioQuality,
            onToggleDataSaver = viewModel::setDataSaverEnabled,
            onToggleWifiOnlyDownload = viewModel::setWifiOnlyDownload,
            onToggleAutoplay = viewModel::setAutoplayEnabled,
            onToggleGapless = viewModel::setGaplessEnabled,
            onToggleReplayGain = viewModel::setReplayGainEnabled,
            onOpenEqDialog = { viewModel.setEqPresetDialogVisible(true) },
            onDismissEqDialog = { viewModel.setEqPresetDialogVisible(false) },
            onSelectEqPreset = viewModel::selectEqPreset,
            onCrossfadeChange = viewModel::setCrossfadeSeconds,
            onToggleAccountSecurityNotif = { enabled ->
                ensurePostNotificationPermission(enabled)
                viewModel.setAccountSecurityNotifications(enabled)
            },
            onToggleNewReleaseNotif = { enabled ->
                ensurePostNotificationPermission(enabled)
                viewModel.setNewReleaseNotifications(enabled)
            },
            onTogglePremiumNotif = { enabled ->
                ensurePostNotificationPermission(enabled)
                viewModel.setPremiumNotifications(enabled)
            },
            onToggleSystemNotif = { enabled ->
                ensurePostNotificationPermission(enabled)
                viewModel.setSystemNotifications(enabled)
            },
            onOpenAuth = onOpenAuth,
            onOpenPersonalInfo = onOpenPersonalInfo,
            onOpenPersonalData = onOpenPersonalData,
            onOpenDevices = onOpenDevices,
            onSignOut = viewModel::signOut
        )

        GrandSoniqSnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 12.dp)
        )
    }
}

/**
 * Giao diện Cài đặt thuần UI (stateless).
 */
@Composable
fun SettingsScreen(
    state: SettingsUiState,
    onBack: () -> Unit,
    onOpenQualityDialog: () -> Unit,
    onDismissQualityDialog: () -> Unit,
    onSelectQuality: (AudioQuality) -> Unit,
    onOpenEqDialog: () -> Unit,
    onDismissEqDialog: () -> Unit,
    onSelectEqPreset: (String) -> Unit,
    onCrossfadeChange: (Int) -> Unit,
    onOpenAuth: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenLanguageDialog: () -> Unit = {},
    onDismissLanguageDialog: () -> Unit = {},
    onSelectLanguage: (AppLanguage) -> Unit = {},
    onOpenDownloadQualityDialog: () -> Unit = {},
    onDismissDownloadQualityDialog: () -> Unit = {},
    onSelectDownloadQuality: (AudioQuality) -> Unit = {},
    onToggleDataSaver: (Boolean) -> Unit = {},
    onToggleWifiOnlyDownload: (Boolean) -> Unit = {},
    onToggleAutoplay: (Boolean) -> Unit = {},
    onToggleGapless: (Boolean) -> Unit = {},
    onToggleReplayGain: (Boolean) -> Unit = {},
    onToggleAccountSecurityNotif: (Boolean) -> Unit = {},
    onToggleNewReleaseNotif: (Boolean) -> Unit = {},
    onTogglePremiumNotif: (Boolean) -> Unit = {},
    onToggleSystemNotif: (Boolean) -> Unit = {},
    onOpenPersonalInfo: () -> Unit = {},
    onOpenPersonalData: () -> Unit = {},
    onOpenDevices: () -> Unit = {},
    onSignOut: () -> Unit = {}
) {
    val listState = rememberLazyListState()
    val headerAlpha by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 1f
            else (listState.firstVisibleItemScrollOffset / 120f).coerceIn(0f, 1f)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(GrandSoniqBackground)
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 68.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item {
                AccountHeroCard(
                    isSignedIn = state.isSignedIn,
                    userName = state.userName,
                    userEmail = state.userEmail,
                    userAvatarUrl = state.userAvatarUrl,
                    onOpenAuth = {
                        if (state.isSignedIn) onOpenPersonalInfo() else onOpenAuth()
                    },
                    onOpenPersonalData = onOpenPersonalData
                )
            }

            if (state.isSignedIn) {
                item {
                    SettingsSection(title = stringResource(R.string.settings_security_section)) {
                        SettingsActionRow(
                            icon = GrandSoniqIcons.Phone,
                            iconTint = Color(0xFF93C5FD),
                            title = stringResource(R.string.devices_title),
                            subtitle = stringResource(R.string.devices_settings_subtitle),
                            onClick = onOpenDevices
                        )
                    }
                }
            }

            item {
                SettingsSection(title = stringResource(R.string.settings_language_section)) {
                    val currentLanguageName = stringResource(
                        if (state.language == AppLanguage.EN) R.string.language_name_en
                        else R.string.language_name_vi
                    )
                    SettingsActionRow(
                        icon = GrandSoniqIcons.Language,
                        iconTint = Color(0xFF7DD3FC),
                        title = stringResource(R.string.settings_language_title),
                        valueBadge = currentLanguageName,
                        onClick = onOpenLanguageDialog
                    )
                }
            }

            if (!state.isStrictGovernanceWorkspace) {
                item {
                    SettingsSection(title = stringResource(R.string.settings_quality_section)) {
                        val streamQualityLabel = stringResource(state.audioQuality.labelRes)
                        val streamQualityDesc = stringResource(state.audioQuality.descriptionRes)
                        val streamSubtitle = if (state.dataSaverEnabled) {
                            stringResource(R.string.settings_stream_quality_datasaver_subtitle, streamQualityLabel)
                        } else {
                            streamQualityDesc
                        }
                        SettingsActionRow(
                            icon = GrandSoniqIcons.AudioWave,
                            iconTint = GrandSoniqAccent,
                            title = stringResource(R.string.settings_stream_quality_title),
                            subtitle = streamSubtitle,
                            valueBadge = streamQualityLabel,
                            accentBadge = true,
                            onClick = onOpenQualityDialog
                        )
                        SectionDivider()
                        SettingsActionRow(
                            icon = GrandSoniqIcons.CloudDownload,
                            iconTint = Color(0xFF6EE7B7),
                            title = stringResource(R.string.settings_download_quality_title),
                            subtitle = stringResource(state.downloadAudioQuality.descriptionRes),
                            valueBadge = stringResource(state.downloadAudioQuality.labelRes),
                            onClick = onOpenDownloadQualityDialog
                        )
                        SectionDivider()
                        SettingsSwitchRow(
                            icon = GrandSoniqIcons.Speed,
                            title = stringResource(R.string.settings_data_saver_title),
                            subtitle = stringResource(R.string.settings_data_saver_subtitle),
                            checked = state.dataSaverEnabled,
                            onCheckedChange = onToggleDataSaver
                        )
                        SectionDivider()
                        SettingsSwitchRow(
                            icon = GrandSoniqIcons.Wifi,
                            title = stringResource(R.string.settings_wifi_only_title),
                            subtitle = stringResource(R.string.settings_wifi_only_subtitle),
                            checked = state.wifiOnlyDownload,
                            onCheckedChange = onToggleWifiOnlyDownload
                        )
                    }
                }

                item {
                    SettingsSection(title = stringResource(R.string.settings_playback_section)) {
                        SettingsSwitchRow(
                            icon = GrandSoniqIcons.Sparkle,
                            title = stringResource(R.string.settings_autoplay_title),
                            subtitle = stringResource(R.string.settings_autoplay_subtitle),
                            checked = state.autoplayEnabled,
                            onCheckedChange = onToggleAutoplay
                        )
                        SectionDivider()
                        SettingsSwitchRow(
                            icon = GrandSoniqIcons.Infinity,
                            title = stringResource(R.string.settings_gapless_title),
                            subtitle = if (state.crossfadeSeconds > 0) {
                                stringResource(R.string.settings_gapless_crossfade_subtitle, state.crossfadeSeconds)
                            } else {
                                stringResource(R.string.settings_gapless_subtitle)
                            },
                            checked = state.gaplessEnabled,
                            onCheckedChange = onToggleGapless
                        )
                        SectionDivider()
                        SettingsSwitchRow(
                            icon = GrandSoniqIcons.VolumeUp,
                            title = stringResource(R.string.settings_replaygain_title),
                            subtitle = stringResource(R.string.settings_replaygain_subtitle),
                            checked = state.replayGainEnabled,
                            onCheckedChange = onToggleReplayGain
                        )
                        SectionDivider()
                        SettingsActionRow(
                            icon = GrandSoniqIcons.Equalizer,
                            iconTint = Color(0xFFC4B5FD),
                            title = stringResource(R.string.settings_eq_title),
                            valueBadge = if (state.equalizerEnabled) {
                                stringResource(R.string.settings_eq_on_subtitle, state.eqPreset)
                            } else {
                                stringResource(R.string.settings_eq_off_subtitle, state.eqPreset)
                            },
                            onClick = onOpenEqDialog
                        )
                        SectionDivider()
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.settings_crossfade_title),
                                    color = GrandSoniqTextPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = if (state.crossfadeSeconds == 0) {
                                        stringResource(R.string.settings_crossfade_off)
                                    } else {
                                        stringResource(R.string.settings_crossfade_seconds, state.crossfadeSeconds)
                                    },
                                    color = GrandSoniqAccent,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(GrandSoniqAccent.copy(alpha = 0.14f))
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            Slider(
                                value = state.crossfadeSeconds.toFloat(),
                                onValueChange = { onCrossfadeChange(it.roundToInt()) },
                                valueRange = 0f..12f,
                                colors = SliderDefaults.colors(
                                    thumbColor = GrandSoniqAccent,
                                    activeTrackColor = GrandSoniqAccent,
                                    inactiveTrackColor = GrandSoniqElevated
                                )
                            )
                        }
                    }
                }
            }

            item {
                SettingsSection(title = stringResource(R.string.settings_notifications_section)) {
                    SettingsSwitchRow(
                        icon = GrandSoniqIcons.Security,
                        title = stringResource(R.string.settings_notif_account_title),
                        subtitle = stringResource(R.string.settings_notif_account_subtitle),
                        checked = state.notifAccountSecurityEnabled,
                        onCheckedChange = onToggleAccountSecurityNotif
                    )
                    if (!state.isStrictGovernanceWorkspace) {
                        SectionDivider()
                        SettingsSwitchRow(
                            icon = GrandSoniqIcons.LibraryMusic,
                            title = stringResource(R.string.settings_notif_releases_title),
                            subtitle = stringResource(R.string.settings_notif_releases_subtitle),
                            checked = state.notifNewReleasesEnabled,
                            onCheckedChange = onToggleNewReleaseNotif
                        )
                        if (!state.isPremiumRoleExempt) {
                            SectionDivider()
                            SettingsSwitchRow(
                                icon = GrandSoniqIcons.Premium,
                                title = stringResource(R.string.settings_notif_premium_title),
                                subtitle = stringResource(R.string.settings_notif_premium_subtitle),
                                checked = state.notifPremiumUpdatesEnabled,
                                onCheckedChange = onTogglePremiumNotif
                            )
                        }
                    }
                    SectionDivider()
                    SettingsSwitchRow(
                        icon = GrandSoniqIcons.Campaign,
                        title = stringResource(R.string.settings_notif_system_title),
                        subtitle = stringResource(R.string.settings_notif_system_subtitle),
                        checked = state.notifSystemAnnouncementsEnabled,
                        onCheckedChange = onToggleSystemNotif
                    )
                }
            }

            item {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "${stringResource(R.string.settings_app_version_title)} · ${stringResource(R.string.settings_app_version_value)}",
                        color = GrandSoniqTextMuted,
                        fontSize = 12.sp
                    )
                    if (state.isSignedIn) {
                        OutlinedButton(
                            onClick = onSignOut,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, GrandSoniqError.copy(alpha = 0.35f)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = GrandSoniqError.copy(alpha = 0.10f),
                                contentColor = GrandSoniqError
                            )
                        ) {
                            Icon(
                                imageVector = GrandSoniqIcons.Logout,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.common_sign_out),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }

        SettingsTopBar(
            title = stringResource(R.string.settings_title),
            headerAlpha = headerAlpha,
            onBack = onBack,
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }

    if (state.showLanguageDialog) {
        OptionChooserDialog(
            title = stringResource(R.string.settings_language_dialog_title),
            options = listOf(
                AppLanguage.VI.code to stringResource(R.string.language_name_vi),
                AppLanguage.EN.code to stringResource(R.string.language_name_en)
            ),
            selectedKey = state.language.code,
            onSelect = { key -> onSelectLanguage(AppLanguage.fromCode(key)) },
            onDismiss = onDismissLanguageDialog
        )
    }

    if (state.showQualityDialog) {
        OptionChooserDialog(
            title = stringResource(R.string.settings_stream_quality_title),
            options = AudioQuality.entries.map {
                it.key to "${stringResource(it.labelRes)} (${stringResource(it.descriptionRes)})"
            },
            selectedKey = state.audioQuality.key,
            onSelect = { key -> onSelectQuality(AudioQuality.fromKey(key)) },
            onDismiss = onDismissQualityDialog
        )
    }

    if (state.showDownloadQualityDialog) {
        OptionChooserDialog(
            title = stringResource(R.string.settings_download_quality_title),
            options = AudioQuality.entries.map {
                it.key to "${stringResource(it.labelRes)} (${stringResource(it.descriptionRes)})"
            },
            selectedKey = state.downloadAudioQuality.key,
            onSelect = { key -> onSelectDownloadQuality(AudioQuality.fromKey(key)) },
            onDismiss = onDismissDownloadQualityDialog
        )
    }

    if (state.showEqPresetDialog) {
        OptionChooserDialog(
            title = stringResource(R.string.settings_eq_dialog_title),
            options = SettingsViewModel.EQ_PRESETS.map { it to it },
            selectedKey = state.eqPreset,
            onSelect = onSelectEqPreset,
            onDismiss = onDismissEqDialog
        )
    }
}

@Composable
private fun SettingsTopBar(
    title: String,
    headerAlpha: Float,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgTop = GrandSoniqBackground.copy(alpha = 0.96f * headerAlpha)
    val bgMid = GrandSoniqBackground.copy(alpha = 0.78f * headerAlpha)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (headerAlpha > 0.01f) {
                    Modifier.background(
                        Brush.verticalGradient(
                            0f to bgTop,
                            0.65f to bgMid,
                            1f to Color.Transparent
                        )
                    )
                } else {
                    Modifier
                }
            )
            .padding(bottom = 14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.10f))
                    .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape)
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = GrandSoniqIcons.Back,
                    contentDescription = stringResource(R.string.common_back),
                    tint = GrandSoniqTextPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = title,
                color = GrandSoniqTextPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun AccountHeroCard(
    isSignedIn: Boolean,
    userName: String,
    userEmail: String,
    userAvatarUrl: String,
    onOpenAuth: () -> Unit,
    onOpenPersonalData: () -> Unit
) {
    val displayName = if (isSignedIn) {
        userName.ifBlank { stringResource(R.string.settings_account_fallback) }
    } else {
        stringResource(R.string.settings_account_switch_title)
    }
    val displaySubtitle = if (isSignedIn) {
        userEmail.ifBlank { stringResource(R.string.settings_account_signed_in_fallback) }
    } else {
        stringResource(R.string.settings_account_signed_out_subtitle)
    }
    val initials = remember(displayName) {
        displayName.trim()
            .split(Regex("\\s+"))
            .filter { it.isNotEmpty() }
            .take(2)
            .mapNotNull { it.firstOrNull()?.uppercaseChar() }
            .joinToString("")
            .ifBlank { "G" }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = 0.08f),
                        GrandSoniqPanel.copy(alpha = 0.90f)
                    )
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(24.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable(onClick = onOpenAuth)
                .padding(4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(GrandSoniqAccent, Color(0xFF2FBF71))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = initials,
                    color = GrandSoniqOnAccent,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                if (isSignedIn && userAvatarUrl.isNotBlank()) {
                    AsyncImage(
                        model = userAvatarUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize()
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = displayName,
                    color = GrandSoniqTextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = displaySubtitle,
                    color = GrandSoniqTextMuted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = GrandSoniqIcons.ChevronRight,
                contentDescription = null,
                tint = GrandSoniqTextMuted
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White.copy(alpha = 0.05f))
                .border(1.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(16.dp))
                .clickable(onClick = onOpenPersonalData)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = GrandSoniqIcons.ManageAccounts,
                contentDescription = null,
                tint = GrandSoniqAccent,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = stringResource(R.string.settings_personal_data_title),
                color = GrandSoniqTextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = GrandSoniqIcons.ChevronRight,
                contentDescription = null,
                tint = GrandSoniqTextMuted,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title.uppercase(),
            color = GrandSoniqTextMuted,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.7.sp,
            modifier = Modifier.padding(horizontal = 6.dp)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(GrandSoniqPanel.copy(alpha = 0.85f))
                .border(1.dp, Color.White.copy(alpha = 0.07f), RoundedCornerShape(24.dp))
        ) {
            content()
        }
    }
}

@Composable
private fun SettingsIconBadge(
    icon: ImageVector,
    tint: Color
) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(tint.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun SectionDivider() {
    HorizontalDivider(
        color = Color.White.copy(alpha = 0.05f),
        modifier = Modifier.padding(horizontal = 16.dp)
    )
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    valueBadge: String? = null,
    accentBadge: Boolean = false,
    iconTint: Color = GrandSoniqTextPrimary,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SettingsIconBadge(icon = icon, tint = iconTint)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = GrandSoniqTextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = GrandSoniqTextMuted,
                    fontSize = 12.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (!valueBadge.isNullOrBlank()) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(
                        if (accentBadge) GrandSoniqAccent.copy(alpha = 0.14f)
                        else Color.White.copy(alpha = 0.08f)
                    )
                    .padding(start = 10.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = valueBadge,
                    color = if (accentBadge) GrandSoniqAccent else GrandSoniqTextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Icon(
                    imageVector = GrandSoniqIcons.ChevronRight,
                    contentDescription = null,
                    tint = if (accentBadge) GrandSoniqAccent else GrandSoniqTextMuted,
                    modifier = Modifier.size(16.dp)
                )
            }
        } else {
            Icon(
                imageVector = GrandSoniqIcons.ChevronRight,
                contentDescription = null,
                tint = GrandSoniqTextMuted
            )
        }
    }
}

@Composable
private fun SettingsSwitchRow(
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
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SettingsIconBadge(
            icon = icon,
            tint = if (checked) GrandSoniqAccent else GrandSoniqTextMuted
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
private fun OptionChooserDialog(
    title: String,
    options: List<Pair<String, String>>,
    selectedKey: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GrandSoniqPanel,
        titleContentColor = GrandSoniqTextPrimary,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                options.forEach { (key, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelect(key) }
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        RadioButton(
                            selected = key == selectedKey,
                            onClick = { onSelect(key) },
                            colors = RadioButtonDefaults.colors(
                                selectedColor = GrandSoniqAccent,
                                unselectedColor = GrandSoniqTextMuted
                            )
                        )
                        Text(
                            text = label,
                            color = GrandSoniqTextPrimary,
                            fontSize = 14.sp
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_close), color = GrandSoniqAccent, fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Preview(showBackground = true, backgroundColor = 0xFF111514, heightDp = 820)
@Composable
private fun SettingsScreenPreview() {
    GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
        SettingsScreen(
            state = SettingsUiState(
                isSignedIn = true,
                userName = "Minh Anh",
                userEmail = "minhanh@grandsoniq.app"
            ),
            onBack = {},
            onOpenQualityDialog = {},
            onDismissQualityDialog = {},
            onSelectQuality = {},
            onOpenEqDialog = {},
            onDismissEqDialog = {},
            onSelectEqPreset = {},
            onCrossfadeChange = {},
            onOpenAuth = {}
        )
    }
}
