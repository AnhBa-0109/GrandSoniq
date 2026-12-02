package ntu.ntth.grandsoniq.feature.auth.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class SubscriptionScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun demoPaymentCanBeCanceledWithoutSaving() {
        var confirmations = 0
        compose.setContent {
            GrandSoniqTheme(darkTheme = true) {
                SubscriptionContent(
                    demoAvailable = true,
                    isPremium = false,
                    onConfirm = { confirmations++ },
                    onBack = {},
                    signedIn = true,
                    onSignIn = {}
                )
            }
        }

        compose.onNodeWithText("Quyền lợi Premium").assertExists()
        compose.onNodeWithText("Tải nhạc để nghe offline").assertExists()
        compose.onNodeWithText("Tiếp tục thanh toán").performClick()
        compose.onNodeWithText("Không trừ tiền thật.").assertExists()
        compose.onNodeWithText("Hủy").performClick()
        compose.onNodeWithText("Premium đã được kích hoạt").assertDoesNotExist()
        assertEquals(0, confirmations)
    }

    @Test
    fun showsSuccessOnlyAfterConfirmedPremiumAndAllowsRetryOnFailure() {
        var isPremium by mutableStateOf(false)
        var saving by mutableStateOf(false)
        var saveFailed by mutableStateOf(false)
        var confirmations = 0
        var backCount = 0
        compose.setContent {
            GrandSoniqTheme(darkTheme = true) {
                SubscriptionContent(
                    demoAvailable = true,
                    isPremium = isPremium,
                    onConfirm = {
                        confirmations++
                        saving = true
                        saveFailed = false
                    },
                    onBack = { backCount++ },
                    signedIn = true,
                    onSignIn = {},
                    saving = saving,
                    saveFailed = saveFailed
                )
            }
        }

        compose.onNodeWithText("Tiếp tục thanh toán").performClick()
        compose.onNodeWithText("Xác nhận thanh toán thử").performClick()
        compose.onNodeWithText("Đang kích hoạt…").assertIsNotEnabled()
        compose.onNodeWithText("Premium đã được kích hoạt").assertDoesNotExist()

        compose.runOnIdle {
            saving = false
            saveFailed = true
        }
        compose.onNodeWithText("Chưa thể lưu trạng thái Premium.", substring = true).assertExists()
        compose.onNodeWithText("Premium đã được kích hoạt").assertDoesNotExist()
        compose.onNodeWithText("Xác nhận thanh toán thử").performClick()

        compose.runOnIdle {
            saving = false
            isPremium = true
        }
        compose.onNodeWithText("Premium đã được kích hoạt").assertExists()
        compose.onNodeWithText("Nghe tiếp").performClick()
        assertEquals(2, confirmations)
        assertEquals(1, backCount)
    }

    @Test
    fun signedOutUserCanOpenSignInFromPremium() {
        var signInClicks = 0
        compose.setContent {
            GrandSoniqTheme(darkTheme = true) {
                SubscriptionContent(
                    demoAvailable = true,
                    isPremium = false,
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
