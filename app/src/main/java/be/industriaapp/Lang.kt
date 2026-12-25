package be.industriaapp

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale

/** The language of the app. Screens redraw when it changes. */
object Lang {
    var dutch by mutableStateOf(false)
        private set

    val locale: Locale get() = if (dutch) Locale("nl", "BE") else Locale.ENGLISH

    /** [choice] is "nl", "en", or null to follow the phone. */
    fun use(choice: String?) {
        dutch = (choice ?: Locale.getDefault().language) == "nl"
    }
}

fun t(english: String, dutch: String) = if (Lang.dutch) dutch else english
