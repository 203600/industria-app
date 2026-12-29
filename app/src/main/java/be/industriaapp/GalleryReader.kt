package be.industriaapp

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.view.View
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import be.industriaapp.data.ContentItem
import be.industriaapp.data.Gallery
import be.industriaapp.data.Kept
import be.industriaapp.data.NotKept
import be.industriaapp.data.NotSignedIn
import be.industriaapp.data.SiteBusy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONTokener
import java.io.IOException
import java.time.Duration
import java.time.Instant
import kotlin.coroutines.resume

/** Reads the lesson recordings of a course on a page that isn't shown, because only a browser gets past its login. */
class GalleryReader(private val context: Context, private val kept: Kept) {
    suspend fun recordings(courseId: String): List<ContentItem> {
        val url = Gallery.url(courseId)
        val recent = withContext(Dispatchers.IO) {
            kept.date(url)?.takeIf { Duration.between(it, Instant.now()) < Duration.ofMinutes(10) }?.let { kept.text(url) }
        }
        recent?.let(Gallery::recordings)?.let { return it }
        return try {
            val answer = read(url)
            val recordings = Gallery.recordings(answer).orEmpty()
            if (recordings.isNotEmpty()) withContext(Dispatchers.IO) { kept.keep(url, answer) }
            recordings
        } catch (e: IOException) {
            withContext(Dispatchers.IO) { kept.text(url) }?.let(Gallery::recordings) ?: throw e
        }
    }

    /** Without asking Toledo, for a course that the student no longer has. */
    suspend fun saved(courseId: String): List<ContentItem> = withContext(Dispatchers.IO) { kept.text(Gallery.url(courseId)) }?.let(Gallery::recordings) ?: throw NotKept()

    @SuppressLint("SetJavaScriptEnabled")
    private suspend fun read(url: String): String = withContext(Dispatchers.Main) {
        val script = withContext(Dispatchers.IO) { context.assets.open("gallery.js").bufferedReader().use { it.readText() } }
        var failed = false
        val page = WebView(context)
        try {
            page.settings.javaScriptEnabled = true
            page.settings.domStorageEnabled = true
            page.settings.allowFileAccess = false
            CookieManager.getInstance().setAcceptThirdPartyCookies(page, true)
            page.webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) = request.url.scheme != "https"

                override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                    if (request.isForMainFrame) failed = true
                }

                override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                    failed = true
                    return true
                }
            }
            // Without a size, the page has nothing in view.
            page.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY))
            page.layout(0, 0, 1080, 1920)
            page.loadUrl(url)

            var best = ""
            var count = 0
            // How many seconds the list stayed the same, and how long the login page was there.
            var same = 0
            var login = 0
            repeat(SECONDS) {
                delay(1000)
                if (failed) throw IOException("The recordings didn't load")
                val host = Uri.parse(page.url.orEmpty()).host
                // KU Leuven often logs in again by itself, so the login page gets some time.
                if (host == LOGIN && ++login > 8) throw NotSignedIn()
                if (host != Uri.parse(Gallery.SITE).host) return@repeat
                val answer = page.run(script) ?: return@repeat
                val now = Gallery.recordings(answer)?.size ?: return@repeat
                if (now > count || best.isEmpty()) {
                    best = answer
                    count = now
                    same = 0
                } else {
                    same++
                }
                val enough = if (count == 0) 8 else if (Gallery.hasMore(answer)) 5 else 2
                if (same >= enough) return@withContext best
            }
            if (count > 0) best else throw SiteBusy()
        } finally {
            page.destroy()
        }
    }

    private suspend fun WebView.run(script: String): String? = suspendCancellableCoroutine { result ->
        evaluateJavascript(script) { text -> result.resume(runCatching { JSONTokener(text).nextValue() as? String }.getOrNull()) }
    }

    private companion object {
        const val SECONDS = 60
        const val LOGIN = "idp.kuleuven.be"
    }
}
