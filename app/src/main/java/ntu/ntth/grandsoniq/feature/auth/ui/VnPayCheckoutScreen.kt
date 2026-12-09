package ntu.ntth.grandsoniq.feature.auth.ui

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.os.Message
import android.util.Log
import android.view.View
import android.webkit.ConsoleMessage
import android.webkit.CookieManager
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.io.ByteArrayInputStream
import kotlinx.coroutines.delay
import ntu.ntth.grandsoniq.BuildConfig
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.feature.auth.data.checkoutConsoleCategory
import ntu.ntth.grandsoniq.feature.auth.data.checkoutLogUrl
import ntu.ntth.grandsoniq.feature.auth.data.isVnPayAppReturn
import ntu.ntth.grandsoniq.feature.auth.data.isVnPayCheckoutPage
import ntu.ntth.grandsoniq.feature.auth.data.isVnPayWebReturn
import ntu.ntth.grandsoniq.feature.auth.data.strictHttpsUri
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqBackground
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqOnAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqPanel
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextPrimary

private const val CheckoutLoadTimeoutMs = 30_000L

@Composable
internal fun VnPayCheckoutScreen(
    paymentUrl: String,
    onReturn: () -> Unit,
    onCancel: () -> Unit,
    onOpenBrowser: () -> Boolean
) {
    var checkout by remember { mutableStateOf<CheckoutWebViews?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<Int?>(null) }
    var confirmCancel by rememberSaveable { mutableStateOf(false) }
    var browserUnavailable by remember { mutableStateOf(false) }

    fun openBrowser() {
        browserUnavailable = !onOpenBrowser()
    }

    fun showError(@StringRes message: Int) {
        if (error == null) error = message
        loading = false
    }

    LaunchedEffect(attempt, loading) {
        if (loading) {
            delay(CheckoutLoadTimeoutMs)
            showError(R.string.premium_checkout_timeout)
            checkout?.active?.stopLoading()
            checkoutDebug { "checkout load timeout" }
        }
    }

    Dialog(
        onDismissRequest = {
            val views = checkout
            val active = views?.active
            when {
                active?.canGoBack() == true -> {
                    error = null
                    loading = true
                    active.goBack()
                }
                views?.closePopup() == true -> Unit
                else -> confirmCancel = true
            }
        },
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = GrandSoniqBackground,
            topBar = {
                Column(Modifier.fillMaxWidth().background(GrandSoniqBackground).padding(horizontal = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { confirmCancel = true }) {
                            Icon(Icons.Default.Close, stringResource(R.string.premium_checkout_close), tint = GrandSoniqTextPrimary)
                        }
                        Text(
                            stringResource(R.string.premium_checkout_title),
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.titleLarge,
                            color = GrandSoniqTextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        IconButton(onClick = ::openBrowser) {
                            Icon(
                                Icons.Default.OpenInBrowser,
                                stringResource(R.string.premium_checkout_open_browser),
                                tint = GrandSoniqTextPrimary
                            )
                        }
                    }
                    if (browserUnavailable) {
                        Text(
                            stringResource(R.string.premium_checkout_browser_unavailable),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            color = GrandSoniqTextPrimary
                        )
                    }
                }
            }
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                key(attempt) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { context ->
                            val views = try {
                                CheckoutWebViews(
                                    context,
                                    onReturn,
                                    onLoading = { if (error == null) loading = it },
                                    onError = ::showError,
                                    onPopupClosed = {
                                        error = null
                                        loading = false
                                    }
                                )
                            } catch (_: RuntimeException) {
                                showError(R.string.premium_checkout_unavailable)
                                return@AndroidView View(context)
                            }
                            checkout = views
                            if (isVnPayCheckoutPage(paymentUrl)) {
                                views.active.loadUrl(paymentUrl)
                            } else {
                                showError(R.string.premium_checkout_address)
                            }
                            views
                        },
                        onRelease = { released ->
                            if (released is CheckoutWebViews) {
                                if (checkout === released) checkout = null
                                released.release()
                            }
                        }
                    )
                }
                val message = error
                if (message != null) {
                    Column(
                        Modifier.fillMaxSize().background(GrandSoniqBackground).padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(stringResource(message), color = GrandSoniqTextPrimary, textAlign = TextAlign.Center)
                        Button(
                            onClick = {
                                error = null
                                loading = true
                                attempt++
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = GrandSoniqAccent,
                                contentColor = GrandSoniqOnAccent
                            )
                        ) { Text(stringResource(R.string.premium_payment_retry)) }
                        TextButton(onClick = ::openBrowser) {
                            Text(stringResource(R.string.premium_checkout_open_browser), color = GrandSoniqAccent)
                        }
                    }
                } else if (loading) {
                    CircularProgressIndicator(Modifier.align(Alignment.Center), color = GrandSoniqAccent)
                }
            }
        }
    }

    if (confirmCancel) {
        AlertDialog(
            onDismissRequest = { confirmCancel = false },
            containerColor = GrandSoniqPanel,
            titleContentColor = GrandSoniqTextPrimary,
            title = { Text(stringResource(R.string.premium_checkout_cancel_title)) },
            confirmButton = {
                TextButton(onClick = onCancel) {
                    Text(stringResource(R.string.premium_checkout_cancel_confirm), color = GrandSoniqAccent)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmCancel = false }) {
                    Text(stringResource(R.string.premium_checkout_continue), color = GrandSoniqTextPrimary)
                }
            }
        )
    }
}

