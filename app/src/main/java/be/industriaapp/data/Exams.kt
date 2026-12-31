package be.industriaapp.data

import be.industriaapp.t
import org.json.JSONArray
import org.json.JSONObject
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset

/**
 * One of KU Leuven's three exam periods: January, June, or August and September. An exam outside them,
 * such as a partial exam in November, belongs to the next period.
 */
enum class ExamPeriod {
    WINTER, SUMMER, RESIT;

    fun label(year: Int) = when (this) {
        WINTER -> t("Exam period of January $year", "Examenperiode januari $year", "Session de janvier $year")
        SUMMER -> t("Exam period of June $year", "Examenperiode juni $year", "Session de juin $year")
        RESIT -> t("Exam period of August and September $year", "Examenperiode augustus en september $year", "Session d'août et septembre $year")
    }

    companion object {
        /** The period of [day] and its year. */
        fun of(day: LocalDate): Pair<ExamPeriod, Int> = when (day.monthValue) {
            in 10..12 -> WINTER to day.year + 1
            1, 2 -> WINTER to day.year
            in 3..7 -> SUMMER to day.year
            else -> RESIT to day.year
        }
    }
}

/** An exam from KU Loket, or one that the student added. */
data class Exam(
    val title: String,
    val start: LocalDateTime,
    /** Null when KU Loket gives no end. */
    val end: LocalDateTime?,
    val location: String? = null,
    /** Such as "Written". */
    val note: String? = null,
    /** True while the hour isn't known. */
    val allDay: Boolean = false,
    /** The own agenda item behind this exam, if the student added it. */
    val personalId: Long? = null,
) {
    val day: LocalDate get() = start.toLocalDate()
    val over: LocalDateTime get() = if (allDay) day.plusDays(1).atStartOfDay() else end ?: start.plusHours(3)

    companion object {
        fun of(item: PersonalItem) = Exam(item.title, item.start, item.end.takeIf { it > item.start }, item.location, allDay = item.allDay, personalId = item.id)

        /**
         * The exams in KU Loket's [answer], which is empty until the exam schedule is published.
         * Null when [answer] is something else, such as a login page.
         */
        fun parse(answer: String): List<Exam>? = runCatching {
            JSONObject(answer).getJSONObject("d").getJSONArray("results").objects().mapNotNull(::read).distinct().sortedBy { it.start }
        }.getOrNull()

        private fun read(o: JSONObject): Exam? {
            val title = o.text("moduleTitle") ?: o.text("moduleCode") ?: return null
            val day = day(o.text("examDate").orEmpty()) ?: return null
            val from = time(o.text("examBegtime"))
            val to = time(o.text("examEndtime"))
            val places = o.optJSONObject("toLocation")?.optJSONArray("results")?.objects().orEmpty()
                .mapNotNull(::place)
            return Exam(
                title, day.atTime(from ?: LocalTime.MIDNIGHT), to?.takeIf { from != null && it > from }?.let(day::atTime),
                (places.ifEmpty { listOfNotNull(o.text("groupInfo")) }).distinct().joinToString("; ").ifEmpty { null },
                o.text("evaluationText"), from == null,
            )
        }

        /** The name of a room alone, such as "Grote aula", doesn't say where it is. */
        private fun place(room: JSONObject): String? {
            val parts = listOfNotNull(room.text("roomName"), room.text("mnemonic"), room.text("buildingName")).distinctBy { it.lowercase() }
            return parts.filter { part -> parts.none { it != part && it.contains(part, ignoreCase = true) } }.joinToString(", ").ifEmpty { null }
        }

        private fun JSONArray.objects() = List(length()) { getJSONObject(it) }

        private fun JSONObject.text(key: String) = if (isNull(key)) null else optString(key).trim().ifEmpty { null }

        /** SAP writes a day as /Date(milliseconds)/ in UTC, or as 20270112. */
        private fun day(text: String): LocalDate? = Regex("""/Date\((-?\d+)""").find(text)
            ?.let { Instant.ofEpochMilli(it.groupValues[1].toLong()).atZone(ZoneOffset.UTC).toLocalDate() }
            ?: Regex("""^(\d{4})-?(\d\d)-?(\d\d)""").find(text)?.destructured?.let { (y, m, d) -> LocalDate.of(y.toInt(), m.toInt(), d.toInt()) }

        /** Such as PT09H00M00S. Midnight means that the hour isn't known. */
        private fun time(text: String?): LocalTime? = text?.let { runCatching { Duration.parse(it) }.getOrNull() }
            ?.takeIf { it > Duration.ZERO && it < Duration.ofDays(1) }?.let { LocalTime.ofSecondOfDay(it.seconds) }

        fun write(exams: List<Exam>): String = JSONArray(exams.map {
            JSONObject().put("title", it.title).put("start", it.start.toString()).putOpt("end", it.end?.toString())
                .putOpt("location", it.location).putOpt("note", it.note).put("allDay", it.allDay)
        }).toString()

        fun read(json: String?): List<Exam> = runCatching {
            JSONArray(json!!).objects().map { o ->
                Exam(o.getString("title"), LocalDateTime.parse(o.getString("start")), o.text("end")?.let(LocalDateTime::parse), o.text("location"), o.text("note"), o.getBoolean("allDay"))
            }
        }.getOrDefault(emptyList())
    }
}
