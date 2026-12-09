package ntu.ntth.grandsoniq.feature.auth.ui

import android.content.ActivityNotFoundException
import android.content.Context
import androidx.core.net.toUri
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import ntu.ntth.grandsoniq.feature.auth.data.PaymentOrigin
import ntu.ntth.grandsoniq.feature.auth.data.isVnPayCheckoutPage
import ntu.ntth.grandsoniq.feature.auth.viewmodel.PaymentCheckMode
import ntu.ntth.grandsoniq.feature.auth.viewmodel.SubscriptionPaymentState
import ntu.ntth.grandsoniq.feature.auth.viewmodel.SubscriptionViewModel

private const val USE_IN_APP_WEBVIEW = true

internal data class PremiumPaymentFlowState(
    val isPremium: Boolean,
    val payment: SubscriptionPaymentState,
    val onCreatePayment: () -> Unit,
    val onCheckPayment: () -> Unit
)

@Composable
internal fun rememberPremiumPaymentFlow(
    accountId: String?,
    origin: PaymentOrigin,
    paymentReturnRequest: Long?,
    onPaymentReturnHandled: (Long) -> Unit,
    onOpenOrderOrigin: (PaymentOrigin) -> Unit,
    viewModel: SubscriptionViewModel
): PremiumPaymentFlowState {
    val premiumAccount by viewModel.premiumAccount.collectAsStateWithLifecycle()
    val accessSummary by viewModel.accessSummary.collectAsStateWithLifecycle()
    val payment by viewModel.payment.collectAsStateWithLifecycle()
    val initialPayment = remember(viewModel, accountId) { viewModel.initialState(accountId) }
    val accountPayment = payment.takeIf { it.uid == accountId } ?: initialPayment
    val checkout by viewModel.checkout.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val context = LocalContext.current
    val checks = remember(accountId) { Channel<PaymentCheckMode>(Channel.CONFLATED) }
    val returnRequest by rememberUpdatedState(paymentReturnRequest)
    val onReturnHandled by rememberUpdatedState(onPaymentReturnHandled)

    LaunchedEffect(viewModel, accountId, lifecycle, checks, origin) {
        val uid = accountId ?: return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            merge(
                snapshotFlow { returnRequest }.filterNotNull()
                    .map { PaymentCheckRequest(PaymentCheckMode.DEEP_LINK, it) },
                checks.receiveAsFlow().map { PaymentCheckRequest(it) }
            ).onStart {
                if (returnRequest == null) emit(PaymentCheckRequest(PaymentCheckMode.RESUME))
            }.collectLatest { request ->
                request.returnRequest?.let {
                    viewModel.checkout.value?.takeIf { it.uid == uid }?.let { viewModel.finishCheckout(it) }
                    onReturnHandled(it)
                }
                viewModel.checkPendingOrder(uid, request.mode, origin)
            }
        }
    }
    checkout?.takeIf { it.uid == accountId }?.let { launch ->
        key(launch) {
            var showWebView by remember { mutableStateOf(USE_IN_APP_WEBVIEW) }
            fun openBrowser(): Boolean {
                if (!openVnPayCustomTab(context, launch.url)) return false
                viewModel.finishCheckout(launch)
                return true
            }
            if (!USE_IN_APP_WEBVIEW) {
                LaunchedEffect(launch) {
                    if (!openBrowser()) showWebView = true
                }
            }
            if (showWebView) {
                VnPayCheckoutScreen(
                    paymentUrl = launch.url,
                    onReturn = {
                        if (viewModel.finishCheckout(launch)) checks.trySend(PaymentCheckMode.DEEP_LINK)
                    },
                    onCancel = { viewModel.finishCheckout(launch, canceled = true) },
                    onOpenBrowser = ::openBrowser
                )
            }
        }
    }

    return key(accountId) {
        PremiumPaymentFlowState(
            isPremium = premiumAccount?.let {
                it.uid == accountId && accessSummary.hasEffectivePremium
            } == true,
            payment = accountPayment,
            onCreatePayment = { accountId?.let { viewModel.createPayment(it, origin) } },
            onCheckPayment = {
                val savedOrigin = viewModel.initialState(accountId).order?.origin
                if (savedOrigin != null && savedOrigin != origin) onOpenOrderOrigin(savedOrigin)
                else checks.trySend(PaymentCheckMode.MANUAL)
            }
        )
    }
}

private data class PaymentCheckRequest(val mode: PaymentCheckMode, val returnRequest: Long? = null)

private fun openVnPayCustomTab(context: Context, url: String): Boolean {
    if (!isVnPayCheckoutPage(url)) return false
    return try {
        CustomTabsIntent.Builder().build().launchUrl(context, url.toUri())
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }
}
