package be.industriaapp

import be.industriaapp.data.EventParser
import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime

class EventParserTest {
    private fun at(y: Int, m: Int, d: Int, h: Int, min: Int) = LocalDateTime.of(y, m, d, h, min)

    @Test fun `reads the date formats used on the website`() {
        assertEquals(
            at(2027, 1, 29, 20, 0) to at(2027, 2, 6, 12, 0),
            EventParser.parseDates("29 januari 2027, 20:00 – 06 februari 2027, 12:00"),
        )
        assertEquals(at(2027, 2, 9, 11, 0) to at(2027, 2, 9, 15, 0), EventParser.parseDates("09 februari 2027, 11:00 – 15:00"))
        assertEquals(at(2027, 2, 11, 9, 0) to null, EventParser.parseDates("11 februari 2027, 09:00"))
        assertEquals(at(2026, 11, 4, 21, 30) to at(2026, 11, 5, 2, 0), EventParser.parseDates("4 November 2026, 21:30 - 02:00"))
        assertEquals(at(2026, 12, 2, 0, 0) to at(2026, 12, 2, 23, 59), EventParser.parseDates("02 dec 2026"))
    }

    @Test fun `rejects text without a real date`() {
        assertNull(EventParser.parseDates("Tot binnenkort"))
        assertNull(EventParser.parseDates("31 februari 2027, 10:00"))
    }

    @Test fun `lists each activity once and ignores other links`() {
        val doc = Jsoup.parse(
            """<a href="/activities/53/">a</a><a href="/activities/53/"><img></a><a href="/activities/me/">me</a>
               <a href="/activities/?month=2027-01">next</a><a href="https://app.industria.be/activities/76/?x=1">b</a>""",
        )
        assertEquals(listOf(53, 76), EventParser.listIds(doc))
    }

    @Test fun `reads a detail page`() {
        val doc = Jsoup.parse(
            """<html><body><nav>Home Inloggen</nav><main>
               <div class="activity-hero"><img src="/files/activities/b.png"></div>
               <h1>Croque bevraging</h1>
               <div><span class="material-symbols-outlined">calendar_month</span><div><p class="activity-schedule">
                 <span>09 februari 2027, 11:00</span><span aria-hidden="true"> – </span><span>15:00</span></p></div></div>
               <div><p>Atrium - Groep T</p><span class="material-symbols-outlined">location_on</span></div>
               <div><p>Laat je stem horen!<br>Kom langs.</p></div>
               <a href="/shifts/?a=76" class="btn"><span class="material-symbols-outlined">schedule</span>Shiften bekijken</a>
               </main><a href="/activities/" class="btn">Terug</a></body></html>""",
            "https://app.industria.be/activities/76/",
        )
        val event = EventParser.detail(76, doc)!!
        assertEquals("Croque bevraging", event.title)
        assertEquals("Atrium - Groep T", event.location)
        assertEquals("https://app.industria.be/files/activities/b.png", event.imageUrl)
        assertEquals("Laat je stem horen!\nKom langs.", event.description)
        assertEquals(at(2027, 2, 9, 15, 0), event.end)
    }
}
