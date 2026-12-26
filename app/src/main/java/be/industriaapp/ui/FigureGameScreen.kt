package be.industriaapp.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleStartEffect
import be.industriaapp.Lang
import be.industriaapp.data.Figure
import be.industriaapp.data.Whereabouts
import be.industriaapp.t
import org.json.JSONObject

const val RUN_NAME = "Praesidium Run"
const val SKI_NAME = "Les Sybelles"

/**
 * A game with the figures of the praesidium, on a page from avatars/ that is the same for Android and iPhone. The [function] there starts it.
 * [look] is the own figure of a praesidium member, [records] is what the game remembers, and [tell] hears what to remember next time.
 */
class FigureGame(val name: String, val page: String, private val function: String, private val look: String?, private val records: Map<String, Any>, private val dark: Boolean, val tell: (event: String, value: String) -> Unit) {
    /** [figures] is what is in [Figure.FILE]. */
    fun start(figures: String) = "$function({ look: ${look ?: "null"}, team: ${Figure.team(figures)}, ${JSONObject(records + mapOf("lang" to Lang.code, "night" to dark)).toString().drop(1)})"
}

/** The only site that a game may open: that of the ski resort. */
private const val RESORT = "https://www.sybelles.ski/"
private val LOCATION = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun FigureGameScreen(game: FigureGame, onBack: () -> Unit) {
    // Very old phones can't show 3D.
    var works by remember { mutableStateOf(true) }
    val context = LocalContext.current
    var view by remember { mutableStateOf<WebView?>(null) }
    // The ski navigator asks where the phone is. The answer only goes to the page in the app.
    var locating by remember { mutableStateOf(false) }
    val places = remember { Whereabouts(context) { view?.evaluateJavascript("located(${it.latitude}, ${it.longitude}, ${it.accuracy})", null) } }
    fun locate() {
        locating = places.start()
        view?.keepScreenOn = locating
        if (!locating) view?.evaluateJavascript("located(null, 'off')", null)
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { given ->
        if (given.values.any { it }) locate() else view?.evaluateJavascript("located(null, 'no')", null)
    }
    fun hear(event: String, value: String) {
        when {
            event == "web" -> if (value.startsWith(RESORT)) Actions.web(context, value)
            event != "locate" -> game.tell(event, value)
            value != "on" -> {
                locating = false
                places.stop()
                view?.keepScreenOn = false
            }
            LOCATION.any { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED } -> locate()
            else -> permission.launch(LOCATION)
        }
    }
    // Not while the app isn't on the screen.
    LifecycleStartEffect(Unit) {
        if (locating) locate()
        onStopOrDispose { places.stop() }
    }
    Column(Modifier.fillMaxSize()) {
        ReaderBar(game.name, null, onBack)
        if (works) AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = {
                WebView(it).apply {
                    layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                    settings.javaScriptEnabled = true
                    addJavascriptInterface(GamePage { event, value -> post { hear(event, value) } }, "app")
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(page: WebView, url: String) {
                            page.evaluateJavascript(game.start(page.context.assets.open(Figure.FILE).bufferedReader().use { file -> file.readText() })) { shown -> works = shown == "true" }
                        }
                    }
                    loadUrl(game.page)
                    view = this
                }
            },
            onRelease = {
                view = null
                it.destroy()
            },
        ) else EmptyNote(t("This phone can't show the game.", "Deze telefoon kan het spel niet tonen.", "Ce téléphone ne peut pas afficher le jeu."), Modifier.padding(16.dp))
    }
}

/** What the page of a game can call. */
private class GamePage(private val tell: (String, String) -> Unit) {
    /** A new record in points. */
    @JavascriptInterface
    fun best(points: Int) = tell("best", points.toString())

    /** A new record in the 24-hour run, in tenths of a lap. */
    @JavascriptInterface
    fun laps(tenths: Int) = tell("laps", tenths.toString())

    /** The best time on each ski slope. */
    @JavascriptInterface
    fun ski(times: String) = tell("ski", times)

    /** Who was chosen to play with. */
    @JavascriptInterface
    fun who(id: Int) = tell("who", id.toString())

    /** The ski navigator wants to know where the phone is: "on" or "off". */
    @JavascriptInterface
    fun locate(want: String) = tell("locate", want)

    /** A page of the ski resort. */
    @JavascriptInterface
    fun web(url: String) = tell("web", url)
}
