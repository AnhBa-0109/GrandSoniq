package ntu.ntth.grandsoniq.feature.auth.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import java.util.concurrent.TimeUnit
import ntu.ntth.grandsoniq.core.auth.PermissionChecker
import ntu.ntth.grandsoniq.core.model.User
import ntu.ntth.grandsoniq.feature.auth.data.PaidPayment
import ntu.ntth.grandsoniq.feature.auth.data.PaymentError
import ntu.ntth.grandsoniq.feature.auth.viewmodel.PaymentHistoryState
import ntu.ntth.grandsoniq.feature.auth.viewmodel.SubscriptionPaymentState
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTheme

@Preview(name = "Đang hoạt động", widthDp = 360, heightDp = 640, locale = "vi")
@Preview(name = "Giao dịch đã thanh toán", widthDp = 360, heightDp = 850, locale = "vi")
@Preview(name = "Giao dịch · Chữ lớn", widthDp = 360, heightDp = 850, fontScale = 1.3f, locale = "vi")
@Composable
private fun PremiumActivePreview() = PremiumManagementPreview()

@Preview(name = "Sắp hết hạn · Chữ lớn", widthDp = 360, heightDp = 640, fontScale = 1.3f, locale = "vi")
@Composable
private fun PremiumExpiringPreview() = PremiumManagementPreview(days = 2)

@Preview(name = "Đã hết hạn", widthDp = 360, heightDp = 640, locale = "vi")
@Composable
private fun PremiumExpiredPreview() = PremiumManagementPreview(days = -1)

@Preview(name = "Đang tải lịch sử", widthDp = 360, heightDp = 850, locale = "vi")
@Composable
private fun PremiumHistoryLoadingPreview() = PremiumManagementPreview(history = PaymentHistoryState(isLoading = true))

@Preview(name = "Lịch sử rỗng", widthDp = 360, heightDp = 760, locale = "vi")
@Composable
private fun PremiumHistoryEmptyPreview() = PremiumManagementPreview(history = PaymentHistoryState(loaded = true))

@Preview(name = "Lỗi tải lịch sử", widthDp = 360, heightDp = 760, locale = "vi")
@Composable
private fun PremiumHistoryErrorPreview() =
    PremiumManagementPreview(history = PaymentHistoryState(loaded = true, error = PaymentError.NETWORK))

@Preview(name = "Ngoại tuyến", widthDp = 360, heightDp = 640, locale = "vi")
@Composable
private fun PremiumOfflinePreview() = PremiumManagementPreview(isOnline = false)

@Composable
private fun PremiumManagementPreview(
    days: Long = 27,
    history: PaymentHistoryState? = null,
    isOnline: Boolean = true
) {
    val now = remember { System.currentTimeMillis() }
    val summary = remember(days, now) {
        PermissionChecker.summarize(
            User(isPremium = true, premiumUntil = now + TimeUnit.DAYS.toMillis(days) + TimeUnit.HOURS.toMillis(1)),
            now
        )
    }
    val sampleHistory = remember(now) {
        PaymentHistoryState(
            loaded = true,
            orders = listOf(
                PaidPayment("preview-1", 29_000, now - TimeUnit.DAYS.toMillis(3), "10392742"),
                PaidPayment("preview-2", 29_000, now - TimeUnit.DAYS.toMillis(33), "10371648")
            )
        )
    }

    GrandSoniqTheme(darkTheme = true) {
        Box(
            Modifier.fillMaxSize()
                .premiumManagementBackdrop()
                .windowInsetsPadding(WindowInsets(top = 24.dp))
        ) {
            PremiumManagementContent(
                summary = summary,
                history = history ?: sampleHistory,
                payment = SubscriptionPaymentState(),
                signedIn = true,
                isOnline = isOnline,
                onBack = {},
                onSignIn = {},
                onCreatePayment = {},
                onCheckPayment = {},
                onRetryHistory = {}
            )
        }
    }
}
