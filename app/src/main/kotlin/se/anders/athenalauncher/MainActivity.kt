package se.anders.athenalauncher

import se.anders.athenalauncher.data.apps.iconStyleFor
import android.app.Activity
import android.appwidget.AppWidgetProviderInfo
import android.app.role.RoleManager
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.viewModelFactory
import se.anders.athenalauncher.ui.LauncherViewModel
import se.anders.athenalauncher.ui.Screen
import se.anders.athenalauncher.ui.drawer.DrawerScreen
import se.anders.athenalauncher.ui.home.DndActions
import se.anders.athenalauncher.ui.home.DndUiState
import se.anders.athenalauncher.ui.home.HomeScreen
import se.anders.athenalauncher.ui.onboarding.SetDefaultHomeScreen
import se.anders.athenalauncher.ui.components.AppActions
import se.anders.athenalauncher.ui.search.SearchScreen
import se.anders.athenalauncher.ui.settings.SettingsCallbacks
import se.anders.athenalauncher.ui.licences.LicencesScreen
import se.anders.athenalauncher.ui.settings.SettingsScreen
import se.anders.athenalauncher.ui.settings.SettingsState
import se.anders.athenalauncher.ui.theme.useDarkTheme
import se.anders.athenalauncher.ui.theme.AthenaTheme
import se.anders.athenalauncher.ui.widgets.WidgetPickerScreen

class MainActivity : ComponentActivity() {

    private val viewModel: LauncherViewModel by viewModels {
        viewModelFactory {
            initializer { LauncherViewModel((application as AthenaApplication).container, createSavedStateHandle()) }
        }
    }

