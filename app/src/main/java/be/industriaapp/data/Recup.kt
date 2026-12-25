package be.industriaapp.data

import be.industriaapp.t
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import java.io.IOException
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import kotlin.math.abs

enum class RecupRole {
    BAR, STEWARD, DJ, PHOTOGRAPHER;

    val label get() = when (this) {
        BAR -> t("Bartender", "Tapper", "Bar")
        STEWARD -> "Steward"
        DJ -> "DJ"
        PHOTOGRAPHER -> t("Photographer", "Fotograaf", "Photographe")
    }
}

/** Free places for one role at one time. [from] is null when the list gives no hours, [to] when it only says "...". */
data class RecupShift(val role: RecupRole, val from: LocalTime?, val to: LocalTime?, val free: Int) {
    val hours get() = when {
        from == null -> null
        to == null -> t("from $from", "vanaf $from", "à partir de $from")
        else -> "$from – $to"
    }
}

/** An evening at Recup. [party] is the name of the party, when the list has one. */
data class RecupDay(val date: LocalDate, val party: String?, val free: List<RecupShift>)

/** Who to message for a shift. */
data class RecupContact(val name: String, val url: String)

data class Recup(val days: List<RecupDay>, val contact: RecupContact)

/**
 * Recup's shift list is a public Google Sheet, filled in by hand. It holds the names of the volunteers.
 * The app only counts the empty places, and doesn't keep or show those names.
 */
object RecupList {
    const val SHEET = "https://docs.google.com/spreadsheets/d/1HJNiYIYjEe56jF3qs8qugbwaF-8y2JlM"
    const val PRICES = "https://fakbarrecup.be/index.php/prijslijst"
    const val INSTAGRAM = "https://www.instagram.com/fakbar_recup/"
    private const val HELP = "https://fakbarrecup.be/index.php/help-mee"
    private val recup = RecupContact("Recup", "https://m.me/FakbarRecup")

    @Volatile private var kept: Pair<LocalDate, Recup>? = null

    /** For Home: the list as the app last read it today, because reading it takes a few seconds. */
    suspend fun recent(today: LocalDate): Recup = kept?.takeIf { it.first == today }?.second ?: load(today)

    suspend fun load(today: LocalDate): Recup = withContext(Dispatchers.IO) {
        val tabs = tabs(get("$SHEET/htmlview").html())
        if (tabs.isEmpty()) throw IOException("No tabs in the shift list")
        val days = tabs.flatMap { parse(get("$SHEET/htmlview/sheet?headers=true&gid=$it")) }
        if (days.isEmpty()) throw IOException("The shift list could not be read")
        val contact = runCatching { contact(get(HELP)) }.getOrNull() ?: recup
        Recup(days.filter { it.date >= today }.sortedBy { it.date }, contact).also { kept = today to it }
    }

    private fun get(url: String): Document = Jsoup.connect(url).timeout(20_000).maxBodySize(8 * 1024 * 1024).get()

