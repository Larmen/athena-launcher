package se.anders.athenalauncher.domain

import android.app.NotificationManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DndTest {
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
}