    private val exportLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            uri?.let(viewModel::exportSettingsTo)
        }

    private val importLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(viewModel::previewImport) }

    private val settingsCallbacks by lazy {
        SettingsCallbacks(
            onFavouriteCountChange = viewModel::setFavouriteCount,
            onAlignmentChange = viewModel::setHomeAlignment,
            onShowHomeButtonsChange = viewModel::setShowHomeButtons,
            onGestureChange = viewModel::setGesture,
            onGestureChooseApp = viewModel::showGestureAppPick,
            onAutoOpenKeyboardChange = viewModel::setAutoOpenKeyboard,
            onThemeModeChange = viewModel::setThemeMode,
            onIconStyleChange = viewModel::setIconStyle,
            onTypefaceChange = viewModel::setTypeface,
            onTextScaleChange = viewModel::setTextScale,
            onClockScaleChange = viewModel::setClockScale,
            onSetWallpaper = viewModel::setSolidWallpaper,
            onDismissWallpaperResult = viewModel::dismissWallpaperResult,
            onOpenLicences = viewModel::showLicences,
            onDndModeChange = viewModel::setDndMode,
            onDndPlacementChange = viewModel::setDndPlacement,
            onWidgetCapChange = viewModel::setWidgetHeightCap,
            onAddWidget = { viewModel.showWidgetPicker() },
            onReplaceWidget = viewModel::showWidgetPicker,
            onRemoveWidget = viewModel::removeWidget,
            onWidgetHeightChange = viewModel::setWidgetHeight,
            onUnhide = viewModel::unhide,
            onExport = { exportLauncher.launch("athena-settings.json") },
            onImport = { importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
            onConfirmImport = viewModel::confirmImport,
            onCancelImport = viewModel::cancelImport,
            onDismissBackupMessage = viewModel::dismissBackupMessage,
            onBack = viewModel::showHome,
        )
    }

    private val appActions by lazy {
        AppActions(
            onAppInfo = viewModel::openAppInfo,
            onUninstall = viewModel::uninstall,
            onHide = viewModel::hide,
        )
    }

    private val dndActions by lazy {
        DndActions(
            onToggle = viewModel::toggleDnd,
            onStart = viewModel::startDnd,
            onTurnOff = viewModel::turnOffDnd,
            onDismissNotice = viewModel::dismissDndNotice,
        )
    }

    private var isDefaultHome by mutableStateOf(false)
    private var showSettingsFallback by mutableStateOf(false)

    private val roleRequest =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            refreshHomeRole()
            // The system stops showing the role dialog after repeated denials; offer the settings page then.
            if (!isDefaultHome) showSettingsFallback = true
        }

    private val bindRequest =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK) configureOrCommitWidget() else viewModel.cancelWidget()
        }

    /** FR-031: allocate an id, bind (asking the user if needed), configure if the widget needs it, then place it. */
    private fun addWidget(provider: AppWidgetProviderInfo) {
        val host = viewModel.widgetHost
        val id = host.allocateId()
        viewModel.beginWidget(id)
        if (host.bindIfAllowed(id, provider.provider)) {
            configureOrCommitWidget()
        } else {
            bindRequest.launch(host.bindIntent(id, provider.provider))
        }
    }

    private fun configureOrCommitWidget() {
        val pending = viewModel.pendingWidget ?: return
        val host = viewModel.widgetHost
        if (host.info(pending.widgetId)?.configure != null) {
            host.host.startAppWidgetConfigureActivityForResult(this, pending.widgetId, 0, REQUEST_CONFIGURE_WIDGET, null)
        } else {
            viewModel.commitWidget()
        }
    }

    // AppWidgetHost.startAppWidgetConfigureActivityForResult reports through onActivityResult.
    @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_CONFIGURE_WIDGET) {
            if (resultCode == Activity.RESULT_OK) viewModel.commitWidget() else viewModel.cancelWidget()
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.widgetHost.startListening()
    }

    override fun onStop() {
        viewModel.widgetHost.stopListening()
        super.onStop()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Bar icons follow the system light/dark setting (FR-014); the activity is recreated when it changes.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        refreshHomeRole()

        // FR-003: Back on home does nothing.
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = Unit
        })

        setContent {
            val themeMode by viewModel.settings.collectAsStateWithLifecycle()
            val dark = useDarkTheme(themeMode.themeMode)
            // FR-026: icons follow the chosen style and the theme. setStyle does nothing when the style is unchanged, so this is cheap on every recomposition.
            viewModel.iconCache.setStyle(iconStyleFor(themeMode.iconStyle, dark))
            // The bar icons follow the theme the user chose, which may differ from the system's (FR-014, FR-060).
            DisposableEffect(dark) {
                val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose {}
            }
            AthenaTheme(themeMode.themeMode, themeMode.typeface, themeMode.textScalePercent) {
                if (isDefaultHome) {
                    val screen by viewModel.screen.collectAsStateWithLifecycle()
                    when (screen) {
                        Screen.Home -> {
                            val settings by viewModel.settings.collectAsStateWithLifecycle()
                            val favourites by viewModel.favourites.collectAsStateWithLifecycle()
                            val widgetSlots by viewModel.widgetSlots.collectAsStateWithLifecycle()
                            val widgetHeights by viewModel.widgetHeights.collectAsStateWithLifecycle()
                            val dndStatus by viewModel.dndStatus.collectAsStateWithLifecycle()
                            val stillOnElsewhere by viewModel.dndStillOnElsewhere.collectAsStateWithLifecycle()
                            val timersExact by viewModel.dndTimersExact.collectAsStateWithLifecycle()
                            HomeScreen(
                                alignment = settings.homeAlignment,
                                favourites = favourites,
                                iconCache = viewModel.iconCache,
                                actions = appActions,
                                onLaunch = viewModel::launch,
                                onPickFavourite = viewModel::showPick,
                                onRemoveFavourite = viewModel::removeFavourite,
                                onOpenSearch = viewModel::showSearch,
                                onOpenDrawer = viewModel::showDrawer,
                                onOpenSettings = viewModel::showSettings,
                                dnd = DndUiState(dndStatus, settings.dndMode, settings.dndPlacement, settings.dndTimerEnd, stillOnElsewhere, timersExact),
                                dndActions = dndActions,
                                widgetSlots = widgetSlots,
                                widgetHeights = widgetHeights,
                                onReplaceWidget = viewModel::showWidgetPicker,
                                onRemoveWidget = viewModel::removeWidget,
                                widgetHost = viewModel.widgetHost,
                                canAddWidget = widgetSlots.any { it == null },
                                onAddWidget = { viewModel.showWidgetPicker() },
                                showButtons = settings.showHomeButtons,
                                widgetCapPercent = settings.widgetHeightCapPercent,
                                clockScalePercent = settings.clockScalePercent,
                                onGesture = viewModel::onGesture,
                            )
                        }
                        Screen.Search -> {
                            val query by viewModel.query.collectAsStateWithLifecycle()
                            val results by viewModel.results.collectAsStateWithLifecycle()
                            val searchSettings by viewModel.settings.collectAsStateWithLifecycle()
                            SearchScreen(
                                query = query,
                                onQueryChange = viewModel::setQuery,
                                results = results,
                                iconCache = viewModel.iconCache,
                                onLaunch = viewModel::launch,
                                actions = appActions,
                                onBack = viewModel::showHome,
                                autoOpenKeyboard = searchSettings.autoOpenKeyboard,
                            )
                        }
                        Screen.Drawer -> {
                            val apps by viewModel.apps.collectAsStateWithLifecycle()
                            DrawerScreen(
                                apps = apps,
                                iconCache = viewModel.iconCache,
                                onLaunch = viewModel::launch,
                                actions = appActions,
                                onBack = viewModel::showHome,
                            )
                        }
                        Screen.Pick -> {
                            val apps by viewModel.apps.collectAsStateWithLifecycle()
                            DrawerScreen(
                                apps = apps,
                                iconCache = viewModel.iconCache,
                                onLaunch = viewModel::pick,
                                actions = appActions,
                                onBack = viewModel::cancelPick,
                                title = stringResource(R.string.pick_title),
                            )
                        }
                        Screen.WidgetPicker -> WidgetPickerScreen(
                            controller = viewModel.widgetHost,
                            onPick = ::addWidget,
                            onBack = viewModel::showHome,
                        )
                        Screen.Licences -> LicencesScreen(onBack = viewModel::showSettings)
                        Screen.Settings -> {
                            val widgets by viewModel.widgetEntries.collectAsStateWithLifecycle()
                            val widgetSlots by viewModel.widgetSlots.collectAsStateWithLifecycle()
                            val settings by viewModel.settings.collectAsStateWithLifecycle()
                            val hidden by viewModel.hiddenApps.collectAsStateWithLifecycle()
                            val dndStatus by viewModel.dndStatus.collectAsStateWithLifecycle()
                            val timersExact by viewModel.dndTimersExact.collectAsStateWithLifecycle()
                            val allApps by viewModel.allApps.collectAsStateWithLifecycle()
                            val backupMessage by viewModel.backupMessage.collectAsStateWithLifecycle()
                            val wallpaperResult by viewModel.wallpaperResult.collectAsStateWithLifecycle()
                            val pendingImport by viewModel.pendingImport.collectAsStateWithLifecycle()
                            SettingsScreen(
                                state = SettingsState(
                                    settings = settings,
                                    dndStatus = dndStatus,
                                    dndTimersExact = timersExact,
                                    hiddenApps = hidden,
                                    widgets = widgets,
                                    canAddWidget = widgetSlots.any { it == null },
                                    appLabel = { key -> allApps.firstOrNull { it.key == key }?.label },
                                    backupMessage = backupMessage,
                                    importPending = pendingImport != null,
                                    wallpaperResult = wallpaperResult,
                                ),
                                callbacks = settingsCallbacks,
                                iconCache = viewModel.iconCache,
                            )
                        }
                    }
                } else {
                    SetDefaultHomeScreen(
                        showSettingsFallback = showSettingsFallback,
                        onRequestRole = ::requestHomeRole,
                        onOpenSettings = { startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) },
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshHomeRole()
        viewModel.reconcileDnd()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // FR-003: the Home button returns to the home state and closes search/drawer.
        viewModel.showHome()
    }

    private fun refreshHomeRole() {
        val roles = getSystemService(RoleManager::class.java)
        isDefaultHome = roles.isRoleHeld(RoleManager.ROLE_HOME)
    }

    private companion object {
        const val REQUEST_CONFIGURE_WIDGET = 1001
    }

    private fun requestHomeRole() {
        val roles = getSystemService(RoleManager::class.java)
        roleRequest.launch(roles.createRequestRoleIntent(RoleManager.ROLE_HOME))
    }
}
