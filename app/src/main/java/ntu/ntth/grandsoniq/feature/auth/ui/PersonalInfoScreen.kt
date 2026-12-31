package ntu.ntth.grandsoniq.feature.auth.ui

import android.graphics.Bitmap
import android.graphics.Rect
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.auth.AdminRole
import ntu.ntth.grandsoniq.core.auth.PermissionChecker
import ntu.ntth.grandsoniq.core.auth.hasEffectivePremium
import ntu.ntth.grandsoniq.core.ui.GrandSoniqArtwork
import ntu.ntth.grandsoniq.core.ui.GrandSoniqSnackbarHost
import ntu.ntth.grandsoniq.core.ui.icons.GrandSoniqIcons
import ntu.ntth.grandsoniq.core.ui.showFeedback
import ntu.ntth.grandsoniq.feature.auth.viewmodel.PersonalInfoUiEvent
import ntu.ntth.grandsoniq.feature.auth.viewmodel.PersonalInfoViewModel
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqBackground
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqError
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqOnAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqPanel
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextMuted
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextPrimary

private val PersonalGenderOptions = listOf(
    "male" to R.string.gender_male,
    "female" to R.string.gender_female,
    "other" to R.string.gender_other,
    "unspecified" to R.string.gender_unspecified
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PersonalInfoRoute(
    onBack: () -> Unit,
    onOpenAuth: () -> Unit,
    onOpenChangeEmail: () -> Unit = {},
    viewModel: PersonalInfoViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showGenderSheet by remember { mutableStateOf(false) }
    var showBirthdaySheet by remember { mutableStateOf(false) }
    var showPasswordSheet by remember { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is PersonalInfoUiEvent.ShowMessage -> snackbarHostState.showFeedback(event.message)
                PersonalInfoUiEvent.PasswordChanged -> showPasswordSheet = false
            }
        }
    }

    val user = state.user
    if (user == null) {
        Box(
            modifier = Modifier.fillMaxSize().background(GrandSoniqBackground),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.settings_account_signed_out_subtitle),
                    color = GrandSoniqTextMuted,
                    fontSize = 14.sp
                )
                Button(
                    onClick = onOpenAuth,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GrandSoniqAccent,
                        contentColor = GrandSoniqOnAccent
                    )
                ) {
                    Text(stringResource(R.string.notifications_sign_in), fontWeight = FontWeight.Bold)
                }
            }
        }
        return
    }

    val initialBirthIso = remember(user.birthDate) {
        user.birthDate?.let { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(it)) }
    }
    var nameDraft by rememberSaveable(user.uid, user.displayName) { mutableStateOf(user.displayName) }
    var genderDraft by rememberSaveable(user.uid, user.gender) {
        mutableStateOf(user.gender.ifBlank { "unspecified" })
    }
    var birthDateDraft by rememberSaveable(user.uid, initialBirthIso) { mutableStateOf(initialBirthIso) }
    var photoDraft by rememberSaveable(user.uid) { mutableStateOf<String?>(null) }
    var cropDraft by remember(user.uid) { mutableStateOf<Rect?>(null) }
    var croppingPhoto by remember(user.uid) { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.toString()?.let { croppingPhoto = it }
    }
    val previewSource = croppingPhoto ?: photoDraft
    val preview by produceState<Pair<String, Bitmap?>?>(null, previewSource) {
        value = previewSource?.let { it to viewModel.loadAvatarCropPreview(it.toUri()) }
    }
    val avatarBitmap = remember(preview, cropDraft, photoDraft) {
        val current = photoDraft ?: return@remember null
        val crop = cropDraft ?: return@remember null
        val bmp = preview?.takeIf { it.first == current }?.second ?: return@remember null
        if (Rect(0, 0, bmp.width, bmp.height).contains(crop)) {
            Bitmap.createBitmap(bmp, crop.left, crop.top, crop.width(), crop.height())
        } else null
    }

    val accessSummary = remember(user) { PermissionChecker.summarize(user) }
    val hidePersonalDemographics = AdminRole.PUBLISHER in accessSummary.adminRoles ||
        AdminRole.EDITOR in accessSummary.adminRoles ||
        AdminRole.ADMIN in accessSummary.adminRoles
    val validName = validProfileName(nameDraft)
    val hasChanges = (validName != null && validName != user.displayName.trim()) ||
        (!hidePersonalDemographics && (
            genderDraft != user.gender.ifBlank { "unspecified" } ||
                birthDateDraft != initialBirthIso
            )) ||
        (photoDraft != null && cropDraft != null)
    val listState = rememberLazyListState()
    val headerAlpha by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 1f
            else (listState.firstVisibleItemScrollOffset / 100f).coerceIn(0f, 1f)
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(GrandSoniqBackground)) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 68.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item {
                CenteredAvatarHeader(
                    displayName = user.displayName,
                    avatarUrl = user.effectiveAvatarUrl,
                    croppedBitmap = avatarBitmap,
                    onPickAvatar = {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                )
            }

            if (!accessSummary.isPremiumRoleExempt) {
                item {
                    val expiryText = remember(user.premiumUntil) {
                        user.premiumUntil?.let {
                            SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(it))
                        }
                    }
                    PersonalSection(title = stringResource(R.string.personal_info_plan_section)) {
                        YourPlanCard(
                            isPremium = user.hasEffectivePremium(),
                            expiryDate = expiryText
                        )
                    }
                }
            }

            item {
                val genderLabelRes = PersonalGenderOptions.firstOrNull { it.first == genderDraft }?.second
                    ?: R.string.gender_unspecified
                val displayBirthDate = remember(birthDateDraft) { formatBirthDateDisplay(birthDateDraft) }

                PersonalSection(title = stringResource(R.string.personal_info_basic_section)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .background(GrandSoniqPanel.copy(alpha = 0.85f))
                            .border(1.dp, Color.White.copy(alpha = 0.07f), RoundedCornerShape(24.dp))
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.personal_info_display_name),
                                color = GrandSoniqTextMuted,
                                fontSize = 12.sp
                            )
                            BasicTextField(
                                value = nameDraft,
                                onValueChange = { nameDraft = limitProfileName(it) },
                                singleLine = true,
                                cursorBrush = SolidColor(GrandSoniqAccent),
                                textStyle = TextStyle(
                                    color = GrandSoniqTextPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 6.dp)
                            )
                            HorizontalDivider(color = Color.White.copy(alpha = 0.14f))
                            if (nameDraft.isNotBlank() && validName == null) {
                                Text(
                                    text = stringResource(R.string.profile_edit_name_error),
                                    color = GrandSoniqError,
                                    fontSize = 11.sp
                                )
                            }
                        }

                        if (!hidePersonalDemographics) {
                            HorizontalDivider(
                                color = Color.White.copy(alpha = 0.05f),
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )

                            PersonalPickerRow(
                                label = stringResource(R.string.personal_info_gender),
                                value = stringResource(genderLabelRes),
                                onClick = { showGenderSheet = true }
                            )

                            HorizontalDivider(
                                color = Color.White.copy(alpha = 0.05f),
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )

                            PersonalPickerRow(
                                label = stringResource(R.string.personal_info_birth_date),
                                value = displayBirthDate ?: stringResource(R.string.personal_info_birth_date_unset),
                                trailingAction = stringResource(R.string.personal_info_change_action),
                                onClick = { showBirthdaySheet = true }
                            )
                        }
                    }
                }
            }

            item {
                val verifiedAtText = remember(user.emailVerifiedAt) {
                    user.emailVerifiedAt?.let {
                        SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(it))
                    }
                }
                PersonalSection(title = stringResource(R.string.personal_info_email_security_section)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .background(GrandSoniqPanel.copy(alpha = 0.85f))
                            .border(1.dp, Color.White.copy(alpha = 0.07f), RoundedCornerShape(24.dp))
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.personal_info_email_label),
                                    color = GrandSoniqTextMuted,
                                    fontSize = 12.sp
                                )
                                val badgeColor = if (user.emailVerified) Color(0xFF6EE7B7) else Color(0xFFFCD34D)
                                Text(
                                    text = stringResource(
                                        if (user.emailVerified) R.string.personal_info_email_verified
                                        else R.string.personal_info_email_unverified
                                    ),
                                    color = badgeColor,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(badgeColor.copy(alpha = 0.14f))
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            Text(
                                text = user.email.ifBlank { stringResource(R.string.settings_account_signed_in_fallback) },
                                color = GrandSoniqTextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (user.emailVerified && verifiedAtText != null) {
                                    stringResource(R.string.personal_info_email_verified_at, verifiedAtText)
                                } else {
                                    stringResource(R.string.personal_info_email_unverified_hint)
                                },
                                color = GrandSoniqTextMuted,
                                fontSize = 12.sp
                            )
                        }

                        HorizontalDivider(
                            color = Color.White.copy(alpha = 0.05f),
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onOpenChangeEmail)
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(GrandSoniqAccent.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = GrandSoniqIcons.Email,
                                    contentDescription = null,
                                    tint = GrandSoniqAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                text = stringResource(R.string.personal_info_change_email_btn),
                                color = GrandSoniqTextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = GrandSoniqIcons.ChevronRight,
                                contentDescription = null,
                                tint = GrandSoniqTextMuted
                            )
                        }

                        HorizontalDivider(
                            color = Color.White.copy(alpha = 0.05f),
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = state.hasPasswordProvider) {
                                    viewModel.clearPasswordError()
                                    showPasswordSheet = true
                                }
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(GrandSoniqAccent.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = GrandSoniqIcons.Security,
                                    contentDescription = null,
                                    tint = GrandSoniqAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.personal_info_change_password),
                                    color = GrandSoniqTextPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = stringResource(
                                        if (state.hasPasswordProvider) R.string.personal_info_change_password_subtitle
                                        else R.string.personal_info_change_password_oauth
                                    ),
                                    color = GrandSoniqTextMuted,
                                    fontSize = 12.sp
                                )
                            }
                            if (state.hasPasswordProvider) {
                                Icon(
                                    imageVector = GrandSoniqIcons.ChevronRight,
                                    contentDescription = null,
                                    tint = GrandSoniqTextMuted
                                )
                            }
                        }
                    }
                }
            }
        }

        PersonalInfoTopBar(
            title = stringResource(R.string.personal_info_title),
            headerAlpha = headerAlpha,
            onBack = onBack,
            modifier = Modifier.align(Alignment.TopCenter)
        )

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.35f to GrandSoniqBackground.copy(alpha = 0.94f),
                        1f to GrandSoniqBackground
                    )
                )
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Button(
                onClick = {
                    viewModel.savePersonalInfo(
                        displayName = nameDraft,
                        gender = if (hidePersonalDemographics) null else genderDraft,
                        birthDateIso = if (hidePersonalDemographics) null else birthDateDraft,
                        photo = photoDraft?.toUri(),
                        crop = cropDraft
                    )
                },
                enabled = hasChanges && !state.isSaving,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = GrandSoniqAccent,
                    contentColor = GrandSoniqOnAccent,
                    disabledContainerColor = GrandSoniqAccent.copy(alpha = 0.28f),
                    disabledContentColor = GrandSoniqOnAccent.copy(alpha = 0.5f)
                ),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                if (state.isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = GrandSoniqOnAccent
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.profile_edit_saving), fontWeight = FontWeight.Bold)
                } else {
                    Text(stringResource(R.string.personal_info_save_changes), fontWeight = FontWeight.Bold)
                }
            }
        }

        GrandSoniqSnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 72.dp)
        )
    }

    if (croppingPhoto != null) {
        AvatarCropEditor(
            bitmap = preview?.takeIf { it.first == croppingPhoto }?.second,
            loadFailed = preview?.first == croppingPhoto && preview?.second == null,
            onCancel = { croppingPhoto = null },
            onConfirm = { rect ->
                photoDraft = croppingPhoto
                cropDraft = rect
                croppingPhoto = null
            }
        )
    }

    if (showGenderSheet) {
        GenderPickerSheet(
            selected = genderDraft,
            onSelect = {
                genderDraft = it
                showGenderSheet = false
            },
            onDismiss = { showGenderSheet = false }
        )
    }

    if (showBirthdaySheet) {
        BirthdayPickerSheet(
            value = birthDateDraft,
            onDismiss = { showBirthdaySheet = false },
            onConfirm = {
                birthDateDraft = it
                showBirthdaySheet = false
            }
        )
    }

    if (showPasswordSheet) {
        ChangePasswordSheet(
            isSubmitting = state.isChangingPassword,
            errorMessage = state.passwordError,
            onDismiss = { showPasswordSheet = false },
            onConfirm = viewModel::changePassword
        )
    }

    if (state.showLogoutDevicesDialog) {
        AlertDialog(
            onDismissRequest = {
                if (!state.isRevokingOtherDevices) {
                    viewModel.keepOtherDevicesSignedIn()
                }
            },
            containerColor = GrandSoniqPanel,
            title = {
                Text(
                    text = stringResource(R.string.personal_info_logout_devices_title),
                    color = GrandSoniqTextPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                val otherCount = state.otherActiveDevicesCount
                Text(
                    text = if (otherCount != null && otherCount > 0) {
                        stringResource(R.string.personal_info_logout_devices_body_count, otherCount)
                    } else {
                        stringResource(R.string.personal_info_logout_devices_body_generic)
                    },
                    color = GrandSoniqTextMuted,
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !state.isRevokingOtherDevices,
                    onClick = viewModel::signOutOtherDevicesAfterPasswordChange
                ) {
                    if (state.isRevokingOtherDevices) {
                        CircularProgressIndicator(
                            color = GrandSoniqError,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.personal_info_sign_out_other_devices_cta),
                            color = GrandSoniqError,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !state.isRevokingOtherDevices,
                    onClick = viewModel::keepOtherDevicesSignedIn
                ) {
                    Text(
                        text = stringResource(R.string.personal_info_keep_devices_cta),
                        color = GrandSoniqTextPrimary
                    )
                }
            }
        )
    }
}

@Composable
private fun PersonalInfoTopBar(
    title: String,
    headerAlpha: Float,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (headerAlpha > 0.01f) {
                    Modifier.background(
                        Brush.verticalGradient(
                            0f to GrandSoniqBackground.copy(alpha = 0.96f * headerAlpha),
                            0.65f to GrandSoniqBackground.copy(alpha = 0.78f * headerAlpha),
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
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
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
private fun CenteredAvatarHeader(
    displayName: String,
    avatarUrl: String,
    croppedBitmap: Bitmap?,
    onPickAvatar: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(modifier = Modifier.size(96.dp)) {
            if (croppedBitmap != null) {
                Image(
                    bitmap = croppedBitmap.asImageBitmap(),
                    contentDescription = displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .border(2.dp, Color.White.copy(alpha = 0.15f), CircleShape)
                        .clickable(onClick = onPickAvatar)
                )
            } else {
                ntu.ntth.grandsoniq.core.ui.UserInitialAvatar(
                    name = displayName,
                    avatarUrl = avatarUrl,
                    size = 96.dp,
                    modifier = Modifier
                        .border(2.dp, Color.White.copy(alpha = 0.15f), CircleShape)
                        .clickable(onClick = onPickAvatar)
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF1C2024))
                    .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                    .clickable(onClick = onPickAvatar),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = GrandSoniqIcons.Edit,
                    contentDescription = stringResource(R.string.profile_edit_photo),
                    tint = GrandSoniqAccent,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
        Text(
            text = stringResource(R.string.personal_info_tap_avatar_hint),
            color = GrandSoniqTextMuted,
            fontSize = 12.sp
        )
    }
}

@Composable
private fun YourPlanCard(
    isPremium: Boolean,
    expiryDate: String?
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        GrandSoniqAccent.copy(alpha = if (isPremium) 0.15f else 0.06f),
                        GrandSoniqPanel.copy(alpha = 0.92f)
                    )
                )
            )
            .border(
                1.dp,
                if (isPremium) GrandSoniqAccent.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.08f),
                RoundedCornerShape(24.dp)
            )
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF0B0D0F))
                .border(1.dp, GrandSoniqAccent.copy(alpha = 0.30f), RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center
        ) {
            GrandSoniqLogoMark(modifier = Modifier.size(26.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(
                    if (isPremium) R.string.personal_info_plan_premium
                    else R.string.personal_info_plan_free
                ),
                color = GrandSoniqTextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = if (isPremium && expiryDate != null) {
                    stringResource(R.string.personal_info_plan_valid_until, expiryDate)
                } else {
                    stringResource(R.string.personal_info_plan_free_desc)
                },
                color = GrandSoniqTextMuted,
                fontSize = 12.sp
            )
        }
        Text(
            text = stringResource(
                if (isPremium) R.string.personal_info_plan_active
                else R.string.personal_info_plan_free_badge
            ),
            color = if (isPremium) GrandSoniqOnAccent else GrandSoniqTextPrimary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .clip(CircleShape)
                .background(if (isPremium) GrandSoniqAccent else Color.White.copy(alpha = 0.10f))
                .padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun GrandSoniqLogoMark(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = size.minDimension * 0.14f
        val inset = stroke * 0.8f
        val arcSize = size.minDimension - inset * 2
        drawArc(
            color = GrandSoniqAccent,
            startAngle = -38f,
            sweepAngle = -318f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = Size(arcSize, arcSize),
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
        val wave = Path().apply {
            moveTo(size.width * 0.27f, size.height * 0.52f)
            lineTo(size.width * 0.36f, size.height * 0.52f)
            lineTo(size.width * 0.43f, size.height * 0.41f)
            lineTo(size.width * 0.52f, size.height * 0.62f)
            lineTo(size.width * 0.61f, size.height * 0.52f)
            lineTo(size.width * 0.84f, size.height * 0.52f)
        }
        drawPath(
            path = wave,
            color = GrandSoniqAccent,
            style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
private fun PersonalSection(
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
        content()
    }
}

@Composable
private fun PersonalPickerRow(
    label: String,
    value: String,
    onClick: () -> Unit,
    trailingAction: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, color = GrandSoniqTextMuted, fontSize = 12.sp)
            Spacer(Modifier.height(2.dp))
            Text(
                text = value,
                color = GrandSoniqTextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        if (trailingAction != null) {
            Text(
                text = "$trailingAction ›",
                color = GrandSoniqAccent,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        } else {
            Icon(
                imageVector = GrandSoniqIcons.ChevronRight,
                contentDescription = null,
                tint = GrandSoniqTextMuted
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GenderPickerSheet(
    selected: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = GrandSoniqPanel,
        contentColor = GrandSoniqTextPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(R.string.onboarding_gender_pick),
                color = GrandSoniqTextPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )
            PersonalGenderOptions.forEach { (key, labelRes) ->
                val isSelected = key == selected
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            if (isSelected) GrandSoniqAccent.copy(alpha = 0.14f)
                            else Color.White.copy(alpha = 0.05f)
                        )
                        .border(
                            1.dp,
                            if (isSelected) GrandSoniqAccent.copy(alpha = 0.45f)
                            else Color.Transparent,
                            RoundedCornerShape(16.dp)
                        )
                        .clickable { onSelect(key) }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(labelRes),
                        color = if (isSelected) GrandSoniqAccent else GrandSoniqTextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (isSelected) {
                        Icon(
                            imageVector = GrandSoniqIcons.Check,
                            contentDescription = null,
                            tint = GrandSoniqAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChangePasswordSheet(
    isSubmitting: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onConfirm: (current: String, new: String, confirm: String) -> Unit
) {
    var currentPassword by rememberSaveable { mutableStateOf("") }
    var newPassword by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = GrandSoniqPanel,
        contentColor = GrandSoniqTextPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.personal_info_change_password),
                color = GrandSoniqTextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )

            val fieldColors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = GrandSoniqTextPrimary,
                unfocusedTextColor = GrandSoniqTextPrimary,
                focusedBorderColor = GrandSoniqAccent,
                unfocusedBorderColor = Color.White.copy(alpha = 0.14f),
                focusedLabelColor = GrandSoniqAccent,
                unfocusedLabelColor = GrandSoniqTextMuted
            )

            AuthPasswordOutlinedField(
                value = currentPassword,
                onValueChange = { currentPassword = it },
                label = stringResource(R.string.personal_info_current_password),
                enabled = !isSubmitting,
                colors = fieldColors
            )
            AuthPasswordOutlinedField(
                value = newPassword,
                onValueChange = { newPassword = it },
                label = stringResource(R.string.personal_info_new_password),
                enabled = !isSubmitting,
                colors = fieldColors
            )
            AuthPasswordOutlinedField(
                value = confirmPassword,
                onValueChange = { confirmPassword = it },
                label = stringResource(R.string.personal_info_confirm_password),
                enabled = !isSubmitting,
                colors = fieldColors
            )

            if (!errorMessage.isNullOrBlank()) {
                Text(text = errorMessage, color = GrandSoniqError, fontSize = 12.sp)
            }

            Button(
                onClick = { onConfirm(currentPassword, newPassword, confirmPassword) },
                enabled = !isSubmitting,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = GrandSoniqAccent,
                    contentColor = GrandSoniqOnAccent
                ),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = GrandSoniqOnAccent
                    )
                } else {
                    Text(stringResource(R.string.personal_info_confirm_password_btn), fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

private fun formatBirthDateDisplay(iso: String?): String? {
    val clean = iso?.trim()?.takeIf { it.isNotBlank() } ?: return null
    val parts = clean.split("-")
    return if (parts.size == 3) "${parts[2]} / ${parts[1]} / ${parts[0]}" else clean
}
