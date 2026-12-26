package be.industriaapp

import be.industriaapp.data.MembershipParser
import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Test

/** Only the sentence in the first test is from a real account page. */
class MembershipParserTest {
    private fun year(html: String) = MembershipParser.year(Jsoup.parse("<nav><a>Word lid</a></nav><main><h1>Mijn account</h1>$html</main>"), 2026)

    @Test fun `reads the real account page`() {
        val form = "<form><label>Voornaam</label><input value=\"An\"><button>Opslaan</button></form><h2>Wachtwoord</h2><a>Wachtwoord wijzigen</a>"
        assertEquals(2026, year("<a>Profielfoto wijzigen</a><div>Je bent lid voor het academiejaar 2026-2027.</div>$form"))
        assertEquals(2025, year("<div>Je bent lid voor het academiejaar 2025-2026.</div>$form"))
        assertEquals(null, year("<div>Je bent geen lid voor het academiejaar 2026-2027.</div>$form"))
    }

    @Test fun `reads the year of the membership`() {
        assertEquals(2026, year("<p>Lidmaatschap: 2026-2027</p>"))
        assertEquals(2026, year("<dl><dt>Membership</dt><dd>2026 – 27</dd></dl>"))
        assertEquals(2025, year("<table><tr><td>Lid</td><td>2025/2026</td></tr></table>"))
        assertEquals(2026, year("<p>Lidmaatschap 2025-2026</p><p>Lidmaatschap 2026-2027</p>"))
    }

    @Test fun `an active membership without a year is for this year`() {
        assertEquals(2026, year("<p>Lidmaatschapsstatus</p><p>Actief</p>"))
        assertEquals(2026, year("<p>You are a member</p>"))
    }

    @Test fun `does not guess`() {
        assertEquals(null, year("<p>Fase 2</p><p>Academiejaar 2026-2027</p>"))
        assertEquals(null, year("<p>Je bent geen lid</p>"))
        assertEquals(null, year("<h2>Lidmaatschap 2026-2027</h2><p>Je bent nog geen lid.</p>"))
        assertEquals(null, year("<h2>Lidmaatschap 2026-2027</h2><p>€13,33</p><a>Koop je lidmaatschap</a>"))
        assertEquals(null, year("<p>Membership</p><p>Inactive</p>"))
        assertEquals(null, year("<p>Lid 2026-2031</p>"))
        assertEquals(null, year("<p>Lidmaatschap</p>"))
    }

    @Test fun `only sees an admin when the site links to its administration`() {
        fun admin(menu: String) = MembershipParser.isAdmin(org.jsoup.Jsoup.parse("<nav><a href='/'>Home</a>$menu</nav><main>admin</main>"))
        assertEquals(true, admin("<a href='/admin/'>Admin</a>"))
        assertEquals(false, admin("<a href='/activities/'>Admin</a>"))
    }
}
