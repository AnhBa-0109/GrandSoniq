package ntu.ntth.grandsoniq.feature.auth.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.auth.AccountAccessSummary
import ntu.ntth.grandsoniq.feature.auth.data.PaidPayment
import ntu.ntth.grandsoniq.feature.auth.data.PaymentError
import ntu.ntth.grandsoniq.feature.auth.viewmodel.PaymentHistoryState
import ntu.ntth.grandsoniq.feature.auth.viewmodel.PaymentStep
import ntu.ntth.grandsoniq.feature.auth.viewmodel.SubscriptionViewModel
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqBackground
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqOnAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqPanel
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextMuted
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextPrimary

@Composable
internal fun PremiumManagementScreen(
    accountId: String?,
    onBack: () -> Unit,
    onSignIn: () -> Unit,
    paymentReturnRequest: Long? = null,
    onPaymentReturnHandled: (Long) -> Unit = {},
    viewModel: SubscriptionViewModel = hiltViewModel()
) {
    val flow = rememberPremiumPaymentFlow(accountId, paymentReturnRequest, onPaymentReturnHandled, viewModel)
    val summary by viewModel.accessSummary.collectAsStateWithLifecycle()
    val history by viewModel.paymentHistory.collectAsStateWithLifecycle()
    var historyRetry by remember(accountId) { mutableIntStateOf(0) }

    LaunchedEffect(accountId, historyRetry) {
        accountId?.let { viewModel.loadPaymentHistory(it) }
    }
    LaunchedEffect(accountId, flow.payment.activatedByPayment) {
        if (flow.payment.activatedByPayment) accountId?.let { viewModel.loadPaymentHistory(it) }
    }

    PremiumManagementContent(
        summary = summary,
        history = history.takeIf { it.uid == accountId } ?: PaymentHistoryState(),
        payment = flow.payment,
        signedIn = accountId != null,
        onBack = onBack,
        onSignIn = onSignIn,
        onCreatePayment = flow.onCreatePayment,
        onCheckPayment = flow.onCheckPayment,
        onRetryHistory = { historyRetry++ }
    )
}

@Composable
internal fun PremiumManagementContent(
    summary: AccountAccessSummary,
    history: PaymentHistoryState,
    payment: ntu.ntth.grandsoniq.feature.auth.viewmodel.SubscriptionPaymentState,
    signedIn: Boolean,
    onBack: () -> Unit,
    onSignIn: () -> Unit,
    onCreatePayment: () -> Unit,
    onCheckPayment: () -> Unit,
    onRetryHistory: () -> Unit
) {
    val now = System.currentTimeMillis()
    val term = premiumTermStatus(summary.effectiveTier, summary.premiumUntil, now)
    val expiryDate = premiumDate(summary.premiumUntil)
    val newExpiryDate = premiumDate(renewedPremiumUntil(summary.premiumUntil, now))
    val paymentLoading = payment.step == PaymentStep.CREATING || payment.step == PaymentStep.CHECKING
    val paymentMessage = paymentMessage(payment.step)

    Scaffold(
        containerColor = GrandSoniqBackground,
        topBar = {
            Row(
                Modifier.fillMaxWidth().padding(end = 20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.premium_back), tint = GrandSoniqTextPrimary)
                }
                Text(
                    stringResource(R.string.premium_management_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = GrandSoniqTextPrimary,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        bottomBar = {
            Column(Modifier.fillMaxWidth().background(GrandSoniqBackground).padding(horizontal = 20.dp, vertical = 12.dp)) {
                if (paymentMessage != null) {
                    Text(
                        stringResource(paymentMessage),
                        Modifier.padding(bottom = 10.dp),
                        color = GrandSoniqTextMuted,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                Button(
                    onClick = when {
                        !signedIn || payment.step == PaymentStep.SIGN_IN -> onSignIn
                        payment.order != null -> onCheckPayment
                        else -> onCreatePayment
                    },
                    enabled = !paymentLoading,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = GrandSoniqAccent, contentColor = GrandSoniqOnAccent)
                ) {
                    if (paymentLoading) {
                        CircularProgressIndicator(Modifier.size(19.dp), strokeWidth = 2.dp, color = GrandSoniqOnAccent)
                        Spacer(Modifier.size(9.dp))
                    }
                    Text(
                        stringResource(paymentButtonLabel(term.isActive, payment.step, payment.order != null, signedIn)),
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp
                    )
                }
                if (payment.canRetryOrder && !paymentLoading && payment.step != PaymentStep.SIGN_IN) {
                    OutlinedButton(
                        onClick = onCreatePayment,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 48.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text(stringResource(R.string.premium_payment_retry), color = GrandSoniqTextPrimary)
                    }
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = GrandSoniqPanel),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Filled.WorkspacePremium, null, tint = GrandSoniqAccent, modifier = Modifier.size(28.dp))
                            Text(stringResource(R.string.premium_brand), color = GrandSoniqTextPrimary, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            stringResource(if (term.isActive) R.string.premium_management_active else R.string.premium_management_expired),
                            color = if (term.isActive) GrandSoniqAccent else GrandSoniqTextMuted,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        HorizontalDivider(color = GrandSoniqTextMuted.copy(alpha = .25f))
                        Text(stringResource(R.string.premium_management_expiry, expiryDate), color = GrandSoniqTextPrimary)
                        if (term.isActive) {
                            Text(
                                when (term.daysRemaining) {
                                    null -> stringResource(R.string.premium_management_days_unknown)
                                    0L -> stringResource(R.string.premium_management_expires_today)
                                    else -> stringResource(R.string.premium_management_days_left, term.daysRemaining)
                                },
                                color = GrandSoniqTextMuted
                            )
                        }
                        Text(stringResource(R.string.premium_management_note, expiryDate), color = GrandSoniqTextMuted)
                    }
                }
            }
            item {
                Text(
                    stringResource(if (term.isActive) R.string.premium_management_new_expiry else R.string.premium_management_restart_expiry, newExpiryDate),
                    color = GrandSoniqTextMuted,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.History, null, tint = GrandSoniqAccent)
                    Text(stringResource(R.string.premium_management_history), color = GrandSoniqTextPrimary, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
            }
            when {
                !signedIn -> item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.premium_payment_sign_in_again), color = GrandSoniqTextMuted)
                        TextButton(onClick = onSignIn) {
                            Text(stringResource(R.string.premium_payment_reauthenticate))
                        }
                    }
                }
                history.isLoading || !history.loaded -> item {
                    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.Center) {
                        CircularProgressIndicator(color = GrandSoniqAccent)
                    }
                }
                history.error != null -> item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            stringResource(if (history.error == PaymentError.SESSION) R.string.premium_payment_sign_in_again else R.string.premium_management_history_error),
                            color = GrandSoniqTextMuted
                        )
                        TextButton(onClick = if (history.error == PaymentError.SESSION) onSignIn else onRetryHistory) {
                            Text(stringResource(if (history.error == PaymentError.SESSION) R.string.premium_payment_reauthenticate else R.string.premium_management_history_retry))
                        }
                    }
                }
                history.orders.isEmpty() -> item {
                    Text(stringResource(R.string.premium_management_history_empty), color = GrandSoniqTextMuted)
                }
                else -> items(history.orders, key = PaidPayment::orderId) { order -> PaymentHistoryRow(order) }
            }
        }
    }
}

