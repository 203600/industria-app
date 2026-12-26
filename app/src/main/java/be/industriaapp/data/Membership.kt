package be.industriaapp.data

import org.jsoup.nodes.Document

/**
 * Reads from the student's own account page on app.industria.be whether they are a member.
 * The iPhone app has the same parser in Membership.swift; change both together.
 * A member sees "Je bent lid voor het academiejaar 2026-2027." there; the other wordings are guesses.
 * It only says yes when the page clearly does. Any sign of the opposite, such as an offer to buy a membership, means unknown.
 */
object MembershipParser {
    private fun words(pattern: String) = Regex("""(?<![\p{L}\d])(?:$pattern)(?![\p{L}\d])""", RegexOption.IGNORE_CASE)
    private val member = words("lid|lidmaatschap|lidmaatschapsstatus|lidmaatschapsjaar|member|membership")
    private val against = words("geen|niet|nee|not|no|none|verlopen|vervallen|expired|inactief|inactive|koop|kopen|buy|word|worden|become|verleng|verlengen|renew")
    private val active = words("actief|active|ja|yes|je bent lid|you are a member|you're a member")
    private val years = Regex("""(?<!\d)(20\d\d)\s*[-–/]\s*(?:20)?(\d\d)(?!\d)""")

    /** The first year of the academic year that the membership is for, such as 2026 for 2026-2027, or null when unknown. */
    fun year(doc: Document, current: Int): Int? {
        val main = (doc.selectFirst("main") ?: doc.body()).clone()
        main.select("nav, script, style, [class*=material-symbols]").remove()
        val lines = EventParser.textLines(main)
        // A label and its value can be on two lines.
        val parts = lines.indices.filter { member.containsMatchIn(lines[it]) }.map { lines[it] + " " + lines.getOrElse(it + 1) { "" } }
        if (parts.any(against::containsMatchIn)) return null
        val found = parts.flatMap { years.findAll(it) }.mapNotNull { match ->
            val first = match.groupValues[1].toInt()
            first.takeIf { (it + 1) % 100 == match.groupValues[2].toInt() }
        }
        return found.maxOrNull() ?: current.takeIf { parts.any(active::containsMatchIn) }
    }
}
