package be.industriaapp.data

import be.industriaapp.t
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup
import java.io.IOException
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** One of KU Leuven's libraries in Leuven, as it is now. The counts are null when KU Leuven doesn't give them. */
data class Library(
    val id: String,
    val name: String,
    /** The page of this library on KURT, where students book a seat. */
    val bookUrl: String,
    val people: Int?,
    val seats: Int?,
    /** Today's hours in minutes after midnight. Null when it is closed today. */
    val hours: IntRange?,
    val hoursKnown: Boolean,
) {
    fun isOpen(now: LocalDateTime) = hours != null && now.hour * 60 + now.minute in hours.first until hours.last

    /** From 0 to 1, or null when closed or unknown. */
    fun fill(now: LocalDateTime): Float? =
        if (people == null || seats == null || seats == 0 || !isOpen(now)) null else (people.toFloat() / seats).coerceIn(0f, 1f)

    fun status(now: LocalDateTime): String {
        val minute = now.hour * 60 + now.minute
        return when {
            !hoursKnown -> t("Hours unknown", "Uren niet bekend", "Horaires inconnus")
            hours == null || minute >= hours.last -> t("Closed", "Gesloten", "Fermé")
            minute < hours.first -> t("Opens at ${clock(hours.first)}", "Opent om ${clock(hours.first)}", "Ouvre à ${clock(hours.first)}")
            hours.last == 24 * 60 -> t("Open until midnight", "Open tot middernacht", "Ouvert jusqu'à minuit")
            else -> t("Open until ${clock(hours.last)}", "Open tot ${clock(hours.last)}", "Ouvert jusqu'à ${clock(hours.last)}")
        }
    }

    private fun clock(minutes: Int) = "%02d:%02d".format(minutes / 60, minutes % 60)
}

/** The public counts behind "Blokken in Leuven" on bib.kuleuven.be, which need no login. */
object Libraries {
    private const val FEED = "https://bib.kuleuven.be/apps/ub/blokkeninleuven/api/libraries/"
    private const val KURT = "https://kurt3.ghum.kuleuven.be"

    /** KU Leuven's short name, the number on KURT, and the names in each language. */
    private class Known(val id: String, val kurt: Int, val english: String, val dutch: String, val french: String)

    private val known = listOf(
        Known("agora", 10, "AGORA Learning Centre", "Leercentrum AGORA", "Centre d'apprentissage AGORA"),
        Known("cba", 1, "Arenberg Campus Library", "Campusbibliotheek Arenberg", "Bibliothèque du campus Arenberg"),
        Known("mgas", 2, "Désiré Collen, Gasthuisberg", "Désiré Collen, Gasthuisberg", "Désiré Collen, Gasthuisberg"),
        Known("ebib", 7, "Economics and Business", "Economie en Bedrijfswetenschappen", "Économie et gestion"),
        Known("lbib", 3, "Erasmushuis", "Erasmushuis", "Erasmushuis"),
        Known("rbib", 26, "Law", "Rechtsgeleerdheid", "Droit"),
        Known("fbib", 9, "Philosophy", "Wijsbegeerte", "Philosophie"),
        Known("pbib", 16, "Psychology and Education", "Psychologie en Pedagogiek", "Psychologie et pédagogie"),
        Known("sbib", 12, "Social Sciences", "Sociale Wetenschappen", "Sciences sociales"),
        Known("gbib", 11, "Maurits Sabbe", "Maurits Sabbe", "Maurits Sabbe"),
    )

    suspend fun load(today: LocalDate = LocalDate.now()): List<Library> = withContext(Dispatchers.IO) {
        try {
            val json = Jsoup.connect(FEED).ignoreContentType(true).timeout(15_000).execute().body()
            Kept.public?.keep(FEED, json)
            parse(json, today)
        } catch (e: IOException) {
            // The opening hours are still right, but not how many people were there.
            parse(Kept.public?.text(FEED) ?: throw e, today).map { it.copy(people = null) }
        }
    }

    fun parse(json: String, today: LocalDate): List<Library> {
        val array = JSONArray(json)
        val all = (0 until array.length()).mapNotNull { array.optJSONObject(it) }.associateBy { it.optString("afk") }
        return known.mapNotNull { library ->
            val raw = all[library.id] ?: return@mapNotNull null
            val day = days(raw).find { it.optString("date") == today.format(DateTimeFormatter.BASIC_ISO_DATE) }
            val from = day?.optString("begin")?.let(::minutes)
            val to = day?.optString("einde")?.let(::minutes)
            Library(
                library.id, t(library.english, library.dutch, library.french), "$KURT/locations/${library.kurt}",
                count(raw, "occupancy"), count(raw, "zitjes"),
                if (from != null && to != null && to > from) from..to else null, hoursKnown = day != null,
            )
        }
    }

    /** The week is an object with a key for each day, or an empty list when there are no hours. */
    private fun days(raw: JSONObject): List<JSONObject> = when (val week = raw.opt("hours")) {
        is JSONObject -> week.keys().asSequence().mapNotNull { week.optJSONObject(it) }.toList()
        is JSONArray -> (0 until week.length()).mapNotNull { week.optJSONObject(it) }
        else -> emptyList()
    }

    /** Numbers can come as text. */
    private fun count(raw: JSONObject, key: String) =
        raw.opt(key)?.toString()?.trim()?.toDoubleOrNull()?.takeIf { it >= 0 }?.toInt()

    /** "8.30" and "24.00" to minutes. */
    private fun minutes(text: String): Int? {
        val (hour, minute) = Regex("""^(\d{1,2})[.:](\d{2})$""").find(text.trim())?.destructured ?: return null
        return (hour.toInt() * 60 + minute.toInt()).takeIf { it <= 24 * 60 }
    }
}

/** Rooms on Campus Groep T, on KU Leuven's own campus guide. */
object Rooms {
    const val BUILDING = "https://www.kuleuven.be/kulag/nl/gebouw/861-02"
    private val number = Regex("""(?<![\d.])(\d{2})\.(\d{1,2})\.(\d{2})(?![\d.])""")

    /** The guide's page for the room in [text], such as "GT 03.13.05". Null when it names no room at Groep T. */
    fun page(text: String): String? {
        val (a, b, c) = number.find(text)?.destructured ?: return null
        return "https://www.kuleuven.be/kulag/nl/lokaal/861-02-$a$b$c/onderwijs"
    }
}
