package ntu.ntth.grandsoniq.feature.auth.ui

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.feature.auth.viewmodel.ChangeEmailViewModel
import ntu.ntth.grandsoniq.core.ui.icons.GrandSoniqIcons
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqBackground
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqError
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqOnAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqPanel
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextMuted
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextPrimary
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTheme

enum class ChangeEmailStep {
    INPUT_EMAIL,
    VERIFY_OTP,
    SUCCESS
}

data class ChangeEmailUiState(
    val step: ChangeEmailStep = ChangeEmailStep.INPUT_EMAIL,
    val oldEmail: String = "",
    val newEmail: String = "",
    val currentPassword: String = "",
    val requiresCurrentPassword: Boolean = true,
    val otpCode: String = "",
    val resendCooldownSeconds: Int = 0,
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null
)

@Composable
internal fun ChangeEmailRoute(
    profileEmail: String,
    onExit: () -> Unit,
    viewModel: ChangeEmailViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(profileEmail) {
        viewModel.onProfileEmailChanged(profileEmail)
    }
    val goBack: () -> Unit = {
        if (!state.isSubmitting) {
            if (state.step == ChangeEmailStep.VERIFY_OTP) viewModel.backToEmail() else onExit()
        }
    }
    BackHandler(enabled = state.isSubmitting || state.step == ChangeEmailStep.VERIFY_OTP, onBack = goBack)
    ChangeEmailScreen(
        state = state,
        onBack = goBack,
        onNewEmailChange = viewModel::onNewEmailChange,
        onCurrentPasswordChange = viewModel::onCurrentPasswordChange,
        onSendCode = viewModel::sendCode,
        onOtpCodeChange = viewModel::onOtpCodeChange,
        onResendCode = viewModel::resendCode,
        onConfirmOtp = viewModel::confirmCode,
        onDone = onExit
    )
}

