package store.taleemerp.app.ui.web

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.os.Environment
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.SslErrorHandler
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import store.taleemerp.app.ui.motion.LocalScreenArriving
import store.taleemerp.core.designsystem.EmptyState
import store.taleemerp.core.designsystem.Motion
import store.taleemerp.core.designsystem.PageBar
import store.taleemerp.core.designsystem.PrimaryButton
import store.taleemerp.core.designsystem.TkIcons

/**
 * A website page shown as an app screen. The school's site opens in "app mode" (no website
 * sidebar or header), so it looks like the rest of the app.
 *
 * Locked down:
 *  - only https pages on the school's own address load here; any other link opens outside;
 *  - no file or content access, no mixed content, no JavaScript bridge, no pop-up windows;
 *  - a certificate problem stops the page (never "continue anyway");
 *  - the sign-in cookie lives only in the app and is wiped on sign-out ([clearWebSession]).
 *
 * If the website session has ended (the page lands on a login page), [onSignInAgain] fetches a
 * fresh one-time link once.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun InAppWebScreen(title: String, url: String?, allowedHost: String, onBack: () -> Unit, onSignInAgain: () -> Unit) {
    val context = LocalContext.current
    var progress by remember { mutableIntStateOf(0) }
    var failed by remember { mutableStateOf(false) }
    var retried by remember(url) { mutableStateOf(false) }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var canGoBack by remember { mutableStateOf(false) }
    // Skeleton until the website has drawn its page (no white screen while it loads).
    var drawing by remember { mutableStateOf(true) }
    val bg = MaterialTheme.colorScheme.background.toArgb()

    // Back goes through the website first; then the page slides away with the finger (OpenOver).
    BackHandler(enabled = canGoBack) { webView?.goBack() }
    // Android's web view takes long to start, so it starts when the page has slid in.
    val arriving by LocalScreenArriving.current
    DisposableEffect(Unit) { onDispose { webView?.apply { stopLoading(); destroy() } } }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).windowInsetsPadding(WindowInsets.safeDrawing)) {
        PageBar(title, onBack = { if (canGoBack) webView?.goBack() else onBack() })
        Box(Modifier.fillMaxWidth().height(2.dp)) {
            if (progress in 1..99) LinearProgressIndicator(progress = { progress / 100f }, modifier = Modifier.fillMaxWidth())
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (url != null && (webView != null || !arriving)) AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        // Without this the page is told that the screen is 0 high (vh, dvh), and its boxes open as a thin strip.
                        layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                        setBackgroundColor(bg)
                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            allowFileAccess = false
                            allowContentAccess = false
                            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                            setSupportMultipleWindows(false)
                            javaScriptCanOpenWindowsAutomatically = false
                            setGeolocationEnabled(false)
                            builtInZoomControls = false
                            userAgentString = "$userAgentString TaleemERPApp"
                        }
                        CookieManager.getInstance().setAcceptCookie(true)
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, false)
                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView, newProgress: Int) { progress = newProgress }
                        }
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                                val u = request.url
                                if (isAllowed(u, allowedHost)) {
                                    if (isLoginPage(u)) { signInAgainOnce(); return true }
                                    return false
                                }
                                openOutside(ctx, u)
                                return true
                            }

                            override fun onPageStarted(view: WebView, pageUrl: String?, favicon: Bitmap?) {
                                failed = false
                                drawing = true
                                val u = pageUrl?.let(Uri::parse)
                                if (u != null && isAllowed(u, allowedHost) && isLoginPage(u)) { view.stopLoading(); signInAgainOnce() }
                            }

                            // The page has drawn its first frame: the skeleton can go.
                            override fun onPageCommitVisible(view: WebView, pageUrl: String?) { drawing = false }

                            override fun onPageFinished(view: WebView, pageUrl: String?) { drawing = false }

                            override fun doUpdateVisitedHistory(view: WebView, pageUrl: String?, isReload: Boolean) {
                                canGoBack = view.canGoBack()
                            }

                            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                                if (request.isForMainFrame) failed = true
                            }

                            @SuppressLint("WebViewClientOnReceivedSslError")
                            override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: SslError) {
                                handler.cancel()
                                failed = true
                            }

                            private fun signInAgainOnce() {
                                if (!retried) { retried = true; onSignInAgain() } else failed = true
                            }
                        }
                        setDownloadListener { dUrl, ua, disposition, mime, _ -> download(ctx, dUrl, ua, disposition, mime, allowedHost) }
                        webView = this
                        if (isAllowed(Uri.parse(url), allowedHost)) loadUrl(url) else failed = true
                    }
                },
                update = { view ->
                    // A fresh one-time link (after the website session ended) replaces the page.
                    if (view.tag != url) {
                        if (view.tag != null && isAllowed(Uri.parse(url), allowedHost)) view.loadUrl(url)
                        view.tag = url
                    }
                },
            )
            // Fetching the sign-in link, or the website still drawing: show the page's shape instead of white.
            androidx.compose.animation.AnimatedVisibility(
                visible = !failed && (url == null || drawing),
                enter = androidx.compose.animation.fadeIn(Motion.quick()),
                exit = androidx.compose.animation.fadeOut(Motion.quick()),
            ) { store.taleemerp.core.designsystem.SkeletonPage() }
            if (failed) {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.TopCenter) {
                    EmptyState(
                        icon = TkIcons.CloudOff,
                        title = "Couldn't open $title",
                        message = "Check the internet connection and try again.",
                        modifier = Modifier.padding(top = 48.dp),
                        action = { PrimaryButton("Try again", onClick = { failed = false; retried = false; onSignInAgain() }, modifier = Modifier.padding(horizontal = 24.dp)) },
                    )
                }
            }
        }
    }
}

private fun isAllowed(u: Uri, host: String): Boolean =
    u.scheme == "https" && u.host.equals(host, ignoreCase = true)

private fun isLoginPage(u: Uri): Boolean {
    val segs = u.pathSegments
    return segs.lastOrNull() == "login" || (segs.size >= 2 && segs[segs.size - 2] == "login")
}

private fun openOutside(ctx: Context, u: Uri) {
    if (u.scheme !in setOf("https", "http", "tel", "mailto", "sms", "whatsapp")) return
    runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, u).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

/** Receipts, reports and exports download with the in-app sign-in, to the phone's Downloads. */
private fun download(ctx: Context, url: String, ua: String?, disposition: String?, mime: String?, host: String) {
    val u = Uri.parse(url)
    if (!isAllowed(u, host)) return
    runCatching {
        val name = URLUtil.guessFileName(url, disposition, mime)
        val req = DownloadManager.Request(u)
            .addRequestHeader("Cookie", CookieManager.getInstance().getCookie(url) ?: "")
            .addRequestHeader("User-Agent", ua ?: "")
            .setMimeType(mime)
            .setTitle(name)
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name)
        (ctx.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(req)
        Toast.makeText(ctx, "Downloading $name", Toast.LENGTH_SHORT).show()
    }.onFailure { Toast.makeText(ctx, "Couldn't download this file", Toast.LENGTH_SHORT).show() }
}

/** Forgets the website sign-in kept for in-app pages (called on sign-out and account switch). */
fun clearWebSession() {
    runCatching {
        CookieManager.getInstance().removeAllCookies(null)
        CookieManager.getInstance().flush()
    }
}
