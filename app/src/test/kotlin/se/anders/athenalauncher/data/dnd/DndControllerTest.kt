package se.anders.athenalauncher.data.dnd

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import se.anders.athenalauncher.domain.DndMode
import se.anders.athenalauncher.domain.DndOutcome
import se.anders.athenalauncher.domain.DndStatus

/** The controller against a fake system. */
class DndControllerTest {
    /**
     * Like Android: Athena controls only its own mode, and the effective state is on while any mode is on.
     * [external] stands in for quick settings or a schedule. [lagMillis] makes the system apply a turn-off late.
     */
    private class FakeSystem(var hasAccess: Boolean = true) : DndSystem {
        var ours: DndMode? = null
        var external: DndMode? = null
        var lagMillis = 0L
        private val state = MutableStateFlow(DndStatus(hasAccess, null))
        override val status: Flow<DndStatus> = state
        override fun currentStatus() = DndStatus(hasAccess, ours ?: external)

        /** What Athena set, as a mode, for assertions. */
        val athenaMode: DndMode? get() = ours

        fun turnOnElsewhere(mode: DndMode?) { external = mode; state.value = currentStatus() }

        override fun setMode(mode: DndMode?): Boolean {
            if (!hasAccess) return false
            if (mode == null && lagMillis > 0) {
                Thread { Thread.sleep(lagMillis); ours = null; state.value = currentStatus() }.start()
            } else {
                ours = mode
                state.value = currentStatus()
            }
            return true
        }
    }

    private val system = FakeSystem()
    private val controller = DndController(system, settleMillis = 0)

    @Test fun tapTurnsOnTheSelectedModeUntilTurnedOff() = runBlocking {
        assertEquals(DndOutcome.Done, controller.toggle(DndMode.Alarms))
        assertEquals(DndMode.Alarms, system.currentStatus().mode)
    }

    @Test fun tapWhileOnTurnsOff() = runBlocking {
        controller.toggle(DndMode.Priority)
        assertEquals(DndOutcome.Done, controller.toggle(DndMode.Priority))
        assertEquals(null, system.currentStatus().mode)
    }

    @Test fun tapWhileAnotherModeKeepsDndOnReportsThatItIsStillOn() = runBlocking {
        system.turnOnElsewhere(DndMode.Priority) // switched on in quick settings, not by Athena
        assertEquals(DndOutcome.StillOnElsewhere, controller.toggle(DndMode.Priority))
        assertEquals(DndMode.Priority, system.currentStatus().mode)
    }

    @Test fun turningOffEndsAthenasModeEvenWhenAnotherModeStaysOn() = runBlocking {
        controller.start(DndMode.Silence)
        system.turnOnElsewhere(DndMode.Priority)
        assertEquals(DndOutcome.StillOnElsewhere, controller.turnOff())
        assertEquals(null, system.athenaMode)
    }

    @Test fun turnOffWaitsForTheSystemToApplyTheChangeBeforeJudging() = runBlocking {
        val patient = DndController(system, settleMillis = 2_000)
        patient.start(DndMode.Priority)
        system.lagMillis = 300
        assertEquals(DndOutcome.Done, patient.turnOff())
        assertEquals(null, system.currentStatus().mode)
    }

    @Test fun withoutAccessNothingHappens() = runBlocking {
        system.hasAccess = false
        assertEquals(DndOutcome.NoAccess, controller.toggle(DndMode.Priority))
        assertFalse(controller.start(DndMode.Priority))
        assertEquals(DndOutcome.NoAccess, controller.turnOff())
        assertEquals(null, system.currentStatus().mode)
    }

    @Test fun startTurnsOnTheChosenModeUntilTurnedOff() = runBlocking {
        assertTrue(controller.start(DndMode.Silence))
        assertEquals(DndMode.Silence, system.currentStatus().mode)
        assertEquals(DndOutcome.Done, controller.turnOff())
        assertEquals(null, system.currentStatus().mode)
    }
}
