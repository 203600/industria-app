package be.industriaapp.ui

import be.industriaapp.data.IndustriaEvent
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

private val dayMonth = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)
private val longDay = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ENGLISH)
private val clock = DateTimeFormatter.ofPattern("HH:mm")

fun LocalDate.long(): String = format(longDay)
fun LocalDate.short(): String = format(dayMonth)
fun LocalDateTime.clock(): String = format(clock)

fun LocalDate.relative(today: LocalDate): String = when (this) {
    today -> "Today"
    today.plusDays(1) -> "Tomorrow"
    else -> long()
}

fun IndustriaEvent.dateText(): String {
    val end = end
    val from = if (start.toLocalTime() == LocalTime.MIDNIGHT) start.toLocalDate().short()
    else "${start.toLocalDate().short()}, ${start.clock()}"
    return when {
        end == null -> from
        end.toLocalDate() == start.toLocalDate() || Duration.between(start, end) < Duration.ofHours(12) ->
            if (end.toLocalTime() == LocalTime.of(23, 59)) from else "$from – ${end.clock()}"
        else -> "${start.toLocalDate().short()} – ${end.toLocalDate().short()}"
    }
}

fun IndustriaEvent.countdown(now: LocalDateTime): String {
    if (start <= now) return "Happening now"
    val days = ChronoUnit.DAYS.between(now.toLocalDate(), start.toLocalDate())
    val minutes = Duration.between(now, start).toMinutes()
    return when {
        days == 0L && minutes < 60 -> "In ${minutes.coerceAtLeast(1)} min"
        days == 0L -> "Today at ${start.clock()}"
        days == 1L -> "Tomorrow"
        else -> "In $days days"
    }
}
