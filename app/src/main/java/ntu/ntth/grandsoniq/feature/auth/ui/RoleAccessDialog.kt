package ntu.ntth.grandsoniq.feature.auth.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import ntu.ntth.grandsoniq.core.auth.AccountAccessSummary
import ntu.ntth.grandsoniq.core.auth.AppPermission
import ntu.ntth.grandsoniq.core.auth.DailyQuotaUsage
import ntu.ntth.grandsoniq.core.auth.PermissionCheckResult
import ntu.ntth.grandsoniq.core.auth.PermissionChecker
import ntu.ntth.grandsoniq.core.auth.QuotaType
import ntu.ntth.grandsoniq.core.auth.TierQuotaConfig
import ntu.ntth.grandsoniq.core.model.User
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqDivider
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqElevated
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqError
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqOnAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqPanel
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextMuted
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextPrimary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RoleAccessDialog(
    user: User?,
    tierConfig: TierQuotaConfig = TierQuotaConfig(),
    dailyUsage: DailyQuotaUsage = DailyQuotaUsage(),
    onDismiss: () -> Unit,
    onSwitchAccount: () -> Unit,
    onSignOut: () -> Unit,
    onTestSkip: () -> PermissionCheckResult = { PermissionChecker.check(user, AppPermission.SKIP_SONG, config = tierConfig, usage = dailyUsage) },
    onTestAiPlaylist: suspend () -> PermissionCheckResult = { PermissionChecker.check(user, AppPermission.GENERATE_AI_PLAYLIST, config = tierConfig, usage = dailyUsage) },
    onOpenGovernanceConsole: (() -> Unit)? = null,
    onAttemptSelfEscalation: suspend () -> Result<String>,
    onAttemptQuotaResetTamper: suspend () -> Result<String> = { Result.success("Chưa cấu hình kiểm thử server") }
) {
    val summary: AccountAccessSummary = remember(user, tierConfig) { PermissionChecker.summarize(user) }
    val skipQuota = remember(user, tierConfig, dailyUsage) {
        PermissionChecker.quotaStatus(user, QuotaType.SKIP_SONG, tierConfig, dailyUsage)
    }
    val aiQuota = remember(user, tierConfig, dailyUsage) {
        PermissionChecker.quotaStatus(user, QuotaType.AI_PLAYLIST, tierConfig, dailyUsage)
    }
    val coroutineScope = rememberCoroutineScope()
    var testResultBanner by remember(user) { mutableStateOf<Pair<Boolean, String>?>(null) }
    var isRunningRemoteCheck by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GrandSoniqPanel,
        titleContentColor = GrandSoniqTextPrimary,
        textContentColor = GrandSoniqTextPrimary,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Security,
                    contentDescription = null,
                    tint = GrandSoniqAccent,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = "Phân quyền & Hạn mức gói nghe",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 450.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = user?.displayName?.ifBlank { "Người dùng" } ?: "Khách (Guest)",
                    color = GrandSoniqTextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                if (!user?.email.isNullOrBlank()) {
                    Text(
                        text = user?.email.orEmpty(),
                        color = GrandSoniqTextMuted,
                        fontSize = 12.sp
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val tierLabel = when {
                        summary.isPremiumExpired -> "Gói: Premium (Hết hạn → Free)"
                        else -> "Gói: ${summary.effectiveTier.displayName}"
                    }
                    AccessBadgeChip(
                        text = tierLabel,
                        container = if (summary.hasEffectivePremium) GrandSoniqAccent else GrandSoniqElevated,
                        content = if (summary.hasEffectivePremium) GrandSoniqOnAccent else GrandSoniqTextPrimary
                    )
                    if (summary.adminRoles.isEmpty()) {
                        AccessBadgeChip(
                            text = "Vai trò: Người nghe (Mặc định)",
                            container = GrandSoniqElevated,
                            content = GrandSoniqTextMuted
                        )
                    } else {
                        summary.adminRoles.forEach { role ->
                            AccessBadgeChip(
                                text = "Role: ${role.displayName}",
                                container = Color(0xFF283A21),
                                content = GrandSoniqAccent
                            )
                        }
                    }
                    summary.representedPublishers.forEach { pub ->
                        AccessBadgeChip(
                            text = "Publisher: ${pub.name} (${pub.status.displayName})",
                            container = if (pub.isActive) Color(0xFF1E3228) else GrandSoniqError.copy(alpha = 0.2f),
                            content = if (pub.isActive) GrandSoniqAccent else GrandSoniqError
                        )
                    }
                    if (summary.isLocked) {
                        AccessBadgeChip(
                            text = "Bị khóa",
                            container = GrandSoniqError.copy(alpha = 0.22f),
                            content = GrandSoniqError
                        )
                    }
                }

                // Hạn mức ngày + Config từ Firebase
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(GrandSoniqElevated)
                        .padding(10.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = if (tierConfig.isFromServer) {
                                "Chính sách gói (tier_policies): Firebase Realtime (v${tierConfig.version})"
                            } else {
                                "Chính sách gói (tier_policies): Cache / Mặc định"
                            },
                            color = GrandSoniqAccent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Preview Free/Guest: ${tierConfig.freePreviewSeconds}s · Chất lượng Free: ${tierConfig.freeAllowedQualities.joinToString { it.label }}",
                            color = GrandSoniqTextMuted,
                            fontSize = 11.sp
                        )
                        Text(
                            text = "Free Music DNA: ${if (tierConfig.freeCanUseMusicDna) "Có" else "Không"} · Tạo Live Jam Free: ${if (tierConfig.freeCanCreateLiveJam) "Có" else "Không"}",
                            color = GrandSoniqTextMuted,
                            fontSize = 11.sp
                        )
                        Text(
                            text = "Skip hôm nay (${skipQuota.dateKey}): ${skipQuota.usedToday}/${skipQuota.dailyLimit?.toString() ?: "∞"}",
                            color = GrandSoniqTextPrimary,
                            fontSize = 12.sp
                        )
                        Text(
                            text = "AI Playlist hôm nay: ${aiQuota.usedToday}/${aiQuota.dailyLimit ?: 0}",
                            color = GrandSoniqTextPrimary,
                            fontSize = 12.sp
                        )
                    }
                }

                if (summary.isLocked) {
                    WarningCallout(
                        text = "Tài khoản đang bị khóa${summary.lockReason.takeIf { it.isNotBlank() }?.let { ": $it" }.orEmpty()}. Mọi thao tác bị từ chối."
                    )
                } else if (summary.isPremiumExpired) {
                    WarningCallout(
                        text = "Gói Premium đã hết hạn. Quyền nghe tự động hạ về Free (bị giới hạn Skip, chất lượng chuẩn, không tải Offline)."
                    )
                }

                testResultBanner?.let { (allowed, msg) ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (allowed) GrandSoniqAccent.copy(alpha = 0.14f)
                                else GrandSoniqError.copy(alpha = 0.14f)
                            )
                            .border(
                                1.dp,
                                if (allowed) GrandSoniqAccent else GrandSoniqError,
                                RoundedCornerShape(10.dp)
                            )
                            .padding(10.dp)
                    ) {
                        Text(
                            text = msg,
                            color = if (allowed) GrandSoniqAccent else GrandSoniqError,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                // Nút thử tiêu thụ quota thật
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val res = onTestSkip()
                            testResultBanner = when (res) {
                                PermissionCheckResult.Allowed ->
                                    true to "Skip hợp lệ! Đã ghi nhận lượt bỏ qua hôm nay."
                                is PermissionCheckResult.Denied ->
                                    false to res.message
                            }
                        },
                        enabled = !isRunningRemoteCheck,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Thử Skip (-1)", fontSize = 11.sp, color = GrandSoniqTextPrimary)
                    }
                    OutlinedButton(
                        onClick = {
                            isRunningRemoteCheck = true
                            coroutineScope.launch {
                                val res = onTestAiPlaylist()
                                testResultBanner = when (res) {
                                    PermissionCheckResult.Allowed ->
                                        true to "Tạo AI Playlist hợp lệ! Đã trừ 1 lượt hôm nay."
                                    is PermissionCheckResult.Denied ->
                                        false to res.message
                                }
                                isRunningRemoteCheck = false
                            }
                        },
                        enabled = !isRunningRemoteCheck,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Thử AI Playlist (-1)", fontSize = 11.sp, color = GrandSoniqTextPrimary)
                    }
                }

                HorizontalDivider(color = GrandSoniqDivider)

                Text(
                    text = "Quyền theo Gói nghe (chạm để kiểm tra)",
                    color = GrandSoniqAccent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                AppPermission.entries.filterNot { it.isAdminScoped }.forEach { permission ->
                    val check = PermissionChecker.check(
                        user = user,
                        permission = permission,
                        config = tierConfig,
                        usage = dailyUsage
                    )
                    PermissionCheckRow(
                        permission = permission,
                        result = check,
                        onClick = {
                            testResultBanner = when (check) {
                                PermissionCheckResult.Allowed ->
                                    true to "Hợp lệ: ${permission.title}"
                                is PermissionCheckResult.Denied ->
                                    false to check.message
                            }
                        }
                    )
                }

                HorizontalDivider(color = GrandSoniqDivider)

                Text(
                    text = "Quyền theo Vai trò quản trị (tách biệt gói nghe)",
                    color = GrandSoniqAccent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                AppPermission.entries.filter { it.isAdminScoped }.forEach { permission ->
                    val check = PermissionChecker.check(
                        user = user,
                        permission = permission,
                        config = tierConfig,
                        usage = dailyUsage
                    )
                    PermissionCheckRow(
                        permission = permission,
                        result = check,
                        onClick = {
                            testResultBanner = when (check) {
                                PermissionCheckResult.Allowed ->
                                    true to "Hợp lệ: ${permission.title}"
                                is PermissionCheckResult.Denied ->
                                    false to check.message
                            }
                        }
                    )
                }

                Spacer(Modifier.height(2.dp))
                OutlinedButton(
                    onClick = {
                        if (!isRunningRemoteCheck) {
                            isRunningRemoteCheck = true
                            coroutineScope.launch {
                                val res = onAttemptSelfEscalation()
                                testResultBanner = res.fold(
                                    onSuccess = { msg -> true to msg },
                                    onFailure = { err -> false to (err.localizedMessage ?: "Bị từ chối") }
                                )
                                isRunningRemoteCheck = false
                            }
                        }
                    },
                    enabled = !isRunningRemoteCheck,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Test chặn tự gán Premium / Admin (Server)",
                        color = GrandSoniqTextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                OutlinedButton(
                    onClick = {
                        if (!isRunningRemoteCheck) {
                            isRunningRemoteCheck = true
                            coroutineScope.launch {
                                val res = onAttemptQuotaResetTamper()
                                testResultBanner = res.fold(
                                    onSuccess = { msg -> true to msg },
                                    onFailure = { err -> false to (err.localizedMessage ?: "Bị từ chối") }
                                )
                                isRunningRemoteCheck = false
                            }
                        }
                    },
                    enabled = !isRunningRemoteCheck,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Test chặn vượt / reset hạn mức ngày (Server)",
                        color = GrandSoniqTextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (onOpenGovernanceConsole != null) {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onOpenGovernanceConsole()
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Mở Bảng điều khiển Quản trị",
                            color = GrandSoniqAccent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onDismiss()
                    onSwitchAccount()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = GrandSoniqAccent,
                    contentColor = GrandSoniqOnAccent
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Text("Đổi tài khoản demo", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (user != null) {
                    TextButton(onClick = {
                        onSignOut()
                        onDismiss()
                    }) {
                        Text("Đăng xuất", color = GrandSoniqError, fontSize = 13.sp)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Đóng", color = GrandSoniqTextMuted, fontSize = 13.sp)
                }
            }
        }
    )
}

@Composable
private fun AccessBadgeChip(
    text: String,
    container: Color,
    content: Color
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(container)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            color = content,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun WarningCallout(text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(GrandSoniqError.copy(alpha = 0.14f))
            .padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Outlined.WarningAmber,
            contentDescription = null,
            tint = GrandSoniqError,
            modifier = Modifier.size(18.dp)
        )
        Text(text = text, color = GrandSoniqError, fontSize = 12.sp)
    }
}

@Composable
private fun PermissionCheckRow(
    permission: AppPermission,
    result: PermissionCheckResult,
    onClick: () -> Unit
) {
    val allowed = result.isAllowed
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(GrandSoniqElevated)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = if (allowed) Icons.Outlined.CheckCircle else Icons.Outlined.Lock,
            contentDescription = null,
            tint = if (allowed) GrandSoniqAccent else GrandSoniqTextMuted,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = permission.title,
            color = if (allowed) GrandSoniqTextPrimary else GrandSoniqTextMuted,
            fontSize = 12.sp,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = if (allowed) "Cho phép" else "Chặn",
            color = if (allowed) GrandSoniqAccent else GrandSoniqError,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}
