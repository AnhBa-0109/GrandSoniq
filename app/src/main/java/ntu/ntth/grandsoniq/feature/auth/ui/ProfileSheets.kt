package ntu.ntth.grandsoniq.feature.auth.ui

import android.graphics.Bitmap
import android.graphics.Rect
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import ntu.ntth.grandsoniq.ui.theme.MontserratFontFamily
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.produceState
import androidx.compose.runtime.LaunchedEffect
import ntu.ntth.grandsoniq.core.ui.GrandSoniqSnackbarHost
import ntu.ntth.grandsoniq.core.ui.showFeedback
import ntu.ntth.grandsoniq.core.model.ProfilePrivacy
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect as ComposeRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.roundToInt
import coil.compose.AsyncImage
import dev.chrisbanes.haze.HazeState
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.ui.icons.GrandSoniqIcons
import ntu.ntth.grandsoniq.core.model.ProfilePrivacySection
import ntu.ntth.grandsoniq.feature.auth.viewmodel.ProfileSheet
import ntu.ntth.grandsoniq.feature.auth.viewmodel.ProfileViewModel
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqArtworkBg
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqError
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqOnAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextPrimary

internal val ProfileAvatarSize = 100.dp
internal const val ProfileNameLimit = 100
private fun profileNameLength(input: String): Int = input.codePointCount(0, input.length)

internal fun limitProfileName(input: String): String =
    if (profileNameLength(input) <= ProfileNameLimit) input
    else input.substring(0, input.offsetByCodePoints(0, ProfileNameLimit))

internal fun validProfileName(input: String): String? =
    input.trim().takeIf { profileNameLength(it) in 2..ProfileNameLimit }

private val SheetMuted = Color(0xFFC4CBC1)
private val CameraBorder = Color(0xFF26302B)

@Composable
internal fun ProfileSheetOverlay(sheet: ProfileSheet, viewModel: ProfileViewModel, hazeState: HazeState) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val closeSheet = { viewModel.setProfileSheet(null) }
    when (sheet) {
        ProfileSheet.EDIT -> EditProfileSheet(
            initialName = state.user?.displayName.orEmpty(),
            avatarUrl = state.user?.avatarUrl.orEmpty(),
            isSaving = state.isSavingProfile,
            saveError = state.profileSaveError,
            loadCropPreview = viewModel::loadAvatarCropPreview,
            onSave = viewModel::saveProfile,
            onDismiss = closeSheet,
            hazeState = hazeState
        )
        ProfileSheet.PRIVACY -> ProfilePrivacySheet(
            privacy = state.privacy ?: ProfilePrivacy(),
            enabled = state.privacyConfirmed && state.isOnline,
            isOnline = state.isOnline,
            onToggle = viewModel::setProfileSectionPublic,
            onDismiss = closeSheet,
            hazeState = hazeState
        )
    }
    val host = remember { SnackbarHostState() }
    val saveFailed = stringResource(R.string.profile_privacy_save_failed)
    LaunchedEffect(state.privacyFeedback) {
        if (state.privacyFeedback) {
            host.showFeedback(saveFailed)
            viewModel.clearPrivacyFeedback()
        }
    }
    Box(Modifier.fillMaxSize().safeDrawingPadding()) {
        GrandSoniqSnackbarHost(hostState = host, modifier = Modifier.align(Alignment.TopCenter))
    }
}

