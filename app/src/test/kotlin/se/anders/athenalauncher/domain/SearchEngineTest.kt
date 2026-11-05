package se.anders.athenalauncher.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchEngineTest {
    private data class Item(val label: String) {
        val normalized = normalizeForSearch(label)
    }

    private val items = listOf(
        "Calendar", "Camera", "Google Maps", "Maps Lite", "Gmail", "Åland Ferries", "Chrome",
    ).map(::Item)

    private fun labels(query: String, counts: Map<String, Int> = emptyMap()) =
        SearchEngine.search(items, query, counts, Item::normalized, Item::label).map { it.label }

    @Test fun blankQueryReturnsNothing() {
        assertTrue(labels("").isEmpty())
        assertTrue(labels("   ").isEmpty())
    }

    @Test fun noMatchReturnsNothing() = assertTrue(labels("zzz").isEmpty())

    @Test fun prefixBeforeWordPrefixBeforeSubstring() {
        // "ma": prefix = Maps Lite; word-prefix = Google Maps; substring = Gmail
        assertEquals(listOf("Maps Lite", "Google Maps", "Gmail"), labels("ma"))
    }

    @Test fun caseInsensitive() = assertEquals(listOf("Chrome"), labels("CHR"))

    @Test fun diacriticInsensitive() {
        assertEquals(listOf("Åland Ferries"), labels("aland"))
        assertEquals(listOf("Åland Ferries"), labels("Åla"))
    }

    @Test fun tiesBrokenByLaunchCountThenAlphabetical() {
        assertEquals(listOf("Calendar", "Camera"), labels("ca"))
        assertEquals(listOf("Camera", "Calendar"), labels("ca", mapOf("Camera" to 3)))
    }
}
