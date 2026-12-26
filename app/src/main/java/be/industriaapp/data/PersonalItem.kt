package be.industriaapp.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime

/** Something the student put in the agenda. It only exists on this phone. */
data class PersonalItem(
    val id: Long,
    val title: String,
    /** For an item that takes all day, only the dates of [start] and [end] count. */
    val start: LocalDateTime,
    val end: LocalDateTime,
    val location: String? = null,
    val allDay: Boolean = false,
    val weekly: Boolean = false,
    val exam: Boolean = false,
) {
    /** This item as it falls on [day], or null when it does not. */
    fun on(day: LocalDate): PersonalItem? {
        val weeks = if (weekly) Math.floorDiv(day.toEpochDay() - start.toLocalDate().toEpochDay(), 7L).coerceAtLeast(0) else 0
        val item = if (weeks == 0L) this else copy(start = start.plusWeeks(weeks), end = end.plusWeeks(weeks))
        val first = item.start.toLocalDate()
        return item.takeIf { first == day || (first < day && item.end > day.atStartOfDay()) }
    }

    companion object {
        fun write(items: List<PersonalItem>): String = JSONArray(
            items.map {
                JSONObject().put("id", it.id).put("title", it.title).put("start", it.start.toString()).put("end", it.end.toString())
                    .putOpt("location", it.location).put("allDay", it.allDay).put("weekly", it.weekly).put("exam", it.exam)
            },
        ).toString()

        fun read(json: String): List<PersonalItem> {
            val array = JSONArray(json)
            return List(array.length()) { i ->
                val o = array.getJSONObject(i)
                PersonalItem(
                    o.getLong("id"), o.getString("title"), LocalDateTime.parse(o.getString("start")),
                    LocalDateTime.parse(o.getString("end")), o.optString("location").ifEmpty { null },
                    o.getBoolean("allDay"), o.getBoolean("weekly"), o.optBoolean("exam"),
                )
            }
        }
    }
}
