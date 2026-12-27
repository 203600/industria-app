package be.industriaapp.ui

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import be.industriaapp.data.Archive
import be.industriaapp.data.Exam
import be.industriaapp.data.KuLoket
import be.industriaapp.data.PrintCredit
import be.industriaapp.data.Toledo
import be.industriaapp.t
import org.json.JSONTokener

/** Sites that open inside the app, so that they share one login with it. Others use the browser. */
fun opensInApp(url: String): Boolean {
    val uri = Uri.parse(url)
    val host = uri.host ?: return false
    return uri.scheme == "https" && listOf("industria.be", "kuleuven.be", "kuleuven.cloud", "alma.be", "outlook.office.com", "rondgezang.be", "academia-studentica.eu", "atlasleuven.be", "klaleuven.be")
        .any { host == it || host.endsWith(".$it") }
}

/** True when [address] is the page that a login started with [loginUrl] ends on. */
fun loginFinished(loginUrl: String, address: String) = when (loginUrl) {
    Toledo.LOGIN -> address.startsWith("${Toledo.SITE}/ultra")
    Toledo.PORTAL_LOGIN -> address.startsWith("${Toledo.PORTAL}/portal")
    Archive.LOGIN -> address.startsWith(Archive.SITE)
    Links.ACCOUNT_LOGIN -> address.startsWith(Links.MY_SIGN_UPS)
    else -> false
}

const val AUTHENTICATOR = "be.kuleuven.icts.authenticator"
private const val LOGIN_SITE = "https://idp.kuleuven.be/"

/**
 * A web page inside the app. The app uses the login cookies afterwards, but never reads what is
 * typed on the page. The address stays visible, so students can see whose page they log in on.
 */
@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InAppWeb(
    url: String,
    onDownload: (url: String, name: String) -> Unit,
    onTimetable: (String) -> Unit,
    onPrintCredit: (String) -> Unit,
    onExams: (List<Exam>) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    var host by remember { mutableStateOf(Uri.parse(url).host.orEmpty()) }
    var loading by remember { mutableStateOf(true) }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var exitVideo by remember { mutableStateOf<(() -> Unit)?>(null) }
    var upload by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) {
        upload?.onReceiveValue(it.toTypedArray())
        upload = null
    }
    val view = LocalView.current
    val light = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    LaunchedEffect(light) {
        val window = (view.parent as? DialogWindowProvider)?.window ?: return@LaunchedEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = light
            isAppearanceLightNavigationBars = light
        }
    }
    BackHandler { exitVideo?.invoke() ?: webView?.takeIf { it.canGoBack() }?.goBack() ?: onClose() }

    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.navigationBarsPadding().imePadding()) {
            TopAppBar(
                title = { Text(host, maxLines = 1) },
                navigationIcon = { IconButton(onClose) { Icon(Icons.Rounded.Close, t("Close", "Sluiten", "Fermer")) } },
            )
            if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = {
                    WebView(it).apply {
                        // Without a fixed size, pages that fill the screen height get a height of zero.
                        layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.allowFileAccess = false
                        settings.builtInZoomControls = true
                        settings.displayZoomControls = false
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                                if (request.url.scheme == "https") {
                                    return request.isForMainFrame && view.url.orEmpty().startsWith(LOGIN_SITE) &&
                                        openInAuthenticator(context, request.url.toString())
                                }
                                if (request.isForMainFrame) openExternal(context, request.url.toString())
                                return true
                            }

                            override fun onPageStarted(view: WebView, address: String, favicon: Bitmap?) {
                                host = Uri.parse(address).host.orEmpty()
                                loading = true
                            }

                            override fun onPageFinished(view: WebView, address: String) {
                                loading = false
                                CookieManager.getInstance().flush()
                                if (loginFinished(url, address)) {
                                    val check = when (url) {
                                        Toledo.LOGIN -> Toledo.SIGNED_IN_SCRIPT
                                        Toledo.PORTAL_LOGIN -> Toledo.PORTAL_SIGNED_IN_SCRIPT
                                        Archive.LOGIN -> Archive.SIGNED_IN_SCRIPT
                                        else -> null
                                    }
                                    if (check == null) onClose() else view.evaluateJavascript(check) { if (it == "200") onClose() }
                                }
                                // Not on a bank's page while topping up.
                                if (url == Links.PRINT && Uri.parse(address).host.orEmpty().endsWith(".kuleuven.be")) {
                                    view.evaluateJavascript(PrintCredit.SCRIPT) { text ->
                                        val answer = runCatching { JSONTokener(text).nextValue() as? String }.getOrNull()
                                        answer?.let(PrintCredit::amount)?.let(onPrintCredit)
                                    }
                                }
                                if (url == KuLoket.FEED) readTimetableLink(view, address, onTimetable)
                                if (url == KuLoket.EXAMS) readExams(view, address, onExams)
                            }
                        }
                        webChromeClient = object : WebChromeClient() {
                            private var fullScreen: View? = null

                            // The full-screen button of a video.
                            override fun onShowCustomView(video: View, callback: CustomViewCallback) {
                                val window = (view.parent as? DialogWindowProvider)?.window ?: return callback.onCustomViewHidden()
                                video.setBackgroundColor(android.graphics.Color.BLACK)
                                window.addContentView(video, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
                                fullScreen = video
                                exitVideo = callback::onCustomViewHidden
                            }

                            override fun onHideCustomView() {
                                fullScreen?.let { (it.parent as? ViewGroup)?.removeView(it) }
                                fullScreen = null
                                exitVideo = null
                            }

                            override fun onShowFileChooser(
                                view: WebView, callback: ValueCallback<Array<Uri>>, params: FileChooserParams,
                            ): Boolean {
                                upload?.onReceiveValue(null)
                                upload = callback
                                picker.launch(arrayOf("*/*"))
                                return true
                            }
                        }
                        setDownloadListener { address, _, disposition, type, _ ->
                            loading = false
                            if (address.startsWith("https://")) onDownload(address, URLUtil.guessFileName(address, disposition, type))
                        }
                        loadUrl(url)
                        webView = this
                    }
                },
                onRelease = { it.destroy() },
            )
        }
    }
}

/**
 * Gives a link on KU Leuven's login page to the Authenticator. A browser does this by itself, but a
 * page inside an app doesn't. False when the Authenticator isn't installed or the link isn't for it.
 */
private fun openInAuthenticator(context: Context, link: String?): Boolean {
    if (link?.startsWith("https://") != true) return false
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(link))
        .addCategory(Intent.CATEGORY_BROWSABLE).setPackage(AUTHENTICATOR).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    return runCatching { context.startActivity(intent) }.isSuccess
}

/** Starts another app by its package name. False when it isn't installed. */
fun openApp(context: Context, packageName: String): Boolean {
    val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
    context.startActivity(intent)
    return true
}

/**
 * Hands a link such as mailto:, a bank app or the authenticator to its own app. Web pages write
 * these links, so only screens that other apps offer to browsers can be opened.
 */
private fun openExternal(context: Context, link: String) {
    runCatching {
        val intent = Intent.parseUri(link, Intent.URI_INTENT_SCHEME)
        if (intent.data?.scheme?.lowercase() in setOf(null, "file", "content", "javascript", "data")) return
        intent.addCategory(Intent.CATEGORY_BROWSABLE)
        intent.component = null
        intent.selector = null
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
        context.startActivity(intent)
    }
}
