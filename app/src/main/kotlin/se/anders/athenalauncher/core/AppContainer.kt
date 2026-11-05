package se.anders.athenalauncher.core

import android.content.Context
import se.anders.athenalauncher.data.apps.AppRepository
import se.anders.athenalauncher.data.apps.IconCache
import se.anders.athenalauncher.data.apps.LaunchCountRepository
import se.anders.athenalauncher.data.dnd.DndController
import se.anders.athenalauncher.data.dnd.DndRepository
import se.anders.athenalauncher.data.dnd.DndTimer
import se.anders.athenalauncher.data.settings.SettingsRepository
import se.anders.athenalauncher.data.widgets.WidgetHostController
import se.anders.athenalauncher.data.wallpaper.WallpaperController
import se.anders.athenalauncher.data.widgets.WidgetRepository

/**
 * Manual dependency container (plan §1). Further repositories are added as their tasks land
 * (none planned).
 */
class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext

    val iconCache: IconCache = IconCache(appContext)
    val appRepository: AppRepository = AppRepository(appContext, onPackagesChanged = iconCache::clear)
    val launchCounts: LaunchCountRepository = LaunchCountRepository(appContext)
    val settings: SettingsRepository = SettingsRepository(appContext)
    val dnd: DndController = DndController(DndRepository(appContext), settings, DndTimer(appContext))
    val widgetHost: WidgetHostController = WidgetHostController(appContext)
    val widgets: WidgetRepository = WidgetRepository(appContext)
    val wallpaper: WallpaperController = WallpaperController(appContext)
}
