package be.industriaapp.data

import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import java.time.LocalDate
import java.time.LocalDateTime

/** A shift at an Industria activity that the student signed up for. */
data class Shift(val title: String, val start: LocalDateTime, val end: LocalDateTime?, val location: String?) {
    fun occursOn(day: LocalDate) =
        start.toLocalDate() == day || (start.toLocalDate() < day && end != null && end > day.atStartOfDay())
}

/** What app.industria.be/shifts/me/ says. [points] is null when the page doesn't show them. */
data class MyShifts(val points: Int?, val shifts: List<Shift>) {
    fun write(): String = JSONObject().putOpt("points", points).put(
        "shifts",
        JSONArray(
            shifts.map {
                JSONObject().put("title", it.title).put("start", it.start.toString())
                    .putOpt("end", it.end?.toString()).putOpt("location", it.location)
            },
        ),
    ).toString()

    companion object {
        /** Null when [text] can't be read. */
        fun read(text: String): MyShifts? = runCatching {
            val o = JSONObject(text)
            val list = o.getJSONArray("shifts")
            fun JSONObject.text(key: String) = if (isNull(key)) null else getString(key)
            MyShifts(
                if (o.isNull("points")) null else o.getInt("points"),
                List(list.length()) { i ->
                    val s = list.getJSONObject(i)
                    Shift(
                        s.getString("title"), LocalDateTime.parse(s.getString("start")),
                        s.text("end")?.let(LocalDateTime::parse), s.text("location"),
                    )
                },
            )
        }.getOrNull()
    }
}

/**
 * Reads "My shifts" on app.industria.be. The iPhone app has the same parser in Shifts.swift; change both together.
 * A shift needs a date and a time on the page. Anything else is left out instead of guessed.
 */
object ShiftParser {
    private val points = Regex("""(?:mijn punten|my points)\D{0,20}(\d+)""", RegexOption.IGNORE_CASE)
    /** "09/02/2027 10:00 – 11:00". A second date for a shift past midnight is a guess. */
    private val cardTime = Regex("""(\d{2})/(\d{2})/(\d{4})\D{1,3}(\d{1,2}):(\d{2})\s*[–-]\s*(?:(\d{2})/(\d{2})/(\d{4})\D{1,3})?(\d{1,2}):(\d{2})""")
    private val time = Regex("""^\d{1,2}:\d{2}""")

    /** Activities that the page lets the student pick, because it only shows the shifts of picked ones. */
    fun activityIds(doc: Document): List<Int> {
        val links = doc.select("main a[href*=a=]").mapNotNull { Regex("""[?&]a=(\d+)""").find(it.attr("href"))?.groupValues?.get(1) }
        val fields = doc.select("main input[name=a], main select[name=a] option").map { it.attr("value") }
        return (links + fields).mapNotNull { it.toIntOrNull() }.distinct()
    }

    fun parse(doc: Document): MyShifts {
        val main = (doc.selectFirst("main") ?: doc.body()).clone()
        val found = points.find(main.text())?.groupValues?.get(1)?.toIntOrNull()
        // The site shows each shift as a card on small screens, next to a timeline for large ones.
        val cards = main.select("article.shifts-mobile-card")
        if (cards.isNotEmpty()) return MyShifts(found, cards.mapNotNull(::card).distinct())
        // The list to pick activities from has dates too, but those are not shifts.
        main.select("label:has(input), select, a[href*=a=]").remove()
        val shifts = main.allElements.filter { hasDate(it) && it.children().none(::hasDate) }.mapNotNull(::shift)
        return MyShifts(found, shifts.distinct())
    }

    fun hasCardTime(text: String) = cardTime.containsMatchIn(text)

    fun card(card: Element): Shift? {
        val n = cardTime.find(card.text())?.groupValues?.map { it.toIntOrNull() } ?: return null
        return runCatching {
            val start = LocalDateTime.of(n[3]!!, n[2]!!, n[1]!!, n[4]!!, n[5]!!)
            var end = LocalDateTime.of(n[8] ?: n[3]!!, n[7] ?: n[2]!!, n[6] ?: n[1]!!, n[9]!!, n[10]!!)
            if (end <= start) end = end.plusDays(1)
            // The role, such as "Opbouw", says little without the activity above it.
            val title = listOfNotNull(card.selectFirst("h1, h2, h3, h4")?.text(), card.selectFirst(".card-body > div.small")?.text())
                .filter { it.isNotBlank() }.joinToString(", ")
            Shift(title.ifEmpty { "Industria shift" }, start, end, null)
        }.getOrNull()
    }

    private fun hasDate(e: Element) = EventParser.parseDates(e.text()) != null

    private fun shift(date: Element): Shift? {
        // The largest part of the page around this date that has no other date and not the page title.
        var box = date
        while (true) {
            val parent = box.parent() ?: break
            if (parent.tagName() == "main" || parent.selectFirst("h1") != null) break
            if (parent.children().count(::hasDate) > 1) break
            box = parent
        }
        val location = box.select("[class*=material-symbols]").firstOrNull { it.text() == "location_on" }
            ?.parent()?.text()?.replace("location_on", "")?.trim()?.ifEmpty { null }
        val heading = box.selectFirst("h2, h3, h4, h5, h6, strong, b")?.text()?.takeIf { EventParser.parseDates(it) == null }
        val clean = box.clone()
        clean.select("[class*=material-symbols], script, style, button, a.btn, svg, input").remove()
        val lines = EventParser.textLines(clean)
        val index = lines.indexOfFirst { EventParser.parseDates(it) != null }
        if (index < 0) return null
        // The time can stand on its own line under the date.
        val text = lines[index].let { if (':' in it) it else "$it, ${lines.drop(index + 1).firstOrNull(time::containsMatchIn) ?: return null}" }
        val (start, end) = EventParser.parseDates(text) ?: return null
        val title = heading?.ifEmpty { null }
            ?: lines.firstOrNull { it != location && EventParser.parseDates(it) == null && !time.containsMatchIn(it) }
        return Shift(title ?: "Industria shift", start, end, location)
    }
}
