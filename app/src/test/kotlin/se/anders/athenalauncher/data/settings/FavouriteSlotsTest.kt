package se.anders.athenalauncher.data.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class FavouriteSlotsTest {
    @Test fun nullDecodesToEightEmptySlots() {
        assertEquals(List(MAX_FAVOURITES) { null }, decodeSlots(null))
    }

    @Test fun roundTripPreservesGaps() {
        val slots = listOf("a/b#0", null, "c/d#0", null, null, null, null, "e/f#10")
        assertEquals(slots, decodeSlots(encodeSlots(slots)))
    }

    @Test fun shortInputIsPaddedAndLongInputTruncated() {
        assertEquals("x", decodeSlots("x").first())
        assertEquals(MAX_FAVOURITES, decodeSlots("x").size)
        assertEquals(MAX_FAVOURITES, decodeSlots(List(20) { "k$it" }.joinToString("\n")).size)
    }
}
