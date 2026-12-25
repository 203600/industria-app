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

/** The page's text is real, but the shifts are made up: no real page with a shift was available. */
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

    @Test fun `leaves out a shift without a time`() {
        assertEquals(emptyList<Shift>(), ShiftParser.parse(page("<div><h5>Bar</h5><p>09 februari 2027</p></div>")).shifts)
    }

    @Test fun `keeps shifts on the phone`() {
        val mine = MyShifts(11, listOf(bar, bar.copy(end = null, location = null)))
        assertEquals(mine, MyShifts.read(mine.write()))
        assertNull(MyShifts.read("nonsense"))
    }
}
