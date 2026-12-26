package be.industriaapp

import be.industriaapp.data.MyShifts
import be.industriaapp.data.Shift
import be.industriaapp.data.ShiftParser
import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDateTime

/** The cards look like those on the page with all shifts. The other shifts are made up, because "My shifts" was empty. */
@RunWith(RobolectricTestRunner::class)
class ShiftParserTest {
    private fun page(shifts: String) = Jsoup.parse(
        """<main><div class="card"><h1>Mijn shiften</h1><div>Mijn punten <b>11</b></div>
           <p>Selecteer tot 3 activiteiten om shiften te bekijken.</p>
           <form><label><input type="checkbox" name="a" value="76">Croque bevraging 09 februari 2027, 11:00</label></form>
           $shifts<a class="btn" href="/shifts/">Alle shiften</a></div></main>""",
    )
    private val bar = Shift("Bar", LocalDateTime.of(2027, 2, 9, 18, 0), LocalDateTime.of(2027, 2, 9, 20, 0), "Atrium")

    @Test fun `reads the points and no shifts from an empty page`() {
        val doc = page("<p>Je bent nog niet ingeschreven voor aankomende shiften.</p>")
        assertEquals(MyShifts(11, emptyList()), ShiftParser.parse(doc))
        assertEquals(listOf(76), ShiftParser.activityIds(doc))
    }

    @Test fun `reads shifts in cards and in a table`() {
        val cards = page(
            """<div class="list"><div class="card"><h5>Bar</h5><p><span>09 februari 2027, 18:00</span><span> – </span><span>20:00</span></p>
               <p><span class="material-symbols-outlined">location_on</span>Atrium</p><button>Uitschrijven</button></div>
               <div class="card"><h5>Opruim</h5><p>10 februari 2027</p><p>22:00 – 01:00</p></div></div>""",
        )
        val cleaning = Shift("Opruim", LocalDateTime.of(2027, 2, 10, 22, 0), LocalDateTime.of(2027, 2, 11, 1, 0), null)
        assertEquals(listOf(bar, cleaning), ShiftParser.parse(cards).shifts)
        val table = page(
            """<table><tr><td>Bar</td><td>09 februari 2027, 18:00 – 20:00</td></tr>
               <tr><td>Kassa</td><td>10 februari 2027, 18:00 – 20:00</td></tr></table>""",
        )
        assertEquals(listOf("Bar", "Kassa"), ShiftParser.parse(table).shifts.map { it.title })
    }

    @Test fun `reads the cards of the site`() {
        fun card(time: String) = """<article class="shifts-mobile-card card mb-2"><div class="card-body"><div class="small text-muted mb-1">Croque bevraging</div>
            <h2 class="h6 mb-1">Opbouw</h2><p class="small">Alles klaarzetten</p><p class="small mb-1">$time</p><p>1/2 ingeschreven</p><button>Bekijk</button></div></article>"""
        val timeline = """<div class="shifts-timeline"><span>09/02</span><span>10:00</span><article class="shifts-timeline__block"><span>10:00–11:00</span></article></div>"""
        val read = ShiftParser.parse(page(timeline + card("09/02/2027 10:00 – 11:00") + card("09/02/2027 22:00 – 01:00") + card("09/02/2027 22:00 – 10/02/2027 02:00")))
        val day = LocalDateTime.of(2027, 2, 9, 0, 0)
        assertEquals(11, read.points)
        assertEquals(
            listOf(10L to 11L, 22L to 25L, 22L to 26L).map { (from, to) -> Shift("Opbouw, Croque bevraging", day.plusHours(from), day.plusHours(to), null) },
            read.shifts,
        )
    }

    @Test fun `leaves out a shift without a time`() {
        assertEquals(emptyList<Shift>(), ShiftParser.parse(page("<div><h5>Bar</h5><p>09 februari 2027</p></div>")).shifts)
    }

    @Test fun `keeps shifts on the phone`() {
        val mine = MyShifts(11, listOf(bar, bar.copy(end = null, location = null)))
        assertEquals(mine, MyShifts.read(mine.write()))
        assertNull(MyShifts.read("nonsense"))
    }
}
