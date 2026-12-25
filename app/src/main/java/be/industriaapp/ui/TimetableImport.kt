package be.industriaapp.ui

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import be.industriaapp.data.KuLoket
import kotlinx.coroutines.delay
import org.json.JSONTokener

/** Gives the student's timetable link once [view] shows KU Loket's answer. See [KuLoket.link]. */
fun readTimetableLink(view: WebView, address: String, onLink: (String) -> Unit) {
    if (!KuLoket.isFeed(address)) return
    view.evaluateJavascript("document.body.innerText") { text ->
        val answer = runCatching { JSONTokener(text).nextValue() as? String }.getOrNull() ?: return@evaluateJavascript
        KuLoket.link(answer)?.let(onLink)
    }
}

/**
 * Looks up the timetable link out of sight. KU Loket logs in by itself when the student has just
 * logged in to KU Leuven. [onDone] gets null when that didn't work in time.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun TimetableImport(onDone: (String?) -> Unit) {
    LaunchedEffect(Unit) {
        delay(45_000)
        onDone(null)
    }
    AndroidView(
        modifier = Modifier.size(1.dp).alpha(0f),
        factory = {
            WebView(it).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.allowFileAccess = false
                CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) = request.url.scheme != "https"
                    override fun onPageFinished(view: WebView, address: String) = readTimetableLink(view, address, onDone)
                }
                loadUrl(KuLoket.FEED)
            }
        },
        onRelease = { it.destroy() },
    )
}
