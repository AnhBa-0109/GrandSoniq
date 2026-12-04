package ntu.ntth.grandsoniq.feature.auth.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.CancellationException
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.auth.DemoRoleAccount
import ntu.ntth.grandsoniq.core.auth.DemoRoleAccounts
import ntu.ntth.grandsoniq.feature.auth.viewmodel.AuthMode
import ntu.ntth.grandsoniq.feature.auth.viewmodel.AuthUiEvent
import ntu.ntth.grandsoniq.feature.auth.viewmodel.AuthUiState
import ntu.ntth.grandsoniq.feature.auth.viewmodel.AuthViewModel
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqBackground
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqDivider
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqError
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqOnAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqPanel
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextMuted
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextPrimary
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTheme

private val AuthFieldContainerColor = Color(0xFF171B18)
private val AuthButtonShape = RoundedCornerShape(12.dp)
private val AuthFieldShape = RoundedCornerShape(12.dp)

@Composable
fun AuthRoute(
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    onAuthSuccess: (displayName: String, email: String) -> Unit = { _, _ -> },
    viewModel: AuthViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var hasNavigatedOut by remember { mutableStateOf(false) }
    val launchFacebookLogin = rememberFacebookLoginLauncher(
        onStart = viewModel::onFacebookLoginStarted,
        onTokenReceived = viewModel::onFacebookTokenReceived,
        onCancel = viewModel::onFacebookCancelled,
        onError = viewModel::onFacebookError
    )
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner, state.mode) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME && state.mode == AuthMode.VERIFY_EMAIL) {
                viewModel.checkVerificationOnce()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val context = LocalContext.current
    val resources = LocalResources.current
    val coroutineScope = rememberCoroutineScope()
    val launchGoogleLogin: () -> Unit = {
        if (!state.isLoading) {
            val resourceId = resources.getIdentifier("default_web_client_id", "string", context.packageName)
            if (resourceId == 0) {
                viewModel.onGoogleLoginFinished("Bản cài đặt này chưa được cấu hình đăng nhập Google.")
            } else {
                viewModel.onGoogleLoginStarted()
                coroutineScope.launch {
                    try {
                        val option = GetSignInWithGoogleOption.Builder(resources.getString(resourceId)).build()
                        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
                        val result = CredentialManager.create(context).getCredential(context, request).credential
                        if (result is CustomCredential &&
                            result.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                        ) {
                            viewModel.onGoogleTokenReceived(GoogleIdTokenCredential.createFrom(result.data).idToken)
                        } else {
                            viewModel.onGoogleLoginFinished("Không nhận được thông tin đăng nhập Google.")
                        }
                    } catch (_: GetCredentialCancellationException) {
                        viewModel.onGoogleLoginFinished()
                    } catch (cancelled: CancellationException) {
                        viewModel.onGoogleLoginFinished()
                        throw cancelled
                    } catch (_: Exception) {
                        viewModel.onGoogleLoginFinished("Không mở được đăng nhập Google. Hãy thử lại.")
                    }
                }
            }
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is AuthUiEvent.ShowMessage -> launch {
                    snackbarHostState.showSnackbar(event.message)
                }
                is AuthUiEvent.AuthSuccess -> {
                    if (!hasNavigatedOut) {
                        hasNavigatedOut = true
                        onAuthSuccess(event.displayName, event.email)
                    }
                }
            }
        }
    }
    LaunchedEffect(state.mode) {
        if (state.mode == AuthMode.VERIFY_EMAIL) {
            viewModel.pollEmailVerification()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = GrandSoniqBackground,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        AuthScreenContent(
            state = state,
            modifier = Modifier.padding(innerPadding),
            onBackFromLogin = onBack,
            onSwitchMode = viewModel::switchMode,
            onDisplayNameChanged = viewModel::onDisplayNameChanged,
            onEmailChanged = viewModel::onEmailChanged,
            onPasswordChanged = viewModel::onPasswordChanged,
            onConfirmPasswordChanged = viewModel::onConfirmPasswordChanged,
            onTogglePasswordVisibility = viewModel::togglePasswordVisibility,
            onToggleConfirmPasswordVisibility = viewModel::toggleConfirmPasswordVisibility,
            onForgotPasswordClick = viewModel::openForgotPasswordDialog,
            onSubmitLogin = viewModel::submitLogin,
            onSubmitRegister = viewModel::submitRegister,
            onResendVerificationEmail = viewModel::submitResendVerificationEmail,
            onCancelVerification = viewModel::cancelVerificationAndBackToRegister,
           
            onGoogleClick = launchGoogleLogin,
            onFacebookClick = launchFacebookLogin,
            onDemoAccountClick = viewModel::loginWithDemoAccount,
            onContinueAsGuest = viewModel::continueAsGuest
        )
    }

    if (state.showForgotPasswordDialog) {
        ForgotPasswordDemoDialog(
            email = state.resetPasswordEmail,
            onEmailChanged = viewModel::onResetEmailChanged,
            onDismiss = viewModel::dismissForgotPasswordDialog,
            onConfirm = viewModel::submitForgotPassword
        )
    }
}