@Composable
private fun EditProfileSheet(
    initialName: String,
    avatarUrl: String,
    isSaving: Boolean,
    saveError: String?,
    loadCropPreview: suspend (Uri) -> Bitmap?,
    onSave: (String, Uri?, Rect?) -> Unit,
    onDismiss: () -> Unit,
    hazeState: HazeState
) {
    var nameDraft by rememberSaveable { mutableStateOf<String?>(null) }
    var photoDraft by rememberSaveable { mutableStateOf<String?>(null) }
    var acceptedCrop by rememberSaveable { mutableStateOf<Rect?>(null) }
    var pendingPhoto by rememberSaveable { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) pendingPhoto = uri.toString()
    }
    val photo = photoDraft?.let(Uri::parse)
    val previewSource = pendingPhoto ?: photoDraft
    val preview by produceState<Pair<String, Bitmap?>?>(null, previewSource) {
        previewSource?.let { value = it to loadCropPreview(Uri.parse(it)) }
    }
    val bitmap = preview?.takeIf { it.first == previewSource }?.second
    val avatarPreview = remember(bitmap, acceptedCrop, pendingPhoto) {
        val crop = acceptedCrop
        if (pendingPhoto == null && bitmap != null && crop != null &&
            Rect(0, 0, bitmap.width, bitmap.height).contains(crop)
        ) {
            Bitmap.createBitmap(bitmap, crop.left, crop.top, crop.width(), crop.height())
        } else null
    }
    val name = nameDraft ?: initialName
    val validName = validProfileName(name)
    GlassBottomSheet(
        title = stringResource(R.string.profile_edit_title),
        onDismiss = onDismiss,
        hazeState = hazeState,
        dismissEnabled = !isSaving
    ) {
        EditProfileFields(
            name = name,
            avatarName = initialName,
            avatar = avatarPreview ?: avatarUrl.takeIf { it.isNotBlank() },
            onPickPhoto = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            onNameChange = { nameDraft = limitProfileName(it) },
            showError = nameDraft != null && validName == null,
            canSave = validName != null && (photo == null || avatarPreview != null) &&
                (validName != initialName.trim() || acceptedCrop != null),
            onCancel = onDismiss,
            onSave = { validName?.let { onSave(it, photo, acceptedCrop) } },
            isSaving = isSaving,
            saveError = if (photo != null && preview?.first == photoDraft && avatarPreview == null) {
                stringResource(R.string.cloudinary_err_unreadable)
            } else saveError
        )
    }
    pendingPhoto?.let { source ->
        AvatarCropEditor(
            bitmap = bitmap,
            loadFailed = preview?.first == source && bitmap == null,
            onCancel = { pendingPhoto = null },
            onConfirm = { crop ->
                photoDraft = source
                acceptedCrop = crop
                pendingPhoto = null
            }
        )
    }
}

