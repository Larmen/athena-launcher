package se.anders.athenalauncher.data.appearance

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import se.anders.athenalauncher.data.settings.Settings
import se.anders.athenalauncher.data.settings.ThemeMode
import se.anders.athenalauncher.data.settings.TypefaceChoice

class AppearanceBridgeTest {
    @Test
    fun rowCarriesExactlyTheThreeAppearanceValuesInColumnOrder() {
        val row = appearanceRow(Settings(themeMode = ThemeMode.Dark, typeface = TypefaceChoice.JetBrainsMono, textScalePercent = 120))
        assertArrayEquals(arrayOf<Any>(1, "Dark", "JetBrainsMono", 120), row)
        assertEquals(AppearanceBridge.COLUMNS.size, row.size)
    }

    @Test
    fun columnNamesAreTheContractWithOtherApps() {
        assertEquals(listOf("version", "themeMode", "typeface", "textScalePercent"), AppearanceBridge.COLUMNS.toList())
        assertEquals("com.anderslarm.athenalauncher.appearance", AppearanceBridge.AUTHORITY)
    }

    @Test
    fun defaultsAreShared() {
        assertArrayEquals(arrayOf<Any>(1, "System", "System", 100), appearanceRow(Settings()))
    }
}
