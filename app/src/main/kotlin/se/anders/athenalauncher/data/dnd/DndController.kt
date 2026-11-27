package se.anders.athenalauncher.data.dnd

import kotlinx.coroutines.delay
import se.anders.athenalauncher.domain.DndMode
import se.anders.athenalauncher.domain.DndOutcome

/** Turns Do Not Disturb on and off (FR-041). There are no timers: it stays on until turned off. */
class DndController(
    private val repository: DndSystem,
    /** How long to wait for the system to report Do Not Disturb as off after switching it off. */
    private val settleMillis: Long = 1_000,
) {
    val status = repository.status

    fun currentStatus() = repository.currentStatus()

    /** FR-041: off → [mode] until turned off; on → off. */
    suspend fun toggle(mode: DndMode): DndOutcome {
        val status = repository.currentStatus()
        if (!status.hasAccess) return DndOutcome.NoAccess
        return if (status.isOn) turnOff() else if (start(mode)) DndOutcome.Done else DndOutcome.NoAccess
    }

    /** Turns Do Not Disturb on in [mode]; false when access has not been granted. */
    fun start(mode: DndMode): Boolean = repository.setMode(mode)

    /**
     * Ends the Do Not Disturb Athena started. Android gives each app its own mode, so if something else
     * (quick settings, a schedule) also has Do Not Disturb on, it stays on: that is [DndOutcome.StillOnElsewhere].
     */
    suspend fun turnOff(): DndOutcome {
        if (!repository.setMode(null)) return DndOutcome.NoAccess
        // The system applies the change asynchronously; give it a moment before judging.
        var waited = 0L
        while (repository.currentStatus().isOn && waited < settleMillis) {
            delay(POLL_MILLIS)
            waited += POLL_MILLIS
        }
        return if (repository.currentStatus().isOn) DndOutcome.StillOnElsewhere else DndOutcome.Done
    }

    private companion object {
        const val POLL_MILLIS = 100L
    }
}
