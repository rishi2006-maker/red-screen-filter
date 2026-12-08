package app.red.filter

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime

class ScheduleMathTest {

    private fun m(h: Int, min: Int = 0) = h * 60 + min

    @Test
    fun sameDayWindow() {
        val start = m(9); val end = m(17)
        assertFalse(ScheduleMath.isActive(m(8, 59), start, end))
        assertTrue(ScheduleMath.isActive(m(9), start, end))
        assertTrue(ScheduleMath.isActive(m(16, 59), start, end))
        assertFalse(ScheduleMath.isActive(m(17), start, end))
    }

    @Test
    fun windowCrossingMidnight() {
        val start = m(21); val end = m(7)
        assertFalse(ScheduleMath.isActive(m(20, 59), start, end))
        assertTrue(ScheduleMath.isActive(m(21), start, end))
        assertTrue(ScheduleMath.isActive(m(23, 59), start, end))
        assertTrue(ScheduleMath.isActive(0, start, end))
        assertTrue(ScheduleMath.isActive(m(6, 59), start, end))
        assertFalse(ScheduleMath.isActive(m(7), start, end))
        assertFalse(ScheduleMath.isActive(m(12), start, end))
    }

    @Test
    fun midnightBoundaries() {
        // Ending exactly at midnight.
        assertTrue(ScheduleMath.isActive(m(23, 59), m(22), 0))
        assertFalse(ScheduleMath.isActive(0, m(22), 0))
        // Starting exactly at midnight.
        assertTrue(ScheduleMath.isActive(0, 0, m(6)))
        assertFalse(ScheduleMath.isActive(m(23, 59), 0, m(6)))
    }

    @Test
    fun equalTimesMeanNoWindow() {
        for (minute in listOf(0, m(7), m(12), m(23, 59))) {
            assertFalse(ScheduleMath.isActive(minute, m(7), m(7)))
        }
    }

    private val zone = ZoneId.of("Europe/London")
    private fun at(y: Int, mo: Int, d: Int, h: Int, min: Int = 0) =
        ZonedDateTime.of(LocalDateTime.of(y, mo, d, h, min), zone)

    @Test
    fun nextOccurrenceLaterToday() {
        assertEquals(at(2026, 6, 1, 21), ScheduleMath.nextOccurrence(m(21), at(2026, 6, 1, 18)))
    }

    @Test
    fun nextOccurrenceTomorrowWhenPassedOrNow() {
        assertEquals(at(2026, 6, 2, 7), ScheduleMath.nextOccurrence(m(7), at(2026, 6, 1, 18)))
        // Exactly now is not "next": an alarm that just fired re-arms for tomorrow.
        assertEquals(at(2026, 6, 2, 21), ScheduleMath.nextOccurrence(m(21), at(2026, 6, 1, 21)))
    }

    @Test
    fun nextOccurrenceAcrossMonthAndYear() {
        assertEquals(at(2027, 1, 1, 7), ScheduleMath.nextOccurrence(m(7), at(2026, 12, 31, 22)))
    }

    @Test
    fun daylightSavingGapIsHandled() {
        // UK clocks jump 01:00 -> 02:00 on 2026-03-29; 01:30 doesn't exist that day.
        val next = ScheduleMath.nextOccurrence(m(1, 30), at(2026, 3, 29, 0, 30))
        assertEquals(29, next.dayOfMonth)
        assertEquals(2, next.hour)
        assertEquals(30, next.minute)
        assertTrue(next.isAfter(at(2026, 3, 29, 0, 30)))
    }
}
