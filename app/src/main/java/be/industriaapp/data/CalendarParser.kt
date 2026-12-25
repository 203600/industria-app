package be.industriaapp.data

import be.industriaapp.t
import biweekly.Biweekly
import biweekly.component.VEvent
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Date
import java.util.TimeZone

/** Turns an iCal feed (KU Leuven timetable or Toledo calendar) into entries inside a date window. */
object CalendarParser {
    fun parse(
        ics: String,
        source: CalendarSource,
        from: LocalDate,
        until: LocalDate,
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<CalendarEntry> {
        val calendar = Biweekly.parse(ics).first()
            ?: throw IllegalArgumentException("Not a calendar feed")
        val windowStart = from.atStartOfDay()
        val windowEnd = until.atStartOfDay()

        // A moved or cancelled lesson is a separate event that replaces one repeat of the series.
        val replaced = calendar.events
            .filter { it.recurrenceId != null }
            .mapNotNull { e -> e.uid?.value?.let { it to e.recurrenceId.value.time } }
            .toSet()

        return calendar.events.flatMap { event ->
            if (event.status?.isCancelled == true) return@flatMap emptyList()
            val first = event.dateStart?.value ?: return@flatMap emptyList()
            val allDay = !first.hasTime()
            val length = lengthMillis(event, first, allDay)
            val zoneOfEvent = calendar.timezoneInfo.getTimezone(event.dateStart)?.timeZone
                ?: TimeZone.getTimeZone(zone)

            val starts: List<Date> = if (event.recurrenceRule == null && event.recurrenceDates.isEmpty()) {
                listOf(first)
            } else {
                val limit = Date.from(windowEnd.atZone(zone).toInstant())
                event.getDateIterator(zoneOfEvent).asSequence()
                    .takeWhile { it < limit }
                    .filterNot { event.uid?.value to it.time in replaced }
                    .toList()
            }

            starts.map { s ->
                val begin = s.toInstant().atZone(zone).toLocalDateTime()
                CalendarEntry(
                    title = event.summary?.value?.trim().orEmpty().ifEmpty { t("Untitled", "Zonder titel", "Sans titre") },
                    start = begin,
                    end = Date(s.time + length).toInstant().atZone(zone).toLocalDateTime(),
                    location = event.location?.value?.trim()?.ifEmpty { null },
                    source = source,
                    allDay = allDay,
                )
            }.filter { it.inWindow(windowStart, windowEnd) }
        }.sortedBy { it.start }
    }

    private fun CalendarEntry.inWindow(from: LocalDateTime, until: LocalDateTime) =
        start < until && (end > from || start >= from)

    private fun lengthMillis(event: VEvent, first: Date, allDay: Boolean): Long =
        event.dateEnd?.value?.let { (it.time - first.time).coerceAtLeast(0) }
            ?: event.duration?.value?.toMillis()
            ?: if (allDay) 24 * 3600_000L else 0L
}
