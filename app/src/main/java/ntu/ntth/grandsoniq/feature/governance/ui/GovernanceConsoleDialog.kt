package ntu.ntth.grandsoniq.feature.governance.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import ntu.ntth.grandsoniq.core.auth.AdminRole
import ntu.ntth.grandsoniq.core.auth.AppPermission
import ntu.ntth.grandsoniq.core.auth.PermissionChecker
import ntu.ntth.grandsoniq.core.auth.TierQuotaConfig
import ntu.ntth.grandsoniq.core.model.ArtistAnalyticsSummary
import ntu.ntth.grandsoniq.core.model.AuditLogEntry
import ntu.ntth.grandsoniq.core.model.CatalogSubmission
import ntu.ntth.grandsoniq.core.model.ContentReport
import ntu.ntth.grandsoniq.core.model.HomeBanner
import ntu.ntth.grandsoniq.core.model.ReportStatus
import ntu.ntth.grandsoniq.core.model.User
import ntu.ntth.grandsoniq.feature.governance.data.AdminGovernanceService
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqDivider
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqElevated
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqError
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqOnAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqPanel
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextMuted
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextPrimary

private enum class GovernanceTab(val label: String) {
    ARTIST("Artist"),
    EDITOR("Editor"),
    ADMIN("Admin")
}

/**
 * Bảng điều khiển quản trị cho phép kiểm thử trực tiếp 3 vai trò Artist / Editor / Admin
 * cùng nguyên tắc quyền tối thiểu (Artist chỉ sửa của mình, Editor không tự nâng Admin).
 */
