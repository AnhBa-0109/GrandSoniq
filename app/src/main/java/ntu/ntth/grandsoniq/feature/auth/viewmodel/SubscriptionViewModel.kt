package ntu.ntth.grandsoniq.feature.auth.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.locale.AppLocaleManager
import ntu.ntth.grandsoniq.core.network.FirestoreSchema
import ntu.ntth.grandsoniq.core.notifications.PushNavigationRequest
import ntu.ntth.grandsoniq.core.notifications.PushNotificationCategory
import ntu.ntth.grandsoniq.core.notifications.UserNotificationRepository
import ntu.ntth.grandsoniq.feature.auth.data.BillingRepository
import ntu.ntth.grandsoniq.feature.auth.data.PaymentError
import ntu.ntth.grandsoniq.feature.auth.data.PaymentOrderStatus
import ntu.ntth.grandsoniq.feature.auth.data.PaymentOrigin
import ntu.ntth.grandsoniq.feature.auth.data.PaymentRepository
import ntu.ntth.grandsoniq.feature.auth.data.PaymentResult
import ntu.ntth.grandsoniq.feature.auth.data.PendingPayment
import ntu.ntth.grandsoniq.feature.auth.data.PaidPayment
import javax.inject.Inject

internal enum class PaymentStep {
    READY, CREATING, CHECKING, PENDING, UNFINISHED, SYNCING, FAILED, NETWORK, SIGN_IN, SYSTEM, CANCELED
}

internal enum class PaymentCheckMode(val attempts: Int, val timeoutMillis: Long) {
    RESUME(attempts = 3, timeoutMillis = 10_000),
    DEEP_LINK(attempts = Int.MAX_VALUE, timeoutMillis = 30_000),
    MANUAL(attempts = 1, timeoutMillis = 15_000)
}

internal data class SubscriptionPaymentState(
    val uid: String? = null,
    val order: PendingPayment? = null,
    val step: PaymentStep = PaymentStep.READY,
    val canRetryOrder: Boolean = false,
    val activatedByPayment: Boolean = false,
    val activatedUntilMs: Long? = null
)

internal data class PaymentHistoryState(
    val uid: String? = null,
    val isLoading: Boolean = false,
    val loaded: Boolean = false,
    val orders: List<PaidPayment> = emptyList(),
    val error: PaymentError? = null
)

internal class CheckoutLaunch(val uid: String, val url: String)

