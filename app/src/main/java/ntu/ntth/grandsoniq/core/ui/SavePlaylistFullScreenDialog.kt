package ntu.ntth.grandsoniq.core.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.ui.icons.GrandSoniqIcons
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqBackground
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqBackgroundGlow
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqDivider
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqElevated
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqOnAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqPanel
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextMuted
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextPrimary
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTheme

/**
 * Full-screen dialog for saving a playlist (e.g. saving an AI/curated playlist as a personal
 * playlist or saving the playback queue as a playlist), exposing dedicated fields for playlist
 * name, detailed description, and public visibility.
 */
@Composable
fun SavePlaylistFullScreenDialog(
    title: String,
    defaultName: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (name: String, description: String, isPublic: Boolean) -> Unit,
    subtitle: String? = null,
    defaultDescription: String = "",
    defaultPublic: Boolean = false,
    coverUrl: String = "",
    songCount: Int = 0,
    isSaving: Boolean = false,
    errorMessage: String? = null
) {
    Dialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        SavePlaylistFullScreenContent(
            title = title,
            defaultName = defaultName,
            confirmLabel = confirmLabel,
            onDismiss = onDismiss,
            onConfirm = onConfirm,
            subtitle = subtitle,
            defaultDescription = defaultDescription,
            defaultPublic = defaultPublic,
            coverUrl = coverUrl,
            songCount = songCount,
            isSaving = isSaving,
            errorMessage = errorMessage
        )
    }
}

