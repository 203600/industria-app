package be.industriaapp

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import be.industriaapp.data.CalendarSource
import be.industriaapp.data.PrintCredit
import be.industriaapp.data.Store
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDateTime

@RunWith(RobolectricTestRunner::class)
class EraseTest {
    @Test fun `forgets everything`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = Store(context)
        store.setLink(CalendarSource.TIMETABLE, "https://example.org/timetable")
        store.setFeed(CalendarSource.TIMETABLE, "BEGIN:VCALENDAR")
        store.printCredit = PrintCredit("€1.00", LocalDateTime.of(2027, 2, 9, 8, 0))
        store.accountYear = 2026
        store.admin = true
        store.toledoKnown = setOf("1")
        store.signUps = setOf(1)
        store.erase()
        val again = Store(context)
        assertNull(again.link(CalendarSource.TIMETABLE))
        assertNull(again.feed(CalendarSource.TIMETABLE))
        assertNull(again.printCredit)
        assertNull(again.signUps)
        assertEquals(0, again.accountYear)
        assertEquals(false, again.admin)
        assertNull(again.toledoKnown)
        assertEquals(0, context.filesDir.listFiles().orEmpty().size)
    }
}
