package be.industriaapp

import be.industriaapp.data.PersonalItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.LocalDateTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PersonalItemTest {
    private val day = LocalDate.of(2027, 2, 9)
    private val late = PersonalItem(1, "Example", day.atTime(22, 0), day.plusDays(1).atTime(1, 0))

    @Test fun `falls on its own day and past midnight`() {
        assertEquals(late, late.on(day))
        assertEquals(late, late.on(day.plusDays(1)))
        assertNull(late.on(day.plusDays(2)))
        assertNull(late.on(day.minusDays(1)))
        assertNull(late.on(day.plusWeeks(1)))
    }

    @Test fun `repeats every week from its first day`() {
        val weekly = late.copy(weekly = true)
        assertEquals(LocalDateTime.of(2027, 3, 2, 22, 0), weekly.on(LocalDate.of(2027, 3, 2))?.start)
        assertEquals(LocalDateTime.of(2027, 3, 2, 22, 0), weekly.on(LocalDate.of(2027, 3, 3))?.start)
        assertNull(weekly.on(LocalDate.of(2027, 3, 4)))
        assertNull(weekly.on(day.minusWeeks(1)))
    }

    @Test fun `survives being stored`() {
        val items = listOf(late.copy(location = "Example hall", weekly = true), late.copy(id = 2, allDay = true))
        assertEquals(items, PersonalItem.read(PersonalItem.write(items)))
    }
}
