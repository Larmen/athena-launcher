package se.anders.athenalauncher.ui.home

import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class ClockFormatTest {
    private val now = ZonedDateTime.of(2026, 11, 4, 17, 5, 0, 0, ZoneId.of("Europe/Stockholm"))

    @Test
    fun formats24HourClockAndDate() {
        val text = formatClock(now, Locale.ENGLISH, "HH:mm", "EEEE, MMMM d")
        assertEquals("17:05", text.time)
        assertEquals("Wednesday, November 4", text.date)
    }

    @Test
    fun formats12HourClock() {
        val text = formatClock(now, Locale.US, "h:mm a", "EEEE, MMMM d")
        assertEquals("5:05 PM", text.time)
    }

    @Test
    fun usesLocaleForDate() {
        val text = formatClock(now, Locale.forLanguageTag("sv-SE"), "HH:mm", "EEEE d MMMM")
        assertEquals("onsdag 4 november", text.date)
    }
}