@Composable
private fun AvatarCropEditor(
    bitmap: Bitmap?,
    loadFailed: Boolean,
    onCancel: () -> Unit,
    onConfirm: (Rect) -> Unit
) {
    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().background(Color(0xFF0E0D14))
                .safeDrawingPadding().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                stringResource(R.string.profile_avatar_crop_title),
                color = GrandSoniqTextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold
            )
            Text(
                stringResource(R.string.profile_avatar_crop_hint),
                color = SheetMuted, fontSize = 14.sp, textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(12.dp))
            if (bitmap == null) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    if (loadFailed) {
                        Text(stringResource(R.string.cloudinary_err_unreadable), color = GrandSoniqError)
                    } else {
                        CircularProgressIndicator(color = GrandSoniqAccent)
                    }
                }
                ProfileOutlineButton(stringResource(R.string.common_cancel), onCancel, Modifier.fillMaxWidth())
            } else {
                AvatarCropImage(bitmap, onCancel, onConfirm, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun AvatarCropImage(
    bitmap: Bitmap,
    onCancel: () -> Unit,
    onConfirm: (Rect) -> Unit,
    modifier: Modifier
) {
    var zoom by rememberSaveable { mutableStateOf(1f) }
    var selection by rememberSaveable { mutableStateOf(0.5f to 0.5f) }
    val image = remember(bitmap) { bitmap.asImageBitmap() }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val controlsHeight = 68.dp
        val viewportWidth = maxWidth
        val viewportHeight = (maxHeight - controlsHeight).coerceAtLeast(0.dp)
        val density = LocalDensity.current
        val viewport = with(density) { Offset(viewportWidth.toPx(), viewportHeight.toPx()) }
        val fitScale = minOf(viewport.x / bitmap.width, viewport.y / bitmap.height)
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            if (fitScale > 0f) {
                val ringDiameter = with(density) { 300.dp.toPx() }
                    .coerceAtMost(fitScale * minOf(bitmap.width, bitmap.height))
                val radius = ringDiameter / 2f
                val scale = fitScale * zoom
                val imageSize = Offset(bitmap.width * scale, bitmap.height * scale)
                val halfX = radius / imageSize.x
                val halfY = radius / imageSize.y
                val selected = Offset(
                    selection.first.coerceIn(halfX, (1f - halfX).coerceAtLeast(halfX)),
                    selection.second.coerceIn(halfY, (1f - halfY).coerceAtLeast(halfY))
                )
                val inImage = Offset(selected.x * imageSize.x, selected.y * imageSize.y)
                val origin = Offset(
                    ((viewport.x - imageSize.x) / 2f).coerceIn(
                        radius - inImage.x, (viewport.x - radius - inImage.x).coerceAtLeast(radius - inImage.x)
                    ),
                    ((viewport.y - imageSize.y) / 2f).coerceIn(
                        radius - inImage.y, (viewport.y - radius - inImage.y).coerceAtLeast(radius - inImage.y)
                    )
                )
                val ring = origin + inImage
                val transform by rememberUpdatedState<(Offset, Float) -> Unit>({ pan, pinch ->
                    if (pinch != 1f) {
                        zoom = (zoom * pinch).coerceIn(1f, 4f)
                        selection = selected.x to selected.y
                    } else {
                        val nextX = (ring.x + pan.x).coerceIn(radius, (viewport.x - radius).coerceAtLeast(radius))
                        val nextY = (ring.y + pan.y).coerceIn(radius, (viewport.y - radius).coerceAtLeast(radius))
                        selection = ((nextX - origin.x) / imageSize.x).coerceIn(halfX, (1f - halfX).coerceAtLeast(halfX)) to
                            ((nextY - origin.y) / imageSize.y).coerceIn(halfY, (1f - halfY).coerceAtLeast(halfY))
                    }
                })
                Canvas(
                    Modifier.fillMaxWidth().weight(1f).clipToBounds().pointerInput(bitmap) {
                        detectTransformGestures { _, pan, pinch, _ -> transform(pan, pinch) }
                    }
                ) {
                    drawImage(
                        image,
                        dstOffset = IntOffset(origin.x.roundToInt(), origin.y.roundToInt()),
                        dstSize = IntSize(imageSize.x.roundToInt().coerceAtLeast(1), imageSize.y.roundToInt().coerceAtLeast(1))
                    )
                    val mask = Path().apply {
                        fillType = PathFillType.EvenOdd
                        addRect(ComposeRect(Offset.Zero, size))
                        addOval(ComposeRect(ring, radius))
                    }
                    drawPath(mask, Color.Black.copy(alpha = 0.58f))
                    drawCircle(Color.White, radius, ring, style = Stroke(2.dp.toPx()))
                }
                val side = (ringDiameter / scale).roundToInt().coerceIn(1, minOf(bitmap.width, bitmap.height))
                val left = (selected.x * bitmap.width - side / 2f).roundToInt().coerceIn(0, bitmap.width - side)
                val top = (selected.y * bitmap.height - side / 2f).roundToInt().coerceIn(0, bitmap.height - side)
                Row(
                    modifier = Modifier.fillMaxWidth().height(controlsHeight).padding(top = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ProfileOutlineButton(stringResource(R.string.common_cancel), onCancel, Modifier.weight(1f))
                    ProfileActionButton(stringResource(R.string.common_confirm), {
                        onConfirm(Rect(left, top, left + side, top + side))
                    }, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun EditProfileFields(
    name: String,
    avatarName: String,
    avatar: Any?,
    onPickPhoto: () -> Unit,
    onNameChange: (String) -> Unit,
    showError: Boolean,
    canSave: Boolean,
    onCancel: () -> Unit,
    onSave: () -> Unit,
    isSaving: Boolean = false,
    saveError: String? = null
) {
    Spacer(Modifier.height(20.dp))
    val photoLabel = stringResource(R.string.profile_edit_photo)
    val ring = remember { Brush.linearGradient(listOf(GrandSoniqAccent, Color(0xFF2FBF71))) }
    val initial = avatarName.trim().ifBlank { stringResource(R.string.settings_account_fallback) }
        .firstOrNull()?.uppercase().orEmpty()
    Box(
        Modifier.size(104.dp)
            .clickable(enabled = !isSaving, role = Role.Button, onClick = onPickPhoto)
            .semantics { contentDescription = photoLabel },
        contentAlignment = Alignment.Center
    ) {
        Box(Modifier.fillMaxSize().background(ring, CircleShape).padding(3.dp)
            .clip(CircleShape).background(GrandSoniqArtworkBg), contentAlignment = Alignment.Center) {
            Text(initial, color = GrandSoniqTextPrimary, fontSize = 36.sp, fontWeight = FontWeight.Bold)
            if (avatar != null) {
                AsyncImage(avatar, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
        }
        Box(Modifier.align(Alignment.BottomEnd).size(36.dp).background(GrandSoniqAccent, CircleShape)
            .border(3.dp, CameraBorder, CircleShape), contentAlignment = Alignment.Center) {
            Icon(GrandSoniqIcons.Camera, null, tint = GrandSoniqOnAccent, modifier = Modifier.size(18.dp))
        }
    }
    Spacer(Modifier.height(10.dp))
    TextButton(onClick = onPickPhoto, enabled = !isSaving, modifier = Modifier.heightIn(min = 48.dp)) {
        Text(photoLabel, color = GrandSoniqAccent, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
    Spacer(Modifier.height(14.dp))
    val nameLabel = stringResource(R.string.auth_display_name_label)
    val errorMessage = stringResource(R.string.profile_edit_name_error)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(nameLabel, color = SheetMuted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Text(stringResource(R.string.profile_edit_name_count, profileNameLength(name), ProfileNameLimit), color = SheetMuted, fontSize = 12.sp)
    }
    Spacer(Modifier.height(6.dp))
    val shape = RoundedCornerShape(18.dp)
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val outline = when {
        showError -> GrandSoniqError
        focused -> GrandSoniqAccent.copy(alpha = 0.55f)
        else -> Color.Transparent
    }
    BasicTextField(
        value = name,
        onValueChange = onNameChange,
        enabled = !isSaving,
        modifier = Modifier.fillMaxWidth().clip(shape).background(Color.White.copy(alpha = 0.08f))
            .border(1.5.dp, outline, shape)
            .semantics {
                contentDescription = nameLabel
                if (showError) error(errorMessage)
            },
        textStyle = TextStyle(color = GrandSoniqTextPrimary, fontSize = 16.sp, fontFamily = MontserratFontFamily),
        singleLine = true,
        cursorBrush = SolidColor(GrandSoniqAccent),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        interactionSource = interaction,
        decorationBox = { field ->
            Box(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 8.dp),
                contentAlignment = Alignment.CenterStart) { field() }
        }
    )
    Spacer(Modifier.height(6.dp))
    Text(
        if (showError) errorMessage else stringResource(R.string.profile_edit_name_hint),
        modifier = Modifier.fillMaxWidth(), color = if (showError) GrandSoniqError else SheetMuted,
        fontSize = 12.sp, lineHeight = 17.sp
    )
    if (saveError != null) {
        Spacer(Modifier.height(6.dp))
        Text(saveError, modifier = Modifier.fillMaxWidth(), color = GrandSoniqError, fontSize = 13.sp)
    }
    Spacer(Modifier.height(22.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        ProfileOutlineButton(stringResource(R.string.common_cancel), onCancel, Modifier.weight(1f), enabled = !isSaving)
        val saveEnabled = canSave && !isSaving
        val shadow = if (saveEnabled) Modifier.shadow(
            7.dp, CircleShape, spotColor = GrandSoniqAccent.copy(alpha = 0.35f)
        ) else Modifier
        ProfileActionButton(
            stringResource(if (isSaving) R.string.profile_edit_saving else R.string.common_save),
            onSave,
            Modifier.weight(1.4f).then(shadow),
            enabled = saveEnabled
        )
    }
}

private data class PrivacyItem(
    val icon: ImageVector,
    @param:StringRes val title: Int,
    @param:StringRes val description: Int
)

private val PrivacySheetBottomPadding = 20.dp

private val PrivacyItems = listOf(
    PrivacyItem(GrandSoniqIcons.PlaylistPlay, R.string.profile_privacy_playlists, R.string.profile_privacy_playlists_desc),
    PrivacyItem(GrandSoniqIcons.Mic, R.string.profile_privacy_artists, R.string.profile_privacy_artists_desc),
    PrivacyItem(GrandSoniqIcons.MusicNote, R.string.profile_privacy_songs, R.string.profile_privacy_songs_desc),
    PrivacyItem(GrandSoniqIcons.Group, R.string.profile_privacy_following, R.string.profile_privacy_following_desc)
)

@Composable
private fun ProfilePrivacySheet(
    privacy: ProfilePrivacy,
    enabled: Boolean,
    isOnline: Boolean,
    onToggle: (ProfilePrivacySection, Boolean) -> Unit,
    onDismiss: () -> Unit,
    hazeState: HazeState
) {
    GlassBottomSheet(stringResource(R.string.profile_privacy_title), onDismiss, hazeState, bottomPadding = PrivacySheetBottomPadding) {
        PrivacyFields(privacy, enabled, isOnline, onToggle)
    }
}

@Composable
private fun PrivacyFields(
    privacy: ProfilePrivacy,
    enabled: Boolean,
    isOnline: Boolean,
    onToggle: (ProfilePrivacySection, Boolean) -> Unit
) {
    Spacer(Modifier.height(8.dp))
    Text(stringResource(R.string.profile_privacy_description), color = SheetMuted, fontSize = 13.sp,
        lineHeight = 19.sp, textAlign = TextAlign.Center)
    if (!isOnline) {
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.profile_privacy_offline), color = SheetMuted, fontSize = 13.sp,
            textAlign = TextAlign.Center)
    }
    Spacer(Modifier.height(16.dp))
    val shape = RoundedCornerShape(24.dp)
    Column(Modifier.fillMaxWidth().clip(shape).background(Color.White.copy(alpha = 0.06f))
        .border(1.dp, Color.White.copy(alpha = 0.08f), shape)) {
        ProfilePrivacySection.entries.forEachIndexed { index, section ->
            val item = PrivacyItems[index]
            val public = when (section) {
                ProfilePrivacySection.PLAYLISTS -> privacy.showPlaylists
                ProfilePrivacySection.ARTISTS -> privacy.showRecentArtists
                ProfilePrivacySection.SONGS -> privacy.showRecentSongs
                ProfilePrivacySection.FOLLOWING -> privacy.showFollowLists
            }
            if (index > 0) HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
            Row(
                Modifier.fillMaxWidth().heightIn(min = 64.dp)
                    .toggleable(value = public, enabled = enabled, role = Role.Switch, onValueChange = { onToggle(section, it) })
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically
            ) {
                ProfileSheetIcon(item.icon, 40, 20)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(stringResource(item.title), color = GrandSoniqTextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text(stringResource(item.description),
                        color = SheetMuted, fontSize = 12.5.sp, lineHeight = 17.sp)
                }
                Box(
                    Modifier.size(width = 52.dp, height = 32.dp).alpha(if (enabled) 1f else 0.45f)
                        .background(if (public) GrandSoniqAccent else Color.White.copy(alpha = 0.20f), CircleShape)
                        .padding(horizontal = 4.dp),
                    contentAlignment = if (public) Alignment.CenterEnd else Alignment.CenterStart
                ) {
                    Box(Modifier.size(24.dp).background(if (public) GrandSoniqOnAccent else GrandSoniqTextPrimary, CircleShape))
                }
            }
        }
    }
}

@Composable
internal fun followListTitle(followers: Boolean) = stringResource(
    if (followers) R.string.profile_hidden_followers_title else R.string.profile_following_title
)



@Composable
internal fun HiddenListNotice(title: String, profileName: String, onDismiss: () -> Unit, hazeState: HazeState) {
    GlassBottomSheet(title, onDismiss, hazeState) { HiddenNoticeContent(profileName, onDismiss) }
}

@Composable
private fun HiddenNoticeContent(profileName: String, onClose: () -> Unit) {
    Spacer(Modifier.height(24.dp))
    ProfileSheetIcon(GrandSoniqIcons.Lock, 64, 30)
    Spacer(Modifier.height(12.dp))
    Text(stringResource(R.string.profile_hidden_list_title), color = GrandSoniqTextPrimary, fontSize = 17.sp,
        fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    Spacer(Modifier.height(6.dp))
    Text(stringResource(R.string.profile_hidden_list_description, profileName), Modifier.widthIn(max = 280.dp),
        color = SheetMuted, fontSize = 14.sp, lineHeight = 20.sp, textAlign = TextAlign.Center)
    Spacer(Modifier.height(26.dp))
    ProfileOutlineButton(stringResource(R.string.common_close), onClose, Modifier.fillMaxWidth())
}

@Composable
private fun ProfileSheetIcon(icon: ImageVector, circleSize: Int, iconSize: Int) {
    Box(Modifier.size(circleSize.dp).background(GrandSoniqAccent.copy(alpha = 0.16f), CircleShape),
        contentAlignment = Alignment.Center) {
        Icon(icon, null, Modifier.size(iconSize.dp), tint = GrandSoniqAccent)
    }
}

@Composable
private fun ProfileActionButton(label: String, onClick: () -> Unit, modifier: Modifier, enabled: Boolean = true) {
    Button(
        onClick = onClick, modifier = modifier.heightIn(min = 56.dp), enabled = enabled, shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = GrandSoniqAccent, contentColor = GrandSoniqOnAccent,
            disabledContainerColor = GrandSoniqAccent.copy(alpha = 0.30f),
            disabledContentColor = GrandSoniqOnAccent.copy(alpha = 0.50f)
        )
    ) { Text(label, fontSize = 16.sp, fontWeight = FontWeight.Bold) }
}

@Composable
private fun ProfileOutlineButton(label: String, onClick: () -> Unit, modifier: Modifier, enabled: Boolean = true) {
    OutlinedButton(
        onClick = onClick, enabled = enabled, modifier = modifier.heightIn(min = 56.dp), shape = CircleShape,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f))
    ) { Text(label, color = GrandSoniqTextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold) }
}

@Preview(name = "VI", widthDp = 390, locale = "vi", showBackground = true, backgroundColor = 0xFF111514)
@Preview(name = "EN", widthDp = 390, locale = "en", showBackground = true, backgroundColor = 0xFF111514)
private annotation class ProfileSheetLocalePreview

@ProfileSheetLocalePreview
@Composable
private fun EditProfileSheetPreview() {
    GlassSheetPreview(stringResource(R.string.profile_edit_title)) {
        EditProfileFields("Thanh Hương", "Thanh Hương", null, {}, {}, false, true, {}, {})
    }
}

@ProfileSheetLocalePreview
@Composable
private fun ProfilePrivacySheetPreview() {
    GlassSheetPreview(stringResource(R.string.profile_privacy_title), bottomPadding = PrivacySheetBottomPadding) {
        PrivacyFields(ProfilePrivacy(showRecentArtists = false), true, true, { _, _ -> })
    }
}

@ProfileSheetLocalePreview
@Composable
private fun HiddenListNoticePreview() {
    GlassSheetPreview(stringResource(R.string.profile_hidden_followers_title)) {
        HiddenNoticeContent("Thanh Hương", {})
    }
}
