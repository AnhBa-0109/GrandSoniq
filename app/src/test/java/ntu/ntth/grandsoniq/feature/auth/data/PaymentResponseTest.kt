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
        assertEquals(PaymentOrderStatus.EXPIRED, parsePaymentOrderStatus("""{"status":"EXPIRED"}"""))
        assertEquals(PaymentOrderStatus.EXPIRED, parsePaymentOrderStatus("""{"status":"CANCELLED"}"""))
        assertNull(parsePaymentOrderStatus("""{"status":"unknown"}"""))
        assertNull(parsePaymentOrderStatus("""{"status":null}"""))
        assertNull(parsePaymentOrderStatus("not JSON"))
    }

    @Test
    fun parsesPaymentHistoryAndRejectsMalformedRecords() {
        val orders = parsePaymentHistory(
            """{"orders":[{"orderId":"order-123","amount":29000,"paidAt":1796284778294,"vnpTransactionNo":"14253678"}]}"""
        )
        assertEquals(listOf(PaidPayment("order-123", 29_000, 1_796_284_778_294L, "14253678")), orders)
        assertEquals(emptyList<PaidPayment>(), parsePaymentHistory("""{"orders":[]}"""))
        assertNull(parsePaymentHistory("""{"orders":[{"orderId":"../x","amount":29000,"paidAt":10,"vnpTransactionNo":"1"}]}"""))
        assertNull(parsePaymentHistory("""{"orders":[{"orderId":"order-123","amount":0,"paidAt":10,"vnpTransactionNo":"1"}]}"""))
        assertNull(parsePaymentHistory("not JSON"))
    }

    @Test
    fun keepsPaidOrdersWithMissingGatewayDetails() {
        val orders = parsePaymentHistory(
            """{"orders":[{"orderId":"order-123","amount":29000,"paidAt":null,"vnpTransactionNo":null}]}"""
        )
        assertEquals(listOf(PaidPayment("order-123", 29_000, null, null)), orders)
        assertNull(parsePaymentHistory(
            """{"orders":[{"orderId":"order-123","amount":29000,"paidAt":"invalid"}]}"""
        ))
    }

    private fun response(url: String, orderId: String = "order-123", amount: String = "29000"): String =
        """{"orderId":"$orderId","amount":$amount,"paymentUrl":"$url"}"""
}