/**
 * Giao diện không trạng thái (stateless) cho cả màn hình Đăng nhập và Đăng ký.
 */
@Composable
fun AuthScreenContent(
    state: AuthUiState,
    modifier: Modifier = Modifier,
    onBackFromLogin: (() -> Unit)? = null,
    onSwitchMode: (AuthMode) -> Unit,
    onDisplayNameChanged: (String) -> Unit,
    onEmailChanged: (String) -> Unit,
    onPasswordChanged: (String) -> Unit,
    onConfirmPasswordChanged: (String) -> Unit,
    onTogglePasswordVisibility: () -> Unit,
    onToggleConfirmPasswordVisibility: () -> Unit,
    onForgotPasswordClick: () -> Unit,
    onSubmitLogin: () -> Unit,
    onSubmitRegister: () -> Unit,
    onResendVerificationEmail: () -> Unit,
    onCancelVerification: () -> Unit,
    onGoogleClick: () -> Unit,
    onFacebookClick: () -> Unit,
    onDemoAccountClick: (DemoRoleAccount) -> Unit = {},
    onContinueAsGuest: () -> Unit = {}
) {
    AnimatedContent(
        targetState = state.mode,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "auth_mode_transition",
        modifier = modifier
            .fillMaxSize()
            .background(GrandSoniqBackground)
    ) { mode ->
        when (mode) {
            AuthMode.LOGIN -> LoginScreenContent(
                email = state.email,
                password = state.password,
                isPasswordVisible = state.isPasswordVisible,
                isLoading = state.isLoading,
                errorMessage = state.errorMessage,
                onBack = onBackFromLogin,
                onEmailChanged = onEmailChanged,
                onPasswordChanged = onPasswordChanged,
                onTogglePasswordVisibility = onTogglePasswordVisibility,
                onForgotPasswordClick = onForgotPasswordClick,
                onLoginClick = onSubmitLogin,
                onGoogleClick = onGoogleClick,
                onFacebookClick = onFacebookClick,
                onSwitchToRegister = { onSwitchMode(AuthMode.REGISTER) },
                onDemoAccountClick = onDemoAccountClick,
                onContinueAsGuest = onContinueAsGuest
            )

            AuthMode.REGISTER -> RegisterScreenContent(
                displayName = state.displayName,
                email = state.email,
                password = state.password,
                confirmPassword = state.confirmPassword,
                isPasswordVisible = state.isPasswordVisible,
                isConfirmPasswordVisible = state.isConfirmPasswordVisible,
                isLoading = state.isLoading,
                errorMessage = state.errorMessage,
                onBack = { onSwitchMode(AuthMode.LOGIN) },
                onDisplayNameChanged = onDisplayNameChanged,
                onEmailChanged = onEmailChanged,
                onPasswordChanged = onPasswordChanged,
                onConfirmPasswordChanged = onConfirmPasswordChanged,
                onTogglePasswordVisibility = onTogglePasswordVisibility,
                onToggleConfirmPasswordVisibility = onToggleConfirmPasswordVisibility,
                onCreateAccountClick = onSubmitRegister,
                onGoogleClick = onGoogleClick,
                onFacebookClick = onFacebookClick,
                onSwitchToLogin = { onSwitchMode(AuthMode.LOGIN) }
            )
            AuthMode.VERIFY_EMAIL -> VerifyEmailScreenContent(
                email = state.email,
                isLoading = state.isLoading,
                errorMessage = state.errorMessage,
                onResendClick = onResendVerificationEmail,
                onBackToRegister = onCancelVerification
            )
        }
    }
}

