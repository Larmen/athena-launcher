package se.anders.athenalauncher.domain

import android.app.NotificationManager
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DndTest {
    private val stockholm = ZoneId.of("Europe/Stockholm")
    private fun millis(y: Int, mo: Int, d: Int, h: Int, mi: Int, zone: ZoneId = stockholm) =
        ZonedDateTime.of(y, mo, d, h, mi, 0, 0, zone).toInstant().toEpochMilli()

    // --- mode mapping (FR-041, FR-043)

    @Test fun filtersMapToModes() {
        assertEquals(DndMode.Priority, DndMode.fromFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY))
        assertEquals(DndMode.Alarms, DndMode.fromFilter(NotificationManager.INTERRUPTION_FILTER_ALARMS))
        assertEquals(DndMode.Silence, DndMode.fromFilter(NotificationManager.INTERRUPTION_FILTER_NONE))
    }

    @Test fun allAndUnknownFiltersMeanOff() {
        assertNull(DndMode.fromFilter(NotificationManager.INTERRUPTION_FILTER_ALL))
        assertNull(DndMode.fromFilter(NotificationManager.INTERRUPTION_FILTER_UNKNOWN))
        assertNull(DndMode.fromFilter(99))
    }

    @Test fun modesRoundTripThroughTheirFilter() {
        DndMode.entries.forEach { assertEquals(it, DndMode.fromFilter(it.filter)) }
    }

    @Test fun statusIsOnOnlyWithAMode() {
        assertTrue(DndStatus(hasAccess = true, mode = DndMode.Priority).isOn)
        assertFalse(DndStatus(hasAccess = true, mode = null).isOn)
        assertFalse(DndStatus(hasAccess = false, mode = null).isOn)
    }

    // --- timer end times (FR-042)

    @Test fun halfAnHourAndOneHourAreRelativeToNow() {
        val now = millis(2026, 11, 4, 10, 0)
        assertEquals(now + 30 * 60_000L, DndTimerOption.Minutes30.endMillis(now, stockholm))
        assertEquals(now + 60 * 60_000L, DndTimerOption.Hour1.endMillis(now, stockholm))
    }

    @Test fun untilOffHasNoEnd() = assertNull(DndTimerOption.UntilOff.endMillis(0L, stockholm))

    @Test fun tomorrowMorningFromTheEveningIsTheNextDayAtSeven() {
        val now = millis(2026, 11, 4, 22, 30)
        assertEquals(millis(2026, 11, 5, 7, 0), DndTimerOption.TomorrowMorning.endMillis(now, stockholm))
    }

    @Test fun tomorrowMorningFromTheSmallHoursIsSevenTheSameDay() {
        val now = millis(2026, 11, 5, 3, 0)
        assertEquals(millis(2026, 11, 5, 7, 0), DndTimerOption.TomorrowMorning.endMillis(now, stockholm))
    }

    @Test fun tomorrowMorningAtExactlySevenMovesToTheNextDay() {
        val now = millis(2026, 11, 5, 7, 0)
        assertEquals(millis(2026, 11, 6, 7, 0), DndTimerOption.TomorrowMorning.endMillis(now, stockholm))
    }

    @Test fun tomorrowMorningStaysAtSevenLocalTimeAcrossADaylightSavingChange() {
        // Clocks go back in Sweden on 2026-10-25; the night is 25 hours long but "07:00" is still 07:00.
        val now = millis(2026, 10, 24, 23, 0)
        assertEquals(millis(2026, 10, 25, 7, 0), DndTimerOption.TomorrowMorning.endMillis(now, stockholm))
    }

    @Test fun tomorrowMorningFollowsTheTimeZone() {
        val tokyo = ZoneId.of("Asia/Tokyo")
        val now = millis(2026, 11, 4, 22, 0, tokyo)
        assertEquals(millis(2026, 11, 5, 7, 0, tokyo), DndTimerOption.TomorrowMorning.endMillis(now, tokyo))
    }

    // --- stored timer handling

    @Test fun noStoredTimerMeansNothingToDo() {
        assertEquals(TimerAction.None, reconcileTimer(endMillis = 0, nowMillis = 1000, isOn = true))
        assertEquals(TimerAction.None, reconcileTimer(endMillis = 0, nowMillis = 1000, isOn = false))
    }

    @Test fun runningTimerIsRearmedBecauseAlarmsDoNotSurviveAReboot() {
        assertEquals(TimerAction.Rearm(5000), reconcileTimer(endMillis = 5000, nowMillis = 1000, isOn = true))
    }

    @Test fun expiredTimerTurnsDndOff() {
        assertEquals(TimerAction.Expire, reconcileTimer(endMillis = 5000, nowMillis = 5000, isOn = true))
        assertEquals(TimerAction.Expire, reconcileTimer(endMillis = 5000, nowMillis = 9000, isOn = true))
    }

    @Test fun timerIsForgottenWhenSomeoneElseTurnedDndOff() {
        assertEquals(TimerAction.ClearStale, reconcileTimer(endMillis = 5000, nowMillis = 1000, isOn = false))
        assertEquals(TimerAction.ClearStale, reconcileTimer(endMillis = 5000, nowMillis = 9000, isOn = false))
    }
}
