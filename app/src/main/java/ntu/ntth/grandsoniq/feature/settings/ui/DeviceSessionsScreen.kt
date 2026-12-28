package ntu.ntth.grandsoniq.feature.settings.ui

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.model.DeviceSession
import ntu.ntth.grandsoniq.core.ui.ErrorStateView
import ntu.ntth.grandsoniq.core.ui.FeedbackType
import ntu.ntth.grandsoniq.core.ui.GrandSoniqSnackbarHost
import ntu.ntth.grandsoniq.core.ui.icons.GrandSoniqIcons
import ntu.ntth.grandsoniq.core.ui.showFeedback
import ntu.ntth.grandsoniq.feature.settings.viewmodel.DeviceSessionsUiEvent
import ntu.ntth.grandsoniq.feature.settings.viewmodel.DeviceSessionsUiState
import ntu.ntth.grandsoniq.feature.settings.viewmodel.DeviceSessionsViewModel
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqBackground
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqError
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqOnAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqPanel
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextMuted
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextPrimary
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DeviceSessionsRoute(
    onBack: () -> Unit,
    onOpenAuth: () -> Unit,
    viewModel: DeviceSessionsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is DeviceSessionsUiEvent.ShowMessage -> snackbarHostState.showFeedback(
                    message = event.message,
                    type = if (event.isError) FeedbackType.ERROR else FeedbackType.SUCCESS
                )
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(GrandSoniqBackground)
    ) {
        DeviceSessionsScreen(
            state = state,
            onBack = onBack,
            onRefresh = viewModel::refresh,
            onOpenAuth = onOpenAuth,
            onRequestRevokeDevice = viewModel::requestRevokeDevice,
            onDismissRevokeDevice = viewModel::dismissRevokeDevice,
            onConfirmRevokeDevice = viewModel::confirmRevokeDevice,
            onRequestRevokeAllOther = viewModel::requestRevokeAllOther,
            onDismissRevokeAllOther = viewModel::dismissRevokeAllOther,
            onConfirmRevokeAllOther = viewModel::confirmRevokeAllOther
        )

        GrandSoniqSnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 12.dp)
        )
    }
}

