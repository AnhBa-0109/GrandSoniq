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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Equalizer
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.ManageAccounts
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ntu.ntth.grandsoniq.core.audio.AudioQuality
import ntu.ntth.grandsoniq.feature.settings.viewmodel.SettingsUiEvent
import ntu.ntth.grandsoniq.feature.settings.viewmodel.SettingsUiState
import ntu.ntth.grandsoniq.feature.settings.viewmodel.SettingsViewModel
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqBackground
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqDivider
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqElevated
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqError
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqPanel
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextMuted
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextPrimary
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTheme
import kotlin.math.roundToInt

@Composable
fun SettingsRoute(
    onBack: () -> Unit,
    onOpenAuth: () -> Unit,
    onOpenPersonalData: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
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
            onOpenAuth = onOpenAuth,
            onOpenPersonalData = onOpenPersonalData,
            onSignOut = viewModel::signOut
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
    onOpenPersonalData: () -> Unit = {},
    onSignOut: () -> Unit = {}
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

            if (state.isSignedIn) {
                item {
                    Button(
                        onClick = onSignOut,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GrandSoniqError,
                            contentColor = GrandSoniqBackground
                        )
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Logout,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Đăng xuất", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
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
