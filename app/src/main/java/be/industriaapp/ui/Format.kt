package be.industriaapp.ui

import be.industriaapp.Lang
import be.industriaapp.data.IndustriaEvent
import be.industriaapp.t
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

private fun pattern(text: String) = DateTimeFormatter.ofPattern(text, Lang.locale)
private val clock = DateTimeFormatter.ofPattern("HH:mm")

fun LocalDate.long(): String = format(pattern("EEEE d MMMM"))
fun LocalDate.short(): String = format(pattern("EEE d MMM"))
fun LocalDateTime.clock(): String = format(clock)

fun LocalDate.relative(today: LocalDate): String = when (this) {
    today -> t("Today", "Vandaag", "Aujourd'hui")
    today.plusDays(1) -> t("Tomorrow", "Morgen", "Demain")
    else -> long().replaceFirstChar { it.uppercase() }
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
    if (start <= now) return t("Happening now", "Nu bezig", "En ce moment")
    val days = ChronoUnit.DAYS.between(now.toLocalDate(), start.toLocalDate())
    val minutes = Duration.between(now, start).toMinutes()
    return when {
        days == 0L && minutes < 60 -> t("In ${minutes.coerceAtLeast(1)} min", "Over ${minutes.coerceAtLeast(1)} min", "Dans ${minutes.coerceAtLeast(1)} min")
        days == 0L -> t("Today at ${start.clock()}", "Vandaag om ${start.clock()}", "Aujourd'hui à ${start.clock()}")
        days == 1L -> t("Tomorrow", "Morgen", "Demain")
        else -> t("In $days days", "Over $days dagen", "Dans $days jours")
    }
}