@Composable
fun GovernanceConsoleDialog(
    user: User?,
    tierConfig: TierQuotaConfig,
    governanceService: AdminGovernanceService,
    onDismiss: () -> Unit
) {
    val summary = remember(user) { PermissionChecker.summarize(user) }
    val initialTab = when {
        AdminRole.ADMIN in summary.adminRoles -> GovernanceTab.ADMIN
        AdminRole.EDITOR in summary.adminRoles -> GovernanceTab.EDITOR
        else -> GovernanceTab.ARTIST
    }
    var selectedTab by remember(user?.uid) { mutableStateOf(initialTab) }
    var isBusy by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    val scope = rememberCoroutineScope()

    var analytics by remember { mutableStateOf<ArtistAnalyticsSummary?>(null) }
    var submissions by remember { mutableStateOf<List<CatalogSubmission>>(emptyList()) }
    var banners by remember { mutableStateOf<List<HomeBanner>>(emptyList()) }
    var reports by remember { mutableStateOf<List<ContentReport>>(emptyList()) }
    var managedUsers by remember { mutableStateOf<List<User>>(emptyList()) }
    var auditLogs by remember { mutableStateOf<List<AuditLogEntry>>(emptyList()) }
    var refreshNonce by remember { mutableIntStateOf(0) }

    LaunchedEffect(selectedTab, user?.uid, refreshNonce) {
        isBusy = true
        when (selectedTab) {
            GovernanceTab.ARTIST -> {
                if (PermissionChecker.check(user, AppPermission.VIEW_OWN_ARTIST_ANALYTICS).isAllowed) {
                    governanceService.loadMyArtistAnalytics()
                        .onSuccess { analytics = it }
                        .onFailure { statusMessage = false to (it.localizedMessage ?: "Không tải được thống kê") }
                } else {
                    analytics = null
                }
            }
            GovernanceTab.EDITOR -> {
                if (PermissionChecker.check(user, AppPermission.REVIEW_SUBMISSIONS).isAllowed) {
                    governanceService.loadPendingSubmissions().onSuccess { submissions = it }
                    governanceService.loadHomeBanners().onSuccess { banners = it }
                    governanceService.loadContentReports().onSuccess { reports = it }
                } else {
                    submissions = emptyList()
                    banners = emptyList()
                    reports = emptyList()
                }
            }
            GovernanceTab.ADMIN -> {
                if (PermissionChecker.check(user, AppPermission.MANAGE_USERS_AND_ROLES).isAllowed) {
                    governanceService.loadManagedUsers().onSuccess { managedUsers = it }
                    governanceService.loadAuditLogs().onSuccess { auditLogs = it }
                } else {
                    managedUsers = emptyList()
                    auditLogs = emptyList()
                }
            }
        }
        isBusy = false
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GrandSoniqPanel,
        titleContentColor = GrandSoniqTextPrimary,
        textContentColor = GrandSoniqTextPrimary,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Bảng quản trị RBAC (Artist / Editor / Admin)",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GovernanceTab.entries.forEach { tab ->
                        val active = tab == selectedTab
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) GrandSoniqAccent else GrandSoniqElevated)
                                .clickable {
                                    selectedTab = tab
                                    statusMessage = null
                                }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tab.label,
                                color = if (active) GrandSoniqOnAccent else GrandSoniqTextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                statusMessage?.let { (ok, msg) ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (ok) GrandSoniqAccent.copy(alpha = 0.14f) else GrandSoniqError.copy(alpha = 0.14f))
                            .border(1.dp, if (ok) GrandSoniqAccent else GrandSoniqError, RoundedCornerShape(10.dp))
                            .padding(10.dp)
                    ) {
                        Text(
                            text = msg,
                            color = if (ok) GrandSoniqAccent else GrandSoniqError,
                            fontSize = 12.sp
                        )
                    }
                }

                if (isBusy) {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = GrandSoniqAccent)
                    }
                }

                when (selectedTab) {
                    GovernanceTab.ARTIST -> ArtistGovernanceSection(
                        user = user,
                        analytics = analytics,
                        onUpdateBio = { artistId, bio ->
                            scope.launch {
                                governanceService.updateOwnArtistProfile(artistId, bio)
                                    .onSuccess {
                                        statusMessage = true to "Đã cập nhật hồ sơ nghệ sĩ $artistId"
                                        refreshNonce++
                                    }
                                    .onFailure { statusMessage = false to (it.localizedMessage ?: "Bị từ chối") }
                            }
                        },
                        onSubmitDemoSong = { artistId, title ->
                            scope.launch {
                                governanceService.submitSongForReview(
                                    artistId = artistId,
                                    title = title,
                                    genre = "V-Pop",
                                    audioUrl = "https://example.com/demo-pending.mp3",
                                    coverUrl = ""
                                )
                                    .onSuccess { songId ->
                                        statusMessage = true to "Đã gửi bài ($songId) ở trạng thái Chờ duyệt (pending_review)"
                                        refreshNonce++
                                    }
                                    .onFailure { statusMessage = false to (it.localizedMessage ?: "Bị từ chối") }
                            }
                        },
                        onTestEditOtherArtist = {
                            scope.launch {
                                governanceService.updateOwnArtistProfile("art_other_unauthorized", "Hack bio")
                                    .onSuccess { statusMessage = false to "CẢNH BÁO: Cần kiểm tra lại Rule!" }
                                    .onFailure { statusMessage = true to "Chặn thành công: ${it.localizedMessage}" }
                            }
                        }
                    )

                    GovernanceTab.EDITOR -> EditorGovernanceSection(
                        user = user,
                        submissions = submissions,
                        banners = banners,
                        reports = reports,
                        onReview = { item, approve ->
                            scope.launch {
                                governanceService.reviewSubmission(
                                    type = item.type,
                                    targetId = item.id,
                                    approve = approve,
                                    note = if (approve) "Đạt tiêu chuẩn phát hành" else "Không đạt chất lượng"
                                )
                                    .onSuccess {
                                        statusMessage = true to "${if (approve) "Đã duyệt" else "Đã từ chối"} ${item.title}"
                                        refreshNonce++
                                    }
                                    .onFailure { statusMessage = false to (it.localizedMessage ?: "Bị từ chối") }
                            }
                        },
                        onCreateDemoBanner = {
                            scope.launch {
                                governanceService.upsertHomeBanner(
                                    HomeBanner(
                                        title = "Tuyển tập tuần mới",
                                        subtitle = "Biên tập viên đề xuất",
                                        targetType = "playlist",
                                        targetId = "pl_top_vpop",
                                        priority = 10,
                                        isActive = true
                                    )
                                )
                                    .onSuccess { id ->
                                        statusMessage = true to "Đã tạo banner trang chủ ($id)"
                                        refreshNonce++
                                    }
                                    .onFailure { statusMessage = false to (it.localizedMessage ?: "Bị từ chối") }
                            }
                        },
                        onResolveReport = { rep ->
                            scope.launch {
                                governanceService.handleContentReport(
                                    reportId = rep.id,
                                    status = ReportStatus.RESOLVED,
                                    resolutionNote = "Đã kiểm duyệt xử lý"
                                )
                                    .onSuccess {
                                        statusMessage = true to "Đã xử lý báo cáo ${rep.id}"
                                        refreshNonce++
                                    }
                                    .onFailure { statusMessage = false to (it.localizedMessage ?: "Bị từ chối") }
                            }
                        }
                    )

                    GovernanceTab.ADMIN -> AdminGovernanceSection(
                        user = user,
                        tierConfig = tierConfig,
                        managedUsers = managedUsers,
                        auditLogs = auditLogs,
                        onToggleLock = { target ->
                            scope.launch {
                                val nextLocked = target.accountStatus != "locked"
                                governanceService.setAccountLocked(
                                    targetUid = target.uid,
                                    locked = nextLocked,
                                    reason = if (nextLocked) "Khóa kiểm thử bởi Admin" else ""
                                )
                                    .onSuccess {
                                        statusMessage = true to "${if (nextLocked) "Đã khóa" else "Đã mở khóa"} ${target.email}"
                                        refreshNonce++
                                    }
                                    .onFailure { statusMessage = false to (it.localizedMessage ?: "Bị từ chối") }
                            }
                        },
                        onUpdateSkipLimit = { newSkipLimit ->
                            scope.launch {
                                governanceService.updateTierQuotaConfig(
                                    tierConfig.copy(freeDailySkipLimit = newSkipLimit)
                                )
                                    .onSuccess {
                                        statusMessage = true to "Đã cập nhật freeDailySkipLimit = $newSkipLimit trên Firestore"
                                        refreshNonce++
                                    }
                                    .onFailure { statusMessage = false to (it.localizedMessage ?: "Bị từ chối") }
                            }
                        }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(
                    containerColor = GrandSoniqAccent,
                    contentColor = GrandSoniqOnAccent
                )
            ) {
                Text("Đóng", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = { refreshNonce++ }) {
                Text("Tải lại", color = GrandSoniqTextMuted)
            }
        }
    )
}

