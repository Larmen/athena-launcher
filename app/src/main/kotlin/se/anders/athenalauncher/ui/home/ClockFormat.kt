package se.anders.athenalauncher.ui.home

import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

data class ClockText(val time: String, val date: String)

/** FR-011: formats the home clock. Patterns come from the system (locale and 12/24 h preference). */
fun formatClock(now: ZonedDateTime, locale: Locale, timePattern: String, datePattern: String): ClockText =
    ClockText(
        time = DateTimeFormatter.ofPattern(timePattern, locale).format(now),
        date = DateTimeFormatter.ofPattern(datePattern, locale).format(now),
    )
