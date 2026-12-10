package ntu.ntth.grandsoniq.feature.auth.data

import android.content.Context
import android.content.SharedPreferences
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import ntu.ntth.grandsoniq.core.auth.PermissionChecker
import ntu.ntth.grandsoniq.core.model.User
import ntu.ntth.grandsoniq.feature.auth.viewmodel.PaymentCheckMode
import ntu.ntth.grandsoniq.feature.auth.viewmodel.PaymentStep
import ntu.ntth.grandsoniq.feature.auth.viewmodel.SubscriptionViewModel
import ntu.ntth.grandsoniq.navigation.AppDestination
import ntu.ntth.grandsoniq.navigation.destinationForPayment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.ArgumentMatchers.anyLong
import org.mockito.ArgumentMatchers.anyString
import org.mockito.ArgumentMatchers.isNull
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`

class VnPayNavigationTest {
    @Test
    fun diagnosticsKeepOnlySafeUrlPartsAndConsoleCategories() {
        assertEquals(
            "https://sandbox.vnpayment.vn/paymentv2/vpcpay.html",
            checkoutLogUrl("https://sandbox.vnpayment.vn/paymentv2/vpcpay.html?card=4111111111111111#Sample+Name")
        )
        assertEquals(
            "https://example.com/[path redacted]",
            checkoutLogUrl("https://person:secret@user-input.example.com/4111111111111111?name=Sample")
        )
        assertEquals("[non-http URL redacted]", checkoutLogUrl("intent://bank?card=4111111111111111#Intent;end"))
        assertEquals("mixed-content", checkoutConsoleCategory("Mixed Content: Sample Name 4111111111111111"))
        assertEquals("other", checkoutConsoleCategory("Sample Name 4111111111111111"))
    }

    @Test
    fun returnAddressNeverUsesTheResultParameters() {
        val callback = "https://grandsonic-sepia.vercel.app/api/vnpay-return"
        assertTrue(isVnPayWebReturn(callback))
        assertTrue(isVnPayWebReturn("$callback?vnp_ResponseCode=00"))
        assertTrue(isVnPayWebReturn("$callback?vnp_ResponseCode=24"))
        assertFalse(isVnPayWebReturn("http://grandsonic-sepia.vercel.app/api/vnpay-return"))
        assertFalse(isVnPayWebReturn("https://grandsonic-sepia.vercel.app:444/api/vnpay-return"))
        assertFalse(isVnPayWebReturn("https://grandsonic-sepia.vercel.app.evil.test/api/vnpay-return"))
        assertFalse(isVnPayWebReturn("https://grandsonic-sepia.vercel.app@evil.test/api/vnpay-return"))
        assertFalse(isVnPayWebReturn("https://grandsonic-sepia.vercel.app/api/vnpay-return/other"))
        assertFalse(isVnPayWebReturn("https://grandsonic-sepia.vercel.app/api%2fvnpay-return"))
    }

    @Test
    fun fallbackAlsoRequiresAnExactAddress() {
        assertTrue(isVnPayAppReturn("myapp://vnpay-return?vnp_ResponseCode=00"))
        assertFalse(isVnPayAppReturn("myapp://vnpay-return.other"))
        assertFalse(isVnPayAppReturn("myapp://vnpay-return/other"))
        assertFalse(isVnPayAppReturn("myapp://anything@vnpay-return"))
    }

    @Test
    fun checkoutAllowsOnlyHttpsOnTheVnPayDomain() {
        assertTrue(isVnPayCheckoutPage("https://sandbox.vnpayment.vn/payment"))
        assertFalse(isVnPayCheckoutPage("http://sandbox.vnpayment.vn/payment"))
        assertFalse(isVnPayCheckoutPage("https://vnpayment.vn.evil.test/payment"))
        assertFalse(isVnPayCheckoutPage("https://fakevnpayment.vn/payment"))
        assertFalse(isVnPayCheckoutPage("file:///sandbox.vnpayment.vn/payment"))
    }

    @Test
    fun restoringEachOriginChecksItsOrderAndKeepsPendingSeparateFromPaid() = runTest {
        for (origin in PaymentOrigin.entries) {
            val uid = "user"
            val order = PendingPayment("order-1", 29_000L, origin)
            val payments = mock(PaymentRepository::class.java)
            val billing = mock(BillingRepository::class.java)
            val expiry = 1_900_000_000_000L
            `when`(billing.accessSummary).thenReturn(
                MutableStateFlow(PermissionChecker.summarize(User(isPremium = true, premiumUntil = expiry)))
            )
            `when`(billing.refreshPremiumFlag(uid)).thenReturn(true)
            `when`(payments.pendingOrder(uid)).thenReturn(order)
            `when`(payments.getOrderStatus(uid, order.orderId)).thenReturn(
                PaymentResult.Success(PaymentOrderStatus.PENDING)
            )
            val viewModel = SubscriptionViewModel(billing, payments)
            val expected = if (origin == PaymentOrigin.MANAGEMENT) AppDestination.PremiumManagement else AppDestination.Premium

            viewModel.checkPendingOrder(uid, PaymentCheckMode.RESUME, PaymentOrigin.entries.first { it != origin })
            assertEquals(PaymentStep.READY, viewModel.payment.value.step)

            viewModel.checkPendingOrder(uid, PaymentCheckMode.RESUME, origin)
            assertEquals(expected, viewModel.payment.value.order?.origin?.destinationForPayment())
            assertEquals(PaymentStep.UNFINISHED, viewModel.payment.value.step)
            assertFalse(viewModel.payment.value.activatedByPayment)

            `when`(payments.getOrderStatus(uid, order.orderId)).thenReturn(
                PaymentResult.Success(PaymentOrderStatus.PAID)
            )
            viewModel.checkPendingOrder(uid, PaymentCheckMode.MANUAL, origin)
            assertTrue(viewModel.payment.value.activatedByPayment)
            assertEquals(expiry, viewModel.payment.value.activatedUntilMs)
        }
    }

    @Test
    fun recreatingRepositoryRestoresOrderAndItsOriginalDestination() {
        val storage = mutableMapOf<String, Any>()
        val preferences = mock(SharedPreferences::class.java)
        val editor = mock(SharedPreferences.Editor::class.java)
        val context = mock(Context::class.java)
        val auth = mock(FirebaseAuth::class.java)
        `when`(context.getSharedPreferences("pending_vnpay_orders", Context.MODE_PRIVATE)).thenReturn(preferences)
        `when`(preferences.edit()).thenReturn(editor)
        `when`(editor.putString(anyString(), anyString())).thenAnswer {
            storage[it.getArgument(0)] = it.getArgument<String>(1)
            editor
        }
        `when`(editor.putLong(anyString(), anyLong())).thenAnswer {
            storage[it.getArgument(0)] = it.getArgument<Long>(1)
            editor
        }
        `when`(editor.commit()).thenReturn(true)
        `when`(preferences.getString(anyString(), isNull())).thenAnswer { storage[it.getArgument<String>(0)] as? String }
        `when`(preferences.getLong(anyString(), anyLong())).thenAnswer {
            storage[it.getArgument<String>(0)] as? Long ?: it.getArgument<Long>(1)
        }

        val firstProcess = PaymentRepository(context, auth)
        val renewal = PendingPayment("order-renew", 29_000L, PaymentOrigin.MANAGEMENT)
        val upgrade = PendingPayment("order-upgrade", 29_000L, PaymentOrigin.UPGRADE)
        assertTrue(firstProcess.savePendingOrder("premium-user", renewal))
        assertTrue(firstProcess.savePendingOrder("free-user", upgrade))

        val nextProcess = PaymentRepository(context, auth)
        assertEquals(renewal, nextProcess.pendingOrder("premium-user"))
        assertEquals(upgrade, nextProcess.pendingOrder("free-user"))
        assertEquals(AppDestination.PremiumManagement, nextProcess.pendingOrder("premium-user")?.origin?.destinationForPayment())
        assertEquals(AppDestination.Premium, nextProcess.pendingOrder("free-user")?.origin?.destinationForPayment())

        storage.remove("origin:free-user")
        assertEquals(AppDestination.Premium, nextProcess.pendingOrder("free-user")?.origin?.destinationForPayment())
    }
}
