package ntu.ntth.grandsoniq.feature.auth.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class PaymentResponseTest {
    @Test
    fun parsesServerAmountAndSandboxUrl() {
        val checkout = parsePaymentCheckout(response("https://sandbox.vnpayment.vn/paymentv2/vpcpay.html?ref=test"))
        assertNotNull(checkout)
        assertEquals(PendingPayment("order-123", 29_000), checkout?.order)
    }

    @Test
    fun rejectsInvalidOrderOrUnsafeRedirect() {
        assertNull(parsePaymentCheckout(response("http://sandbox.vnpayment.vn/payment")))
        assertNull(parsePaymentCheckout(response("https://sandbox.vnpayment.vn.attacker.invalid/payment")))
        assertNull(parsePaymentCheckout(response("https://sandbox.vnpayment.vn@other.invalid/payment")))
        assertNull(parsePaymentCheckout(response("https://sandbox.vnpayment.vn/payment", orderId = "..")))
        assertNull(parsePaymentCheckout(response("https://sandbox.vnpayment.vn/payment", amount = "0")))
        assertNull(parsePaymentCheckout(response("https://sandbox.vnpayment.vn/payment", amount = "29000.5")))
        assertNull(parsePaymentCheckout(response("https://sandbox.vnpayment.vn/payment", amount = "\"29000\"")))
        assertNull(parsePaymentCheckout("[]"))
    }

    @Test
    fun onlyParsesKnownOrderStatuses() {
        assertEquals(PaymentOrderStatus.PENDING, parsePaymentOrderStatus("""{"status":"PENDING"}"""))
        assertEquals(PaymentOrderStatus.PAID, parsePaymentOrderStatus("""{"status":"PAID"}"""))
        assertEquals(PaymentOrderStatus.FAILED, parsePaymentOrderStatus("""{"status":"FAILED"}"""))
        assertNull(parsePaymentOrderStatus("""{"status":"paid"}"""))
        assertNull(parsePaymentOrderStatus("""{"status":null}"""))
        assertNull(parsePaymentOrderStatus("not JSON"))
    }

    private fun response(url: String, orderId: String = "order-123", amount: String = "29000"): String =
        """{"orderId":"$orderId","amount":$amount,"paymentUrl":"$url"}"""
}
