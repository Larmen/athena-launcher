package se.anders.athenalauncher.data.apps

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.launchCountStore: DataStore<Preferences> by preferencesDataStore("launch_counts")

private const val PREFIX = "launch:"

/** Local-only launch counts used to rank search ties (FR-020, constitution §3). */
class LaunchCountRepository(context: Context) {
    private val store = context.applicationContext.launchCountStore

    val counts: Flow<Map<String, Int>> = store.data.map { prefs ->
        prefs.asMap().entries
            .filter { it.key.name.startsWith(PREFIX) }
            .associate { it.key.name.removePrefix(PREFIX) to (it.value as Int) }
    }

    suspend fun increment(appKey: String) {
        val key = intPreferencesKey(PREFIX + appKey)
        store.edit { it[key] = (it[key] ?: 0) + 1 }
    }
}