@Composable
private fun PaymentHistoryRow(order: PaidPayment) {
    val date = remember(order.paidAt) { premiumDate(order.paidAt) }
    val amount = remember(order.amount) { NumberFormat.getIntegerInstance(Locale.forLanguageTag("vi-VN")).format(order.amount) }
    val transaction = remember(order.vnpTransactionNo) {
        order.vnpTransactionNo.takeIf { it.length <= 12 }
            ?: "${order.vnpTransactionNo.take(6)}…${order.vnpTransactionNo.takeLast(4)}"
    }
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(date, color = GrandSoniqTextPrimary, fontWeight = FontWeight.SemiBold)
            Text(stringResource(R.string.premium_management_amount, amount), color = GrandSoniqAccent, fontWeight = FontWeight.Bold)
        }
        Text(
            stringResource(R.string.premium_management_transaction, transaction),
            color = GrandSoniqTextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        HorizontalDivider(Modifier.padding(top = 8.dp), color = GrandSoniqTextMuted.copy(alpha = .2f))
    }
}

@Composable
private fun paymentButtonLabel(active: Boolean, step: PaymentStep, hasOrder: Boolean, signedIn: Boolean): Int = when {
    !signedIn -> R.string.premium_sign_in
    step == PaymentStep.SIGN_IN -> R.string.premium_payment_reauthenticate
    step == PaymentStep.CREATING -> R.string.premium_payment_creating
    step == PaymentStep.CHECKING -> R.string.premium_payment_checking
    hasOrder -> R.string.premium_payment_check_again
    step != PaymentStep.READY -> R.string.premium_payment_retry
    active -> R.string.premium_management_renew
    else -> R.string.premium_management_upgrade_again
}

private fun paymentMessage(step: PaymentStep): Int? = when (step) {
    PaymentStep.PENDING -> R.string.premium_payment_pending
    PaymentStep.UNFINISHED -> R.string.premium_payment_unfinished
    PaymentStep.SYNCING -> R.string.premium_payment_syncing
    PaymentStep.FAILED -> R.string.premium_payment_failed
    PaymentStep.NETWORK -> R.string.premium_payment_network_error
    PaymentStep.SIGN_IN -> R.string.premium_payment_sign_in_again
    PaymentStep.SYSTEM -> R.string.premium_payment_system_error
    PaymentStep.BROWSER_UNAVAILABLE -> R.string.premium_payment_browser_error
    else -> null
}

private fun premiumDate(timestampMs: Long?): String = timestampMs?.let {
    SimpleDateFormat("dd/MM/yyyy", Locale.forLanguageTag("vi-VN")).format(Date(it))
} ?: "—"