@Composable
fun LoginScreenContent(
    email: String,
    password: String,
    isPasswordVisible: Boolean,
    isLoading: Boolean = false,
    errorMessage: String? = null,
    onBack: (() -> Unit)? = null,
    onEmailChanged: (String) -> Unit,
    onPasswordChanged: (String) -> Unit,
    onTogglePasswordVisibility: () -> Unit,
    onForgotPasswordClick: () -> Unit,
    onLoginClick: () -> Unit,
    onGoogleClick: () -> Unit,
    onFacebookClick: () -> Unit,
    onSwitchToRegister: () -> Unit,
    modifier: Modifier = Modifier,
    onDemoAccountClick: (DemoRoleAccount) -> Unit = {},
    onContinueAsGuest: () -> Unit = {}
) {
    AuthPageContainer(
        footerPromptText = "Chưa có tài khoản?",
        footerActionText = "Đăng ký",
        onFooterActionClick = onSwitchToRegister,
        modifier = modifier
    ) {
        if (onBack != null) {
            AuthTopBackButton(onBack = onBack)
        } else {
            Spacer(Modifier.height(28.dp))
        }

        AuthBrandHeader()

        Spacer(Modifier.height(24.dp))

        Text(
            text = "Đăng nhập",
            color = GrandSoniqTextPrimary,
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(Modifier.height(18.dp))

        AuthLabeledTextField(
            label = "Email",
            value = email,
            onValueChange = onEmailChanged,
            placeholder = "ban@example.com",
            keyboardType = KeyboardType.Email,
            imeAction = ImeAction.Next
        )

        Spacer(Modifier.height(14.dp))

        AuthLabeledTextField(
            label = "Mật khẩu",
            value = password,
            onValueChange = onPasswordChanged,
            placeholder = "Nhập mật khẩu",
            keyboardType = KeyboardType.Password,
            imeAction = ImeAction.Done,
            isPasswordField = true,
            isPasswordVisible = isPasswordVisible,
            onTogglePasswordVisibility = onTogglePasswordVisibility,
            onImeDone = onLoginClick
        )

        Spacer(Modifier.height(8.dp))

        Box(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Quên mật khẩu?",
                color = GrandSoniqAccent,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onForgotPasswordClick)
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            )
        }

        if (!errorMessage.isNullOrBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = errorMessage,
                color = GrandSoniqError,
                fontSize = 13.sp
            )
        }

        Spacer(Modifier.height(18.dp))

        AuthPrimaryButton(
            text = "Đăng nhập",
            isLoading = isLoading,
            onClick = onLoginClick
        )

        Spacer(Modifier.height(20.dp))

        AuthOrDivider()

        Spacer(Modifier.height(20.dp))

        SocialAuthButton(
            text = "Tiếp tục với Google",
            enabled = !isLoading,
            onClick = onGoogleClick,
            leadingIcon = { GoogleBrandIcon(modifier = Modifier.size(20.dp)) }
        )

        Spacer(Modifier.height(12.dp))

        SocialAuthButton(
            text = "Tiếp tục với Facebook",
            enabled = !isLoading,
            onClick = onFacebookClick,
            leadingIcon = { FacebookBrandIcon(modifier = Modifier.size(20.dp)) }
        )

        Spacer(Modifier.height(10.dp))

        OutlinedButton(
            onClick = onContinueAsGuest,
            enabled = !isLoading,
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp),
            shape = AuthButtonShape,
            border = BorderStroke(1.dp, GrandSoniqDivider)
        ) {
            Text(
                text = "Tiếp tục với tư cách Khách (Guest)",
                color = GrandSoniqTextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(Modifier.height(18.dp))

        DemoRoleLoginSection(
            isLoading = isLoading,
            onDemoClick = onDemoAccountClick
        )
    }
}

