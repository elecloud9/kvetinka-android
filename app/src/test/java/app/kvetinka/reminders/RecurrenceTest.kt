package app.kvetinka.reminders

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class RecurrenceTest {
    private val tz = TimeZone.getTimeZone("Europe/Bratislava")
    private fun at(y: Int, m: Int, d: Int, h: Int = 9, mi: Int = 0) =
        Calendar.getInstance(tz).apply { clear(); set(y, m - 1, d, h, mi) }.timeInMillis

    @Test fun `one-off in the past has no next`() {
        assertNull(Recurrence.next(at(2026, 1, 1), Repeat.NONE, at(2026, 2, 1), tz))
        assertEquals(at(2027, 1, 1), Recurrence.next(at(2027, 1, 1), Repeat.NONE, at(2026, 2, 1), tz))
    }

    @Test fun `weekly keeps the weekday and time across daylight saving`() {
        // Saturday 21 March 2026 09:00; clocks change on 29 March.
        val next = Recurrence.next(at(2026, 3, 21), Repeat.WEEKLY, at(2026, 3, 22), tz)
        assertEquals(at(2026, 3, 28), next)
        assertEquals(at(2026, 4, 4), Recurrence.next(at(2026, 3, 21), Repeat.WEEKLY, at(2026, 3, 29), tz))
    }

    @Test fun `monthly on the 31st uses the last day of short months`() {
        val first = at(2027, 1, 31)
        assertEquals(at(2027, 2, 28), Recurrence.occurrence(first, Repeat.MONTHLY, 1, tz))
        assertEquals(at(2027, 3, 31), Recurrence.occurrence(first, Repeat.MONTHLY, 2, tz))
    }

    @Test fun `daily from long ago finds the next one quickly`() {
        assertEquals(at(2026, 12, 15), Recurrence.next(at(2020, 1, 1), Repeat.DAILY, at(2026, 12, 14, 10), tz))
    }

    @Test fun `occurrences in a month view`() {
        val list = Recurrence.between(at(2027, 1, 2), Repeat.WEEKLY, at(2027, 1, 1, 0), at(2027, 2, 1, 0), tz)
        assertEquals(listOf(2, 9, 16, 23, 30).map { at(2027, 1, it) }, list)
    }

    @Test fun `descriptions`() {
        assertEquals("Every Saturday", Recurrence.describe(at(2027, 1, 23), Repeat.WEEKLY, tz))
        assertEquals("Monthly on the 23rd", Recurrence.describe(at(2027, 1, 23), Repeat.MONTHLY, tz))
        assertEquals("Monthly on the 11th", Recurrence.describe(at(2027, 1, 11), Repeat.MONTHLY, tz))
    }
}
