package ntu.ntth.grandsoniq.feature.auth.data

import java.net.URI
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

internal const val PAYMENT_BACKEND_HOST = "grandsonic-sepia.vercel.app"
private val LongNumber = Regex("[0-9]{4,}")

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

internal fun checkoutLogUrl(url: String): String {
    if (isVnPayWebReturn(url)) return "https://$PAYMENT_BACKEND_HOST/api/vnpay-return"
    if (isVnPayAppReturn(url)) return "myapp://vnpay-return"
    val http = url.toHttpUrlOrNull() ?: return "[non-http URL redacted]"
    val host = when (http.host) {
        "sandbox.vnpayment.vn", PAYMENT_BACKEND_HOST -> http.host
        else -> http.topPrivateDomain()?.takeUnless(LongNumber::containsMatchIn) ?: "[host redacted]"
    }
    // Only a known static path is safe to log. Never include credentials, query or fragment.
    val path = if (host == "sandbox.vnpayment.vn" && http.host == host &&
        http.encodedPath == "/paymentv2/vpcpay.html"
    ) http.encodedPath else "/[path redacted]"
    return "${http.scheme}://$host$path"
}

internal fun checkoutConsoleCategory(message: String): String {
    val text = message.lowercase()
    return when {
        "mixed content" in text -> "mixed-content"
        "cookie" in text || "samesite" in text -> "cookies"
        "window.open" in text || "popup" in text || "pop-up" in text -> "popup"
        "user agent" in text || "user-agent" in text || "webview" in text -> "user-agent/webview"
        "cors" in text || "content security policy" in text -> "web-policy"
        "net::" in text || "failed to load" in text -> "resource"
        else -> "other"
    }
}

internal fun isVnPayCheckoutPage(url: String): Boolean = strictHttpsUri(url)?.let {
    val host = it.host.lowercase()
    host == "vnpayment.vn" || host.endsWith(".vnpayment.vn")
} == true
