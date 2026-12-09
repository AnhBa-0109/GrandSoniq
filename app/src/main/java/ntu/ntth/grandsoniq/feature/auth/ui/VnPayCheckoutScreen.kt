package ntu.ntth.grandsoniq.feature.auth.ui

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.view.View
import android.webkit.SslErrorHandler
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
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
import ntu.ntth.grandsoniq.R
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
internal fun VnPayCheckoutScreen(paymentUrl: String, onReturn: () -> Unit, onCancel: () -> Unit) {
    var webView by remember { mutableStateOf<WebView?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<Int?>(null) }
    var confirmCancel by rememberSaveable { mutableStateOf(false) }

    fun showError(@StringRes message: Int) {
        if (error == null) error = message
        loading = false
    }

    LaunchedEffect(attempt, loading) {
        if (loading) {
            delay(CheckoutLoadTimeoutMs)
            showError(R.string.premium_checkout_timeout)
            webView?.stopLoading()
        }
    }

    Dialog(
        onDismissRequest = {
            val view = webView
            if (view != null && view.canGoBack()) {
                error = null
                loading = true
                view.goBack()
            } else {
                confirmCancel = true
            }
        },
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = GrandSoniqBackground,
            topBar = {
                Row(
                    Modifier.fillMaxWidth().background(GrandSoniqBackground).padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { confirmCancel = true }) {
                        Icon(Icons.Default.Close, stringResource(R.string.premium_checkout_close), tint = GrandSoniqTextPrimary)
                    }
                    Text(
                        stringResource(R.string.premium_checkout_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = GrandSoniqTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                key(attempt) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { context ->
                            val view = try {
                                WebView(context)
                            } catch (_: RuntimeException) {
                                showError(R.string.premium_checkout_unavailable)
                                return@AndroidView View(context)
                            }
                            webView = view
                            view.configureCheckout()
                            view.webViewClient = CheckoutWebViewClient(
                                onReturn = onReturn,
                                onLoading = { if (error == null) loading = it },
                                onError = ::showError
                            )
                            if (isVnPayCheckoutPage(paymentUrl)) {
                                view.loadUrl(paymentUrl)
                            } else {
                                showError(R.string.premium_checkout_address)
                            }
                            view
                        },
                        onRelease = { released ->
                            if (released is WebView) {
                                if (webView === released) webView = null
                                released.webViewClient = WebViewClient()
                                released.stopLoading()
                                released.destroy()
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

@SuppressLint("SetJavaScriptEnabled")
private fun WebView.configureCheckout() {
    settings.apply {
        javaScriptEnabled = true
        domStorageEnabled = true
        allowFileAccess = false
        allowContentAccess = false
        mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        cacheMode = WebSettings.LOAD_DEFAULT
    }
}

private class CheckoutWebViewClient(
    private val onReturn: () -> Unit,
    private val onLoading: (Boolean) -> Unit,
    private val onError: (Int) -> Unit
) : WebViewClient() {
    private var returned = false

    private fun isReturn(url: String) = isVnPayWebReturn(url) || isVnPayAppReturn(url)

    private fun finishReturn() {
        if (returned) return
        returned = true
        onReturn()
    }

    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
        val uri = request.url
        val url = uri.toString()
        val webScheme = uri.scheme.equals("https", true) || uri.scheme.equals("http", true)
        if (!request.isForMainFrame) return !webScheme || isReturn(url)
        return when {
            isReturn(url) -> {
                finishReturn()
                true
            }
            isVnPayCheckoutPage(url) -> false
            webScheme -> {
                onError(R.string.premium_checkout_address)
                true
            }
            else -> {
                if ((request.hasGesture() || request.isRedirect) &&
                    view.url?.let(::isVnPayCheckoutPage) == true
                ) openBankApp(view.context, uri)
                true
            }
        }
    }

    override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
        val url = request.url.toString()
        val callback = isReturn(url)
        if (!callback && (!request.isForMainFrame || isVnPayCheckoutPage(url))) return null
        // The navigation callback is skipped for POST requests.
        if (request.isForMainFrame) {
            view.post {
                if (callback) finishReturn() else onError(R.string.premium_checkout_address)
            }
        }
        return WebResourceResponse("text/plain", "UTF-8", ByteArrayInputStream(byteArrayOf()))
    }

    override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
        when {
            isReturn(url) -> {
                view.stopLoading()
                finishReturn()
            }
            !isVnPayCheckoutPage(url) -> {
                view.stopLoading()
                onError(R.string.premium_checkout_address)
            }
            else -> onLoading(true)
        }
    }

    override fun onPageFinished(view: WebView, url: String) {
        if (url == view.url) onLoading(false)
    }

    override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
        if (request.isForMainFrame && !isReturn(request.url.toString())) {
            onError(if (error.errorCode == ERROR_TIMEOUT) R.string.premium_checkout_timeout else R.string.premium_checkout_network)
        }
    }

    override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, errorResponse: WebResourceResponse) {
        if (request.isForMainFrame) onError(R.string.premium_checkout_network)
    }

    override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: SslError) {
        handler.cancel()
        onError(R.string.premium_checkout_ssl)
    }
}

private fun openBankApp(context: Context, uri: Uri) {
    val parsed = if (uri.scheme.equals("intent", ignoreCase = true)) {
        runCatching { Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME) }.getOrNull() ?: return
    } else null
    val data = if (parsed != null) parsed.data ?: return else uri
    val scheme = data.scheme?.lowercase() ?: return
    val bankPackage = parsed?.`package`
    if (bankPackage == context.packageName ||
        scheme in setOf("file", "content", "data", "javascript", "about", "blob", "intent", "android-app",
            "myapp", "grandsoniq", "http", "tel", "sms", "smsto", "mailto", "market")
    ) return
    if (scheme == "https" && (bankPackage == null || strictHttpsUri(data.toString()) == null)) return

    // Rebuild a browsable intent from the URI. Never forward extras, flags, a selector or a component.
    val intent = Intent(Intent.ACTION_VIEW, data).addCategory(Intent.CATEGORY_BROWSABLE).setPackage(bankPackage)
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        // The user can continue with another payment method in the checkout.
    } catch (_: SecurityException) {
        // The handler cannot be launched from this app.
    }
}
