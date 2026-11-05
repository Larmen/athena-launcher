package se.anders.athenalauncher.data.widgets

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.widgetStore: DataStore<Preferences> by preferencesDataStore("widgets")

const val MAX_WIDGET_SLOTS = 2

fun encodeWidgetSlots(slots: List<Int?>): String = slots.joinToString(",") { it?.toString().orEmpty() }

fun decodeWidgetSlots(encoded: String?): List<Int?> {
    val parsed = encoded?.split(",").orEmpty().map { it.toIntOrNull() }
    return List(MAX_WIDGET_SLOTS) { parsed.getOrNull(it) }
}

/** Which AppWidget id sits in each home-screen slot (FR-030, FR-033). */
class WidgetRepository(private val store: DataStore<Preferences>) {
    constructor(context: Context) : this(context.applicationContext.widgetStore)

    val slots: Flow<List<Int?>> = store.data.map { decodeWidgetSlots(it[SLOTS]) }

    /** Chosen height in dp per slot; null = the widget's default (FR-032). */
    val heights: Flow<List<Int?>> = store.data.map { decodeWidgetSlots(it[HEIGHTS]) }

    suspend fun setSlot(slot: Int, widgetId: Int?) {
        if (slot !in 0 until MAX_WIDGET_SLOTS) return
        store.edit { prefs ->
            val current = decodeWidgetSlots(prefs[SLOTS]).toMutableList()
            current[slot] = widgetId
            prefs[SLOTS] = encodeWidgetSlots(current)
            // A different widget starts at its own default height.
            val heights = decodeWidgetSlots(prefs[HEIGHTS]).toMutableList()
            heights[slot] = null
            prefs[HEIGHTS] = encodeWidgetSlots(heights)
        }
    }

    suspend fun setHeight(slot: Int, heightDp: Int?) {
        if (slot !in 0 until MAX_WIDGET_SLOTS) return
        store.edit { prefs ->
            val heights = decodeWidgetSlots(prefs[HEIGHTS]).toMutableList()
            heights[slot] = heightDp
            prefs[HEIGHTS] = encodeWidgetSlots(heights)
        }
    }

    /**
     * FR-033: clears every slot whose widget is no longer valid (its provider was uninstalled or disabled)
     * and reports each dropped id so the caller can free it in the host.
     */
    suspend fun dropStale(isValid: (widgetId: Int) -> Boolean, onDropped: (widgetId: Int) -> Unit) {
        slots.first().forEachIndexed { slot, id ->
            if (id != null && !isValid(id)) {
                onDropped(id)
                setSlot(slot, null)
            }
        }
    }

    private companion object {
        val SLOTS = stringPreferencesKey("widget_slots")
        val HEIGHTS = stringPreferencesKey("widget_heights")
    }
}
