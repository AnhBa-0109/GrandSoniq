package ntu.ntth.grandsoniq.feature.privacy.ui

import android.content.Intent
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ntu.ntth.grandsoniq.core.auth.ListeningTier
import ntu.ntth.grandsoniq.core.model.AccountDeletionResult
import ntu.ntth.grandsoniq.core.model.PersonalDataExportResult
import ntu.ntth.grandsoniq.core.model.PersonalDataExportSummary
import ntu.ntth.grandsoniq.core.model.PersonalDataSecurityGuard
import ntu.ntth.grandsoniq.core.ui.GrandSoniqSnackbarHost
import ntu.ntth.grandsoniq.core.ui.showFeedback
import ntu.ntth.grandsoniq.feature.offline.data.StorageManager
import ntu.ntth.grandsoniq.feature.privacy.viewmodel.PersonalDataUiState
import ntu.ntth.grandsoniq.feature.privacy.viewmodel.PersonalDataViewModel
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqBackground
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqDivider
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqElevated
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqPanel
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextMuted
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextPrimary
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val DangerRed = Color(0xFFFF6B6B)

@Composable
fun PersonalDataRoute(
    onBack: () -> Unit,
    onOpenAuth: () -> Unit,
    onAccountDeletedDone: () -> Unit,
    viewModel: PersonalDataViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.feedbackMessage) {
        val msg = state.feedbackMessage ?: return@LaunchedEffect
        snackbarHostState.showFeedback(msg)
        viewModel.clearFeedback()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(GrandSoniqBackground)
    ) {
        PersonalDataScreen(
            state = state,
            onBack = onBack,
            onOpenAuth = onOpenAuth,
            onRequestExport = viewModel::requestPersonalDataExport,
            onOpenExportedFile = { result ->
                val uri = result.shareUriString.toUri()
                val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/json")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val shareFallback = Intent(Intent.ACTION_SEND).apply {
                    type = "application/json"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                runCatching {
                    context.startActivity(Intent.createChooser(viewIntent, "Mở tệp dữ liệu JSON"))
                }.onFailure {
                    runCatching {
                        context.startActivity(Intent.createChooser(shareFallback, "Lưu hoặc chia sẻ tệp JSON"))
                    }
                }
            },
            onShareExportedFile = { result ->
                val uri = result.shareUriString.toUri()
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/json"
                    putExtra(Intent.EXTRA_SUBJECT, "Dữ liệu cá nhân GrandSoniq (${result.fileName})")
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                runCatching {
                    context.startActivity(Intent.createChooser(sendIntent, "Chia sẻ tệp dữ liệu cá nhân"))
                }
            },
            onOpenDeleteDialog = viewModel::openDeleteIdentityDialog,
            onDismissDeleteDialog = viewModel::dismissDeleteIdentityDialog,
            onConfirmDeleteAccount = viewModel::confirmIdentityAndDeleteAccount,
            onFinishAfterDeletion = {
                viewModel.dismissDeletionResult()
                onAccountDeletedDone()
            }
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
fun PersonalDataScreen(
    state: PersonalDataUiState,
    onBack: () -> Unit,
    onOpenAuth: () -> Unit,
    onRequestExport: () -> Unit,
    onOpenExportedFile: (PersonalDataExportResult) -> Unit,
    onShareExportedFile: (PersonalDataExportResult) -> Unit,
    onOpenDeleteDialog: () -> Unit,
    onDismissDeleteDialog: () -> Unit,
    onConfirmDeleteAccount: (password: String, confirmationPhrase: String) -> Unit,
    onFinishAfterDeletion: () -> Unit,
    modifier: Modifier = Modifier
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
                text = "Quản lý dữ liệu cá nhân",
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
            // 1. Tài khoản sở hữu
            item {
                PrivacySection(title = "Tài khoản sở hữu") {
                    if (state.isSignedIn) {
                        PrivacyInfoRow(
                            title = state.ownerName.ifBlank { "Tài khoản GrandSoniq" },
                            subtitle = buildString {
                                if (state.ownerEmail.isNotBlank()) append("${state.ownerEmail}\n")
                                append("UID: ${state.ownerUid} · Gói ${state.listeningTier.displayName}")
                            }
                        )
                        PrivacyDivider()
                        PrivacyInfoRow(
                            title = "Quyền thao tác chính chủ",
                            subtitle = "Chỉ chủ tài khoản đang đăng nhập mới được yêu cầu xuất hoặc xóa dữ liệu của chính mình."
                        )
                    } else {
                        PrivacyActionRow(
                            title = "Chưa đăng nhập (Guest)",
                            subtitle = "Nhấn để đăng nhập đúng tài khoản sở hữu trước khi xuất hoặc xóa dữ liệu",
                            onClick = onOpenAuth
                        )
                    }
                }
            }

            // 2. Xuất dữ liệu cá nhân
            item {
                PrivacySection(title = "Xuất dữ liệu cá nhân") {
                    PrivacyInfoRow(
                        title = "Dữ liệu trong bản sao (.JSON)",
                        subtitle = "Hồ sơ tài khoản · Playlist sở hữu & cộng tác · Danh sách yêu thích · Danh sách theo dõi · Cài đặt đồng bộ & thiết bị"
                    )
                    PrivacyDivider()
                    PrivacyActionRow(
                        title = "Yêu cầu xuất dữ liệu cá nhân",
                        subtitle = if (state.isExporting) {
                            "Đang tổng hợp và tạo tệp tải xuống..."
                        } else {
                            "Tạo tệp JSON lưu vào thư mục Downloads/GrandSoniq"
                        },
                        enabled = state.isSignedIn && !state.isExporting && !state.isDeletingAccount,
                        isLoading = state.isExporting,
                        trailingLabel = if (state.isSignedIn) "Xuất" else null,
                        onClick = onRequestExport
                    )

                    state.exportResult?.let { result ->
                        val exportedTimeText = remember(result.exportedAtMillis) {
                            SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
                                .format(Date(result.exportedAtMillis))
                        }
                        PrivacyDivider()
                        PrivacyInfoRow(
                            title = "Tệp đã tạo: ${result.fileName}",
                            subtitle = "${StorageManager.formatSize(result.fileSizeBytes)} · Lưu tại ${result.displayLocation}\n" +
                                "Lúc $exportedTimeText · ${result.summary.playlistCount} playlist, " +
                                "${result.summary.favoriteSongCount} bài thích, " +
                                "${result.summary.followingArtistCount + result.summary.followingUserCount} theo dõi",
                            titleColor = GrandSoniqAccent
                        )
                        PrivacyDivider()
                        PrivacyActionRow(
                            title = "Mở tệp dữ liệu đã xuất",
                            subtitle = "Xem trực tiếp hoặc lưu bằng ứng dụng quản lý tệp",
                            onClick = { onOpenExportedFile(result) }
                        )
                        PrivacyDivider()
                        PrivacyActionRow(
                            title = "Chia sẻ / Lưu sang nơi khác",
                            subtitle = "Gửi tệp JSON qua các ứng dụng trên thiết bị",
                            onClick = { onShareExportedFile(result) }
                        )
                    }
                }
            }

            // 3. Xóa tài khoản & Chính sách xử lý
            item {
                PrivacySection(title = "Xóa tài khoản & Chính sách") {
                    PrivacyInfoRow(
                        title = "Dữ liệu bị xóa trên máy chủ",
                        subtitle = "${state.deletionPolicyInfo.firestoreDeletionNote}\n" +
                            "${state.deletionPolicyInfo.storageDeletionNote}\n" +
                            state.deletionPolicyInfo.authDeletionNote
                    )
                    PrivacyDivider()
                    PrivacyInfoRow(
                        title = "Xử lý đăng ký đang hoạt động",
                        subtitle = state.deletionPolicyInfo.activeSubscriptionPolicyNote
                    )
                    PrivacyDivider()
                    PrivacyInfoRow(
                        title = "Nghĩa vụ lưu giữ dữ liệu pháp lý",
                        subtitle = state.deletionPolicyInfo.legalRetentionPolicyNote
                    )
                    PrivacyDivider()
                    PrivacyActionRow(
                        title = "Yêu cầu xóa tài khoản vĩnh viễn",
                        subtitle = "Xác nhận danh tính trước khi xử lý qua Cloud Functions máy chủ",
                        titleColor = if (state.isSignedIn) DangerRed else GrandSoniqTextMuted,
                        enabled = state.isSignedIn && !state.isDeletingAccount && !state.isExporting,
                        trailingLabel = if (state.isSignedIn) "Xóa" else null,
                        trailingColor = DangerRed,
                        onClick = onOpenDeleteDialog
                    )
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (state.showDeleteIdentityDialog) {
        IdentityVerificationDeleteDialog(
            state = state,
            onDismiss = onDismissDeleteDialog,
            onConfirm = onConfirmDeleteAccount
        )
    }

    state.deletionResult?.let { result ->
        AccountDeletionResultDialog(
            result = result,
            onConfirm = onFinishAfterDeletion
        )
    }
}

@Composable
private fun PrivacySection(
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
private fun PrivacyDivider() {
    HorizontalDivider(
        color = GrandSoniqDivider,
        modifier = Modifier.padding(horizontal = 14.dp)
    )
}

@Composable
private fun PrivacyInfoRow(
    title: String,
    subtitle: String,
    titleColor: Color = GrandSoniqTextPrimary
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = title,
            color = titleColor,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subtitle,
            color = GrandSoniqTextMuted,
            fontSize = 12.sp,
            lineHeight = 17.sp
        )
    }
}

@Composable
private fun PrivacyActionRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    titleColor: Color = GrandSoniqTextPrimary,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    trailingLabel: String? = null,
    trailingColor: Color = GrandSoniqAccent
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = title,
                color = if (enabled) titleColor else GrandSoniqTextMuted,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                color = GrandSoniqTextMuted,
                fontSize = 12.sp,
                lineHeight = 17.sp
            )
        }
        when {
            isLoading -> CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                color = GrandSoniqAccent,
                strokeWidth = 2.dp
            )
            trailingLabel != null -> Text(
                text = trailingLabel,
                color = if (enabled) trailingColor else GrandSoniqTextMuted,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
            else -> Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = null,
                tint = GrandSoniqTextMuted
            )
        }
    }
}