@Composable
private fun DemoRoleLoginSection(
    isLoading: Boolean,
    onDemoClick: (DemoRoleAccount) -> Unit
) {
    val accounts = remember { DemoRoleAccounts.presets.filterNot { it.isGuestMode } }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(GrandSoniqPanel)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Tài khoản demo test phân quyền",
            color = GrandSoniqAccent,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Chạm 1 lần để đăng nhập nhanh (mật khẩu chung: ${DemoRoleAccounts.DEMO_PASSWORD})",
            color = GrandSoniqTextMuted,
            fontSize = 11.sp
        )
        accounts.forEach { preset ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(AuthFieldContainerColor)
                    .clickable(enabled = !isLoading) { onDemoClick(preset) }
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = preset.label,
                        color = GrandSoniqTextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    DemoTagPill(
                        text = preset.tierBadge,
                        highlighted = preset.tierBadge == "Premium",
                        warning = preset.isRestricted
                    )
                    preset.roleBadge?.let { role ->
                        DemoTagPill(text = role, highlighted = true, warning = false)
                    }
                    preset.statusBadge?.let { st ->
                        DemoTagPill(text = st, highlighted = false, warning = true)
                    }
                }
                Text(
                    text = preset.email,
                    color = GrandSoniqAccent.copy(alpha = 0.85f),
                    fontSize = 11.sp
                )
                Text(
                    text = preset.description,
                    color = GrandSoniqTextMuted,
                    fontSize = 11.sp
                )
            }
        }
    }
}

