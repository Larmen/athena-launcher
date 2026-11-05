package se.anders.athenalauncher.data.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import se.anders.athenalauncher.domain.DndMode
import se.anders.athenalauncher.domain.Gesture
import se.anders.athenalauncher.domain.GestureAction
import se.anders.athenalauncher.domain.GestureActions

/** The settings store against a real DataStore in a temporary file. */
class SettingsRepositoryTest {
    @get:Rule val temp = TemporaryFolder()

    private lateinit var scope: CoroutineScope
    private lateinit var repo: SettingsRepository

    @Before fun setUp() {
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        repo = SettingsRepository(PreferenceDataStoreFactory.create(scope = scope) { File(temp.root, "s.preferences_pb") })
    }

    @After fun tearDown() = scope.cancel()

    private fun current() = runBlocking { repo.settings.first() }

    @Test fun startsWithDefaults() = assertEquals(Settings(), current())

    @Test fun gesturesStartAtTheirDefaults() = assertEquals(GestureActions.defaults, current().gestures)

    @Test fun aGestureCanBeChangedAndOthersStayPut() = runBlocking {
        repo.setGesture(Gesture.SwipeLeft, GestureAction.OpenApp("a/b#0"))
        repo.setGesture(Gesture.DoubleTap, GestureAction.OpenSearch)
        val g = current().gestures
        assertEquals(GestureAction.OpenApp("a/b#0"), g[Gesture.SwipeLeft])
        assertEquals(GestureAction.OpenSearch, g[Gesture.DoubleTap])
        assertEquals(GestureActions.defaults[Gesture.SwipeUp], g[Gesture.SwipeUp])
    }

    @Test fun otherNewSettingsPersist() = runBlocking {
        repo.setShowHomeButtons(false)
        repo.setAutoOpenKeyboard(false)
        repo.setThemeMode(ThemeMode.Dark)
        repo.setIconStyle(IconStyleMode.Grayscale)
        repo.setTypeface(TypefaceChoice.Monospace)
        repo.setTextScalePercent(500)
        repo.setClockScalePercent(500)
        repo.setWidgetHeightCapPercent(50)
        val s = current()
        assertEquals(false, s.showHomeButtons)
        assertEquals(false, s.autoOpenKeyboard)
        assertEquals(ThemeMode.Dark, s.themeMode)
        assertEquals(IconStyleMode.Grayscale, s.iconStyle)
        assertEquals(TypefaceChoice.Monospace, s.typeface)
        assertEquals(MAX_TEXT_SCALE_PERCENT, s.textScalePercent) // clamped
        assertEquals(MAX_CLOCK_SCALE_PERCENT, s.clockScalePercent) // clamped
        assertEquals(50, s.widgetHeightCapPercent)
    }

    @Test fun widgetCapIsClamped() = runBlocking {
        repo.setWidgetHeightCapPercent(5)
        assertEquals(MIN_WIDGET_CAP_PERCENT, current().widgetHeightCapPercent)
        repo.setWidgetHeightCapPercent(500)
        assertEquals(MAX_WIDGET_CAP_PERCENT, current().widgetHeightCapPercent)
    }

    @Test fun replaceAllWritesEverythingButKeepsTheRunningDndTimer() = runBlocking {
        repo.setDndTimerEnd(999L)
        val imported = Settings(
            homeAlignment = HomeAlignment.Center,
            favouriteCount = 2,
            favouriteSlots = listOf("a/b#0", "c/d#0", null, null, null, null, null, null),
            dndMode = DndMode.Silence,
            dndPlacement = DndPlacement.Bottom,
            hiddenApps = setOf("x/y#0"),
            gestures = GestureActions.defaults + (Gesture.SwipeRight to GestureAction.OpenDrawer),
            showHomeButtons = false,
            autoOpenKeyboard = false,
            themeMode = ThemeMode.Light,
            iconStyle = IconStyleMode.Themed,
            typeface = TypefaceChoice.Cursive,
            textScalePercent = 90,
            clockScalePercent = 70,
            widgetHeightCapPercent = 60,
        )
        repo.replaceAll(imported)
        assertEquals(imported.copy(dndTimerEnd = 999L), current())
    }

    @Test fun anExportedBackupImportsBackToTheSameSettings() = runBlocking {
        repo.setHomeAlignment(HomeAlignment.Center)
        repo.setGesture(Gesture.SwipeLeft, GestureAction.OpenApp("a/b#0"))
        repo.setHidden("h/i#0", true)
        repo.setThemeMode(ThemeMode.Dark)
        val before = current()
        val text = exportSettings(before)

        repo.replaceAll(Settings()) // wipe
        val restored = (parseSettingsBackup(text) as BackupParse.Valid).settings
        repo.replaceAll(restored)
        assertEquals(before, current())
    }
}
