package ntu.ntth.grandsoniq.feature.auth.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import java.util.Calendar
import java.util.GregorianCalendar
import java.util.concurrent.TimeUnit
import ntu.ntth.grandsoniq.core.auth.PermissionChecker
import ntu.ntth.grandsoniq.core.model.User
import ntu.ntth.grandsoniq.feature.auth.data.PaidPayment
import ntu.ntth.grandsoniq.feature.auth.data.PaymentError
import ntu.ntth.grandsoniq.feature.auth.viewmodel.PaymentHistoryState
import ntu.ntth.grandsoniq.feature.auth.viewmodel.PaymentStep
import ntu.ntth.grandsoniq.feature.auth.viewmodel.SubscriptionPaymentState
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class PremiumManagementScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun activeTermDisplaysRemainingDaysWithoutInventingStartDate() {
        showPremium(days = 27)

        compose.onNodeWithText("Premium").assertIsDisplayed()
        compose.onNodeWithText("Đang hoạt động").assertIsDisplayed()
        compose.onNodeWithText("27").assertIsDisplayed()
        compose.onNodeWithText("Hết hạn ", substring = true).assertExists()
        compose.onNodeWithText("Bắt đầu", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Gia hạn").assertIsEnabled()
    }

    @Test
    fun expiringAndExpiredTermsUseTheirOwnLabels() {
        var days by mutableStateOf(2L)
        compose.setContent {
            GrandSoniqTheme(darkTheme = true) {
                PremiumManagementContent(
                    summary = termSummary(days),
                    history = PaymentHistoryState(loaded = true),
                    payment = SubscriptionPaymentState(),
                    signedIn = true,
                    isOnline = true,
                    onBack = {},
                    onSignIn = {},
                    onCreatePayment = {},
                    onCheckPayment = {},
                    onRetryHistory = {}
                )
            }
        }

        compose.onNodeWithText("Sắp hết hạn").assertIsDisplayed()
        compose.onNodeWithText("2").assertIsDisplayed()
        compose.runOnIdle { days = -1L }
        compose.onAllNodes(hasText("Đã hết hạn")).assertCountEquals(2)
        compose.onNodeWithText("Nâng cấp lại").assertIsEnabled()
    }

    @Test
    fun offlineBlocksPaymentAndRestoringNetworkEnablesItAgain() {
        var online by mutableStateOf(false)
        var payment by mutableStateOf(SubscriptionPaymentState())
        var checkouts = 0
        showPremium(
            online = { online },
            payment = { payment },
            onCreate = {
                checkouts++
                payment = payment.copy(step = PaymentStep.CREATING)
            }
        )

        compose.onNodeWithText("Cần kết nối mạng để thanh toán.").assertIsDisplayed()
        compose.onNodeWithText("Gia hạn").assertIsNotEnabled()
        assertEquals(0, checkouts)

        compose.runOnIdle { online = true }
        compose.onNodeWithText("Cần kết nối mạng để thanh toán.").assertDoesNotExist()
        compose.onNodeWithText("Gia hạn").assertIsEnabled().performClick()
        compose.onNodeWithText("Đang tạo đơn…").assertIsNotEnabled()
        compose.runOnIdle {
            assertEquals(1, checkouts)
            payment = payment.copy(step = PaymentStep.NETWORK)
        }
        compose.onNodeWithText("Kết nối bị gián đoạn. Hãy kiểm tra mạng rồi thử lại.").assertIsDisplayed()
        compose.onNodeWithText("Thử lại").assertIsEnabled()
    }

    @Test
    fun historyErrorCanRetryAndPaidOrdersKeepAmountAndStatus() {
        var history by mutableStateOf(PaymentHistoryState(loaded = true, error = PaymentError.NETWORK))
        var retries = 0
        val paidAt = GregorianCalendar(2026, Calendar.JANUARY, 6, 12, 0).timeInMillis
        showPremium(history = { history }, onRetry = { retries++ })

        val list = compose.onNode(hasScrollAction())
        list.performScrollToNode(hasText("Thử tải lại"))
        compose.onNodeWithText("Thử tải lại").performClick()
        compose.runOnIdle {
            assertEquals(1, retries)
            history = PaymentHistoryState(loaded = true)
        }
        list.performScrollToNode(hasText("Chưa có giao dịch nào"))
        compose.onNodeWithText("Chưa có giao dịch nào").assertIsDisplayed()

        compose.runOnIdle {
            history = PaymentHistoryState(
                loaded = true,
                orders = listOf(PaidPayment("order-1", 29_000, paidAt, "123456789012345"))
            )
        }
        list.performScrollToNode(hasText("Thành công"))
        compose.onNodeWithText("06/01/2026").assertIsDisplayed()
        compose.onNodeWithText("29.000đ").assertIsDisplayed()
        compose.onNodeWithText("Thành công").assertIsDisplayed()
        compose.onNodeWithText("Mã giao dịch 123456…2345").assertExists()
        compose.onNodeWithText("Gia hạn").assertIsDisplayed()
    }

    @Test
    fun confirmedRenewalStaysOnManagementAndDisplaysNewExpiry() {
        val expiry = GregorianCalendar(2027, Calendar.FEBRUARY, 5, 12, 0).timeInMillis
        showPremium(
            payment = { SubscriptionPaymentState(activatedByPayment = true, activatedUntilMs = expiry) }
        )

        compose.onNodeWithText("Quản lý Premium").assertIsDisplayed()
        compose.onNodeWithText("Gia hạn thành công. Hạn mới: 05/02/2027").assertIsDisplayed()
        compose.onNodeWithText("Premium đã được kích hoạt").assertDoesNotExist()
    }

    private fun showPremium(
        days: Long = 27,
        online: () -> Boolean = { true },
        history: () -> PaymentHistoryState = { PaymentHistoryState(loaded = true) },
        payment: () -> SubscriptionPaymentState = { SubscriptionPaymentState() },
        onCreate: () -> Unit = {},
        onRetry: () -> Unit = {}
    ) {
        val summary = termSummary(days)
        compose.setContent {
            GrandSoniqTheme(darkTheme = true) {
                PremiumManagementContent(
                    summary = summary,
                    history = history(),
                    payment = payment(),
                    signedIn = true,
                    isOnline = online(),
                    onBack = {},
                    onSignIn = {},
                    onCreatePayment = onCreate,
                    onCheckPayment = {},
                    onRetryHistory = onRetry
                )
            }
        }
    }

    private fun termSummary(days: Long) = PermissionChecker.summarize(
        User(isPremium = true, premiumUntil = System.currentTimeMillis() + TimeUnit.DAYS.toMillis(days) + TimeUnit.HOURS.toMillis(1))
    )
}
