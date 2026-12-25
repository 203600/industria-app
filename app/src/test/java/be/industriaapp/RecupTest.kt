package be.industriaapp

import be.industriaapp.data.RecupContact
import be.industriaapp.data.RecupList
import be.industriaapp.data.RecupRole
import be.industriaapp.data.RecupShift
import kotlinx.coroutines.runBlocking
import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class RecupTest {
    private val days = RecupList.parse(Jsoup.parse(javaClass.getResource("/recup.html")!!.readText())).associateBy { it.date }

    @Test fun `counts empty places and leaves out taken ones`() {
        val sunday = days.getValue(LocalDate.of(2027, 2, 14))
        assertEquals(
            listOf(
                RecupShift(RecupRole.BAR, LocalTime.of(21, 0), null, 1),
                RecupShift(RecupRole.STEWARD, LocalTime.of(23, 0), LocalTime.of(2, 0), 2),
                RecupShift(RecupRole.PHOTOGRAPHER, LocalTime.of(23, 0), LocalTime.of(1, 0), 1),
            ),
            sunday.free,
        )
        assertEquals(null, sunday.party)
    }

    @Test fun `reads parties and closed evenings`() {
        assertEquals("TESTPARTY", days.getValue(LocalDate.of(2027, 2, 21)).party)
        assertTrue(days.getValue(LocalDate.of(2027, 2, 21)).free.isEmpty())
        assertEquals(null, days.getValue(LocalDate.of(2027, 2, 22)).party)
        assertEquals("BIG QUIZ", days.getValue(LocalDate.of(2027, 2, 15)).party)
    }

    @Test fun `follows the weekday when the date has a typing error`() = assertTrue(LocalDate.of(2027, 3, 15) in days)

    @Test fun `never shows names`() = assertTrue(days.values.none { "Example" in it.toString() })

    @Test fun `finds the coordinator`() = assertEquals(
        RecupContact("Robin", "https://m.me/robin.example"),
        RecupList.contact(Jsoup.parse("<p>stuur een berichtje naar Robin Example via <a href='https://www.facebook.com/robin.example'>Facebook Messenger</a></p>")),
    )

    @Test fun `reads the real list`() = runBlocking {
        assumeTrue(System.getenv("LIVE_SITE") == "1")
        val recup = RecupList.load(LocalDate.of(2026, 12, 25))
        recup.days.forEach { println("RECUP ${it.date.dayOfWeek} $it") }
        println("RECUP ${recup.contact.url.substringBefore("me/")} ${recup.days.size}")
        assertTrue(recup.days.isNotEmpty())
    }
}