@Composable
private fun DemoTagPill(
    text: String,
    highlighted: Boolean,
    warning: Boolean
) {
    val bg = when {
        warning -> GrandSoniqError.copy(alpha = 0.18f)
        highlighted -> GrandSoniqAccent.copy(alpha = 0.2f)
        else -> Color(0xFF28302A)
    }
    val fg = when {
        warning -> GrandSoniqError
        highlighted -> GrandSoniqAccent
        else -> GrandSoniqTextMuted
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 2.dp)
    ) {
        Text(
            text = text,
            color = fg,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun RegisterScreenContent(
    displayName: String,
    email: String,
    password: String,
    confirmPassword: String,
    isPasswordVisible: Boolean,
    isConfirmPasswordVisible: Boolean,
    isLoading: Boolean = false,
    errorMessage: String? = null,
    onBack: () -> Unit,
    onDisplayNameChanged: (String) -> Unit,
    onEmailChanged: (String) -> Unit,
    onPasswordChanged: (String) -> Unit,
    onConfirmPasswordChanged: (String) -> Unit,
    onTogglePasswordVisibility: () -> Unit,
    onToggleConfirmPasswordVisibility: () -> Unit,
    onCreateAccountClick: () -> Unit,
    onGoogleClick: () -> Unit,
    onFacebookClick: () -> Unit,
    onSwitchToLogin: () -> Unit,
    modifier: Modifier = Modifier
) {
    AuthPageContainer(
        footerPromptText = "Đã có tài khoản?",
        footerActionText = "Đăng nhập",
        onFooterActionClick = onSwitchToLogin,
        modifier = modifier
    ) {
        AuthTopBackButton(onBack = onBack)

        AuthBrandHeader()

        Spacer(Modifier.height(18.dp))

        Text(
            text = "Đăng ký",
            color = GrandSoniqTextPrimary,
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(Modifier.height(16.dp))

        AuthLabeledTextField(
            label = "Tên hiển thị",
            value = displayName,
            onValueChange = onDisplayNameChanged,
            placeholder = "Nhập tên hiển thị",
            keyboardType = KeyboardType.Text,
            imeAction = ImeAction.Next
        )

        Spacer(Modifier.height(12.dp))

        AuthLabeledTextField(
            label = "Email",
            value = email,
            onValueChange = onEmailChanged,
            placeholder = "ban@example.com",
            keyboardType = KeyboardType.Email,
            imeAction = ImeAction.Next
        )

        Spacer(Modifier.height(12.dp))

        AuthLabeledTextField(
            label = "Mật khẩu",
            value = password,
            onValueChange = onPasswordChanged,
            placeholder = "Tạo mật khẩu",
            keyboardType = KeyboardType.Password,
            imeAction = ImeAction.Next,
            isPasswordField = true,
            isPasswordVisible = isPasswordVisible,
            onTogglePasswordVisibility = onTogglePasswordVisibility
        )

        Spacer(Modifier.height(12.dp))

        AuthLabeledTextField(
            label = "Xác nhận mật khẩu",
            value = confirmPassword,
            onValueChange = onConfirmPasswordChanged,
            placeholder = "Nhập lại mật khẩu",
            keyboardType = KeyboardType.Password,
            imeAction = ImeAction.Done,
            isPasswordField = true,
            isPasswordVisible = isConfirmPasswordVisible,
            onTogglePasswordVisibility = onToggleConfirmPasswordVisibility,
            onImeDone = onCreateAccountClick
        )

        if (!errorMessage.isNullOrBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = errorMessage,
                color = GrandSoniqError,
                fontSize = 13.sp
            )
        }

        Spacer(Modifier.height(18.dp))

        AuthPrimaryButton(
            text = "Tạo tài khoản",
            isLoading = isLoading,
            onClick = onCreateAccountClick
        )

        Spacer(Modifier.height(18.dp))

        AuthOrDivider()

        Spacer(Modifier.height(18.dp))

        SocialAuthButton(
            text = "Đăng kí với Google",
            enabled = !isLoading,
            onClick = onGoogleClick,
            leadingIcon = { GoogleBrandIcon(modifier = Modifier.size(20.dp)) }
        )

        Spacer(Modifier.height(12.dp))

        SocialAuthButton(
            text = "Đăng kí với Facebook",
            enabled = !isLoading,
            onClick = onFacebookClick,
            leadingIcon = { FacebookBrandIcon(modifier = Modifier.size(20.dp)) }
        )
    }
}
@Composable
fun VerifyEmailScreenContent(
    email: String,
    isLoading: Boolean = false,
    errorMessage: String? = null,
    onResendClick: () -> Unit,
    onBackToRegister: () -> Unit,
    modifier: Modifier = Modifier
) {
    AuthPageContainer(
        footerPromptText = "Sai địa chỉ email?",
        footerActionText = "Quay lại đăng ký",
        onFooterActionClick = onBackToRegister,
        modifier = modifier
    ) {
        AuthTopBackButton(onBack = onBackToRegister)
        AuthBrandHeader()
        Spacer(Modifier.height(24.dp))
        Text(
            text = "Xác thực Email",
            color = GrandSoniqTextPrimary,
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = "Chúng tôi đã gửi liên kết xác thực đến:\n$email\n\nVui lòng mở email (kiểm tra cả mục Spam) và bấm vào liên kết. Ứng dụng sẽ tự động chuyển trang ngay sau khi bạn xác nhận.",
            color = GrandSoniqTextMuted,
            fontSize = 14.sp,
            lineHeight = 20.sp
        )
        if (!errorMessage.isNullOrBlank()) {
            Spacer(Modifier.height(14.dp))
            Text(text = errorMessage, color = GrandSoniqError, fontSize = 13.sp)
        }
        Spacer(Modifier.height(28.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            CircularProgressIndicator(
                color = GrandSoniqAccent,
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = "Đang chờ xác nhận từ email...",
                color = GrandSoniqAccent,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
        }
        Spacer(Modifier.height(24.dp))
        OutlinedButton(
            onClick = onResendClick,
            enabled = !isLoading,
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = AuthButtonShape,
            border = BorderStroke(1.dp, GrandSoniqDivider),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = AuthFieldContainerColor,
                contentColor = GrandSoniqTextPrimary
            )
        ) {
            Text(text = "Gửi lại email xác thực", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun AuthPageContainer(
    footerPromptText: String,
    footerActionText: String,
    onFooterActionClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(GrandSoniqBackground)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight)
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                content()
            }
            Column(modifier = Modifier.fillMaxWidth()) {
                Spacer(Modifier.height(20.dp))
                AuthFooterSwitch(
                    promptText = footerPromptText,
                    actionText = footerActionText,
                    onActionClick = onFooterActionClick
                )
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun AuthTopBackButton(onBack: () -> Unit) {
    Box(modifier = Modifier.fillMaxWidth()) {
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .size(36.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Quay lại",
                tint = GrandSoniqTextPrimary
            )
        }
    }
}

@Composable
private fun AuthBrandHeader() {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(
            painter = painterResource(id = R.drawable.logo),
            contentDescription = "GrandSoniq",
            modifier = Modifier
                .size(74.dp)
                .clip(RoundedCornerShape(18.dp))
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "GrandSoniq",
            color = GrandSoniqTextPrimary,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.2.sp
        )
    }
}

@Composable
private fun AuthLabeledTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    keyboardType: KeyboardType,
    imeAction: ImeAction,
    isPasswordField: Boolean = false,
    isPasswordVisible: Boolean = false,
    onTogglePasswordVisibility: (() -> Unit)? = null,
    onImeDone: (() -> Unit)? = null
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            color = GrandSoniqTextPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = AuthFieldShape,
            placeholder = {
                Text(
                    text = placeholder,
                    color = GrandSoniqTextMuted.copy(alpha = 0.72f),
                    fontSize = 14.sp
                )
            },
            visualTransformation = if (isPasswordField && !isPasswordVisible) {
                PasswordVisualTransformation()
            } else {
                VisualTransformation.None
            },
            trailingIcon = if (isPasswordField && onTogglePasswordVisibility != null) {
                {
                    IconButton(onClick = onTogglePasswordVisibility) {
                        Icon(
                            imageVector = if (isPasswordVisible) {
                                Icons.Outlined.Visibility
                            } else {
                                Icons.Outlined.VisibilityOff
                            },
                            contentDescription = if (isPasswordVisible) {
                                "Ẩn mật khẩu"
                            } else {
                                "Hiện mật khẩu"
                            },
                            tint = GrandSoniqTextMuted
                        )
                    }
                }
            } else {
                null
            },
            keyboardOptions = KeyboardOptions(
                keyboardType = keyboardType,
                imeAction = imeAction
            ),
            keyboardActions = KeyboardActions(
                onDone = { onImeDone?.invoke() }
            ),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = AuthFieldContainerColor,
                unfocusedContainerColor = AuthFieldContainerColor,
                focusedBorderColor = GrandSoniqAccent,
                unfocusedBorderColor = GrandSoniqDivider,
                focusedTextColor = GrandSoniqTextPrimary,
                unfocusedTextColor = GrandSoniqTextPrimary,
                cursorColor = GrandSoniqAccent
            )
        )
    }
}

@Composable
private fun AuthPrimaryButton(
    text: String,
    isLoading: Boolean = false,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = !isLoading,
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp),
        shape = AuthButtonShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = GrandSoniqAccent,
            contentColor = GrandSoniqOnAccent,
            disabledContainerColor = GrandSoniqAccent.copy(alpha = 0.6f),
            disabledContentColor = GrandSoniqOnAccent
        ),
        contentPadding = PaddingValues(vertical = 12.dp)
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                color = GrandSoniqOnAccent,
                strokeWidth = 2.dp,
                modifier = Modifier.size(20.dp)
            )
        } else {
            Text(
                text = text,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun AuthOrDivider() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            color = GrandSoniqDivider
        )
        Text(
            text = "hoặc",
            color = GrandSoniqTextMuted,
            fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = 12.dp)
        )
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            color = GrandSoniqDivider
        )
    }
}

