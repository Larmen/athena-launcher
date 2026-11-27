package se.anders.athenalauncher.domain

import android.app.NotificationManager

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

