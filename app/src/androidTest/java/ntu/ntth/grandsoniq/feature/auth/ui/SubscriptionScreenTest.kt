package ntu.ntth.grandsoniq.feature.auth.ui

import android.content.Context
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import ntu.ntth.grandsoniq.feature.auth.data.BillingRepository
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import java.util.UUID
import org.junit.Rule
import org.junit.Test

class SubscriptionScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun demoPaymentCanBeCanceledThenConfirmed() {
        var confirmations = 0
        var backCount = 0
        compose.setContent {
            GrandSoniqTheme(darkTheme = true) {
                SubscriptionContent(
                    demoAvailable = true,
                    initiallyPremium = false,
                    onConfirm = {
                        confirmations++
                        true
                    },
                    onBack = { backCount++ },
                    signedIn = true,
                    onSignIn = {}
                )
            }
        }

        compose.onNodeWithText("Quyền lợi Premium").assertExists()
        compose.onNodeWithText("Không quảng cáo giữa các bài").assertExists()
        compose.onNodeWithText("Tải nhạc để nghe offline").assertExists()
        compose.onNodeWithText("Giá minh họa").assertDoesNotExist()

        compose.onNodeWithText("Tiếp tục thanh toán").performClick()
        compose.onNodeWithText("Không trừ tiền thật.").assertExists()
        compose.onNodeWithText("Hủy").performClick()
        compose.onNodeWithText("Premium đã được kích hoạt").assertDoesNotExist()
        assertEquals(0, confirmations)

        compose.onNodeWithText("Tiếp tục thanh toán").performClick()
        compose.onNodeWithText("Xác nhận thanh toán thử").performClick()
        compose.onNodeWithText("Premium đã được kích hoạt").assertExists()
        compose.onNodeWithText("Nghe tiếp").performClick()

        assertEquals(1, confirmations)
        assertEquals(1, backCount)
    }

    @Test
    fun demoPremiumBelongsOnlyToTheSignedInAccount() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "premium_demo_test_${UUID.randomUUID()}"
        val preferences = context.getSharedPreferences(name, Context.MODE_PRIVATE)
        var uid: String? = null
        val billing = BillingRepository(preferences, true) { uid }

        try {
            // The old installation-wide flag must not upgrade any signed-in account.
            preferences.edit().putBoolean("active", true).apply()
            assertFalse(billing.confirmDemoPurchase(null))
            uid = "account-a"
            assertFalse(billing.isPremium)
            assertTrue(billing.confirmDemoPurchase(uid))
            assertTrue(billing.isPremium)

            uid = "account-b"
            assertFalse(billing.isPremium)
            assertFalse(billing.confirmDemoPurchase("account-a"))

            uid = null
            assertFalse(billing.isPremium)
            uid = "account-a"
            assertTrue(billing.isPremium)
            assertFalse(BillingRepository(preferences, false) { uid }.isPremium)
        } finally {
            context.deleteSharedPreferences(name)
        }
    }

    @Test
    fun signedOutUserCanOpenSignInFromPremium() {
        var signInClicks = 0
        compose.setContent {
            GrandSoniqTheme(darkTheme = true) {
                SubscriptionContent(
                    demoAvailable = true,
                    initiallyPremium = false,
                    onConfirm = { error("Signed-out users cannot confirm an upgrade") },
                    onBack = {},
                    signedIn = false,
                    onSignIn = { signInClicks++ }
                )
            }
        }

        compose.onNodeWithText("Đăng nhập để nâng cấp").performClick()
        compose.onNodeWithText("Xác nhận thanh toán thử").assertDoesNotExist()
        assertEquals(1, signInClicks)
    }
}
