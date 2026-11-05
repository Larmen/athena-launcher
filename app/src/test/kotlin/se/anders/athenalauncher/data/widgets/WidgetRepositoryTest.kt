package se.anders.athenalauncher.data.widgets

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

/** Runs against a real DataStore in a temporary file, so it never touches app data. */
class WidgetRepositoryTest {
    @get:Rule val temp = TemporaryFolder()

    private lateinit var scope: CoroutineScope
    private lateinit var repo: WidgetRepository

    @Before fun setUp() {
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        repo = WidgetRepository(PreferenceDataStoreFactory.create(scope = scope) { File(temp.root, "widgets.preferences_pb") })
    }

    @After fun tearDown() = scope.cancel()

    private fun slots() = runBlocking { repo.slots.first() }
    private fun heights() = runBlocking { repo.heights.first() }

    @Test fun startsEmpty() {
        assertEquals(listOf<Int?>(null, null), slots())
        assertEquals(listOf<Int?>(null, null), heights())
    }

    @Test fun slotsAreIndependent() = runBlocking {
        repo.setSlot(0, 11)
        repo.setSlot(1, 22)
        assertEquals(listOf<Int?>(11, 22), slots())
        repo.setSlot(0, null)
        assertEquals(listOf<Int?>(null, 22), slots())
    }

    @Test fun settingASlotResetsItsHeightOnly() = runBlocking {
        repo.setSlot(0, 11)
        repo.setSlot(1, 22)
        repo.setHeight(0, 150)
        repo.setHeight(1, 200)
        repo.setSlot(0, 33) // a different widget starts at its own default
        assertEquals(listOf<Int?>(null, 200), heights())
    }

    @Test fun heightPersistsUntilSlotChanges() = runBlocking {
        repo.setSlot(0, 11)
        repo.setHeight(0, 150)
        assertEquals(listOf<Int?>(150, null), heights())
        repo.setHeight(0, null)
        assertEquals(listOf<Int?>(null, null), heights())
    }

    @Test fun outOfRangeSlotsAreIgnored() = runBlocking {
        repo.setSlot(-1, 5)
        repo.setSlot(MAX_WIDGET_SLOTS, 5)
        repo.setHeight(MAX_WIDGET_SLOTS, 100)
        assertEquals(listOf<Int?>(null, null), slots())
        assertEquals(listOf<Int?>(null, null), heights())
    }

    @Test fun dropStaleClearsOnlyInvalidWidgetsAndReportsThem() = runBlocking {
        repo.setSlot(0, 11)
        repo.setSlot(1, 22)
        repo.setHeight(1, 180)
        val dropped = mutableListOf<Int>()
        repo.dropStale(isValid = { it != 22 }, onDropped = { dropped += it })
        assertEquals(listOf(22), dropped)
        assertEquals(listOf<Int?>(11, null), slots())
        assertEquals(listOf<Int?>(null, null), heights())
    }

    @Test fun dropStaleDoesNothingWhenAllValid() = runBlocking {
        repo.setSlot(0, 11)
        val dropped = mutableListOf<Int>()
        repo.dropStale(isValid = { true }, onDropped = { dropped += it })
        assertEquals(emptyList<Int>(), dropped)
        assertEquals(listOf<Int?>(11, null), slots())
    }
}
