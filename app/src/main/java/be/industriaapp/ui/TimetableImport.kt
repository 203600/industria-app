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
import be.industriaapp.data.Exam
import be.industriaapp.data.KuLoket
import be.industriaapp.data.Toledo
import kotlinx.coroutines.delay
import org.json.JSONTokener

/** Gives the text of KU Loket's answer once [view] shows one, and not a login page. */
private fun readAnswer(view: WebView, address: String, onAnswer: (String) -> Unit) {
    if (!KuLoket.isFeed(address)) return
    view.evaluateJavascript("document.body.innerText") { text ->
        (runCatching { JSONTokener(text).nextValue() as? String }.getOrNull())?.let(onAnswer)
    }
}

/** Gives the student's timetable link. See [KuLoket.link]. */
fun readTimetableLink(view: WebView, address: String, onLink: (String) -> Unit) =
    readAnswer(view, address) { KuLoket.link(it)?.let(onLink) }

/** Gives the student's exams. Asks again without the rooms when KU Loket's answer has no exams in it. */
fun readExams(view: WebView, address: String, onExams: (List<Exam>) -> Unit) = readAnswer(view, address) {
    val exams = Exam.parse(it)
    if (exams != null) onExams(exams) else if ("expand" in address && it.trimStart().startsWith("{")) view.loadUrl(KuLoket.EXAMS_PLAIN)
}

/** Looks up the timetable link. [onDone] gets null when that didn't work in time. */
@Composable
fun TimetableImport(onDone: (String?) -> Unit) = HiddenPage(KuLoket.FEED, { onDone(null) }) { view, address -> readTimetableLink(view, address, onDone) }

/** Looks up the exams. [onDone] gets null when that didn't work in time. */
@Composable
fun ExamImport(onDone: (List<Exam>?) -> Unit) = HiddenPage(KuLoket.EXAMS, { onDone(null) }) { view, address -> readExams(view, address, onDone) }

/** Logs in to Toledo's start page, which works by itself while the login to KU Leuven is still good. */
@Composable
fun PortalImport(onDone: (Boolean) -> Unit) = HiddenPage(Toledo.PORTAL_LOGIN, { onDone(false) }) { view, address ->
    if (loginFinished(Toledo.PORTAL_LOGIN, address)) view.evaluateJavascript(Toledo.PORTAL_SIGNED_IN_SCRIPT) { if (it == "200") onDone(true) }
}

/**
 * Loads a page of KU Leuven out of sight. KU Loket logs in by itself when the student has just
 * logged in to KU Leuven.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun HiddenPage(url: String, onTimeout: () -> Unit, onPage: (WebView, String) -> Unit) {
    LaunchedEffect(Unit) {
        delay(45_000)
        onTimeout()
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
                    override fun onPageFinished(view: WebView, address: String) = onPage(view, address)
                }
                loadUrl(url)
            }
        },
        onRelease = { it.destroy() },
    )
}