@HiltViewModel
class SubscriptionViewModel private constructor(
    private val billing: BillingRepository,
    private val payments: PaymentRepository,
    private val userNotificationRepository: UserNotificationRepository?,
    private val appLocaleManager: AppLocaleManager?,
    @Suppress("UNUSED_PARAMETER") internalMarker: Unit
) : ViewModel() {

    @Inject
    constructor(
        billing: BillingRepository,
        payments: PaymentRepository,
        userNotificationRepository: UserNotificationRepository,
        appLocaleManager: AppLocaleManager
    ) : this(
        billing = billing,
        payments = payments,
        userNotificationRepository = userNotificationRepository,
        appLocaleManager = appLocaleManager,
        internalMarker = Unit
    )

    internal constructor(
        billing: BillingRepository,
        payments: PaymentRepository
    ) : this(
        billing = billing,
        payments = payments,
        userNotificationRepository = null,
        appLocaleManager = null,
        internalMarker = Unit
    )
    internal val premiumAccount = billing.premiumAccount
    internal val accessSummary = billing.accessSummary
    private val _payment = MutableStateFlow(SubscriptionPaymentState())
    internal val payment = _payment.asStateFlow()
    private val _paymentHistory = MutableStateFlow(PaymentHistoryState())
    internal val paymentHistory = _paymentHistory.asStateFlow()
    private val pollingMutex = Mutex()
    private val _checkout = MutableStateFlow<CheckoutLaunch?>(null)
    internal val checkout = _checkout.asStateFlow()

    internal fun initialState(uid: String?): SubscriptionPaymentState {
        val order = uid?.let(payments::pendingOrder)
        return SubscriptionPaymentState(uid, order, if (order == null) PaymentStep.READY else PaymentStep.PENDING)
    }

    internal fun createPayment(uid: String, origin: PaymentOrigin) {
        val current = _payment.value
        val pendingOrder = payments.pendingOrder(uid)
        val canReplaceOrder = current.uid == uid && current.order == pendingOrder && current.canRetryOrder
        if (current.step == PaymentStep.CREATING || current.step == PaymentStep.CHECKING ||
            _checkout.value != null ||
            (pendingOrder != null && !canReplaceOrder)
        ) return

        val creating = SubscriptionPaymentState(uid, pendingOrder, PaymentStep.CREATING, canReplaceOrder)
        _payment.value = creating
        viewModelScope.launch {
            try {
                when (val result = payments.createPayment(uid, origin)) {
                    is PaymentResult.Success -> {
                        _payment.value = SubscriptionPaymentState(uid, result.value.order, PaymentStep.PENDING)
                        _checkout.value = CheckoutLaunch(uid, result.value.paymentUrl)
                    }
                    is PaymentResult.Failure -> {
                        _payment.value = creating.copy(step = result.error.toPaymentStep())
                    }
                }
            } finally {
                _payment.compareAndSet(creating, creating.copy(step = PaymentStep.SYSTEM))
            }
        }
    }

    internal fun finishCheckout(launch: CheckoutLaunch, canceled: Boolean = false): Boolean {
        if (!_checkout.compareAndSet(launch, null)) return false
        if (canceled) _payment.value = _payment.value.copy(step = PaymentStep.CANCELED)
        return true
    }

    internal suspend fun checkPendingOrder(uid: String, mode: PaymentCheckMode, origin: PaymentOrigin) = pollingMutex.withLock {
        val order = payments.pendingOrder(uid)?.takeIf { it.origin == origin } ?: return@withLock
        val current = _payment.value
        if (_checkout.value?.uid == uid || current.step == PaymentStep.CREATING) return@withLock

        val canRetry = mode != PaymentCheckMode.DEEP_LINK &&
            current.uid == uid && current.order == order && current.canRetryOrder
        val checking = SubscriptionPaymentState(uid, order, PaymentStep.CHECKING, canRetry)
        _payment.value = checking
        try {
            _payment.value = when (val result = pollPaymentStatus(mode) { payments.getOrderStatus(uid, order.orderId) }) {
                is PaymentResult.Success -> when (result.value) {
                    PaymentOrderStatus.PAID -> {
                        if (billing.refreshPremiumFlag(uid)) {
                            payments.clearPendingOrder(uid)
                            val premiumUntil = billing.accessSummary.value.premiumUntil
                            runCatching {
                                userNotificationRepository?.recordNotification(
                                    uid = uid,
                                    request = PushNavigationRequest(
                                        notificationId = "premium_order_${order.orderId}",
                                        category = PushNotificationCategory.PREMIUM,
                                        title = appLocaleManager?.getString(R.string.notif_premium_activated_title)
                                            ?: "GrandSoniq Premium đã được kích hoạt",
                                        body = appLocaleManager?.getString(R.string.notif_premium_activated_body_generic)
                                            ?: "Tài khoản của bạn đã được nâng cấp lên gói Premium.",
                                        targetRoute = "premium_management"
                                    ),
                                    source = FirestoreSchema.NotificationSources.BILLING
                                )
                            }
                            SubscriptionPaymentState(
                                uid,
                                activatedByPayment = true,
                                activatedUntilMs = premiumUntil
                            )
                        } else {
                            checking.copy(step = PaymentStep.SYNCING, canRetryOrder = false)
                        }
                    }
                    PaymentOrderStatus.FAILED -> {
                        payments.clearPendingOrder(uid)
                        SubscriptionPaymentState(uid, step = PaymentStep.FAILED)
                    }
                    PaymentOrderStatus.EXPIRED -> checking.copy(step = PaymentStep.UNFINISHED, canRetryOrder = true)
                    PaymentOrderStatus.PENDING -> {
                        val unfinished = mode != PaymentCheckMode.MANUAL ||
                            canRetry || current.step == PaymentStep.CANCELED
                        checking.copy(
                            step = if (unfinished) PaymentStep.UNFINISHED else PaymentStep.PENDING,
                            canRetryOrder = unfinished
                        )
                    }
                }
                is PaymentResult.Failure -> {
                    if (result.error == PaymentError.NOT_FOUND) {
                        payments.clearPendingOrder(uid)
                        SubscriptionPaymentState(uid, step = PaymentStep.FAILED)
                    } else {
                        checking.copy(step = result.error.toPaymentStep())
                    }
                }
            }
        } finally {
            val idleStep = if (canRetry) PaymentStep.UNFINISHED else PaymentStep.PENDING
            _payment.compareAndSet(checking, checking.copy(step = idleStep))
        }
    }

    internal suspend fun loadPaymentHistory(uid: String) {
        _paymentHistory.value = _paymentHistory.value
            .takeIf { it.uid == uid }
            ?.copy(isLoading = true, error = null)
            ?: PaymentHistoryState(uid = uid, isLoading = true)
        try {
            when (val result = payments.getPaymentHistory(uid)) {
                is PaymentResult.Success -> _paymentHistory.value = PaymentHistoryState(
                    uid = uid,
                    loaded = true,
                    orders = result.value
                )
                is PaymentResult.Failure -> _paymentHistory.value = _paymentHistory.value.copy(
                    isLoading = false,
                    loaded = true,
                    error = result.error
                )
            }
        } finally {
            if (_paymentHistory.value.uid == uid && _paymentHistory.value.isLoading) {
                _paymentHistory.value = _paymentHistory.value.copy(isLoading = false)
            }
        }
    }
}

internal suspend fun pollPaymentStatus(
    mode: PaymentCheckMode,
    check: suspend () -> PaymentResult<PaymentOrderStatus>
): PaymentResult<PaymentOrderStatus> {
    var result: PaymentResult<PaymentOrderStatus> = PaymentResult.Failure(PaymentError.NETWORK)
    withTimeoutOrNull(mode.timeoutMillis) {
        repeat(mode.attempts) { attempt ->
            if (attempt > 0) delay(2_000)
            result = check()
            if (result != PaymentResult.Success(PaymentOrderStatus.PENDING)) return@withTimeoutOrNull
        }
    }
    return result
}

private fun PaymentError.toPaymentStep(): PaymentStep = when (this) {
    PaymentError.SESSION -> PaymentStep.SIGN_IN
    PaymentError.NETWORK -> PaymentStep.NETWORK
    PaymentError.SYSTEM -> PaymentStep.SYSTEM
    PaymentError.NOT_FOUND -> PaymentStep.FAILED
}