@Composable
private fun IdentityVerificationDeleteDialog(
    state: PersonalDataUiState,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit
) {
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var confirmationPhrase by remember { mutableStateOf("") }
    var acceptedPolicy by remember { mutableStateOf(false) }

    val canSubmit = !state.isDeletingAccount &&
        acceptedPolicy &&
        PersonalDataSecurityGuard.isValidDeletionPhrase(confirmationPhrase) &&
        (!state.requiresPasswordReauth || password.isNotBlank())

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GrandSoniqPanel,
        titleContentColor = GrandSoniqTextPrimary,
        title = {
            Text(
                text = "Xác nhận danh tính trước khi xóa",
                color = DangerRed,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    color = GrandSoniqElevated,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, GrandSoniqDivider)
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Tài khoản: ${state.ownerName.ifBlank { state.ownerEmail }}",
                            color = GrandSoniqTextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Xác thực qua: ${state.identityProviderDescription}",
                            color = GrandSoniqTextMuted,
                            fontSize = 12.sp
                        )
                    }
                }

                if (state.requiresPasswordReauth) {
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Mật khẩu hiện tại") },
                        singleLine = true,
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            TextButton(onClick = { passwordVisible = !passwordVisible }) {
                                Text(
                                    text = if (passwordVisible) "Ẩn" else "Hiện",
                                    color = GrandSoniqTextMuted,
                                    fontSize = 12.sp
                                )
                            }
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = DangerRed,
                            unfocusedBorderColor = GrandSoniqDivider,
                            focusedTextColor = GrandSoniqTextPrimary,
                            unfocusedTextColor = GrandSoniqTextPrimary,
                            cursorColor = DangerRed,
                            focusedLabelColor = DangerRed,
                            unfocusedLabelColor = GrandSoniqTextMuted
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Text(
                        text = "Phiên đăng nhập liên kết sẽ được máy chủ xác minh lại thời gian xác thực trước khi xóa.",
                        color = GrandSoniqTextMuted,
                        fontSize = 12.sp
                    )
                }

                OutlinedTextField(
                    value = confirmationPhrase,
                    onValueChange = { confirmationPhrase = it },
                    label = { Text("Nhập '${PersonalDataSecurityGuard.DELETE_CONFIRMATION_PHRASE}' để xác nhận") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = DangerRed,
                        unfocusedBorderColor = GrandSoniqDivider,
                        focusedTextColor = GrandSoniqTextPrimary,
                        unfocusedTextColor = GrandSoniqTextPrimary,
                        cursorColor = DangerRed,
                        focusedLabelColor = DangerRed,
                        unfocusedLabelColor = GrandSoniqTextMuted
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { acceptedPolicy = !acceptedPolicy },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = acceptedPolicy,
                        onCheckedChange = { acceptedPolicy = it },
                        colors = CheckboxDefaults.colors(
                            checkedColor = DangerRed,
                            uncheckedColor = GrandSoniqTextMuted
                        )
                    )
                    Text(
                        text = "Tôi hiểu mọi dữ liệu cá nhân sẽ bị xóa, gói đang hoạt động bị hủy ngay và chứng từ tài chính được ẩn danh lưu giữ 5 năm theo quy định pháp lý.",
                        color = GrandSoniqTextMuted,
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(password, confirmationPhrase) },
                enabled = canSubmit,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = DangerRed,
                    contentColor = Color.White
                )
            ) {
                if (state.isDeletingAccount) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Đang xóa...", fontWeight = FontWeight.Bold)
                } else {
                    Text("Xóa vĩnh viễn", fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !state.isDeletingAccount) {
                Text("Hủy", color = GrandSoniqTextMuted)
            }
        }
    )
}