@Composable
fun DeviceSessionsScreen(
    state: DeviceSessionsUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onOpenAuth: () -> Unit,
    onRequestRevokeDevice: (DeviceSession) -> Unit,
    onDismissRevokeDevice: () -> Unit,
    onConfirmRevokeDevice: () -> Unit,
    onRequestRevokeAllOther: () -> Unit,
    onDismissRevokeAllOther: () -> Unit,
    onConfirmRevokeAllOther: () -> Unit,
    modifier: Modifier = Modifier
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
        when {
            !state.isLoading && !state.isSignedIn -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(GrandSoniqAccent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = GrandSoniqIcons.Security,
                            contentDescription = null,
                            tint = GrandSoniqAccent,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = stringResource(R.string.devices_guest_title),
                        color = GrandSoniqTextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.devices_guest_subtitle),
                        color = GrandSoniqTextMuted,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(20.dp))
                    Button(
                        onClick = onOpenAuth,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GrandSoniqAccent,
                            contentColor = GrandSoniqOnAccent
                        )
                    ) {
                        Text(
                            text = stringResource(R.string.devices_sign_in_cta),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            state.isLoading -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = GrandSoniqAccent)
                }
            }

            state.errorMessage != null && state.devices.isEmpty() -> {
                ErrorStateView(
                    message = state.errorMessage,
                    onRetry = onRefresh,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            else -> {
                val currentDevice = state.currentDevice
                val otherDevices = state.otherDevices
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 70.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item(key = "summary_card") {
                        DevicesSummaryCard(
                            totalCount = state.devices.size,
                            otherCount = otherDevices.size
                        )
                    }

                    if (currentDevice != null) {
                        item(key = "current_header") {
                            SectionHeaderLabel(stringResource(R.string.devices_section_current))
                        }
                        item(key = "current_${currentDevice.deviceId}") {
                            DeviceSessionCard(
                                device = currentDevice,
                                isRevoking = false,
                                onRevokeClick = null
                            )
                        }
                    }

                    item(key = "other_header") {
                        SectionHeaderLabel(
                            stringResource(R.string.devices_section_others, otherDevices.size)
                        )
                    }

                    if (otherDevices.isEmpty()) {
                        item(key = "other_empty") {
                            EmptyOtherDevicesCard()
                        }
                    } else {
                        items(
                            items = otherDevices,
                            key = { "other_${it.deviceId}" }
                        ) { device ->
                            DeviceSessionCard(
                                device = device,
                                isRevoking = device.deviceId in state.revokingDeviceIds || state.isRevokingAll,
                                onRevokeClick = { onRequestRevokeDevice(device) }
                            )
                        }

                        item(key = "revoke_all_button") {
                            Spacer(Modifier.height(4.dp))
                            OutlinedButton(
                                onClick = onRequestRevokeAllOther,
                                enabled = !state.isRevokingAll && state.revokingDeviceIds.isEmpty(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 50.dp),
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(1.dp, GrandSoniqError.copy(alpha = 0.40f)),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = GrandSoniqError.copy(alpha = 0.10f),
                                    contentColor = GrandSoniqError
                                )
                            ) {
                                if (state.isRevokingAll) {
                                    CircularProgressIndicator(
                                        color = GrandSoniqError,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(18.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = GrandSoniqIcons.Logout,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.devices_revoke_all_cta),
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    item(key = "security_note") {
                        Text(
                            text = stringResource(R.string.devices_remote_note),
                            color = GrandSoniqTextMuted,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }

        DeviceSessionsTopBar(
            title = stringResource(R.string.devices_title),
            headerAlpha = headerAlpha,
            showRefresh = state.isSignedIn,
            isRefreshing = state.isRefreshing,
            onBack = onBack,
            onRefresh = onRefresh,
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }

    state.pendingRevokeDevice?.let { target ->
        val deviceLabel = resolveDeviceDisplayName(target)
        AlertDialog(
            onDismissRequest = onDismissRevokeDevice,
            containerColor = GrandSoniqPanel,
            title = {
                Text(
                    text = stringResource(R.string.devices_revoke_single_dialog_title),
                    color = GrandSoniqTextPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.devices_revoke_single_dialog_body, deviceLabel),
                    color = GrandSoniqTextMuted,
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                TextButton(onClick = onConfirmRevokeDevice) {
                    Text(
                        text = stringResource(R.string.devices_revoke_confirm_cta),
                        color = GrandSoniqError,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissRevokeDevice) {
                    Text(
                        text = stringResource(R.string.common_cancel),
                        color = GrandSoniqTextPrimary
                    )
                }
            }
        )
    }

    if (state.showRevokeAllConfirm) {
        AlertDialog(
            onDismissRequest = onDismissRevokeAllOther,
            containerColor = GrandSoniqPanel,
            title = {
                Text(
                    text = stringResource(R.string.devices_revoke_all_dialog_title),
                    color = GrandSoniqTextPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = stringResource(
                        R.string.devices_revoke_all_dialog_body,
                        state.otherDevices.size
                    ),
                    color = GrandSoniqTextMuted,
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                TextButton(onClick = onConfirmRevokeAllOther) {
                    Text(
                        text = stringResource(R.string.devices_revoke_all_confirm_cta),
                        color = GrandSoniqError,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissRevokeAllOther) {
                    Text(
                        text = stringResource(R.string.common_cancel),
                        color = GrandSoniqTextPrimary
                    )
                }
            }
        )
    }
}

@Composable
private fun DeviceSessionsTopBar(
    title: String,
    headerAlpha: Float,
    showRefresh: Boolean,
    isRefreshing: Boolean,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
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
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (showRefresh) {
                IconButton(onClick = onRefresh, enabled = !isRefreshing) {
                    if (isRefreshing) {
                        CircularProgressIndicator(
                            color = GrandSoniqAccent,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Icon(
                            imageVector = GrandSoniqIcons.Refresh,
                            contentDescription = stringResource(R.string.common_retry),
                            tint = GrandSoniqTextPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DevicesSummaryCard(
    totalCount: Int,
    otherCount: Int
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        GrandSoniqAccent.copy(alpha = 0.14f),
                        GrandSoniqPanel.copy(alpha = 0.94f)
                    )
                )
            )
            .border(1.dp, GrandSoniqAccent.copy(alpha = 0.25f), RoundedCornerShape(22.dp))
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(GrandSoniqAccent.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = GrandSoniqIcons.Security,
                contentDescription = null,
                tint = GrandSoniqAccent,
                modifier = Modifier.size(22.dp)
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = stringResource(R.string.devices_summary_title, totalCount),
                color = GrandSoniqTextPrimary,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = if (otherCount > 0) {
                    stringResource(R.string.devices_summary_with_others, otherCount)
                } else {
                    stringResource(R.string.devices_summary_only_current)
                },
                color = GrandSoniqTextMuted,
                fontSize = 12.5.sp,
                lineHeight = 17.sp
            )
        }
    }
}

@Composable
private fun SectionHeaderLabel(text: String) {
    val locale = LocalConfiguration.current.locales[0] ?: Locale.ROOT
    Text(
        text = text.uppercase(locale),
        color = GrandSoniqTextMuted,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.7.sp,
        modifier = Modifier.padding(horizontal = 6.dp)
    )
}

@Composable
private fun DeviceSessionCard(
    device: DeviceSession,
    isRevoking: Boolean,
    onRevokeClick: (() -> Unit)?
) {
    val deviceLabel = resolveDeviceDisplayName(device)
    val platformIcon = if (device.platform.equals(DeviceSession.PLATFORM_WEB, ignoreCase = true)) {
        GrandSoniqIcons.Public
    } else {
        GrandSoniqIcons.Phone
    }
    val iconTint = if (device.isCurrentDevice) GrandSoniqAccent else Color(0xFF93C5FD)
    val metaLine = buildList {
        if (device.osVersion.isNotBlank()) add(device.osVersion)
        if (device.appVersion.isNotBlank()) add("v${device.appVersion}")
    }.joinToString(" · ").ifBlank {
        when (device.platform.lowercase(Locale.ROOT)) {
            DeviceSession.PLATFORM_WEB -> stringResource(R.string.devices_platform_web)
            DeviceSession.PLATFORM_IOS -> stringResource(R.string.devices_platform_ios)
            else -> stringResource(R.string.devices_platform_android)
        }
    }
    val lastActiveLabel = formatDeviceTimestamp(device.lastActiveAt)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(GrandSoniqPanel.copy(alpha = 0.90f))
            .border(
                width = 1.dp,
                color = if (device.isCurrentDevice) GrandSoniqAccent.copy(alpha = 0.35f)
                else Color.White.copy(alpha = 0.07f),
                shape = RoundedCornerShape(20.dp)
            )
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(iconTint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = platformIcon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = deviceLabel,
                        color = GrandSoniqTextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (device.isCurrentDevice) {
                        Text(
                            text = stringResource(R.string.devices_badge_current),
                            color = GrandSoniqAccent,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(GrandSoniqAccent.copy(alpha = 0.16f))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = metaLine,
                    color = GrandSoniqTextMuted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (lastActiveLabel.isNotBlank()) {
                    Text(
                        text = stringResource(R.string.devices_last_active, lastActiveLabel),
                        color = GrandSoniqTextMuted,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (device.signedInAt > 0L) {
                    Text(
                        text = stringResource(
                            R.string.devices_signed_in_at,
                            formatDeviceTimestamp(device.signedInAt)
                        ),
                        color = GrandSoniqTextMuted.copy(alpha = 0.8f),
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (onRevokeClick != null) {
                OutlinedButton(
                    onClick = onRevokeClick,
                    enabled = !isRevoking,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, GrandSoniqError.copy(alpha = 0.38f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = GrandSoniqError.copy(alpha = 0.08f),
                        contentColor = GrandSoniqError
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    if (isRevoking) {
                        CircularProgressIndicator(
                            color = GrandSoniqError,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(14.dp)
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.common_sign_out),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyOtherDevicesCard() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(GrandSoniqPanel.copy(alpha = 0.72f))
            .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(20.dp))
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = GrandSoniqIcons.CheckCircle,
            contentDescription = null,
            tint = GrandSoniqAccent,
            modifier = Modifier.size(26.dp)
        )
        Text(
            text = stringResource(R.string.devices_no_other_devices),
            color = GrandSoniqTextPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun resolveDeviceDisplayName(device: DeviceSession): String =
    device.deviceName.ifBlank {
        when (device.platform.lowercase(Locale.ROOT)) {
            DeviceSession.PLATFORM_WEB -> stringResource(R.string.devices_platform_web)
            DeviceSession.PLATFORM_IOS -> stringResource(R.string.devices_platform_ios)
            else -> stringResource(R.string.devices_platform_android)
        }
    }

@Composable
private fun formatDeviceTimestamp(epochMs: Long): String {
    if (epochMs <= 0L) return ""
    val locale = LocalConfiguration.current.locales[0] ?: Locale.ROOT
    return remember(epochMs, locale) {
        SimpleDateFormat("HH:mm · dd/MM/yyyy", locale).format(Date(epochMs))
    }
}

@Preview(name = "Thiết bị đăng nhập - Nhiều thiết bị", showBackground = true, widthDp = 390, heightDp = 820)
@Composable
private fun DeviceSessionsPreview() {
    val now = System.currentTimeMillis()
    GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
        DeviceSessionsScreen(
            state = DeviceSessionsUiState(
                isSignedIn = true,
                isLoading = false,
                devices = listOf(
                    DeviceSession(
                        deviceId = "android_1",
                        deviceName = "Samsung SM-S928B",
                        osVersion = "Android 15",
                        appVersion = "1.2.0",
                        platform = "android",
                        signedInAt = now - 86_400_000L * 3,
                        lastActiveAt = now - 120_000L,
                        isCurrentDevice = true
                    ),
                    DeviceSession(
                        deviceId = "android_2",
                        deviceName = "Xiaomi 14 Pro",
                        osVersion = "Android 14",
                        appVersion = "1.1.9",
                        platform = "android",
                        signedInAt = now - 86_400_000L * 10,
                        lastActiveAt = now - 3_600_000L * 5,
                        isCurrentDevice = false
                    ),
                    DeviceSession(
                        deviceId = "web_1",
                        deviceName = "Chrome trên Windows",
                        osVersion = "Windows 11",
                        platform = "web",
                        signedInAt = now - 86_400_000L * 15,
                        lastActiveAt = now - 86_400_000L * 2,
                        isCurrentDevice = false
                    )
                )
            ),
            onBack = {},
            onRefresh = {},
            onOpenAuth = {},
            onRequestRevokeDevice = {},
            onDismissRevokeDevice = {},
            onConfirmRevokeDevice = {},
            onRequestRevokeAllOther = {},
            onDismissRevokeAllOther = {},
            onConfirmRevokeAllOther = {}
        )
    }
}

@Preview(name = "Thiết bị đăng nhập - Chỉ 1 thiết bị", showBackground = true, widthDp = 390, heightDp = 640)
@Composable
private fun DeviceSessionsOnlyCurrentPreview() {
    val now = System.currentTimeMillis()
    GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
        DeviceSessionsScreen(
            state = DeviceSessionsUiState(
                isSignedIn = true,
                isLoading = false,
                devices = listOf(
                    DeviceSession(
                        deviceId = "android_1",
                        deviceName = "Google Pixel 8",
                        osVersion = "Android 15",
                        appVersion = "1.2.0",
                        platform = "android",
                        signedInAt = now - 86_400_000L,
                        lastActiveAt = now,
                        isCurrentDevice = true
                    )
                )
            ),
            onBack = {},
            onRefresh = {},
            onOpenAuth = {},
            onRequestRevokeDevice = {},
            onDismissRevokeDevice = {},
            onConfirmRevokeDevice = {},
            onRequestRevokeAllOther = {},
            onDismissRevokeAllOther = {},
            onConfirmRevokeAllOther = {}
        )
    }
}
