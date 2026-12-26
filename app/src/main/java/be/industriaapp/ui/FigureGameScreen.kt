package be.industriaapp.ui

import android.annotation.SuppressLint
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import be.industriaapp.Lang
import be.industriaapp.data.Figure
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

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun FigureGameScreen(game: FigureGame, onBack: () -> Unit) {
    // Very old phones can't show 3D.
    var works by remember { mutableStateOf(true) }
    Column(Modifier.fillMaxSize()) {
        ReaderBar(game.name, null, onBack)
        if (works) AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = {
                WebView(it).apply {
                    layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                    settings.javaScriptEnabled = true
                    addJavascriptInterface(GamePage { event, value -> post { game.tell(event, value) } }, "app")
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView, url: String) {
                            view.evaluateJavascript(game.start(view.context.assets.open(Figure.FILE).bufferedReader().use { file -> file.readText() })) { shown -> works = shown == "true" }
                        }
                    }
                    loadUrl(game.page)
                }
            },
            onRelease = { it.destroy() },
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
}