@Composable
internal fun SavePlaylistFullScreenContent(
    title: String,
    defaultName: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (name: String, description: String, isPublic: Boolean) -> Unit,
    subtitle: String? = null,
    defaultDescription: String = "",
    defaultPublic: Boolean = false,
    coverUrl: String = "",
    songCount: Int = 0,
    isSaving: Boolean = false,
    errorMessage: String? = null
) {
    var name by remember(defaultName) { mutableStateOf(defaultName) }
    var description by remember(defaultDescription) { mutableStateOf(defaultDescription) }
    var isPublic by remember(defaultName, defaultPublic) { mutableStateOf(defaultPublic) }
    val canSubmit = name.isNotBlank() && !isSaving

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = GrandSoniqAccent,
        unfocusedBorderColor = GrandSoniqDivider,
        focusedContainerColor = GrandSoniqPanel,
        unfocusedContainerColor = GrandSoniqPanel.copy(alpha = 0.72f),
        focusedTextColor = GrandSoniqTextPrimary,
        unfocusedTextColor = GrandSoniqTextPrimary,
        cursorColor = GrandSoniqAccent,
        focusedLabelColor = GrandSoniqAccent,
        unfocusedLabelColor = GrandSoniqTextMuted
    )

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = GrandSoniqBackground
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            GrandSoniqBackgroundGlow.copy(alpha = 0.28f),
                            GrandSoniqBackground,
                            GrandSoniqBackground
                        )
                    )
                )
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onDismiss,
                    enabled = !isSaving
                ) {
                    Text(
                        text = stringResource(R.string.common_cancel),
                        color = if (isSaving) GrandSoniqTextMuted else GrandSoniqTextPrimary,
                        fontSize = 15.sp
                    )
                }

                Text(
                    text = title,
                    color = GrandSoniqTextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp)
                )

                TextButton(
                    onClick = { onConfirm(name, description, isPublic) },
                    enabled = canSubmit
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            color = GrandSoniqAccent,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Text(
                            text = confirmLabel,
                            color = if (canSubmit) GrandSoniqAccent else GrandSoniqTextMuted,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            HorizontalDivider(color = GrandSoniqDivider.copy(alpha = 0.65f))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                if (!errorMessage.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0x28FF6B6B),
                        border = BorderStroke(1.dp, Color(0x66FF6B6B)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = errorMessage,
                            color = Color(0xFFFF8F8F),
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(136.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(GrandSoniqElevated)
                            .border(1.dp, GrandSoniqDivider, RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (coverUrl.isNotBlank()) {
                            GrandSoniqArtwork(
                                url = coverUrl,
                                modifier = Modifier.fillMaxSize(),
                                shape = RoundedCornerShape(16.dp)
                            )
                        } else {
                            Icon(
                                imageVector = GrandSoniqIcons.LibraryMusic,
                                contentDescription = null,
                                tint = GrandSoniqAccent,
                                modifier = Modifier.size(48.dp)
                            )
                        }
                    }

                    if (songCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = GrandSoniqPanel,
                            border = BorderStroke(1.dp, GrandSoniqDivider)
                        ) {
                            Text(
                                text = stringResource(R.string.home_playlist_songs_count, songCount),
                                color = GrandSoniqTextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }

                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            color = GrandSoniqTextMuted,
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.queue_playlist_name_label),
                        color = GrandSoniqTextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        placeholder = {
                            Text(
                                text = stringResource(R.string.playlist_name_placeholder),
                                color = GrandSoniqTextMuted
                            )
                        },
                        singleLine = true,
                        enabled = !isSaving,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        trailingIcon = if (name.isNotEmpty() && !isSaving) {
                            {
                                IconButton(onClick = { name = "" }) {
                                    Icon(
                                        imageVector = GrandSoniqIcons.Close,
                                        contentDescription = null,
                                        tint = GrandSoniqTextMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        } else null,
                        shape = RoundedCornerShape(12.dp),
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.queue_playlist_desc_label),
                        color = GrandSoniqTextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        placeholder = {
                            Text(
                                text = stringResource(R.string.playlist_desc_placeholder),
                                color = GrandSoniqTextMuted
                            )
                        },
                        minLines = 4,
                        maxLines = 7,
                        enabled = !isSaving,
                        shape = RoundedCornerShape(12.dp),
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = GrandSoniqPanel,
                    border = BorderStroke(1.dp, GrandSoniqDivider),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(enabled = !isSaving) { isPublic = !isPublic }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(GrandSoniqElevated),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isPublic) GrandSoniqIcons.Public else GrandSoniqIcons.Lock,
                                contentDescription = null,
                                tint = if (isPublic) GrandSoniqAccent else GrandSoniqTextMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.queue_public_switch),
                                color = GrandSoniqTextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = stringResource(
                                    if (isPublic) R.string.playlist_type_public else R.string.playlist_type_private
                                ),
                                color = GrandSoniqTextMuted,
                                fontSize = 12.sp
                            )
                        }
                        Switch(
                            checked = isPublic,
                            onCheckedChange = { isPublic = it },
                            enabled = !isSaving,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = GrandSoniqOnAccent,
                                checkedTrackColor = GrandSoniqAccent,
                                uncheckedTrackColor = GrandSoniqElevated
                            )
                        )
                    }
                }
            }

            Surface(
                color = GrandSoniqBackground.copy(alpha = 0.96f),
                tonalElevation = 0.dp
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(color = GrandSoniqDivider.copy(alpha = 0.65f))
                    Button(
                        onClick = { onConfirm(name, description, isPublic) },
                        enabled = canSubmit,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GrandSoniqAccent,
                            contentColor = GrandSoniqOnAccent,
                            disabledContainerColor = GrandSoniqElevated,
                            disabledContentColor = GrandSoniqTextMuted
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 14.dp)
                            .height(50.dp)
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                color = GrandSoniqOnAccent,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(
                            text = confirmLabel,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0A0D0C, heightDp = 760)
@Composable
private fun SavePlaylistFullScreenContentPreview() {
    GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
        SavePlaylistFullScreenContent(
            title = "Lưu thành playlist cá nhân",
            subtitle = "Tạo bản sao riêng từ playlist này để đặt tên và tự chỉnh sửa theo ý bạn.",
            defaultName = "Daily Mix — Đêm muộn",
            defaultDescription = "Những bản nhạc nhẹ nhàng để thư giãn cuối ngày.",
            defaultPublic = false,
            songCount = 18,
            confirmLabel = "Lưu playlist",
            onDismiss = {},
            onConfirm = { _, _, _ -> }
        )
    }
}
