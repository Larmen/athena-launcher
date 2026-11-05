package se.anders.athenalauncher.data.dnd

import android.app.AlarmManager
import android.app.NotificationManager
import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import se.anders.athenalauncher.domain.DndMode
import se.anders.athenalauncher.domain.DndStatus
import se.anders.athenalauncher.waitUntil

/**
 * Runs against the real system Do Not Disturb. It grants Athena policy access through the shell for the duration
 * of each test and puts the emulator's DND state and access back as it found them.
 */
@RunWith(AndroidJUnit4::class)
class DndRepositoryTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val manager = context.getSystemService(NotificationManager::class.java)
    private val pkg = context.packageName
    private lateinit var repository: DndRepository

    private var hadAccess = false
    private var originalFilter = NotificationManager.INTERRUPTION_FILTER_ALL

    private fun shell(command: String) {
        instrumentation.uiAutomation.executeShellCommand(command).use { pfd ->
            ParcelFileDescriptor.AutoCloseInputStream(pfd).readBytes()
        }
    }

    private fun grantAccess() {
        shell("cmd notification allow_dnd $pkg")
        assertTrue("access should be granted", waitUntil { manager.isNotificationPolicyAccessGranted })
    }

    private fun revokeAccess() {
        shell("cmd notification disallow_dnd $pkg")
        assertTrue("access should be revoked", waitUntil { !manager.isNotificationPolicyAccessGranted })
    }

    @Before fun setUp() {
        hadAccess = manager.isNotificationPolicyAccessGranted
        originalFilter = manager.currentInterruptionFilter
        repository = DndRepository(context)
        grantAccess()
        manager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
    }

    @After fun tearDown() {
        if (!manager.isNotificationPolicyAccessGranted) grantAccess()
        manager.setInterruptionFilter(
            if (originalFilter == NotificationManager.INTERRUPTION_FILTER_UNKNOWN) NotificationManager.INTERRUPTION_FILTER_ALL else originalFilter,
        )
        if (!hadAccess) revokeAccess()
    }

    @Test fun reportsOffWithAccess() {
        assertEquals(DndStatus(hasAccess = true, mode = null), repository.currentStatus())
    }

    @Test fun eachModeIsAppliedToTheSystem() {
        DndMode.entries.forEach { mode ->
            assertTrue(repository.setMode(mode))
            assertEquals(mode.filter, manager.currentInterruptionFilter)
            assertEquals(mode, repository.currentStatus().mode)
        }
        assertTrue(repository.setMode(null))
        assertEquals(NotificationManager.INTERRUPTION_FILTER_ALL, manager.currentInterruptionFilter)
        assertNull(repository.currentStatus().mode)
    }

    @Test fun withoutAccessNothingChangesAndTheStatusSaysSo() {
        revokeAccess()
        assertFalse(repository.setMode(DndMode.Silence))
        assertEquals(NotificationManager.INTERRUPTION_FILTER_ALL, manager.currentInterruptionFilter)
        assertFalse(repository.currentStatus().hasAccess)
    }

    /** What quick settings does: a change made by another party, here the shell. */
    private fun externalDnd(arg: String) = shell("cmd notification set_dnd $arg")

    @Test fun aChangeMadeBySomeoneElseReachesTheStatusFlowWithinASecond() {
        val seen = CopyOnWriteArrayList<DndStatus>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        scope.launch { repository.status.collect { seen += it } }
        try {
            assertTrue("initial status", waitUntil(2000) { seen.isNotEmpty() })
            val start = System.currentTimeMillis()
            externalDnd("priority")
            val arrived = waitUntil(6000) { seen.any { it.mode == DndMode.Priority } }
            val elapsed = System.currentTimeMillis() - start
            assertTrue("Priority arrived=$arrived after ${elapsed}ms; seen=$seen; filterNow=${manager.currentInterruptionFilter}", arrived && elapsed <= 1000)
            externalDnd("off")
            assertTrue("Off within 1 s", waitUntil(1000) { seen.last().mode == null })
        } finally {
            scope.cancel()
        }
    }

    @Test fun athenaCannotSwitchOffDndThatAnotherPartyTurnedOn() {
        // Documents how Android's modes work: setMode(null) only ends Athena's own mode.
        externalDnd("priority")
        assertTrue(waitUntil { repository.currentStatus().mode == DndMode.Priority })
        assertTrue(repository.setMode(null))
        Thread.sleep(1000)
        assertEquals(DndMode.Priority, repository.currentStatus().mode)
        externalDnd("off")
        assertTrue(waitUntil { repository.currentStatus().mode == null })
    }

    @Test fun athenasOwnModeAndAnotherPartysModeAreIndependent() {
        assertTrue(repository.setMode(DndMode.Alarms))
        externalDnd("priority")
        externalDnd("off")
        // The shell turning its own mode off must not end Athena's.
        assertTrue(waitUntil { repository.currentStatus().mode == DndMode.Alarms })
        assertTrue(repository.setMode(null))
        assertTrue(waitUntil { repository.currentStatus().mode == null })
    }

    @Test fun lossOfAccessReachesTheStatusFlow() {
        val seen = CopyOnWriteArrayList<DndStatus>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        scope.launch { repository.status.collect { seen += it } }
        try {
            assertTrue(waitUntil(2000) { seen.any { it.hasAccess } })
            revokeAccess()
            assertTrue("no access within 2 s", waitUntil(2000) { seen.last().hasAccess.not() })
        } finally {
            scope.cancel()
        }
    }

    @Test fun theTimerAlarmIsRegisteredWithTheSystemAndCancelled() {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val timer = DndTimer(context)
        fun alarmListing(): String {
            val out = StringBuilder()
            instrumentation.uiAutomation.executeShellCommand("dumpsys alarm").use { pfd ->
                out.append(ParcelFileDescriptor.AutoCloseInputStream(pfd).bufferedReader().readText())
            }
            return out.toString()
        }
        // dumpsys also keeps a "Removal history" of cancelled alarms; only the pending ones count.
        fun pendingLines() = alarmListing().substringBefore("Removal history:").lines()
            .filter { it.contains(pkg) && it.contains("DndTimerReceiver") }
        fun ours() = pendingLines().size

        timer.cancel()
        assertTrue("no stale alarm before the test", waitUntil { ours() == 0 })
        val before = ours()
        timer.schedule(System.currentTimeMillis() + 60 * 60_000L)
        assertTrue("alarm should be registered", waitUntil { ours() == before + 1 })
        timer.cancel()
        val removed = waitUntil(5000) { ours() <= before }
        assertTrue(
            "alarm should be removed (before=$before, now=${ours()}): " +
                pendingLines().joinToString(" | ") { it.trim().take(200) },
            removed,
        )
        assertTrue(alarms != null)
    }
}