@Composable
private fun SocialAuthButton(
    text: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
    leadingIcon: @Composable () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
        shape = AuthButtonShape,
        border = BorderStroke(1.dp, GrandSoniqDivider),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = AuthFieldContainerColor,
            contentColor = GrandSoniqTextPrimary
        ),
        contentPadding = PaddingValues(horizontal = 16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            leadingIcon()
            Spacer(Modifier.width(10.dp))
            Text(
                text = text,
                color = GrandSoniqTextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun AuthFooterSwitch(
    promptText: String,
    actionText: String,
    onActionClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "$promptText ",
            color = GrandSoniqTextMuted,
            fontSize = 13.sp
        )
        Text(
            text = actionText,
            color = GrandSoniqAccent,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .clickable(onClick = onActionClick)
                .padding(horizontal = 4.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun GoogleBrandIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val strokeWidth = size.minDimension * 0.21f
        val inset = strokeWidth / 2f + 1f
        val arcTopLeft = Offset(inset, inset)
        val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
        val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Butt)

        drawArc(
            color = Color(0xFFEA4335),
            startAngle = -146f,
            sweepAngle = 104f,
            useCenter = false,
            topLeft = arcTopLeft,
            size = arcSize,
            style = stroke
        )
        drawArc(
            color = Color(0xFFFBBC05),
            startAngle = 146f,
            sweepAngle = 68f,
            useCenter = false,
            topLeft = arcTopLeft,
            size = arcSize,
            style = stroke
        )
        drawArc(
            color = Color(0xFF34A853),
            startAngle = 42f,
            sweepAngle = 104f,
            useCenter = false,
            topLeft = arcTopLeft,
            size = arcSize,
            style = stroke
        )
        drawArc(
            color = Color(0xFF4285F4),
            startAngle = -4f,
            sweepAngle = 48f,
            useCenter = false,
            topLeft = arcTopLeft,
            size = arcSize,
            style = stroke
        )
        drawLine(
            color = Color(0xFF4285F4),
            start = Offset(size.width * 0.50f, size.height * 0.50f),
            end = Offset(size.width - inset + strokeWidth * 0.12f, size.height * 0.50f),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Butt
        )
    }
}

@Composable
private fun FacebookBrandIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        drawCircle(color = Color(0xFF1877F2))

        val path = Path().apply {
            moveTo(w * 0.43f, h * 0.99f)
            lineTo(w * 0.57f, h * 0.99f)
            lineTo(w * 0.57f, h * 0.57f)
            lineTo(w * 0.69f, h * 0.57f)
            lineTo(w * 0.71f, h * 0.44f)
            lineTo(w * 0.57f, h * 0.44f)
            lineTo(w * 0.57f, h * 0.36f)
            cubicTo(
                w * 0.57f, h * 0.31f,
                w * 0.60f, h * 0.29f,
                w * 0.66f, h * 0.29f
            )
            lineTo(w * 0.72f, h * 0.29f)
            lineTo(w * 0.72f, h * 0.18f)
            lineTo(w * 0.61f, h * 0.18f)
            cubicTo(
                w * 0.49f, h * 0.18f,
                w * 0.43f, h * 0.25f,
                w * 0.43f, h * 0.35f
            )
            lineTo(w * 0.43f, h * 0.44f)
            lineTo(w * 0.33f, h * 0.44f)
            lineTo(w * 0.33f, h * 0.57f)
            lineTo(w * 0.43f, h * 0.57f)
            close()
        }
        drawPath(path = path, color = Color.White)
    }
}

