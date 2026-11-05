package se.anders.athenalauncher.data.dnd

import android.app.NotificationManager
import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import se.anders.athenalauncher.AthenaApplication
import se.anders.athenalauncher.domain.DndMode
import se.anders.athenalauncher.waitUntil

/**
 * The real path: AlarmManager fires [DndTimerReceiver], which asks the app's controller to apply the stored timer.
 * It uses the app's own container, so it saves and restores the stored timer and puts DND and access back as found.
 */
@RunWith(AndroidJUnit4::class)
class DndTimerEndToEndTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val container = (context.applicationContext as AthenaApplication).container
    private val manager = context.getSystemService(NotificationManager::class.java)
    private val repository = DndRepository(context)
    private val timer = DndTimer(context)
    private var hadAccess = false
    private var originalTimerEnd = 0L

    private fun shell(command: String) {
        instrumentation.uiAutomation.executeShellCommand(command).use { ParcelFileDescriptor.AutoCloseInputStream(it).readBytes() }
    }

    @Before fun setUp() {
        hadAccess = manager.isNotificationPolicyAccessGranted
        originalTimerEnd = runBlocking { container.settings.settings.first().dndTimerEnd }
        shell("cmd notification allow_dnd ${context.packageName}")
        assertTrue(waitUntil { manager.isNotificationPolicyAccessGranted })
    }

    @After fun tearDown() {
        timer.cancel()
        runBlocking { container.settings.setDndTimerEnd(originalTimerEnd) }
        repository.setMode(null)
        if (!hadAccess) shell("cmd notification disallow_dnd ${context.packageName}")
    }

    @Test fun anExpiredTimerTurnsDndOffWhenTheAlarmFires() {
        val start = System.currentTimeMillis()
        val end = start + 8_000
        assertTrue(repository.setMode(DndMode.Priority))
        runBlocking { container.settings.setDndTimerEnd(end) }
        timer.schedule(end)

        val ended = waitUntil(180_000) { !repository.currentStatus().isOn }
        val waited = System.currentTimeMillis() - end
        assertTrue("DND should have ended; waited ${waited}ms past the end time", ended)
        println("DND_TIMER_LATENCY_MS=$waited")
        assertTrue("stored timer is cleared", waitUntil(5_000) { runBlocking { container.settings.settings.first().dndTimerEnd } == 0L })
        assertEquals(null, repository.currentStatus().mode)
    }

    /**
     * Without exact access Android used most of the delivery window (a 2-minute timer ended ~90 s late).
     * Skipped unless access was granted from outside before the run, because changing it from inside would kill
     * the test process:
     *   adb shell cmd appops set se.anders.athenalauncher SCHEDULE_EXACT_ALARM allow   (and later: default)
     */
    @Test fun withExactAccessALongerTimerEndsOnTime() {
        assumeTrue("exact alarm access not granted; see the comment above", timer.isExact)
        val end = System.currentTimeMillis() + 60_000
        assertTrue(repository.setMode(DndMode.Priority))
        runBlocking { container.settings.setDndTimerEnd(end) }
        timer.schedule(end)

        assertTrue("DND should end", waitUntil(180_000) { !repository.currentStatus().isOn })
        val late = System.currentTimeMillis() - end
        assertTrue("an exact timer should end within 10 s of its end time, was ${late}ms late", late in -1_000..10_000)
    }
}