private inline fun checkoutDebug(message: () -> String) {
    if (BuildConfig.DEBUG) Log.d("VnPayCheckout", message())
}

@SuppressLint("ViewConstructor")
private class CheckoutWebViews(
    context: Context,
    onReturn: () -> Unit,
    private val onLoading: (Boolean) -> Unit,
    private val onError: (Int) -> Unit,
    private val onPopupClosed: () -> Unit
) : FrameLayout(context) {
    private var popup: WebView? = null
    private val client = CheckoutWebViewClient(
        onReturn, onLoading, onError,
        isPopup = { it === popup },
        isActive = { it === active }
    )
    private val primary = createView()
    val active: WebView get() = popup ?: primary

    init {
        addView(primary, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createView(): WebView = WebView(context).apply {
        if (BuildConfig.DEBUG) WebView.setWebContentsDebuggingEnabled(true)
        settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            cacheMode = WebSettings.LOAD_DEFAULT
            setSupportMultipleWindows(true)
        }
        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
        checkoutDebug {
            "WebView setup: thirdPartyCookies=true, popups=true, mixedContent=never, defaultUserAgent=true"
        }
        webViewClient = client
        webChromeClient = object : WebChromeClient() {
            override fun onCreateWindow(
                view: WebView,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: Message
            ): Boolean {
                val source = view.url.orEmpty()
                val transport = resultMsg.obj as? WebView.WebViewTransport
                val reason = when {
                    !isVnPayCheckoutPage(source) -> "untrusted source"
                    !isUserGesture -> "no user gesture"
                    popup != null -> "popup already open"
                    transport == null -> "missing transport"
                    else -> null
                }
                if (reason != null || transport == null) {
                    checkoutDebug {
                        "onCreateWindow ${checkoutLogUrl(source)} gesture=$isUserGesture dialog=$isDialog block: $reason"
                    }
                    if (view === active && isVnPayCheckoutPage(source)) onError(R.string.premium_checkout_address)
                    return false
                }
                val child = try {
                    createView()
                } catch (_: RuntimeException) {
                    checkoutDebug { "onCreateWindow ${checkoutLogUrl(source)} block: WebView unavailable" }
                    onError(R.string.premium_checkout_unavailable)
                    return false
                }
                // Keep the original request in the popup so a form POST is not converted into a GET.
                popup = child
                onLoading(true)
                primary.visibility = INVISIBLE
                addView(child, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
                transport.webView = child
                resultMsg.sendToTarget()
                checkoutDebug {
                    "onCreateWindow ${checkoutLogUrl(source)} gesture=$isUserGesture dialog=$isDialog allow"
                }
                return true
            }

            override fun onCloseWindow(window: WebView) {
                if (window === popup) closePopup()
            }

            override fun onConsoleMessage(consoleMessage: ConsoleMessage): Boolean {
                checkoutDebug {
                    "onConsoleMessage level=${consoleMessage.messageLevel()} " +
                        "source=${checkoutLogUrl(consoleMessage.sourceId().orEmpty())} " +
                        "line=${consoleMessage.lineNumber()} category=${checkoutConsoleCategory(consoleMessage.message().orEmpty())}"
                }
                return true
            }
        }
    }

    fun closePopup(): Boolean {
        val child = popup ?: return false
        popup = null
        dispose(child)
        primary.visibility = VISIBLE
        onPopupClosed()
        return true
    }

    fun release() {
        popup?.let(::dispose)
        popup = null
        dispose(primary)
    }

    private fun dispose(view: WebView) {
        removeView(view)
        view.webViewClient = WebViewClient()
        view.webChromeClient = null
        view.stopLoading()
        view.destroy()
    }
}

private class CheckoutWebViewClient(
    private val onReturn: () -> Unit,
    private val onLoading: (Boolean) -> Unit,
    private val onError: (Int) -> Unit,
    private val isPopup: (WebView) -> Boolean,
    private val isActive: (WebView) -> Boolean
) : WebViewClient() {
    private var returned = false

    private fun isReturn(url: String) = isVnPayWebReturn(url) || isVnPayAppReturn(url)

    private fun finishReturn() {
        if (returned) return
        returned = true
        onReturn()
    }

    private fun showError(view: WebView, @StringRes message: Int) {
        if (isActive(view)) onError(message)
    }

    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
        val uri = request.url
        val url = uri.toString()
        val https = uri.scheme.equals("https", true)
        val http = uri.scheme.equals("http", true)
        fun decide(block: Boolean, reason: String): Boolean {
            checkoutDebug {
                "shouldOverrideUrlLoading ${checkoutLogUrl(url)} method=${request.safeMethod()} " +
                    "main=${request.isForMainFrame} redirect=${request.isRedirect} " +
                    "${if (block) "block" else "allow"}: $reason"
            }
            return block
        }

        if (isReturn(url)) {
            if (request.isForMainFrame) finishReturn()
            return decide(true, if (request.isForMainFrame) "payment callback" else "callback in subframe")
        }
        if (!request.isForMainFrame) return decide(!https, if (https) "HTTPS subframe" else "non-HTTPS subframe")
        if (isVnPayCheckoutPage(url)) return decide(false, "VNPay HTTPS")
        if (url == "about:blank" && isPopup(view)) return decide(false, "popup bootstrap")
        if (https || http) {
            showError(view, R.string.premium_checkout_address)
            return decide(true, if (http) "cleartext" else "outside payment allowlist")
        }

        val opened = isActive(view) && (request.hasGesture() || request.isRedirect) &&
            view.url?.let(::isVnPayCheckoutPage) == true && openBankApp(view.context, uri)
        return decide(true, if (opened) "opened bank app" else "external app not opened")
    }

    override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
        val url = request.url.toString()
        val callback = isReturn(url)
        if (!callback && (!request.isForMainFrame || isVnPayCheckoutPage(url) || url == "about:blank")) {
            if (request.isForMainFrame) {
                checkoutDebug { "shouldInterceptRequest ${checkoutLogUrl(url)} method=${request.safeMethod()} allow" }
            }
            return null
        }
        checkoutDebug {
            "shouldInterceptRequest ${checkoutLogUrl(url)} method=${request.safeMethod()} " +
                "main=${request.isForMainFrame} block: ${if (callback) "payment callback" else "outside payment allowlist"}"
        }
        // The navigation callback is skipped for POST requests.
        if (request.isForMainFrame) {
            view.post {
                if (callback) finishReturn() else showError(view, R.string.premium_checkout_address)
            }
        }
        return WebResourceResponse("text/plain", "UTF-8", ByteArrayInputStream(byteArrayOf()))
    }

    override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
        checkoutDebug { "onPageStarted ${checkoutLogUrl(url)}" }
        when {
            isReturn(url) -> {
                view.stopLoading()
                finishReturn()
            }
            url == "about:blank" && isPopup(view) -> Unit
            !isVnPayCheckoutPage(url) -> {
                view.stopLoading()
                showError(view, R.string.premium_checkout_address)
            }
            isActive(view) -> onLoading(true)
        }
    }

    override fun onPageFinished(view: WebView, url: String) {
        checkoutDebug { "onPageFinished ${checkoutLogUrl(url)}" }
        if (isActive(view) && url == view.url && url != "about:blank") onLoading(false)
    }

    override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
        checkoutDebug {
            "onReceivedError code=${error.errorCode} main=${request.isForMainFrame} ${checkoutLogUrl(request.url.toString())}"
        }
        if (request.isForMainFrame && !isReturn(request.url.toString())) {
            val message = when (error.errorCode) {
                ERROR_TIMEOUT -> R.string.premium_checkout_timeout
                ERROR_FAILED_SSL_HANDSHAKE -> R.string.premium_checkout_ssl
                else -> R.string.premium_checkout_network
            }
            showError(view, message)
        }
    }

    override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, errorResponse: WebResourceResponse) {
        checkoutDebug {
            "onReceivedHttpError status=${errorResponse.statusCode} main=${request.isForMainFrame} ${checkoutLogUrl(request.url.toString())}"
        }
        if (request.isForMainFrame) showError(view, R.string.premium_checkout_network)
    }

    override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: SslError) {
        handler.cancel()
        checkoutDebug { "onReceivedSslError type=${error.primaryError} ${checkoutLogUrl(error.url.orEmpty())} canceled" }
        showError(view, R.string.premium_checkout_ssl)
    }
}

private fun WebResourceRequest.safeMethod(): String = when (method) {
    "GET", "POST", "HEAD", "OPTIONS" -> method
    else -> "OTHER"
}

private fun openBankApp(context: Context, uri: Uri): Boolean {
    val parsed = if (uri.scheme.equals("intent", ignoreCase = true)) {
        runCatching { Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME) }.getOrNull() ?: return false
    } else null
    val data = if (parsed != null) parsed.data ?: return false else uri
    val scheme = data.scheme?.lowercase() ?: return false
    val bankPackage = parsed?.`package`
    if (bankPackage == context.packageName ||
        scheme in setOf("file", "content", "data", "javascript", "about", "blob", "intent", "android-app",
            "myapp", "grandsoniq", "http", "tel", "sms", "smsto", "mailto", "market")
    ) return false
    if (scheme == "https" && (bankPackage == null || strictHttpsUri(data.toString()) == null)) return false

    // Rebuild a browsable intent from the URI. Never forward extras, flags, a selector or a component.
    val intent = Intent(Intent.ACTION_VIEW, data).addCategory(Intent.CATEGORY_BROWSABLE).setPackage(bankPackage)
    return try {
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }
}
