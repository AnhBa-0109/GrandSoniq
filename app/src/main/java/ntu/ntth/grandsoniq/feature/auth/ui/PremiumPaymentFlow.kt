package ntu.ntth.grandsoniq.feature.auth.ui

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import ntu.ntth.grandsoniq.feature.auth.viewmodel.PaymentCheckMode
import ntu.ntth.grandsoniq.feature.auth.viewmodel.SubscriptionPaymentState
import ntu.ntth.grandsoniq.feature.auth.viewmodel.SubscriptionViewModel

internal data class PremiumPaymentFlowState(
    val isPremium: Boolean,
    val payment: SubscriptionPaymentState,
    val onCreatePayment: () -> Unit,
    val onCheckPayment: () -> Unit
)

@Composable
internal fun rememberPremiumPaymentFlow(
    accountId: String?,
    paymentReturnRequest: Long?,
    onPaymentReturnHandled: (Long) -> Unit,
    viewModel: SubscriptionViewModel
): PremiumPaymentFlowState {
    val premiumAccount by viewModel.premiumAccount.collectAsStateWithLifecycle()
    val accessSummary by viewModel.accessSummary.collectAsStateWithLifecycle()
    val payment by viewModel.payment.collectAsStateWithLifecycle()
    val initialPayment = remember(viewModel, accountId) { viewModel.initialState(accountId) }
    val accountPayment = payment.takeIf { it.uid == accountId } ?: initialPayment
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val manualChecks = remember(accountId) { Channel<Unit>(Channel.CONFLATED) }
    val returnRequest by rememberUpdatedState(paymentReturnRequest)
    val onReturnHandled by rememberUpdatedState(onPaymentReturnHandled)

    LaunchedEffect(viewModel, accountId, lifecycle, manualChecks) {
        val uid = accountId ?: return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            merge(
                snapshotFlow { returnRequest }.filterNotNull()
                    .map { PaymentCheckRequest(PaymentCheckMode.DEEP_LINK, it) },
                manualChecks.receiveAsFlow().map { PaymentCheckRequest(PaymentCheckMode.MANUAL) }
            ).onStart {
                if (returnRequest == null) emit(PaymentCheckRequest(PaymentCheckMode.RESUME))
            }.collectLatest { request ->
                request.returnRequest?.let(onReturnHandled)
                viewModel.checkPendingOrder(uid, request.mode)
            }
        }
    }
    LaunchedEffect(viewModel, accountId, lifecycle, context) {
        if (accountId == null) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            viewModel.checkout.collect { launch ->
                if (launch?.uid != accountId) return@collect
                val opened = try {
                    CustomTabsIntent.Builder().build().launchUrl(context, Uri.parse(launch.url))
                    true
                } catch (_: ActivityNotFoundException) {
                    false
                } catch (_: SecurityException) {
                    false
                }
                viewModel.checkoutOpened(launch, opened)
            }
        }
    }

    return key(accountId) {
        PremiumPaymentFlowState(
            isPremium = premiumAccount?.let {
                it.uid == accountId && accessSummary.hasEffectivePremium
            } == true,
            payment = accountPayment,
            onCreatePayment = { accountId?.let(viewModel::createPayment) },
            onCheckPayment = { manualChecks.trySend(Unit) }
        )
    }
}

private data class PaymentCheckRequest(val mode: PaymentCheckMode, val returnRequest: Long? = null)
