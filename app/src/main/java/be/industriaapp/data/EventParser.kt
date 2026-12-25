package be.industriaapp.data

import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.jsoup.nodes.TextNode
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * Reads activities from the public pages of app.industria.be, which has no API.
 *
 * It looks for link addresses, headings and date text rather than CSS classes, so small
 * changes to the site's styling do not break it.
 */
object EventParser {
    private val activityLink = Regex("""/activities/(\d+)/?$""")

    private val months = listOf(
        listOf("januari", "january", "jan"), listOf("februari", "february", "feb"),
        listOf("maart", "march", "mrt", "mar"), listOf("april", "apr"), listOf("mei", "may"),
        listOf("juni", "june", "jun"), listOf("juli", "july", "jul"),
        listOf("augustus", "august", "aug"), listOf("september", "sep"),
        listOf("oktober", "october", "okt", "oct"), listOf("november", "nov"),
        listOf("december", "dec"),
    ).flatMapIndexed { i, names -> names.map { it to i + 1 } }.toMap()

    private val monthPattern = months.keys.sortedByDescending { it.length }.joinToString("|")
    private val datePattern = """(\d{1,2})\s+($monthPattern)\.?\s+(\d{4})"""
    private const val TIME = """(\d{1,2}:\d{2})"""
    private val dateLine = Regex(
        """$datePattern(?:,?\s+$TIME)?(?:\s*[–—-]\s*(?:$datePattern(?:,?\s+$TIME)?|$TIME))?""",
        RegexOption.IGNORE_CASE,
    )

    /** Ids of the activities linked from a month page, in page order. */
    fun listIds(doc: Document): List<Int> = doc.select("a[href]")
        .mapNotNull { activityLink.find(it.attr("href").substringBefore('?'))?.groupValues?.get(1)?.toInt() }
        .distinct()

    /** Null when the page has no title or date that can be read. */
    fun detail(id: Int, doc: Document): IndustriaEvent? {
        val title = (doc.selectFirst("main h1, h1")?.text() ?: doc.title().substringBefore(" — "))
            .trim().ifEmpty { return null }
        val image = doc.selectFirst("img[src*=/files/activities/]")?.absUrl("src")?.ifEmpty { null }

        val root = (doc.selectFirst("main") ?: doc.body()).clone()
        // Icons are font ligatures, so their names are page text: "location_on" marks the place.
        val location = root.select("[class*=material-symbols]").firstOrNull { it.text() == "location_on" }
            ?.parent()?.ownTextWithout("location_on")
        root.select("[class*=material-symbols], script, style, nav, header, footer, form, button, a.btn, svg").remove()

        val lines = textLines(root)
        val dateIndex = lines.indexOfFirst { dateLine.find(it) != null }
        if (dateIndex < 0) return null
        val (start, end) = parseDates(lines[dateIndex]) ?: return null
        val rest = lines.drop(dateIndex + 1)
        return IndustriaEvent(
            id = id,
            title = title,
            start = start,
            end = end,
            location = location,
            description = (if (location != null && rest.firstOrNull() == location) rest.drop(1) else rest)
                .joinToString("\n"),
            imageUrl = image,
        )
    }

    fun parseDates(text: String): Pair<LocalDateTime, LocalDateTime?>? {
        val g = dateLine.find(text)?.groupValues ?: return null
        val day = date(g[1], g[2], g[3]) ?: return null
        val start = day.atTime(time(g[4]) ?: LocalTime.MIDNIGHT)
        val endDay = date(g[5], g[6], g[7])
        val end = when {
            endDay != null -> endDay.atTime(time(g[8]) ?: LocalTime.of(23, 59))
            g[9].isNotEmpty() -> time(g[9])?.let { t ->
                // "21:30 – 02:00" runs past midnight.
                day.atTime(t).let { if (it <= start) it.plusDays(1) else it }
            }
            g[4].isEmpty() -> day.atTime(23, 59)
            else -> null
        }
        return start to end?.takeIf { it > start }
    }

    private fun date(d: String, m: String, y: String): LocalDate? {
        val month = months[m.lowercase()] ?: return null
        return runCatching { LocalDate.of(y.toInt(), month, d.toInt()) }.getOrNull()
    }

    private fun time(t: String): LocalTime? =
        if (t.isEmpty()) null else runCatching { LocalTime.parse(t.padStart(5, '0')) }.getOrNull()

    private fun Element.ownTextWithout(icon: String) = text().replace(icon, "").trim().ifEmpty { null }

    /** Visible text, with one entry per block element or line break. */
    private fun textLines(root: Element): List<String> {
        val out = StringBuilder()
        fun walk(e: Element) {
            for (node in e.childNodes()) when {
                node is TextNode -> out.append(node.text())
                node is Element && node.tagName() == "br" -> out.append('\n')
                node is Element -> {
                    if (node.isBlock) out.append('\n')
                    walk(node)
                    if (node.isBlock) out.append('\n')
                }
            }
        }
        walk(root)
        return out.lines().map { it.replace(Regex("\\s+"), " ").trim() }.filter { it.isNotEmpty() }
    }
}
