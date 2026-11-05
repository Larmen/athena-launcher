package se.anders.athenalauncher.domain

import android.app.NotificationManager
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

/** The Do Not Disturb levels the user can pick (FR-041). Maps 1:1 to the system interruption filters. */
enum class DndMode(val filter: Int) {
    Priority(NotificationManager.INTERRUPTION_FILTER_PRIORITY),
    Alarms(NotificationManager.INTERRUPTION_FILTER_ALARMS),
    Silence(NotificationManager.INTERRUPTION_FILTER_NONE),
    ;

    companion object {
        /** The mode for a system filter, or null when Do Not Disturb is off (ALL) or the filter is unknown. */
        fun fromFilter(filter: Int): DndMode? = entries.firstOrNull { it.filter == filter }
    }
}

/** What the home control needs to know (FR-040, FR-044). [mode] is null when Do Not Disturb is off. */
data class DndStatus(val hasAccess: Boolean, val mode: DndMode?) {
    val isOn: Boolean get() = mode != null
}

/** What happened when the user asked Athena to turn Do Not Disturb off. */
enum class DndOutcome {
    /** Do Not Disturb is now off. */
    Done,

    /** Athena has no Do Not Disturb access. */
    NoAccess,

    /**
     * Athena switched off what it started, but Do Not Disturb is still on: another mode (quick settings, a schedule)
     * keeps it on, and Android only lets an app end its own.
     */
    StillOnElsewhere,
}

/** FR-042 timer choices. */
enum class DndTimerOption {
    Minutes30,
    Hour1,
    TomorrowMorning,
    UntilOff,
    ;

    /** When Do Not Disturb should end, in epoch millis, or null for "until I turn it off". */
    fun endMillis(nowMillis: Long, zone: ZoneId): Long? = when (this) {
        Minutes30 -> nowMillis + 30 * 60_000L
        Hour1 -> nowMillis + 60 * 60_000L
        TomorrowMorning -> {
            val now = Instant.ofEpochMilli(nowMillis).atZone(zone)
            var morning = now.toLocalDate().atTime(LocalTime.of(MORNING_HOUR, 0)).atZone(zone)
            if (!morning.isAfter(now)) morning = morning.plusDays(1)
            morning.toInstant().toEpochMilli()
        }
        UntilOff -> null
    }

    private companion object {
        const val MORNING_HOUR = 7
    }
}

/** What to do about a stored timer when the app starts, resumes or the alarm fires. */
sealed interface TimerAction {
    data object None : TimerAction
    /** The timer ran out while Do Not Disturb is still on: turn it off. */
    data object Expire : TimerAction
    /** The timer is still running: make sure the alarm exists (it is lost on reboot). */
    data class Rearm(val endMillis: Long) : TimerAction
    /** Do Not Disturb was switched off by someone else: forget the timer. */
    data object ClearStale : TimerAction
}

/** [endMillis] is 0 when no timer is stored. */
fun reconcileTimer(endMillis: Long, nowMillis: Long, isOn: Boolean): TimerAction = when {
    endMillis <= 0 -> TimerAction.None
    !isOn -> TimerAction.ClearStale
    nowMillis >= endMillis -> TimerAction.Expire
    else -> TimerAction.Rearm(endMillis)
}
