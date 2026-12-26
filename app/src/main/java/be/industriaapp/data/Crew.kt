package be.industriaapp.data

import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

/** A shift that Industria looks for people for. [taken] of the [places] have someone. */
data class OpenShift(
    val shift: Shift, val activity: String, val activityId: Int, val description: String?, val taken: Int, val places: Int, val points: Int?,
) {
    val free get() = (places - taken).coerceAtLeast(0)
    val url get() = "https://app.industria.be/shifts/?a=$activityId"
}

/** Something to get for crew points. */
data class Reward(val title: String, val description: String?, val points: Int)

/**
 * Reads the pages with all shifts and the rewards on app.industria.be. The iPhone app has the same
 * parser in Crew.swift; change both together.
 */
object CrewParser {
    private val places = Regex("""^(\d+)\s*/\s*(\d+)(?!\d|/)""")
    private val points = Regex("""(\d+)\s*(?:pt|punt|point)""", RegexOption.IGNORE_CASE)

    /** The shifts of the activity [id], from the page that shows only that one. */
    fun shifts(doc: Document, id: Int): List<OpenShift> = doc.select("main article.shifts-mobile-card").mapNotNull { card ->
        val shift = ShiftParser.card(card) ?: return@mapNotNull null
        val lines = card.select("p").map { it.text().trim() }
        val count = lines.firstNotNullOfOrNull(places::find) ?: return@mapNotNull null
        val line = count.groupValues.let { lines.first { line -> line.startsWith(it[0]) } }
        OpenShift(
            shift.copy(title = card.role() ?: shift.title), card.selectFirst(".card-body > div.small")?.text().orEmpty(), id,
            lines.filter { it.isNotEmpty() && it != line && !ShiftParser.hasCardTime(it) }.joinToString("\n").ifEmpty { null },
            count.groupValues[1].toInt(), count.groupValues[2].toInt(), points.find(line)?.groupValues?.get(1)?.toInt(),
        )
    }.distinct()

    private fun Element.role() = selectFirst("h1, h2, h3, h4")?.text()?.ifBlank { null }

    fun rewards(doc: Document): List<Reward> = doc.select("main .reward-card").mapNotNull { card ->
        Reward(
            card.selectFirst(".reward-card__title")?.text()?.ifBlank { null } ?: return@mapNotNull null,
            card.selectFirst(".card-body > p")?.text()?.ifBlank { null },
            card.selectFirst(".reward-card__points-badge")?.text()?.let { Regex("""\d+""").find(it) }?.value?.toIntOrNull() ?: return@mapNotNull null,
        )
    }.sortedBy { it.points }
}
