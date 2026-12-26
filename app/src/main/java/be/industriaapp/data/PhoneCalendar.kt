package be.industriaapp.data

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract.Calendars
import android.provider.CalendarContract.Instances
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

/** A calendar on the phone, such as one from Google. */
data class PhoneCalendar(val id: Long, val name: String, val account: String)

/** Reads the calendars that the student chose on the phone itself. Nothing of it leaves the phone. Call off the main thread. */
object PhoneCalendars {
    const val PERMISSION = Manifest.permission.READ_CALENDAR

    fun allowed(context: Context) = context.checkSelfPermission(PERMISSION) == PackageManager.PERMISSION_GRANTED

    fun list(context: Context): List<PhoneCalendar> {
        if (!allowed(context)) return emptyList()
        val columns = arrayOf(Calendars._ID, Calendars.CALENDAR_DISPLAY_NAME, Calendars.ACCOUNT_NAME)
        return context.contentResolver.query(Calendars.CONTENT_URI, columns, null, null, Calendars.CALENDAR_DISPLAY_NAME)?.use { row ->
            buildList { while (row.moveToNext()) add(PhoneCalendar(row.getLong(0), row.getString(1).orEmpty(), row.getString(2).orEmpty())) }
        }.orEmpty()
    }

    fun events(context: Context, calendars: Set<Long>, from: LocalDate, to: LocalDate): List<CalendarEntry> {
        if (calendars.isEmpty() || !allowed(context)) return emptyList()
        val zone = ZoneId.systemDefault()
        val uri = Instances.CONTENT_URI.buildUpon().also {
            ContentUris.appendId(it, from.atStartOfDay(zone).toInstant().toEpochMilli())
            ContentUris.appendId(it, to.atStartOfDay(zone).toInstant().toEpochMilli())
        }.build()
        val columns = arrayOf(Instances.TITLE, Instances.BEGIN, Instances.END, Instances.EVENT_LOCATION, Instances.ALL_DAY)
        // The ids are numbers, so they can stand in the text of the question.
        return context.contentResolver.query(uri, columns, "${Instances.CALENDAR_ID} IN (${calendars.joinToString()})", null, Instances.BEGIN)?.use { row ->
            buildList {
                while (row.moveToNext()) {
                    val allDay = row.getInt(4) == 1
                    // Items that take all day are kept in UTC.
                    fun at(column: Int) = LocalDateTime.ofInstant(Instant.ofEpochMilli(row.getLong(column)), if (allDay) ZoneOffset.UTC else zone)
                    add(CalendarEntry(row.getString(0).orEmpty().ifBlank { "–" }, at(1), at(2), row.getString(3)?.ifBlank { null }, CalendarSource.PHONE, allDay))
                }
            }
        }.orEmpty()
    }
}
