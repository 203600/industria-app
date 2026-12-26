package be.industriaapp.data

import java.time.LocalDate
import java.time.LocalDateTime

enum class PlanKind { CLASS, SHIFT, DEADLINE, ACTIVITY, PERSONAL, EXAM }

/** Something that the student has to be at or finish, for the widget and the reminders. */
data class PlanItem(
    val kind: PlanKind,
    val title: String,
    val start: LocalDateTime,
    val end: LocalDateTime?,
    val location: String?,
    val allDay: Boolean = false,
) {
    /** When it no longer matters. */
    val over: LocalDateTime get() = if (allDay) start.toLocalDate().plusDays(1).atStartOfDay() else end?.takeIf { it > start } ?: start
}

data class Reminder(val at: LocalDateTime, val item: PlanItem)

object Plan {
    /** [events] are only the activities that the student saved or signed up for. */
    fun items(
        calendar: List<CalendarEntry>, shifts: List<Shift>, personal: List<PersonalItem>, events: List<IndustriaEvent>,
        now: LocalDateTime, days: Long = 14, exams: List<Exam> = emptyList(),
    ): List<PlanItem> {
        val until = now.plusDays(days)
        val own = (0..days).flatMap { day -> personal.mapNotNull { it.on(now.toLocalDate().plusDays(day)) } }
        return (
            calendar.map {
                PlanItem(if (it.source == CalendarSource.TIMETABLE) PlanKind.CLASS else PlanKind.DEADLINE, it.title, it.start, it.end, it.location, it.allDay)
            } + shifts.map { PlanItem(PlanKind.SHIFT, it.title, it.start, it.end, it.location) } +
                exams.map { PlanItem(PlanKind.EXAM, it.title, it.start, it.end, it.location, it.allDay) } +
                own.map { PlanItem(if (it.exam) PlanKind.EXAM else PlanKind.PERSONAL, it.title, it.start, it.end, it.location, it.allDay) } +
                events.map { PlanItem(PlanKind.ACTIVITY, it.title, it.start, it.effectiveEnd, it.location) }
            ).filter { it.over > now && it.start < until }.distinct().sortedBy { it.start }
    }

    /** Reminders after [after], soonest first. [minutes] holds the time before the start for each kind. */
    fun reminders(items: List<PlanItem>, minutes: Map<PlanKind, Int>, after: LocalDateTime): List<Reminder> =
        items.filter { !it.allDay }
            .mapNotNull { item -> minutes[item.kind]?.let { Reminder(item.start.minusMinutes(it.toLong()), item) } }
            .filter { it.at > after }.sortedBy { it.at }

    /** One row of the widget: a day's name or an item. */
    sealed interface Row {
        data class Day(val day: LocalDate) : Row
        data class Item(val item: PlanItem) : Row
    }

    fun rows(items: List<PlanItem>, today: LocalDate, count: Int): List<Row> = items.take(count)
        .groupBy { maxOf(it.start.toLocalDate(), today) }
        .flatMap { (day, list) -> listOf(Row.Day(day)) + list.map { Row.Item(it) } }
}
