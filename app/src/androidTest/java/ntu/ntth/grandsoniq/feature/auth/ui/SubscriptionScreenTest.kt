package ntu.ntth.grandsoniq.feature.auth.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import ntu.ntth.grandsoniq.feature.auth.data.PendingPayment
import ntu.ntth.grandsoniq.feature.auth.viewmodel.PaymentStep
import ntu.ntth.grandsoniq.feature.auth.viewmodel.SubscriptionPaymentState
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class SubscriptionScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun checkoutRejectsUnexpectedHostAndCloseRequiresConfirmation() {
        var visible by mutableStateOf(true)
        var returns = 0
        var browserAttempts = 0
        compose.setContent {
            GrandSoniqTheme(darkTheme = true) {
                if (visible) {
                    VnPayCheckoutScreen(
                        paymentUrl = "https://example.invalid/payment",
                        onReturn = { returns++ },
                        onCancel = { visible = false },
                        onOpenBrowser = {
                            browserAttempts++
                            false
                        }
                    )
                }
            }
        }

        compose.onNodeWithText("Không thể mở địa chỉ này trong trang thanh toán.").assertIsDisplayed()
        compose.onNodeWithText("Thử lại").assertIsEnabled()
        compose.onNodeWithText("Mở bằng trình duyệt").assertIsEnabled().performClick()
        compose.onNodeWithText("Không mở được trình duyệt. Hãy kiểm tra trình duyệt trên thiết bị.").assertIsDisplayed()
        compose.runOnIdle { assertEquals(1, browserAttempts) }
        compose.onNodeWithContentDescription("Đóng trang thanh toán").performClick()
        compose.onNodeWithText("Hủy thanh toán?").assertIsDisplayed()
        compose.onNodeWithText("Tiếp tục thanh toán").performClick()
        compose.onNodeWithText("Thanh toán VNPay").assertIsDisplayed()
        compose.onNodeWithContentDescription("Đóng trang thanh toán").performClick()
        compose.onNodeWithText("Hủy thanh toán").performClick()
        compose.onNodeWithText("Thanh toán VNPay").assertDoesNotExist()
        compose.runOnIdle { assertEquals(0, returns) }
    }

    @Test
    fun leavingCheckoutShowsIndependentActionsAfterLoadingStops() {
        val order = PendingPayment("order-1", 31_000)
        var payment by mutableStateOf(SubscriptionPaymentState())
        var creations = 0
        var checks = 0
        compose.setContent {
            GrandSoniqTheme(darkTheme = true) {
                SubscriptionContent(
                    isPremium = false,
                    onCreatePayment = {
                        creations++
                        payment = payment.copy(step = PaymentStep.CREATING)
                    },
                    onBack = {},
                    signedIn = true,
                    onSignIn = {},
                    state = payment,
                    onCheckPayment = { checks++ }
                )
            }
        }

        compose.onNodeWithText("Quyền lợi Premium").assertExists()
        compose.onNodeWithText("Tải nhạc để nghe ngoại tuyến").assertExists()
        compose.onNodeWithText("Tiếp tục thanh toán").performClick()
        compose.onNodeWithText("Đang tạo đơn…").assertIsNotEnabled()
        compose.runOnIdle {
            payment = payment.copy(order = order, step = PaymentStep.CHECKING)
        }
        compose.onNodeWithText("Đang kiểm tra thanh toán…").assertIsNotEnabled()
        compose.runOnIdle {
            payment = payment.copy(step = PaymentStep.UNFINISHED, canRetryOrder = true)
        }
        compose.onNodeWithText("31.000 ₫/tháng").assertExists()
        compose.onNodeWithText("Bạn chưa hoàn tất thanh toán").assertExists()
        compose.onNodeWithText("Đang kiểm tra thanh toán…").assertDoesNotExist()
        compose.onNodeWithText("Kiểm tra lại").assertIsEnabled().performClick()
        assertEquals(1, creations)
        assertEquals(1, checks)
        compose.onNodeWithText("Thử lại").assertIsEnabled().performClick()
        compose.onNodeWithText("Đang tạo đơn…").assertIsNotEnabled()
        compose.onNodeWithText("Thử lại").assertDoesNotExist()
        assertEquals(2, creations)
        assertEquals(1, checks)
    }

    @Test
    fun showsSuccessOnlyAfterConfirmedPremiumAndCanRetryFailedOrder() {
        var isPremium by mutableStateOf(false)
        var payment by mutableStateOf(SubscriptionPaymentState(step = PaymentStep.FAILED))
        var creations = 0
        var backCount = 0
        compose.setContent {
            GrandSoniqTheme(darkTheme = true) {
                SubscriptionContent(
                    isPremium = isPremium,
                    onCreatePayment = { creations++ },
                    onBack = { backCount++ },
                    signedIn = true,
                    onSignIn = {},
                    state = payment
                )
            }
        }

        compose.onNodeWithText("Thanh toán không thành công.", substring = true).assertExists()
        compose.onNodeWithText("Thử lại").performClick()
        compose.runOnIdle {
            payment = SubscriptionPaymentState(
                order = PendingPayment("order-2", 29_000),
                step = PaymentStep.SYNCING
            )
        }
        compose.onNodeWithText("Premium đã được kích hoạt").assertDoesNotExist()
        compose.runOnIdle { isPremium = true }
        compose.onNodeWithText("Premium đã được kích hoạt").assertDoesNotExist()
        compose.runOnIdle { payment = payment.copy(activatedByPayment = true) }
        compose.onNodeWithText("Premium đã được kích hoạt").assertExists()
        compose.onNodeWithText("Nghe tiếp").performClick()
        assertEquals(1, creations)
        assertEquals(1, backCount)
    }

    @Test
    fun signedOutUserCanOpenSignInFromPremium() {
        var signInClicks = 0
        compose.setContent {
            GrandSoniqTheme(darkTheme = true) {
                SubscriptionContent(
                    isPremium = false,
                    onCreatePayment = { error("Signed-out users cannot create a payment") },
                    onBack = {},
                    signedIn = false,
                    onSignIn = { signInClicks++ }
                )
            }
        }

        compose.onNodeWithText("Đăng nhập để nâng cấp").performClick()
        assertEquals(1, signInClicks)
    }
}