@Composable
private fun ForgotPasswordDemoDialog(
    email: String,
    onEmailChanged: (String) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GrandSoniqPanel,
        titleContentColor = GrandSoniqTextPrimary,
        textContentColor = GrandSoniqTextMuted,
        title = {
            Text(
                text = "Quên mật khẩu?",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Nhập email đã đăng ký để nhận liên kết đặt lại mật khẩu.",
                    fontSize = 13.sp
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = onEmailChanged,
                    singleLine = true,
                    shape = AuthFieldShape,
                    placeholder = { Text("ban@example.com") },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Done
                    ),
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = AuthFieldContainerColor,
                        unfocusedContainerColor = AuthFieldContainerColor,
                        focusedBorderColor = GrandSoniqAccent,
                        unfocusedBorderColor = GrandSoniqDivider,
                        focusedTextColor = GrandSoniqTextPrimary,
                        unfocusedTextColor = GrandSoniqTextPrimary
                    )
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Gửi liên kết", color = GrandSoniqAccent, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Hủy", color = GrandSoniqTextMuted)
            }
        }
    )
}

@Preview(name = "Màn hình Đăng Nhập", showBackground = true, backgroundColor = 0xFF111514, heightDp = 820)
@Composable
private fun LoginScreenPreview() {
    GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
        LoginScreenContent(
            email = "",
            password = "",
            isPasswordVisible = false,
            onEmailChanged = {},
            onPasswordChanged = {},
            onTogglePasswordVisibility = {},
            onForgotPasswordClick = {},
            onLoginClick = {},
            onGoogleClick = {},
            onFacebookClick = {},
            onSwitchToRegister = {}
        )
    }
}

