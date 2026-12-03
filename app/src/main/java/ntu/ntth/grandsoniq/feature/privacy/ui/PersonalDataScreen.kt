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
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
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
import ntu.ntth.grandsoniq.feature.offline.data.StorageManager
import ntu.ntth.grandsoniq.feature.privacy.viewmodel.PersonalDataUiState
import ntu.ntth.grandsoniq.feature.privacy.viewmodel.PersonalDataViewModel
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqBackground
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqDivider
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqElevated
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqOnAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqPanel
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextMuted
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextPrimary
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val DangerRed = Color(0xFFFF6B6B)
private val WarningAmber = Color(0xFFFFCA64)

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
        snackbarHostState.showSnackbar(msg)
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

        SnackbarHost(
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
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Quay lại",
                    tint = GrandSoniqTextPrimary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Quản lý dữ liệu cá nhân",
                    color = GrandSoniqTextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Quyền truy cập, xuất & xóa tài khoản",
                    color = GrandSoniqTextMuted,
                    fontSize = 12.sp
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Thẻ xác minh chủ sở hữu tài khoản
            item {
                CardContainer(borderColor = GrandSoniqDivider) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.VerifiedUser,
                            contentDescription = null,
                            tint = GrandSoniqAccent,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = "Xác thực chính chủ tài khoản",
                            color = GrandSoniqTextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (state.isSignedIn) {
                        Text(
                            text = buildString {
                                append(state.ownerName.ifBlank { "Người dùng GrandSoniq" })
                                if (state.ownerEmail.isNotBlank()) append(" · ${state.ownerEmail}")
                            },
                            color = GrandSoniqTextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "UID: ${state.ownerUid} · Gói: ${state.listeningTier.displayName}",
                            color = GrandSoniqTextMuted,
                            fontSize = 12.sp
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = null,
                                tint = GrandSoniqAccent,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Chỉ chủ tài khoản đang đăng nhập mới được xuất hoặc xóa dữ liệu của chính mình.",
                                color = GrandSoniqTextMuted,
                                fontSize = 12.sp
                            )
                        }
                    } else {
                        Text(
                            text = "Bạn đang ở chế độ Guest (chưa đăng nhập). Vui lòng đăng nhập đúng tài khoản sở hữu để yêu cầu xuất dữ liệu hoặc xóa tài khoản.",
                            color = GrandSoniqTextMuted,
                            fontSize = 13.sp
                        )
                        Button(
                            onClick = onOpenAuth,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = GrandSoniqAccent,
                                contentColor = GrandSoniqOnAccent
                            )
                        ) {
                            Text("Đăng nhập ngay", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // 2. Mục Xuất dữ liệu cá nhân
            item {
                CardContainer(borderColor = GrandSoniqDivider) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Description,
                            contentDescription = null,
                            tint = GrandSoniqAccent,
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text(
                                text = "1. Xuất dữ liệu cá nhân",
                                color = GrandSoniqTextPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Tạo bản sao tệp JSON tải xuống được",
                                color = GrandSoniqTextMuted,
                                fontSize = 12.sp
                            )
                        }
                    }

                    Text(
                        text = "Gói dữ liệu xuất bao gồm đầy đủ thông tin thuộc tài khoản của bạn:",
                        color = GrandSoniqTextMuted,
                        fontSize = 13.sp
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        BulletLine("Hồ sơ cá nhân (tên, email, gói nghe, vai trò, ngày tạo)")
                        BulletLine("Danh sách Playlist sở hữu & Playlist cộng tác")
                        BulletLine("Danh sách bài hát yêu thích & album đã lưu")
                        BulletLine("Danh sách nghệ sĩ và bạn bè đang theo dõi")
                        BulletLine("Cài đặt tài khoản (chất lượng âm thanh, EQ, riêng tư, tải xuống)")
                    }

                    Button(
                        onClick = onRequestExport,
                        enabled = state.isSignedIn && !state.isExporting && !state.isDeletingAccount,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GrandSoniqAccent,
                            contentColor = GrandSoniqOnAccent
                        )
                    ) {
                        if (state.isExporting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = GrandSoniqOnAccent,
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Đang tổng hợp tệp dữ liệu...", fontWeight = FontWeight.Bold)
                        } else {
                            Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Yêu cầu xuất dữ liệu (.JSON)", fontWeight = FontWeight.Bold)
                        }
                    }

                    state.exportResult?.let { result ->
                        ExportResultCard(
                            result = result,
                            onOpenFile = { onOpenExportedFile(result) },
                            onShareFile = { onShareExportedFile(result) }
                        )
                    }
                }
            }

            // 3. Mục Xóa tài khoản & xử lý dữ liệu liên quan
            item {
                CardContainer(borderColor = DangerRed.copy(alpha = 0.45f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteForever,
                            contentDescription = null,
                            tint = DangerRed,
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text(
                                text = "2. Xóa tài khoản vĩnh viễn",
                                color = DangerRed,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Thực thi thông qua Cloud Functions phía máy chủ",
                                color = GrandSoniqTextMuted,
                                fontSize = 12.sp
                            )
                        }
                    }

                    PolicyBlock(
                        icon = Icons.Outlined.Shield,
                        iconTint = DangerRed,
                        title = "Dữ liệu bị xóa trên hệ thống Firebase",
                        body = "${state.deletionPolicyInfo.firestoreDeletionNote}\n${state.deletionPolicyInfo.storageDeletionNote}\n${state.deletionPolicyInfo.authDeletionNote}"
                    )

                    PolicyBlock(
                        icon = Icons.Outlined.WarningAmber,
                        iconTint = WarningAmber,
                        title = "Xử lý đăng ký đang hoạt động",
                        body = state.deletionPolicyInfo.activeSubscriptionPolicyNote
                    )

                    PolicyBlock(
                        icon = Icons.Outlined.Gavel,
                        iconTint = GrandSoniqAccent,
                        title = "Nghĩa vụ lưu giữ dữ liệu pháp lý",
                        body = state.deletionPolicyInfo.legalRetentionPolicyNote
                    )

                    OutlinedButton(
                        onClick = onOpenDeleteDialog,
                        enabled = state.isSignedIn && !state.isDeletingAccount && !state.isExporting,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, if (state.isSignedIn) DangerRed else GrandSoniqDivider),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = DangerRed)
                    ) {
                        Icon(Icons.Outlined.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Yêu cầu xóa tài khoản", fontWeight = FontWeight.Bold)
                    }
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
private fun CardContainer(
    borderColor: Color,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(GrandSoniqPanel)
            .border(1.dp, borderColor, RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        content()
    }
}

@Composable
private fun BulletLine(text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Outlined.CheckCircle,
            contentDescription = null,
            tint = GrandSoniqAccent,
            modifier = Modifier.size(15.dp)
        )
        Text(text = text, color = GrandSoniqTextPrimary, fontSize = 13.sp)
    }
}

