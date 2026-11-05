package se.anders.athenalauncher.data.dnd

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import java.io.File
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import se.anders.athenalauncher.data.settings.SettingsRepository
import se.anders.athenalauncher.domain.DndMode
import se.anders.athenalauncher.domain.DndOutcome
import se.anders.athenalauncher.domain.DndStatus
import se.anders.athenalauncher.domain.DndTimerOption

/** The controller against a fake system and alarm, with a temporary settings store and a fixed clock. */
class DndControllerTest {
    @get:Rule val temp = TemporaryFolder()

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

    private class FakeAlarm : DndAlarm {
        override var isExact = true
        var scheduledFor: Long? = null
        var cancelled = 0
        override fun schedule(endMillis: Long) { scheduledFor = endMillis }
        override fun cancel() { cancelled++; scheduledFor = null }
    }

    private lateinit var scope: CoroutineScope
    private lateinit var settings: SettingsRepository
    private val system = FakeSystem()
    private val alarm = FakeAlarm()
    private var now = 1_000_000L
    private lateinit var controller: DndController

    @Before fun setUp() {
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        settings = SettingsRepository(PreferenceDataStoreFactory.create(scope = scope) { File(temp.root, "s.preferences_pb") })
        controller = DndController(system, settings, alarm, clock = { now }, zone = { ZoneId.of("UTC") }, settleMillis = 0)
    }

    @After fun tearDown() = scope.cancel()

    private fun storedEnd() = runBlocking { settings.settings.first().dndTimerEnd }

    @Test fun tapTurnsOnTheSelectedModeUntilTurnedOff() = runBlocking {
        assertEquals(DndOutcome.Done, controller.toggle(DndMode.Alarms))
        assertEquals(DndMode.Alarms, system.currentStatus().mode)
        assertEquals(0L, storedEnd())
        assertEquals(null, alarm.scheduledFor)
    }

    @Test fun timersAreExactOnlyWhenTheAlarmSaysSo() {
        assertTrue(controller.timersAreExact)
        alarm.isExact = false
        assertFalse(controller.timersAreExact)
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
        controller.start(DndMode.Silence, DndTimerOption.Hour1)
        system.turnOnElsewhere(DndMode.Priority)
        assertEquals(DndOutcome.StillOnElsewhere, controller.turnOff())
        assertEquals(null, system.athenaMode)
        assertEquals(0L, storedEnd())
        assertEquals(null, alarm.scheduledFor)
    }

    @Test fun turnOffWaitsForTheSystemToApplyTheChangeBeforeJudging() = runBlocking {
        val patient = DndController(system, settings, alarm, clock = { now }, settleMillis = 2_000)
        patient.start(DndMode.Priority, DndTimerOption.UntilOff)
        system.lagMillis = 300
        assertEquals(DndOutcome.Done, patient.turnOff())
        assertEquals(null, system.currentStatus().mode)
    }

    @Test fun withoutAccessNothingHappens() = runBlocking {
        system.hasAccess = false
        assertEquals(DndOutcome.NoAccess, controller.toggle(DndMode.Priority))
        assertFalse(controller.start(DndMode.Priority, DndTimerOption.Hour1))
        assertEquals(DndOutcome.NoAccess, controller.turnOff())
        assertEquals(null, system.currentStatus().mode)
        assertEquals(0L, storedEnd())
        assertEquals(null, alarm.scheduledFor)
    }

    @Test fun timedStartStoresTheEndAndSchedulesTheAlarm() = runBlocking {
        assertTrue(controller.start(DndMode.Silence, DndTimerOption.Minutes30))
        assertEquals(DndMode.Silence, system.currentStatus().mode)
        assertEquals(now + 30 * 60_000L, storedEnd())
        assertEquals(now + 30 * 60_000L, alarm.scheduledFor)
    }

    @Test fun startingWithoutATimerCancelsAnEarlierOne() = runBlocking {
        controller.start(DndMode.Priority, DndTimerOption.Hour1)
        controller.start(DndMode.Priority, DndTimerOption.UntilOff)
        assertEquals(0L, storedEnd())
        assertEquals(null, alarm.scheduledFor)
    }

    @Test fun turningOffClearsTheTimer() = runBlocking {
        controller.start(DndMode.Priority, DndTimerOption.Hour1)
        assertEquals(DndOutcome.Done, controller.turnOff())
        assertEquals(null, system.currentStatus().mode)
        assertEquals(0L, storedEnd())
        assertEquals(null, alarm.scheduledFor)
    }

    @Test fun reconcileTurnsDndOffWhenTheTimerHasRunOut() = runBlocking {
        controller.start(DndMode.Priority, DndTimerOption.Minutes30)
        now += 31 * 60_000L
        controller.reconcile()
        assertEquals(null, system.currentStatus().mode)
        assertEquals(0L, storedEnd())
    }

    @Test fun reconcileLeavesARunningTimerAloneButRearmsTheAlarm() = runBlocking {
        controller.start(DndMode.Priority, DndTimerOption.Hour1)
        alarm.scheduledFor = null // as after a reboot
        now += 10 * 60_000L
        controller.reconcile()
        assertEquals(DndMode.Priority, system.currentStatus().mode)
        assertEquals(1_000_000L + 60 * 60_000L, alarm.scheduledFor)
    }

    @Test fun reconcileForgetsTheTimerWhenDndWasSwitchedOffElsewhere() = runBlocking {
        controller.start(DndMode.Priority, DndTimerOption.Hour1)
        system.setMode(null) // the mode Athena started was ended by someone else
        controller.reconcile()
        assertEquals(0L, storedEnd())
        assertEquals(null, alarm.scheduledFor)
    }

    @Test fun reconcileWithoutAccessForgetsAnExpiredTimerInsteadOfRetryingForever() = runBlocking {
        controller.start(DndMode.Priority, DndTimerOption.Minutes30)
        now += 31 * 60_000L
        system.hasAccess = false
        controller.reconcile()
        assertEquals(0L, storedEnd())
    }

    @Test fun reconcileWithNoTimerDoesNothing() = runBlocking {
        controller.toggle(DndMode.Priority)
        controller.reconcile()
        assertEquals(DndMode.Priority, system.currentStatus().mode)
    }

    @Test fun reconcileExpiryStillClearsTheTimerWhenAnotherModeKeepsDndOn() = runBlocking {
        controller.start(DndMode.Priority, DndTimerOption.Minutes30)
        system.turnOnElsewhere(DndMode.Alarms)
        now += 31 * 60_000L
        controller.reconcile()
        assertEquals(0L, storedEnd())
        assertEquals(null, system.athenaMode)
    }
}
