package se.anders.athenalauncher.data.widgets

import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetSlotsTest {
    @Test fun nullDecodesToEmptySlots() = assertEquals(listOf<Int?>(null, null), decodeWidgetSlots(null))

    @Test fun roundTripKeepsGaps() {
        val slots = listOf(null, 42)
        assertEquals(slots, decodeWidgetSlots(encodeWidgetSlots(slots)))
    }

    @Test fun garbageIsTreatedAsEmpty() = assertEquals(listOf<Int?>(7, null), decodeWidgetSlots("7,abc,9"))
}