@Preview(name = "Màn hình Đăng Ký", showBackground = true, backgroundColor = 0xFF111514, heightDp = 820)
@Composable
private fun RegisterScreenPreview() {
    GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
        RegisterScreenContent(
            displayName = "",
            email = "",
            password = "",
            confirmPassword = "",
            isPasswordVisible = false,
            isConfirmPasswordVisible = false,
            onBack = {},
            onDisplayNameChanged = {},
            onEmailChanged = {},
            onPasswordChanged = {},
            onConfirmPasswordChanged = {},
            onTogglePasswordVisibility = {},
            onToggleConfirmPasswordVisibility = {},
            onCreateAccountClick = {},
            onGoogleClick = {},
            onFacebookClick = {},
            onSwitchToLogin = {}
        )
    }
}

@Preview(
    name = "Demo Đăng Nhập & Đăng Ký",
    showBackground = true,
    backgroundColor = 0xFF1F2220,
    widthDp = 820,
    heightDp = 840
)
@Composable
private fun AuthDemoSideBySidePreview() {
    GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF1F2220))
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Màn hình Đăng Nhập",
                    color = GrandSoniqTextMuted,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                Box(modifier = Modifier.weight(1f)) {
                    LoginScreenContent(
                        email = "",
                        password = "",
                        isPasswordVisible = false,
                        onEmailChanged = {},
                        onPasswordChanged = {},
                        onTogglePasswordVisibility = {},
                        onForgotPasswordClick = {},
                        onLoginClick = {},
                        onGoogleClick = {},
                        onFacebookClick = {},
                        onSwitchToRegister = {}
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Màn hình Đăng Ký",
                    color = GrandSoniqTextMuted,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                Box(modifier = Modifier.weight(1f)) {
                    RegisterScreenContent(
                        displayName = "",
                        email = "",
                        password = "",
                        confirmPassword = "",
                        isPasswordVisible = false,
                        isConfirmPasswordVisible = false,
                        onBack = {},
                        onDisplayNameChanged = {},
                        onEmailChanged = {},
                        onPasswordChanged = {},
                        onConfirmPasswordChanged = {},
                        onTogglePasswordVisibility = {},
                        onToggleConfirmPasswordVisibility = {},
                        onCreateAccountClick = {},
                        onGoogleClick = {},
                        onFacebookClick = {},
                        onSwitchToLogin = {}
                    )
                }
            }
        }
    }
}
