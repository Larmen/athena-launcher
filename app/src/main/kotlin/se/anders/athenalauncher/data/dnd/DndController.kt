package se.anders.athenalauncher.data.dnd

import java.time.ZoneId
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import se.anders.athenalauncher.data.settings.SettingsRepository
import se.anders.athenalauncher.domain.DndMode
import se.anders.athenalauncher.domain.DndOutcome
import se.anders.athenalauncher.domain.DndTimerOption
import se.anders.athenalauncher.domain.TimerAction
import se.anders.athenalauncher.domain.reconcileTimer

/** Ties the system state, the stored timer and the alarm together (FR-041, FR-042). */
class DndController(
    private val repository: DndSystem,
    private val settings: SettingsRepository,
    private val timer: DndAlarm,
    private val clock: () -> Long = System::currentTimeMillis,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
    /** How long to wait for the system to report Do Not Disturb as off after switching it off. */
    private val settleMillis: Long = 1_000,
) {
    val status = repository.status

    /** Whether timers will end on time (needs the optional exact-alarm access). */
    val timersAreExact: Boolean get() = timer.isExact
    fun currentStatus() = repository.currentStatus()

    /** FR-041: off → [mode] until turned off; on → off. */
    suspend fun toggle(mode: DndMode): DndOutcome {
        val status = repository.currentStatus()
        if (!status.hasAccess) return DndOutcome.NoAccess
        return if (status.isOn) turnOff() else if (start(mode, DndTimerOption.UntilOff)) DndOutcome.Done else DndOutcome.NoAccess
    }

    suspend fun start(mode: DndMode, option: DndTimerOption): Boolean {
        if (!repository.setMode(mode)) return false
        val end = option.endMillis(clock(), zone())
        settings.setDndTimerEnd(end ?: 0L)
        if (end != null) timer.schedule(end) else timer.cancel()
        return true
    }

    /**
     * Ends the Do Not Disturb Athena started and its timer. Android gives each app its own mode, so if something
     * else (quick settings, a schedule) also has Do Not Disturb on, it stays on: that is [DndOutcome.StillOnElsewhere].
     */
    suspend fun turnOff(): DndOutcome {
        if (!repository.setMode(null)) return DndOutcome.NoAccess
        settings.setDndTimerEnd(0L)
        timer.cancel()
        // The system applies the change asynchronously; give it a moment before judging.
        var waited = 0L
        while (repository.currentStatus().isOn && waited < settleMillis) {
            delay(POLL_MILLIS)
            waited += POLL_MILLIS
        }
        return if (repository.currentStatus().isOn) DndOutcome.StillOnElsewhere else DndOutcome.Done
    }

    /** Applies the stored timer. Safe to call at any time and repeatedly. */
    suspend fun reconcile() {
        val end = settings.settings.first().dndTimerEnd
        when (val action = reconcileTimer(end, clock(), repository.currentStatus().isOn)) {
            TimerAction.None -> Unit
            TimerAction.Expire -> if (turnOff() == DndOutcome.NoAccess) forgetTimer()
            is TimerAction.Rearm -> timer.schedule(action.endMillis)
            TimerAction.ClearStale -> forgetTimer()
        }
    }

    private companion object {
        const val POLL_MILLIS = 100L
    }

    private suspend fun forgetTimer() {
        settings.setDndTimerEnd(0L)
        timer.cancel()
    }
}
