package be.industriaapp.data

import java.time.LocalDate
import java.time.LocalDateTime

/** An activity published on app.industria.be. */
data class IndustriaEvent(
    val id: Int,
    val title: String,
    val start: LocalDateTime,
    /** Null when the website gives no end time. */
    val end: LocalDateTime?,
    val location: String?,
    val description: String = "",
    val imageUrl: String? = null,
) {
    val url get() = "https://app.industria.be/activities/$id/"

    /** End used for sorting and overlap checks; events without one count as two hours. */
    val effectiveEnd: LocalDateTime get() = end ?: start.plusHours(2)

    fun occursOn(day: LocalDate) = !start.toLocalDate().isAfter(day) && effectiveEnd > day.atStartOfDay()
}

enum class CalendarSource { TIMETABLE, TOLEDO, PHONE }

/** One item from a calendar link that the student added. */
data class CalendarEntry(
    val title: String,
    val start: LocalDateTime,
    val end: LocalDateTime,
    val location: String?,
    val source: CalendarSource,
    val allDay: Boolean = false,
) {
    fun occursOn(day: LocalDate) =
        start.toLocalDate() == day || (start.toLocalDate() < day && end > day.atStartOfDay())
}

/** The classes that overlap [event]. Deadlines and all-day items never count as a clash. */
fun clashes(event: IndustriaEvent, entries: List<CalendarEntry>): List<CalendarEntry> =
    entries.filter {
        it.source == CalendarSource.TIMETABLE && !it.allDay &&
            it.start < event.effectiveEnd && it.end > event.start
    }
