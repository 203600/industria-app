package be.industriaapp

import be.industriaapp.data.Libraries
import be.industriaapp.data.Rooms
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDateTime

@RunWith(RobolectricTestRunner::class)
class LibrariesTest {
    private val now = LocalDateTime.of(2027, 2, 9, 14, 0)
    private val libraries = Libraries.parse(javaClass.getResource("/libraries.json")!!.readText(), now.toLocalDate()).associateBy { it.id }

    @Test fun `reads counts and hours`() {
        assertEquals(setOf("agora", "cba", "ebib", "rbib"), libraries.keys)
        val arenberg = libraries.getValue("cba")
        assertEquals(312f / 700, arenberg.fill(now)!!, 0.001f)
        assertEquals("Open until 22:00", arenberg.status(now))
        assertEquals("Opens at 08:30", arenberg.status(now.withHour(7)))
        assertEquals("Closed", arenberg.status(now.withHour(23)))
        assertNull(arenberg.fill(now.withHour(23)))
        assertEquals("Open until midnight", libraries.getValue("agora").status(now))
        assertEquals("Closed", libraries.getValue("ebib").status(now))
        assertEquals("Hours unknown", libraries.getValue("rbib").status(now))
    }

    @Test fun `finds rooms at Groep T`() {
        assertEquals("https://www.kuleuven.be/kulag/nl/lokaal/861-02-031305/onderwijs", Rooms.page("GT 03.13.05"))
        assertEquals("https://www.kuleuven.be/kulag/nl/lokaal/861-02-00202/onderwijs", Rooms.page("GT 00.2.02"))
        assertNull(Rooms.page("200K 00.06"))
        assertNull(Rooms.page("Atrium"))
    }
}