@Composable
private fun ArtistGovernanceSection(
    user: User?,
    analytics: ArtistAnalyticsSummary?,
    onUpdateBio: (String, String) -> Unit,
    onSubmitDemoSong: (String, String) -> Unit,
    onTestEditOtherArtist: () -> Unit
) {
    val canArtist = PermissionChecker.check(user, AppPermission.VIEW_OWN_ARTIST_ANALYTICS)
    if (!canArtist.isAllowed) {
        RoleGateNotice((canArtist as ntu.ntth.grandsoniq.core.auth.PermissionCheckResult.Denied).message)
    } else {
        val ownArtistId = user?.managedArtistIds?.firstOrNull().orEmpty()
        var bioDraft by remember(ownArtistId) { mutableStateOf("Nghệ sĩ chính thức trên GrandSoniq") }
        var songTitleDraft by remember { mutableStateOf("Single Mới (Demo Artist)") }

        analytics?.let { stats ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(GrandSoniqElevated)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text("Thống kê sở hữu: ${stats.artistName}", color = GrandSoniqAccent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text("Lượt nghe tổng: ${stats.totalSongPlays} · Người theo dõi: ${stats.followerCount}", fontSize = 12.sp)
                Text("Bài hát: ${stats.totalSongs} (Đã duyệt: ${stats.approvedSongs} · Chờ duyệt: ${stats.pendingSongs}) · Album: ${stats.totalAlbums}", fontSize = 11.sp, color = GrandSoniqTextMuted)
            }
        }

        if (ownArtistId.isNotBlank()) {
            OutlinedTextField(
                value = bioDraft,
                onValueChange = { bioDraft = it },
                label = { Text("Tiểu sử nghệ sĩ ($ownArtistId)", fontSize = 12.sp) },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedButton(
                onClick = { onUpdateBio(ownArtistId, bioDraft) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Lưu hồ sơ nghệ sĩ của mình", fontSize = 12.sp)
            }

            HorizontalDivider(color = GrandSoniqDivider)

            OutlinedTextField(
                value = songTitleDraft,
                onValueChange = { songTitleDraft = it },
                label = { Text("Gửi bài hát mới chờ Editor duyệt", fontSize = 12.sp) },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedButton(
                onClick = { onSubmitDemoSong(ownArtistId, songTitleDraft) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Đăng bài hát mới (Pending Review)", fontSize = 12.sp)
            }
        }
    }

    OutlinedButton(onClick = onTestEditOtherArtist, modifier = Modifier.fillMaxWidth()) {
        Text("Test chặn Artist sửa nghệ sĩ khác", fontSize = 12.sp, color = GrandSoniqError)
    }
}

@Composable
private fun EditorGovernanceSection(
    user: User?,
    submissions: List<CatalogSubmission>,
    banners: List<HomeBanner>,
    reports: List<ContentReport>,
    onReview: (CatalogSubmission, Boolean) -> Unit,
    onCreateDemoBanner: () -> Unit,
    onResolveReport: (ContentReport) -> Unit
) {
    val canEdit = PermissionChecker.check(user, AppPermission.REVIEW_SUBMISSIONS)
    if (!canEdit.isAllowed) {
        RoleGateNotice((canEdit as ntu.ntth.grandsoniq.core.auth.PermissionCheckResult.Denied).message)
        return
    }

    Text("Bài gửi chờ duyệt (${submissions.size})", color = GrandSoniqAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    submissions.take(4).forEach { item ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(GrandSoniqElevated)
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(item.title, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text("${item.type} · ${item.moderationStatus.displayName}", fontSize = 10.sp, color = GrandSoniqTextMuted)
            }
            TextButton(onClick = { onReview(item, true) }, contentPadding = PaddingValues(4.dp)) {
                Text("Duyệt", color = GrandSoniqAccent, fontSize = 11.sp)
            }
            TextButton(onClick = { onReview(item, false) }, contentPadding = PaddingValues(4.dp)) {
                Text("Từ chối", color = GrandSoniqError, fontSize = 11.sp)
            }
        }
    }

    HorizontalDivider(color = GrandSoniqDivider)
    Text("Banner trang chủ (${banners.size})", color = GrandSoniqAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    OutlinedButton(onClick = onCreateDemoBanner, modifier = Modifier.fillMaxWidth()) {
        Text("Thêm / Cập nhật Banner trang chủ", fontSize = 12.sp)
    }

    HorizontalDivider(color = GrandSoniqDivider)
    Text("Báo cáo vi phạm (${reports.size})", color = GrandSoniqAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    reports.take(3).forEach { rep ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(GrandSoniqElevated)
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("${rep.targetType}: ${rep.targetId}", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text("${rep.reason} · ${rep.status.displayName}", fontSize = 10.sp, color = GrandSoniqTextMuted)
            }
            TextButton(onClick = { onResolveReport(rep) }) {
                Text("Xử lý", color = GrandSoniqAccent, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun AdminGovernanceSection(
    user: User?,
    tierConfig: TierQuotaConfig,
    managedUsers: List<User>,
    auditLogs: List<AuditLogEntry>,
    onToggleLock: (User) -> Unit,
    onUpdateSkipLimit: (Int) -> Unit
) {
    val canAdmin = PermissionChecker.check(user, AppPermission.MANAGE_USERS_AND_ROLES)
    if (!canAdmin.isAllowed) {
        RoleGateNotice((canAdmin as ntu.ntth.grandsoniq.core.auth.PermissionCheckResult.Denied).message)
        return
    }

    var skipLimitInput by remember(tierConfig.freeDailySkipLimit) {
        mutableStateOf(tierConfig.freeDailySkipLimit.toString())
    }

    OutlinedTextField(
        value = skipLimitInput,
        onValueChange = { skipLimitInput = it.filter { ch -> ch.isDigit() } },
        label = { Text("Giới hạn Skip Free / ngày (hiện tại ${tierConfig.freeDailySkipLimit})", fontSize = 11.sp) },
        modifier = Modifier.fillMaxWidth()
    )
    OutlinedButton(
        onClick = {
            skipLimitInput.toIntOrNull()?.let(onUpdateSkipLimit)
        },
        modifier = Modifier.fillMaxWidth()
    ) {
        Text("Lưu cấu hình hạn mức lên Firebase", fontSize = 12.sp)
    }

    HorizontalDivider(color = GrandSoniqDivider)
    Text("Quản lý tài khoản (${managedUsers.size})", color = GrandSoniqAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    managedUsers.take(6).forEach { target ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(GrandSoniqElevated)
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(target.email.ifBlank { target.uid }, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text(
                    "tier=${target.listeningTier} · roles=${target.adminRoles.joinToString()} · ${target.accountStatus}",
                    fontSize = 10.sp,
                    color = GrandSoniqTextMuted
                )
            }
            if (target.uid != user?.uid) {
                TextButton(onClick = { onToggleLock(target) }) {
                    Text(
                        text = if (target.accountStatus == "locked") "Mở khóa" else "Khóa",
                        color = if (target.accountStatus == "locked") GrandSoniqAccent else GrandSoniqError,
                        fontSize = 11.sp
                    )
                }
            }
        }
    }

    HorizontalDivider(color = GrandSoniqDivider)
    Text("Audit Logs gần nhất (${auditLogs.size})", color = GrandSoniqAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    auditLogs.take(5).forEach { log ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(GrandSoniqElevated)
                .padding(8.dp)
        ) {
            Text(log.action, color = GrandSoniqAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text("actor=${log.actorUid} -> ${log.targetType}:${log.targetId}", fontSize = 10.sp)
            if (log.summary.isNotBlank()) {
                Text(log.summary, fontSize = 10.sp, color = GrandSoniqTextMuted)
            }
        }
    }
}

@Composable
private fun RoleGateNotice(message: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(GrandSoniqError.copy(alpha = 0.14f))
            .padding(10.dp)
    ) {
        Text(text = message, color = GrandSoniqError, fontSize = 12.sp)
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF121212)
@Composable
private fun GovernanceConsoleDialogPreview() {
    val previewUser = User(
        uid = "admin_001",
        email = "admin@grandsoniq.com",
        listeningTier = "premium",
        adminRoles = listOf(AdminRole.ADMIN),
        accountStatus = "active"
    )

    val previewTierConfig = TierQuotaConfig(
        freeDailySkipLimit = 6
    )

    AdminGovernanceSection(
        user = previewUser,
        tierConfig = previewTierConfig,
        managedUsers = emptyList(),
        auditLogs = emptyList(),
        onToggleLock = {},
        onUpdateSkipLimit = {}
    )
}
