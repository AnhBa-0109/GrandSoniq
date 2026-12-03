package ntu.ntth.grandsoniq.feature.settings.ui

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Equalizer
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.ManageAccounts
import androidx.compose.material.icons.outlined.Nightlight
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.SignalCellularAlt
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ntu.ntth.grandsoniq.core.audio.AudioQuality
import ntu.ntth.grandsoniq.core.common.LocalAudioPermissionHelper
import ntu.ntth.grandsoniq.feature.offline.data.StorageManager
import ntu.ntth.grandsoniq.feature.settings.viewmodel.SettingsUiEvent
import ntu.ntth.grandsoniq.feature.settings.viewmodel.SettingsUiState
import ntu.ntth.grandsoniq.feature.settings.viewmodel.SettingsViewModel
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
fun SettingsRoute(
    onBack: () -> Unit,
    onOpenOfflineManager: () -> Unit,
    onOpenAuth: () -> Unit,
    onOpenPersonalData: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is SettingsUiEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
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
            onOpenQualityDialog = { viewModel.setQualityDialogVisible(true) },
            onDismissQualityDialog = { viewModel.setQualityDialogVisible(false) },
            onSelectQuality = viewModel::setAudioQuality,
            onOpenEqDialog = { viewModel.setEqPresetDialogVisible(true) },
            onDismissEqDialog = { viewModel.setEqPresetDialogVisible(false) },
            onSelectEqPreset = viewModel::selectEqPreset,
            onCrossfadeChange = viewModel::setCrossfadeSeconds,
            onToggleWifiOnly = viewModel::setWifiOnlyDownload,
            onToggleDataSaver = viewModel::setDataSaver,
            onOpenOfflineManager = onOpenOfflineManager,
            onToggleDarkMode = viewModel::setDarkMode,
            onTogglePrivateListening = viewModel::setPrivateListening,
            onToggleHideFriendsOnLockScreen = viewModel::setHideFriendsWidgetOnLockScreen,
            onOpenDevicePermissions = {
                LocalAudioPermissionHelper.openAppPermissionSettings(context)
            },
            onOpenClearCacheDialog = { viewModel.setClearCacheDialogVisible(true) },
            onDismissClearCacheDialog = { viewModel.setClearCacheDialogVisible(false) },
            onConfirmClearCache = viewModel::clearPlaybackCache,
            onOpenAuth = onOpenAuth,
            onOpenPersonalData = onOpenPersonalData
        )

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 12.dp)
        )
    }
}

