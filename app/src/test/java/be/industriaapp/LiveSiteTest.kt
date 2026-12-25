package be.industriaapp

import be.industriaapp.data.Web
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.time.YearMonth

/** Checks the parser against the real website. Run with LIVE_SITE=1; skipped otherwise. */
class LiveSiteTest {
    @Test fun `notices when a visitor is not logged in`() = runBlocking {
        assumeTrue(System.getenv("LIVE_SITE") == "1")
        assertNull(Web().signUps("sessionid=not-a-real-session"))
    }

    @Test fun `reads the current activities`() = runBlocking {
        assumeTrue(System.getenv("LIVE_SITE") == "1")
        val events = Web().events(YearMonth.now())
        events.forEach { println(it) }
        assertTrue(events.isNotEmpty())
        assertTrue(events.all { it.title.isNotBlank() && "material" !in it.description && "location_on" !in it.description })
    }
}
