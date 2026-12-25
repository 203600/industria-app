package be.industriaapp

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale

/** The language of the app. Screens redraw when it changes. */
object Lang {
    /** "en", "nl" or "fr". */
    var code by mutableStateOf("en")
        private set

    val locale: Locale get() = if (code == "en") Locale.ENGLISH else Locale(code, "BE")

    /** [choice] is a language code, or null to follow the phone. */
    fun use(choice: String?) {
        code = (choice ?: Locale.getDefault().language).takeIf { it == "nl" || it == "fr" } ?: "en"
    }
}

/** Industria's own pages have no French version, so links to them leave [french] out. */
fun t(english: String, dutch: String, french: String = english) = when (Lang.code) {
    "nl" -> dutch
    "fr" -> french
    else -> english
}
