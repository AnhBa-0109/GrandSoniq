package ntu.ntth.grandsoniq.feature.auth.data

import java.net.URI

internal const val PAYMENT_BACKEND_HOST = "grandsonic-sepia.vercel.app"

private fun parseUri(url: String): URI? = runCatching { URI(url) }.getOrNull()

internal fun strictHttpsUri(url: String): URI? = parseUri(url)?.takeIf {
    it.scheme.equals("https", ignoreCase = true) &&
        it.host != null && it.rawUserInfo == null && (it.port == -1 || it.port == 443)
}

internal fun isVnPayWebReturn(url: String): Boolean = strictHttpsUri(url)?.let {
    it.host.equals(PAYMENT_BACKEND_HOST, ignoreCase = true) && it.rawPath == "/api/vnpay-return"
} == true

internal fun isVnPayAppReturn(url: String): Boolean = parseUri(url)?.let {
    it.scheme.equals("myapp", ignoreCase = true) &&
        it.host.equals("vnpay-return", ignoreCase = true) &&
        it.rawUserInfo == null && it.port == -1 && it.rawPath in listOf("", "/")
} == true

internal fun isVnPayCheckoutPage(url: String): Boolean = strictHttpsUri(url)?.let {
    val host = it.host.lowercase()
    host == "vnpayment.vn" || host.endsWith(".vnpayment.vn")
} == true
