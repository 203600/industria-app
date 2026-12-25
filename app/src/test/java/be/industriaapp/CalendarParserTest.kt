package be.industriaapp

import be.industriaapp.data.CalendarParser
import be.industriaapp.data.CalendarSource
import be.industriaapp.data.IndustriaEvent
import be.industriaapp.data.Web
import be.industriaapp.data.clashes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class CalendarParserTest {
    private val brussels = ZoneId.of("Europe/Brussels")

    private fun parse(vararg events: String) = CalendarParser.parse(
        (listOf("BEGIN:VCALENDAR", "VERSION:2.0", "PRODID:test") + outlookZone +
            events.flatMap { listOf("BEGIN:VEVENT") + it.trimIndent().lines() + "END:VEVENT" } + "END:VCALENDAR")
            .joinToString("\r\n"),
        CalendarSource.TIMETABLE, LocalDate.of(2027, 2, 1), LocalDate.of(2027, 5, 1), brussels,
    )

    // Outlook names zones the Windows way and describes them in the file.
    private val outlookZone = """
        BEGIN:VTIMEZONE
        TZID:Romance Standard Time
        BEGIN:STANDARD
        DTSTART:16010101T030000
        TZOFFSETFROM:+0200
        TZOFFSETTO:+0100
        RRULE:FREQ=YEARLY;INTERVAL=1;BYDAY=-1SU;BYMONTH=10
        END:STANDARD
        BEGIN:DAYLIGHT
        DTSTART:16010101T020000
        TZOFFSETFROM:+0100
        TZOFFSETTO:+0200
        RRULE:FREQ=YEARLY;INTERVAL=1;BYDAY=-1SU;BYMONTH=3
        END:DAYLIGHT
        END:VTIMEZONE
    """.trimIndent().lines()

    @Test fun `weekly class keeps its clock time across summer time, minus moved and skipped weeks`() {
        val entries = parse(
            """
            UID:a
            SUMMARY:Dynamics
            LOCATION:GT 03.14.01
            DTSTART;TZID=Romance Standard Time:20270315T083000
            DTEND;TZID=Romance Standard Time:20270315T103000
            RRULE:FREQ=WEEKLY;COUNT=5
            EXDATE;TZID=Romance Standard Time:20270322T083000
            """,
            """
            UID:a
            SUMMARY:Dynamics moved
            RECURRENCE-ID;TZID=Romance Standard Time:20270405T083000
            DTSTART;TZID=Romance Standard Time:20270406T140000
            DTEND;TZID=Romance Standard Time:20270406T160000
            """,
        )
        assertEquals(
            listOf("2027-03-15T08:30", "2027-03-29T08:30", "2027-04-06T14:00", "2027-04-12T08:30"),
            entries.map { it.start.toString() },
        )
        assertEquals("GT 03.14.01", entries.first().location)
    }

    @Test fun `UTC times are shown in Leuven time and cancelled classes are left out`() {
        val entries = parse(
            "UID:b\nSUMMARY:Chemistry\nDTSTART:20270216T120000Z\nDURATION:PT2H",
            "UID:c\nSUMMARY:Gone\nSTATUS:CANCELLED\nDTSTART:20270217T120000Z\nDTEND:20270217T130000Z",
        )
        assertEquals(LocalDateTime.of(2027, 2, 16, 13, 0), entries.single().start)
        assertEquals(LocalDateTime.of(2027, 2, 16, 15, 0), entries.single().end)
    }

    @Test fun `clash needs a real overlap`() {
        val classes = parse(
            "UID:1\nSUMMARY:Before\nDTSTART:20270216T080000Z\nDTEND:20270216T100000Z",
            "UID:2\nSUMMARY:During\nDTSTART:20270216T110000Z\nDTEND:20270216T130000Z",
            "UID:3\nSUMMARY:Holiday\nDTSTART;VALUE=DATE:20270216\nDTEND;VALUE=DATE:20270217",
        )
        val event = IndustriaEvent(1, "Jobfair", LocalDateTime.of(2027, 2, 16, 11, 0), LocalDateTime.of(2027, 2, 16, 18, 0), null)
        assertEquals(listOf("During"), clashes(event, classes).map { it.title })
    }

    @Test fun `only secure calendar links are accepted`() {
        assertEquals("https://outlook.office365.com/x/calendar.ics", Web.normaliseLink(" webcal://outlook.office365.com/x/calendar.ics "))
        assertNull(Web.normaliseLink("http://example.com/a.ics"))
        assertNull(Web.normaliseLink("my timetable"))
    }
}
