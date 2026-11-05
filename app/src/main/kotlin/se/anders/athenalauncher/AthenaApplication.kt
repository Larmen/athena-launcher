package se.anders.athenalauncher

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import se.anders.athenalauncher.core.AppContainer
import se.anders.athenalauncher.data.appearance.AppearanceBridge

class AthenaApplication : Application() {
    val container: AppContainer by lazy { AppContainer(this) }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        // FR-070: tell sibling apps when theme, typeface or text size change, so they can follow live.
        scope.launch {
            container.settings.settings
                .map { Triple(it.themeMode, it.typeface, it.textScalePercent) }
                .distinctUntilChanged()
                .collect { contentResolver.notifyChange(AppearanceBridge.URI, null) }
        }
    }
}