/**
 * Giao diện Cài đặt hệ thống & cá nhân hóa thuần UI (stateless).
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
    onToggleWifiOnly: (Boolean) -> Unit,
    onToggleDataSaver: (Boolean) -> Unit,
    onOpenOfflineManager: () -> Unit,
    onToggleDarkMode: (Boolean) -> Unit,
    onOpenDevicePermissions: () -> Unit,
    onOpenClearCacheDialog: () -> Unit,
    onDismissClearCacheDialog: () -> Unit,
    onConfirmClearCache: () -> Unit,
    onOpenAuth: () -> Unit,
    modifier: Modifier = Modifier,
    onTogglePrivateListening: (Boolean) -> Unit = {},
    onToggleHideFriendsOnLockScreen: (Boolean) -> Unit = {},
    onOpenPersonalData: () -> Unit = {}
) {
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
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Quay lại",
                    tint = GrandSoniqTextPrimary
                )
            }
            Text(
                text = "Cài đặt",
                color = GrandSoniqTextPrimary,
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold
            )
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                SettingsSection(title = "Phát nhạc & Âm thanh") {
                    SettingsActionRow(
                        icon = Icons.Outlined.GraphicEq,
                        title = "Chất lượng âm thanh",
                        subtitle = "${state.audioQuality.label} · ${state.audioQuality.description}",
                        onClick = onOpenQualityDialog
                    )
                    SectionDivider()
                    SettingsActionRow(
                        icon = Icons.Outlined.Equalizer,
                        title = "Chế độ Equalizer",
                        subtitle = state.eqPreset,
                        onClick = onOpenEqDialog
                    )
                    SectionDivider()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Chuyển bài mượt (Crossfade)",
                                color = GrandSoniqTextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = if (state.crossfadeSeconds == 0) "Tắt" else "${state.crossfadeSeconds} giây",
                                color = GrandSoniqAccent,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Slider(
                            value = state.crossfadeSeconds.toFloat(),
                            onValueChange = { onCrossfadeChange(it.roundToInt()) },
                            valueRange = 0f..12f,
                            steps = 11,
                            colors = SliderDefaults.colors(
                                thumbColor = GrandSoniqAccent,
                                activeTrackColor = GrandSoniqAccent,
                                inactiveTrackColor = GrandSoniqElevated
                            )
                        )
                    }
                }
            }

            item {
                SettingsSection(title = "Tải xuống & Dữ liệu mạng") {
                    SettingsToggleRow(
                        icon = Icons.Outlined.Wifi,
                        title = "Chỉ tải qua Wi-Fi",
                        subtitle = "Tiết kiệm dữ liệu di động khi tải nhạc offline",
                        checked = state.wifiOnlyDownload,
                        onCheckedChange = onToggleWifiOnly
                    )
                    SectionDivider()
                    SettingsToggleRow(
                        icon = Icons.Outlined.SignalCellularAlt,
                        title = "Tiết kiệm dữ liệu",
                        subtitle = "Hạn chế băng thông khi phát trực tuyến",
                        checked = state.dataSaver,
                        onCheckedChange = onToggleDataSaver
                    )
                    SectionDivider()
                    val downloadSummary = if (state.downloadedCount == 0) {
                        "Chưa có bài hát tải xuống"
                    } else {
                        "${state.downloadedCount} bài · Đã dùng ${StorageManager.formatSize(state.downloadedBytes)}"
                    }
                    SettingsActionRow(
                        icon = Icons.Outlined.CloudDownload,
                        title = "Quản lý tải xuống",
                        subtitle = downloadSummary,
                        onClick = onOpenOfflineManager
                    )
                }
            }

            item {
                SettingsSection(title = "Hệ thống & Thiết bị") {
                    SettingsToggleRow(
                        icon = Icons.Outlined.Nightlight,
                        title = "Giao diện tối",
                        subtitle = "Lưu tùy chọn giao diện nền tối GrandSoniq",
                        checked = state.darkModeEnabled,
                        onCheckedChange = onToggleDarkMode
                    )
                    SectionDivider()
                    SettingsToggleRow(
                        icon = Icons.Outlined.VisibilityOff,
                        title = "Chế độ nghe riêng tư",
                        subtitle = "Không lưu lịch sử nghe gần đây và ẩn hoạt động nghe với bạn bè",
                        checked = state.privateListeningEnabled,
                        onCheckedChange = onTogglePrivateListening
                    )
                    SectionDivider()
                    SettingsToggleRow(
                        icon = Icons.Outlined.Lock,
                        title = "Ẩn widget Bạn bè khi khóa màn hình",
                        subtitle = "Che hoạt động của bạn bè trên widget khi thiết bị đang khóa",
                        checked = state.hideFriendsWidgetOnLockScreen,
                        onCheckedChange = onToggleHideFriendsOnLockScreen
                    )
                    SectionDivider()
                    SettingsActionRow(
                        icon = Icons.Outlined.Lock,
                        title = "Quyền ứng dụng trên thiết bị",
                        subtitle = "Mở cài đặt quyền đọc nhạc và thông báo",
                        onClick = onOpenDevicePermissions
                    )
                    SectionDivider()
                    SettingsActionRow(
                        icon = Icons.Outlined.DeleteSweep,
                        title = "Xóa bộ nhớ đệm phiên phát",
                        subtitle = if (state.hasPlaybackCache) {
                            "Đang lưu vị trí bài nghe dở & hàng đợi"
                        } else {
                            "Bộ nhớ đệm đang trống"
                        },
                        onClick = onOpenClearCacheDialog
                    )
                }
            }

            item {
                SettingsSection(title = "Tài khoản & Thông tin") {
                    SettingsActionRow(
                        icon = Icons.Outlined.Person,
                        title = if (state.isSignedIn) {
                            state.userName.ifBlank { "Tài khoản GrandSoniq" }
                        } else {
                            "Đăng nhập / Chuyển tài khoản"
                        },
                        subtitle = if (state.isSignedIn) {
                            state.userEmail.ifBlank { "Đã đăng nhập" }
                        } else {
                            "Chưa đăng nhập · Nhấn để đăng nhập"
                        },
                        onClick = onOpenAuth
                    )
                    SectionDivider()
                    SettingsActionRow(
                        icon = Icons.Outlined.ManageAccounts,
                        title = "Quản lý dữ liệu cá nhân",
                        subtitle = "Xuất bản sao dữ liệu & yêu cầu xóa tài khoản",
                        onClick = onOpenPersonalData
                    )
                    SectionDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = null,
                            tint = GrandSoniqTextMuted,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Phiên bản ứng dụng",
                                color = GrandSoniqTextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "GrandSoniq v1.0",
                                color = GrandSoniqTextMuted,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (state.showQualityDialog) {
        OptionChooserDialog(
            title = "Chất lượng âm thanh",
            options = AudioQuality.entries.map { it.key to "${it.label} (${it.description})" },
            selectedKey = state.audioQuality.key,
            onSelect = { key -> onSelectQuality(AudioQuality.fromKey(key)) },
            onDismiss = onDismissQualityDialog
        )
    }

    if (state.showEqPresetDialog) {
        OptionChooserDialog(
            title = "Chọn chế độ Equalizer",
            options = SettingsViewModel.EQ_PRESETS.map { it to it },
            selectedKey = state.eqPreset,
            onSelect = onSelectEqPreset,
            onDismiss = onDismissEqDialog
        )
    }

    if (state.showClearCacheDialog) {
        AlertDialog(
            onDismissRequest = onDismissClearCacheDialog,
            containerColor = GrandSoniqPanel,
            titleContentColor = GrandSoniqTextPrimary,
            textContentColor = GrandSoniqTextMuted,
            title = { Text("Xóa bộ nhớ đệm phiên phát?", fontWeight = FontWeight.Bold) },
            text = {
                Text("Thao tác này chỉ xóa cache bài nghe dở và hàng đợi lưu cục bộ, không xóa bài hát bạn đã tải xuống.")
            },
            confirmButton = {
                TextButton(onClick = onConfirmClearCache) {
                    Text("Xóa cache", color = GrandSoniqAccent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissClearCacheDialog) {
                    Text("Hủy", color = GrandSoniqTextMuted)
                }
            }
        )
    }
}

@Composable
private fun SettingsSection(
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
private fun SectionDivider() {
    HorizontalDivider(
        color = GrandSoniqDivider,
        modifier = Modifier.padding(horizontal = 14.dp)
    )
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = GrandSoniqTextPrimary,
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
        Icon(
            imageVector = Icons.Outlined.ChevronRight,
            contentDescription = null,
            tint = GrandSoniqTextMuted
        )
    }
}

@Composable
private fun SettingsToggleRow(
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
            tint = GrandSoniqTextPrimary,
            modifier = Modifier.size(22.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = GrandSoniqTextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = subtitle,
                color = GrandSoniqTextMuted,
                fontSize = 12.sp
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = GrandSoniqOnAccent,
                checkedTrackColor = GrandSoniqAccent,
                uncheckedThumbColor = GrandSoniqTextMuted,
                uncheckedTrackColor = GrandSoniqElevated,
                uncheckedBorderColor = Color.Transparent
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
                Text("Đóng", color = GrandSoniqAccent, fontWeight = FontWeight.Bold)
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
                downloadedCount = 4,
                downloadedBytes = 24_500_000L,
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
            onToggleWifiOnly = {},
            onToggleDataSaver = {},
            onOpenOfflineManager = {},
            onToggleDarkMode = {},
            onOpenDevicePermissions = {},
            onOpenClearCacheDialog = {},
            onDismissClearCacheDialog = {},
            onConfirmClearCache = {},
            onOpenAuth = {}
        )
    }
}
