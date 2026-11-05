package se.anders.athenalauncher.data.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import se.anders.athenalauncher.domain.DndMode
import se.anders.athenalauncher.domain.Gesture
import se.anders.athenalauncher.domain.GestureAction
import se.anders.athenalauncher.domain.GestureActions

class SettingsBackupTest {
    private val custom = Settings(
        homeAlignment = HomeAlignment.Center,
        favouriteCount = 3,
        favouriteSlots = listOf("a/b#0", null, "c/d#10", null, null, null, null, null),
        dndMode = DndMode.Silence,
        dndPlacement = DndPlacement.Bottom,
        dndTimerEnd = 12345L, // not part of a backup
        hiddenApps = setOf("x/y#0", "z/w#0"),
        gestures = GestureActions.defaults + (Gesture.SwipeLeft to GestureAction.OpenApp("e/f#0")) +
            (Gesture.DoubleTap to GestureAction.OpenSearch),
        showHomeButtons = false,
        autoOpenKeyboard = false,
        themeMode = ThemeMode.Dark,
        iconStyle = IconStyleMode.Themed,
        typeface = TypefaceChoice.Serif,
        textScalePercent = 120,
        clockScalePercent = 60,
        widgetHeightCapPercent = 50,
    )

    private fun parse(text: String) = parseSettingsBackup(text)
    private fun valid(text: String) = (parse(text) as BackupParse.Valid).settings
    private fun invalid(text: String) = (parse(text) as BackupParse.Invalid).reason

    @Test fun everythingRoundTripsExceptTheRunningTimer() {
        val restored = valid(exportSettings(custom))
        assertEquals(custom.copy(dndTimerEnd = 0L), restored)
    }

    @Test fun defaultsRoundTrip() = assertEquals(Settings(), valid(exportSettings(Settings())))

    @Test fun theFileIdentifiesItself() {
        val text = exportSettings(custom)
        assertTrue(text.contains("\"app\": \"athena-launcher\""))
        assertTrue(text.contains("\"version\": 1"))
    }

    @Test fun garbageIsNotJson() {
        assertEquals(BackupParse.Reason.NotJson, invalid("not json at all"))
        assertEquals(BackupParse.Reason.NotJson, invalid(""))
        assertEquals(BackupParse.Reason.NotJson, invalid("[1,2,3]"))
    }

    @Test fun anotherAppsJsonIsRejected() {
        assertEquals(BackupParse.Reason.NotAthenaBackup, invalid("""{"app":"other","version":1}"""))
        assertEquals(BackupParse.Reason.NotAthenaBackup, invalid("{}"))
        assertEquals(BackupParse.Reason.NotAthenaBackup, invalid("""{"app":"athena-launcher"}""")) // no version
    }

    @Test fun aFileFromANewerVersionIsRefusedRatherThanMisread() {
        assertEquals(BackupParse.Reason.NewerVersion, invalid("""{"app":"athena-launcher","version":2}"""))
    }

    @Test fun missingSettingsFallBackToDefaults() {
        assertEquals(Settings(), valid("""{"app":"athena-launcher","version":1}"""))
    }

    @Test fun unknownFieldsAreIgnored() {
        val s = valid("""{"app":"athena-launcher","version":1,"themeMode":"Light","somethingNew":{"a":1}}""")
        assertEquals(ThemeMode.Light, s.themeMode)
    }

    @Test fun invalidValuesFallBackPerSettingAndNumbersAreClamped() {
        val s = valid(
            """{"app":"athena-launcher","version":1,"homeAlignment":"Sideways","favouriteCount":99,
               "dndMode":"Loud","widgetHeightCapPercent":5,"themeMode":"Purple","iconStyle":"Neon","typeface":"Comic","textScalePercent":500,"clockScalePercent":1,
               "gestures":{"SwipeLeft":"shade","SwipeUp":"app:","Nonsense":"drawer","SwipeRight":"search"}}""",
        )
        assertEquals(HomeAlignment.Start, s.homeAlignment)
        assertEquals(MAX_FAVOURITES, s.favouriteCount)
        assertEquals(DndMode.Priority, s.dndMode)
        assertEquals(MIN_WIDGET_CAP_PERCENT, s.widgetHeightCapPercent)
        assertEquals(ThemeMode.System, s.themeMode)
        assertEquals(IconStyleMode.Original, s.iconStyle)
        assertEquals(TypefaceChoice.System, s.typeface)
        assertEquals(MAX_TEXT_SCALE_PERCENT, s.textScalePercent)
        assertEquals(MIN_CLOCK_SCALE_PERCENT, s.clockScalePercent)
        assertEquals(GestureAction.None, s.gestures[Gesture.SwipeLeft])      // unknown action -> default
        assertEquals(GestureAction.OpenDrawer, s.gestures[Gesture.SwipeUp])  // empty app key -> default
        assertEquals(GestureAction.OpenSearch, s.gestures[Gesture.SwipeRight])
        assertEquals(Gesture.entries.toSet(), s.gestures.keys)
    }

    @Test fun favouriteSlotsArePaddedAndTruncatedToEight() {
        val short = valid("""{"app":"athena-launcher","version":1,"favouriteSlots":["a",null,"b"]}""")
        assertEquals(listOf("a", null, "b", null, null, null, null, null), short.favouriteSlots)
        val long = valid("""{"app":"athena-launcher","version":1,"favouriteSlots":["1","2","3","4","5","6","7","8","9","10"]}""")
        assertEquals(MAX_FAVOURITES, long.favouriteSlots.size)
    }

    @Test fun blankHiddenAppEntriesAreDropped() {
        assertEquals(setOf("a/b#0"), valid("""{"app":"athena-launcher","version":1,"hiddenApps":["a/b#0","","  "]}""").hiddenApps)
    }
}
