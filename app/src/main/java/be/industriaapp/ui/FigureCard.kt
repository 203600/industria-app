package be.industriaapp.ui

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.view.ViewGroup
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import be.industriaapp.data.Figure
import be.industriaapp.t

/** The praesidium member's own 3D figure. [look] comes from [Figure.of]. */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun FigureCard(look: String, onRun: () -> Unit) {
    // Very old phones can't show 3D.
    var works by remember { mutableStateOf(true) }
    Card(colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally) {
            Text(t("That's you!", "Dat ben jij!", "C'est toi !"), style = MaterialTheme.typography.titleLarge)
            if (works) {
                val name = t("Your 3D figure", "Jouw 3D-figuur", "Ta figurine 3D")
                AndroidView(
                    modifier = Modifier.fillMaxWidth().height(320.dp).semantics { contentDescription = name },
                    factory = {
                        WebView(it).apply {
                            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                            setBackgroundColor(AndroidColor.TRANSPARENT)
                            settings.javaScriptEnabled = true
                            isVerticalScrollBarEnabled = false
                            webViewClient = object : WebViewClient() {
                                override fun onPageFinished(view: WebView, url: String) {
                                    view.evaluateJavascript("show($look)") { shown -> works = shown == "true" }
                                }
                            }
                            loadUrl(Figure.VIEWER)
                        }
                    },
                    onRelease = { it.destroy() },
                )
                Text(t("Drag to turn, tap to wave", "Sleep om te draaien, tik om te zwaaien", "Glisse pour tourner, touche pour saluer"), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                Button(onRun, Modifier.padding(top = 8.dp)) { Text(t("Play $RUN_NAME", "Speel $RUN_NAME", "Jouer à $RUN_NAME")) }
            } else {
                EmptyNote(t("This phone can't show the 3D figure.", "Deze telefoon kan het 3D-figuur niet tonen.", "Ce téléphone ne peut pas afficher la figurine 3D."))
            }
        }
    }
}