@Composable
private fun PolicyBlock(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    title: String,
    body: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(GrandSoniqElevated)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(16.dp))
            Text(
                text = title,
                color = GrandSoniqTextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        Text(
            text = body,
            color = GrandSoniqTextMuted,
            fontSize = 12.sp,
            lineHeight = 17.sp
        )
    }
}

@Composable
private fun ExportResultCard(
    result: PersonalDataExportResult,
    onOpenFile: () -> Unit,
    onShareFile: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(GrandSoniqElevated)
            .border(1.dp, GrandSoniqAccent.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.CloudDone,
                contentDescription = null,
                tint = GrandSoniqAccent,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = "Tệp dữ liệu đã sẵn sàng tải xuống",
                color = GrandSoniqAccent,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Text(
            text = "${result.fileName} (${StorageManager.formatSize(result.fileSizeBytes)})",
            color = GrandSoniqTextPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        val exportedTimeText = remember(result.exportedAtMillis) {
            SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date(result.exportedAtMillis))
        }
        Text(
            text = "Vị trí lưu: ${result.displayLocation}\nThời điểm: $exportedTimeText",
            color = GrandSoniqTextMuted,
            fontSize = 12.sp
        )
        Text(
            text = "Bao gồm: ${result.summary.playlistCount} playlist · ${result.summary.favoriteSongCount} bài thích · ${result.summary.savedAlbumCount} album · ${result.summary.followingArtistCount + result.summary.followingUserCount} đang theo dõi · cài đặt cá nhân",
            color = GrandSoniqTextPrimary,
            fontSize = 12.sp
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onOpenFile,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = GrandSoniqAccent,
                    contentColor = GrandSoniqOnAccent
                )
            ) {
                Icon(Icons.Outlined.Description, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Mở tệp", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
            OutlinedButton(
                onClick = onShareFile,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, GrandSoniqDivider),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = GrandSoniqTextPrimary)
            ) {
                Icon(Icons.Outlined.Share, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Chia sẻ", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            }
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
                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                Icon(
                                    imageVector = if (passwordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = "Hiện/ẩn mật khẩu",
                                    tint = GrandSoniqTextMuted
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
                    contentColor = GrandSoniqOnAccent
                )
            ) {
                Text("Hoàn tất", fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Preview(showBackground = true, backgroundColor = 0xFF111514, heightDp = 900)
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
