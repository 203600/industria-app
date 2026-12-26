package be.industriaapp

import be.industriaapp.data.Figure
import org.json.JSONObject
import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32])
class FigureTest {
    /** Made by avatars/seal.mjs for a made-up Test Person. */
    private val figures = """{"2fca3bf13640c09f859fbb80e2848e75": "JqLu4ulmDr2kpHC9EaOPPsxMLx3oqXJRwFGv+VmsfqAeEdXolpdd/YRWvBGpLOcxXqV43FI8+WryWSY4nQQ3aYAKfwlccI6jBjWUjOARMZX+4PpH/IwCd2r3wghDyaur42rFvaJBv0PHIUMuqQfiByUDtJ9oSQsuNBxhzfgMdJ1ExUHCDfUdwqrGbXSWw+N0wCutqcd4DyYD5ZB83tPhqMSP5p4rT26H9n7lCUrlne1hKFxQ/QAYMp3/gSBpY6cNVajmpdekk1NGC1GTJo092kIlhGgtyareRlWUJhUZ5QIjiPV9QZ+PmIBKxL3ysuEBGZxtGUxYBaFqeT6e8GF1ohqB2Gka08JizTBMd8LgCNSfEzdQV9b473xQnraeMZDc3Jwrt5pMqh3v/haxWnndpACwnpxnT4UN8gzsLD4d1D1z5CpaMWn/3uE3FoWifDo2JqVH+b1gFlrGpfvF/YtweBGhc7/zjuNBkeYcNgdBCR8T/407868h1pTbnj6rHVukLnRwvSU4pG80rjNppeScxoUmKvSK4xJY/ivkVWi1Gw5NcGhPCIxELG6buT6msxfvvWRjdzezogf4t5eb8sgOeGt5A1y986RF7B2CWTPWq7LpNKbNEsSAqilXEmkjZ3uaASowLX1PXkkvparDDqdaOX1m6AOkCG+1DHMVSRhMlLkOEqibKTRuSiXmgSGkR0Qvm2vCyPWYg+lVTPl15SvWwonOR5B/ZUrcj37MbtlLRTOMfsJ89LfyCWtbG4aXKiY7pDOdQhBfH6m6hTMfBg+MODVQfvMm7R2DDO+jf1GbJ7f58T0rO3lQRjeiEzlm6d8Ua+K2kQ=="}"""

    private fun page(first: String, last: String) =
        Jsoup.parse("""<main><input name="profile-first_name" value="$first"><input name="profile-last_name" value="$last"></main>""")

    @Test fun `opens only the figure of the person who is logged in`() {
        assertEquals("#4e3323", JSONObject(Figure.of(page("Test", "Person"), figures)!!).getString("hair"))
        assertEquals("#4e3323", JSONObject(Figure.of(page(" T\u00e9st", "per-son "), figures)!!).getString("hair"))
        assertNull(Figure.of(page("Other", "Person"), figures))
        assertNull(Figure.of(Jsoup.parse("<main></main>"), figures))
        assertNull(Figure.of(page("Test", "Person"), "{}"))
    }
}