@Composable
fun ChangeEmailScreen(
    state: ChangeEmailUiState,
    onBack: () -> Unit,
    onNewEmailChange: (String) -> Unit,
    onCurrentPasswordChange: (String) -> Unit,
    onSendCode: () -> Unit,
    onOtpCodeChange: (String) -> Unit,
    onResendCode: () -> Unit,
    onConfirmOtp: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(GrandSoniqBackground)
            .navigationBarsPadding()
            .imePadding()
    ) {
        if (state.step != ChangeEmailStep.SUCCESS) {
            ChangeEmailTopBar(
                title = stringResource(
                    if (state.step == ChangeEmailStep.INPUT_EMAIL) R.string.change_email_title
                    else R.string.change_email_verify_title
                ),
                onBack = onBack
            )
        }

        when (state.step) {
            ChangeEmailStep.INPUT_EMAIL -> ChangeEmailInputStep(
                newEmail = state.newEmail,
                currentPassword = state.currentPassword,
                requiresCurrentPassword = state.requiresCurrentPassword,
                isSubmitting = state.isSubmitting,
                errorMessage = state.errorMessage,
                onNewEmailChange = onNewEmailChange,
                onCurrentPasswordChange = onCurrentPasswordChange,
                onSendCode = onSendCode,
                modifier = Modifier.weight(1f)
            )

            ChangeEmailStep.VERIFY_OTP -> ChangeEmailOtpStep(
                targetEmail = state.newEmail,
                otpCode = state.otpCode,
                resendCooldownSeconds = state.resendCooldownSeconds,
                isSubmitting = state.isSubmitting,
                errorMessage = state.errorMessage,
                onOtpCodeChange = onOtpCodeChange,
                onResendCode = onResendCode,
                onConfirmOtp = onConfirmOtp,
                modifier = Modifier.weight(1f)
            )

            ChangeEmailStep.SUCCESS -> ChangeEmailSuccessStep(
                oldEmail = state.oldEmail,
                newEmail = state.newEmail,
                onDone = onDone,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ChangeEmailTopBar(
    title: String,
    onBack: () -> Unit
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
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun ChangeEmailInputStep(
    newEmail: String,
    currentPassword: String,
    requiresCurrentPassword: Boolean,
    isSubmitting: Boolean,
    errorMessage: String?,
    onNewEmailChange: (String) -> Unit,
    onCurrentPasswordChange: (String) -> Unit,
    onSendCode: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = stringResource(R.string.change_email_subtitle),
                color = GrandSoniqTextMuted,
                fontSize = 13.sp,
                lineHeight = 19.sp
            )

            val fieldColors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = GrandSoniqTextPrimary,
                unfocusedTextColor = GrandSoniqTextPrimary,
                focusedBorderColor = GrandSoniqAccent,
                unfocusedBorderColor = Color.White.copy(alpha = 0.14f),
                focusedLabelColor = GrandSoniqAccent,
                unfocusedLabelColor = GrandSoniqTextMuted
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(GrandSoniqPanel.copy(alpha = 0.85f))
                    .border(1.dp, Color.White.copy(alpha = 0.07f), RoundedCornerShape(24.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                OutlinedTextField(
                    value = newEmail,
                    onValueChange = onNewEmailChange,
                    enabled = !isSubmitting,
                    label = { Text(stringResource(R.string.change_email_new_label)) },
                    placeholder = { Text(stringResource(R.string.change_email_new_placeholder)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    colors = fieldColors,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                if (requiresCurrentPassword) {
                    AuthPasswordOutlinedField(
                        value = currentPassword,
                        onValueChange = onCurrentPasswordChange,
                        label = stringResource(R.string.change_email_password_label),
                        placeholder = stringResource(R.string.change_email_password_placeholder),
                        enabled = !isSubmitting,
                        colors = fieldColors
                    )
                }
            }

            if (!errorMessage.isNullOrBlank()) {
                Text(
                    text = errorMessage,
                    color = GrandSoniqError,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }

        ChangeEmailPrimaryButton(
            text = stringResource(R.string.change_email_send_code_btn),
            isLoading = isSubmitting,
            onClick = onSendCode
        )
    }
}

@Composable
private fun ChangeEmailOtpStep(
    targetEmail: String,
    otpCode: String,
    resendCooldownSeconds: Int,
    isSubmitting: Boolean,
    errorMessage: String?,
    onOtpCodeChange: (String) -> Unit,
    onResendCode: () -> Unit,
    onConfirmOtp: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Spacer(Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .size(60.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(GrandSoniqAccent.copy(alpha = 0.14f))
                    .border(1.dp, GrandSoniqAccent.copy(alpha = 0.30f), RoundedCornerShape(18.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = GrandSoniqIcons.Email,
                    contentDescription = null,
                    tint = GrandSoniqAccent,
                    modifier = Modifier.size(28.dp)
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = stringResource(R.string.change_email_check_inbox_title),
                    color = GrandSoniqTextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stringResource(R.string.change_email_check_inbox_subtitle),
                    color = GrandSoniqTextMuted,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = targetEmail,
                    color = GrandSoniqAccent,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            }

            OtpSixDigitField(
                code = otpCode,
                onCodeChange = onOtpCodeChange,
                modifier = Modifier.padding(vertical = 8.dp)
            )

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = stringResource(R.string.change_email_otp_expiry),
                    color = GrandSoniqTextMuted,
                    fontSize = 12.sp
                )
                TextButton(
                    onClick = onResendCode,
                    enabled = resendCooldownSeconds <= 0 && !isSubmitting
                ) {
                    Text(
                        text = if (resendCooldownSeconds > 0) {
                            stringResource(R.string.change_email_resend_countdown, resendCooldownSeconds)
                        } else {
                            stringResource(R.string.change_email_resend_action)
                        },
                        color = if (resendCooldownSeconds > 0) GrandSoniqTextMuted else GrandSoniqAccent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (!errorMessage.isNullOrBlank()) {
                Text(
                    text = errorMessage,
                    color = GrandSoniqError,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )
            }
        }

        ChangeEmailPrimaryButton(
            text = stringResource(R.string.change_email_confirm_btn),
            isLoading = isSubmitting,
            onClick = onConfirmOtp
        )
    }
}

@Composable
private fun OtpSixDigitField(
    code: String,
    onCodeChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BasicTextField(
        value = code,
        onValueChange = { raw ->
            val digits = raw.filter { it in '0'..'9' }.take(6)
            onCodeChange(digits)
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        cursorBrush = SolidColor(Color.Transparent),
        textStyle = TextStyle(color = Color.Transparent, fontSize = 1.sp),
        modifier = modifier.fillMaxWidth(),
        decorationBox = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
            ) {
                repeat(6) { index ->
                    val char = code.getOrNull(index)?.toString().orEmpty()
                    val isFocused = index == code.length.coerceAtMost(5)
                    Box(
                        modifier = Modifier
                            .size(width = 46.dp, height = 56.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White.copy(alpha = 0.06f))
                            .border(
                                width = if (isFocused || char.isNotEmpty()) 1.5.dp else 1.dp,
                                color = when {
                                    isFocused -> GrandSoniqAccent
                                    char.isNotEmpty() -> GrandSoniqAccent.copy(alpha = 0.55f)
                                    else -> Color.White.copy(alpha = 0.14f)
                                },
                                shape = RoundedCornerShape(16.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = char,
                            color = GrandSoniqTextPrimary,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    )
}

@Composable
private fun ChangeEmailSuccessStep(
    oldEmail: String,
    newEmail: String,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(GrandSoniqAccent.copy(alpha = 0.14f))
                    .border(2.dp, GrandSoniqAccent, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = GrandSoniqIcons.Check,
                    contentDescription = null,
                    tint = GrandSoniqAccent,
                    modifier = Modifier.size(40.dp)
                )
            }

            Spacer(Modifier.height(22.dp))

            Text(
                text = stringResource(R.string.change_email_success_title),
                color = GrandSoniqTextPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(12.dp))

            Text(
                text = stringResource(R.string.change_email_success_prefix),
                color = GrandSoniqTextMuted,
                fontSize = 14.sp,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(8.dp))

            Text(
                text = newEmail,
                color = GrandSoniqAccent,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(GrandSoniqAccent.copy(alpha = 0.14f))
                    .border(1.dp, GrandSoniqAccent.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            )

            Spacer(Modifier.height(8.dp))

            Text(
                text = stringResource(R.string.change_email_success_suffix),
                color = GrandSoniqTextMuted,
                fontSize = 14.sp,
                textAlign = TextAlign.Center
            )

            if (oldEmail.isNotBlank()) {
                Spacer(Modifier.height(24.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(GrandSoniqPanel.copy(alpha = 0.85f))
                        .border(1.dp, Color.White.copy(alpha = 0.07f), RoundedCornerShape(22.dp))
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.change_email_old_label),
                            color = GrandSoniqTextMuted,
                            fontSize = 13.sp
                        )
                        Text(
                            text = oldEmail,
                            color = GrandSoniqTextMuted,
                            fontSize = 13.sp,
                            textDecoration = TextDecoration.LineThrough,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    HorizontalDivider(
                        color = Color.White.copy(alpha = 0.05f),
                        modifier = Modifier.padding(horizontal = 14.dp)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.change_email_new_summary_label),
                            color = GrandSoniqTextMuted,
                            fontSize = 13.sp
                        )
                        Text(
                            text = newEmail,
                            color = Color(0xFF6EE7B7),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        ChangeEmailPrimaryButton(
            text = stringResource(R.string.change_email_done_btn),
            isLoading = false,
            onClick = onDone
        )
    }
}

@Composable
internal fun AuthPasswordOutlinedField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    colors: androidx.compose.material3.TextFieldColors,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    enabled: Boolean = true
) {
    var passwordVisible by rememberSaveable { mutableStateOf(false) }

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it) } },
        singleLine = true,
        enabled = enabled,
        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        trailingIcon = {
            IconButton(onClick = { passwordVisible = !passwordVisible }, enabled = enabled) {
                Icon(
                    imageVector = if (passwordVisible) GrandSoniqIcons.Visibility else GrandSoniqIcons.VisibilityOff,
                    contentDescription = stringResource(
                        if (passwordVisible) R.string.auth_hide_password else R.string.auth_show_password
                    ),
                    tint = GrandSoniqTextMuted
                )
            }
        },
        colors = colors,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
private fun ChangeEmailPrimaryButton(
    text: String,
    isLoading: Boolean,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = !isLoading,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = GrandSoniqAccent,
            contentColor = GrandSoniqOnAccent
        ),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = GrandSoniqOnAccent
            )
        } else {
            Text(text = text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF111514, heightDp = 760)
@Composable
private fun ChangeEmailInputPreview() {
    GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
        ChangeEmailScreen(
            state = ChangeEmailUiState(
                step = ChangeEmailStep.INPUT_EMAIL,
                newEmail = "anhtuan.new@gmail.com"
            ),
            onBack = {},
            onNewEmailChange = {},
            onCurrentPasswordChange = {},
            onSendCode = {},
            onOtpCodeChange = {},
            onResendCode = {},
            onConfirmOtp = {},
            onDone = {}
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF111514, heightDp = 760)
@Composable
private fun ChangeEmailOtpPreview() {
    GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
        ChangeEmailScreen(
            state = ChangeEmailUiState(
                step = ChangeEmailStep.VERIFY_OTP,
                newEmail = "anhtuan.new@gmail.com",
                otpCode = "4829",
                resendCooldownSeconds = 54
            ),
            onBack = {},
            onNewEmailChange = {},
            onCurrentPasswordChange = {},
            onSendCode = {},
            onOtpCodeChange = {},
            onResendCode = {},
            onConfirmOtp = {},
            onDone = {}
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF111514, heightDp = 760)
@Composable
private fun ChangeEmailSuccessPreview() {
    GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
        ChangeEmailScreen(
            state = ChangeEmailUiState(
                step = ChangeEmailStep.SUCCESS,
                oldEmail = "wuockahn4@gmail.com",
                newEmail = "anhtuan.new@gmail.com"
            ),
            onBack = {},
            onNewEmailChange = {},
            onCurrentPasswordChange = {},
            onSendCode = {},
            onOtpCodeChange = {},
            onResendCode = {},
            onConfirmOtp = {},
            onDone = {}
        )
    }
}
