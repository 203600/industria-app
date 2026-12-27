package be.industriaapp

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import be.industriaapp.data.Kept
import be.industriaapp.data.Store
import be.industriaapp.ui.IndustriaRoot
import be.industriaapp.ui.IndustriaTheme
import java.io.File

class MainActivity : ComponentActivity() {
    private val model: AppModel by viewModels()

    private val toledo: ToledoModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Before the first screen is drawn, so that background work never reads a language that is still being set.
        Lang.use(Store(this).settings.language)
        Kept.public = Kept(File(cacheDir, "pages"), limit = 100_000_000)
        if (savedInstanceState == null) model.start.value = intent.getStringExtra(StartPage.EXTRA)
        setContent {
            val dark = model.state.collectAsStateWithLifecycle().value.darkMode
            // The icons in the status bar follow the app's mode, not the phone's.
            LaunchedEffect(dark) {
                val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
                enableEdgeToEdge(style, style)
            }
            IndustriaTheme(dark) { IndustriaRoot(model, toledo) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra(StartPage.EXTRA)?.let { model.start.value = it }
    }

    override fun onStart() {
        super.onStart()
        model.refreshIfStale()
    }
}