@Composable
private fun AccountDeletionResultDialog(
    result: AccountDeletionResult,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onConfirm,
        containerColor = GrandSoniqPanel,
        titleContentColor = GrandSoniqTextPrimary,
        title = { Text("Kết quả xóa tài khoản", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = result.message,
                    color = GrandSoniqAccent,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                HorizontalDivider(color = GrandSoniqDivider)
                Text(
                    text = "• Firestore: ${if (result.firestoreCleaned) "Đã xóa" else "Chưa"} (${result.deletedPlaylistsCount} playlist, rời ${result.leftCollaborativePlaylistsCount} playlist cộng tác, ${result.deletedCommentsCount} bình luận)",
                    color = GrandSoniqTextPrimary,
                    fontSize = 13.sp
                )
                Text(
                    text = "• Firebase Storage: ${result.storageFilesDeleted} tệp đã xóa (${result.storageStatusNote})",
                    color = GrandSoniqTextPrimary,
                    fontSize = 13.sp
                )
                Text(
                    text = "• Firebase Authentication: ${if (result.authDeleted) "Đã xóa tài khoản & thu hồi token" else "Chưa xóa"}",
                    color = GrandSoniqTextPrimary,
                    fontSize = 13.sp
                )
                Text(
                    text = "• Đăng ký hoạt động: Đã hủy ${result.cancelledSubscriptionsCount} gói theo chính sách.",
                    color = GrandSoniqTextPrimary,
                    fontSize = 13.sp
                )
                if (result.legalRetentionRecordId.isNotBlank()) {
                    Text(
                        text = "• Lưu giữ pháp lý: Đã ẩn danh ${result.retainedSubscriptionRecordsCount} chứng từ giao dịch (${result.retentionYears} năm) — Mã hồ sơ: ${result.legalRetentionRecordId}",
                        color = GrandSoniqTextMuted,
                        fontSize = 12.sp
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = GrandSoniqAccent,
                    contentColor = Color.Black
                )
            ) {
                Text("Hoàn tất", fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Preview(showBackground = true, backgroundColor = 0xFF111514, heightDp = 880)
@Composable
private fun PersonalDataScreenPreview() {
    GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
        PersonalDataScreen(
            state = PersonalDataUiState(
                isSignedIn = true,
                ownerUid = "demo_premium_01",
                ownerName = "Minh Anh",
                ownerEmail = "minhanh@grandsoniq.app",
                listeningTier = ListeningTier.PREMIUM,
                requiresPasswordReauth = true,
                identityProviderDescription = "Email & Mật khẩu (minhanh@grandsoniq.app)",
                exportResult = PersonalDataExportResult(
                    fileName = "grandsoniq_personal_data_demo_pre_20261203.json",
                    fileSizeBytes = 14_820L,
                    shareUriString = "",
                    displayLocation = "Downloads/GrandSoniq/grandsoniq_personal_data.json",
                    exportedAtMillis = 1_764_756_000_000L,
                    summary = PersonalDataExportSummary(
                        ownerUid = "demo_premium_01",
                        displayName = "Minh Anh",
                        email = "minhanh@grandsoniq.app",
                        playlistCount = 4,
                        favoriteSongCount = 26,
                        savedAlbumCount = 5,
                        followingArtistCount = 8,
                        followingUserCount = 3
                    )
                )
            ),
            onBack = {},
            onOpenAuth = {},
            onRequestExport = {},
            onOpenExportedFile = {},
            onShareExportedFile = {},
            onOpenDeleteDialog = {},
            onDismissDeleteDialog = {},
            onConfirmDeleteAccount = { _, _ -> },
            onFinishAfterDeletion = {}
        )
    }
}
