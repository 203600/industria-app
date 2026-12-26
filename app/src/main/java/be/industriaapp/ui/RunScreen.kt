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

/** The running game of a praesidium member, whose own figure looks like [look]. [best] is the record in points so far, and [laps] the one of the 24-hour run in tenths of a lap. */
class RunGame(private val look: String, private val best: Int, private val laps: Int, private val dark: Boolean, val onBest: (Int) -> Unit, val onLaps: (Int) -> Unit) {
    /** [figures] is what is in [Figure.FILE], for the others in the relay. */
    fun start(figures: String) = "play({ look: $look, team: ${Figure.team(look, figures) ?: "[]"}, ${JSONObject(mapOf("best" to best, "bestLaps" to laps, "lang" to Lang.code, "night" to dark)).toString().drop(1)})"
}

/** The game itself is in avatars/game.js, the same for Android and iPhone. */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun RunScreen(game: RunGame, onBack: () -> Unit) {
    // Very old phones can't show 3D.
    var works by remember { mutableStateOf(true) }
    Column(Modifier.fillMaxSize()) {
        ReaderBar(RUN_NAME, null, onBack)
        if (works) AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = {
                WebView(it).apply {
                    layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                    settings.javaScriptEnabled = true
                    addJavascriptInterface(Record({ points -> post { game.onBest(points) } }, { laps -> post { game.onLaps(laps) } }), "app")
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView, url: String) {
                            view.evaluateJavascript(game.start(view.context.assets.open(Figure.FILE).bufferedReader().use { file -> file.readText() })) { shown -> works = shown == "true" }
                        }
                    }
                    loadUrl(Figure.VIEWER)
                }
            },
            onRelease = { it.destroy() },
        ) else EmptyNote(t("This phone can't show the game.", "Deze telefoon kan het spel niet tonen.", "Ce téléphone ne peut pas afficher le jeu."), Modifier.padding(16.dp))
    }
}

/** What the page of the game can call. */
private class Record(private val onBest: (Int) -> Unit, private val onLaps: (Int) -> Unit) {
    @JavascriptInterface
    fun best(points: Int) = onBest(points)

    @JavascriptInterface
    fun laps(tenths: Int) = onLaps(tenths)
}