    /** The ids of the visible tabs. */
    fun tabs(html: String): List<String> = Regex("""gid: "(\d+)"""").findAll(html).map { it.groupValues[1] }.distinct().toList()

    /** Recup's site links the volunteer coordinator's Facebook page. */
    fun contact(page: Document): RecupContact? {
        val user = page.select("a[href*=facebook.com/]").find { "messenger" in it.text().lowercase() }
            ?.attr("href")?.let { Regex("""facebook\.com/([\w.]+)/?$""").find(it) }?.groupValues?.get(1) ?: return null
        val name = Regex("""berichtje naar (\p{L}+)""").find(page.text())?.groupValues?.get(1) ?: return null
        return RecupContact(name, "https://m.me/$user")
    }

    private val weekdays = listOf("maandag", "dinsdag", "woensdag", "donderdag", "vrijdag", "zaterdag", "zondag")
    private val months = listOf("jan", "feb", "mrt|mar|maa", "apr", "mei|may", "jun", "jul", "aug", "sep", "okt|oct", "nov", "dec").map { it.split('|') }
    private val closed = Regex("gesloten|vakantie", RegexOption.IGNORE_CASE)

    /**
     * Each evening is a block of cells: the weekday with the date below it, then a column with the roles,
     * then a column with one row per place. A place is free when its cell is empty.
     */
    fun parse(page: Document): List<RecupDay> {
        val rows = page.select("table tr").map { row -> row.select("td").map { it.text().trim() } }
        fun cell(row: Int, column: Int) = rows.getOrNull(row)?.getOrNull(column).orEmpty()
        // The list writes the academic year as '26-'27. A tab without it has no shifts.
        val year = rows.take(3).flatten().firstNotNullOfOrNull { Regex("""['’](\d\d)\s*-\s*['’]\d\d""").find(it) }
            ?.groupValues?.get(1)?.toInt()?.plus(2000) ?: return emptyList()

        val starts = rows.indices.flatMap { row -> rows[row].indices.filter { cell(row, it).lowercase() in weekdays }.map { row to it } }
        return starts.mapNotNull { (top, column) ->
            val date = date(cell(top + 1, column), DayOfWeek.of(weekdays.indexOf(cell(top, column).lowercase()) + 1), year) ?: return@mapNotNull null
            val next = starts.filter { it.second == column && it.first > top }.minOfOrNull { it.first } ?: rows.size
            val bottom = (top until next).lastOrNull { cell(it, column + 1).isNotEmpty() } ?: return@mapNotNull null
            val places = (top..bottom).map { cell(it, column + 2) }

            val free = mutableListOf<RecupShift>()
            var label = ""
            (top..bottom).forEach { row ->
                cell(row, column + 1).ifEmpty { null }?.let { label = it }
                if (cell(row, column + 2).isEmpty()) shift(label)?.let { shift ->
                    val same = free.indexOfFirst { it.copy(free = 1) == shift }
                    if (same < 0) free += shift else free[same] = shift.copy(free = free[same].free + 1)
                }
            }
            RecupDay(date, party(places, (top + 2..bottom).map { cell(it, column) }), free)
        }
    }

    /** The year isn't shown with the date. When the weekday doesn't fit, the date has a typing error and the weekday counts. */
    private fun date(text: String, weekday: DayOfWeek, year: Int): LocalDate? {
        val (day, name) = Regex("""^(\d{1,2})\s+(\p{L}{3})""").find(text.lowercase())?.destructured ?: return null
        val month = months.indexOfFirst { name in it } + 1
        if (month == 0) return null
        val date = runCatching { LocalDate.of(if (month >= 8) year else year + 1, month, day.toInt()) }.getOrNull() ?: return null
        return listOf(date.with(TemporalAdjusters.previousOrSame(weekday)), date.with(TemporalAdjusters.nextOrSame(weekday)))
            .minBy { abs(ChronoUnit.DAYS.between(it, date)) }
    }

    private fun shift(label: String): RecupShift? {
        val text = label.lowercase()
        val role = when {
            text.startsWith("tapper") -> RecupRole.BAR
            text.startsWith("steward") -> RecupRole.STEWARD
            text.startsWith("dj") -> RecupRole.DJ
            text.startsWith("foto") -> RecupRole.PHOTOGRAPHER
            else -> return null
        }
        val times = Regex("""(\d{1,2})[:u](\d{2})?""").findAll(text).toList().mapNotNull {
            runCatching { LocalTime.of(it.groupValues[1].toInt() % 24, it.groupValues[2].ifEmpty { "0" }.toInt()) }.getOrNull()
        }
        return RecupShift(role, times.getOrNull(0), times.getOrNull(1), 1)
    }

    /**
     * A party is written over every place of the evening, or in capitals below the date.
     * Volunteers' names are never written like that, so they can't end up here.
     */
    private fun party(places: List<String>, notes: List<String>): String? {
        val all = places.first().takeIf { it.isNotEmpty() && places.size >= 4 && places.all { place -> place == it } }
        val name = all ?: notes.find { it.length >= 7 && it == it.uppercase() && it.any(Char::isLetter) } ?: return null
        return name.takeUnless { closed.containsMatchIn(it) || it == "FAKTEAM" }
    }
}
