package se.anders.athenalauncher.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import se.anders.athenalauncher.core.AppContainer
import se.anders.athenalauncher.data.apps.AppInfo
import se.anders.athenalauncher.data.settings.DndPlacement
import se.anders.athenalauncher.data.settings.HomeAlignment
import se.anders.athenalauncher.data.settings.Settings
import se.anders.athenalauncher.data.widgets.MAX_WIDGET_SLOTS
import se.anders.athenalauncher.domain.DndMode
import se.anders.athenalauncher.domain.DndOutcome
import se.anders.athenalauncher.domain.DndStatus
import se.anders.athenalauncher.domain.DndTimerOption
import se.anders.athenalauncher.domain.Gesture
import se.anders.athenalauncher.domain.GestureAction
import se.anders.athenalauncher.data.settings.BackupParse
import se.anders.athenalauncher.data.settings.IconStyleMode
import se.anders.athenalauncher.data.settings.TypefaceChoice
import se.anders.athenalauncher.data.settings.ThemeMode
import se.anders.athenalauncher.data.settings.Settings as AppSettings
import se.anders.athenalauncher.data.settings.exportSettings
import se.anders.athenalauncher.data.settings.parseSettingsBackup
import kotlinx.coroutines.withContext
import android.net.Uri
import se.anders.athenalauncher.domain.SearchEngine
import se.anders.athenalauncher.ui.home.FavouriteSlot

/** A widget that has an id but is not yet bound/configured (FR-031). */
class PendingWidget(val slot: Int, val widgetId: Int)

/** A placed widget as shown in Settings. */
class WidgetEntry(
    val slot: Int,
    val widgetId: Int,
    val label: String,
    val minHeightDp: Int,
    val maxHeightDp: Int,
    val heightDp: Int,
    val resizable: Boolean,
)

/** Holds navigation and search state; survives configuration changes (FR-002). */
class LauncherViewModel(
    private val container: AppContainer,
    private val savedState: SavedStateHandle,
) : ViewModel() {

    private val _screen = MutableStateFlow(Screen.Home)
    val screen: StateFlow<Screen> = _screen.asStateFlow()

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    val settings: StateFlow<Settings> = container.settings.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, Settings())

    /** Apps shown in search and the drawer: everything except hidden apps. */
    val apps: StateFlow<List<AppInfo>> =
        combine(container.appRepository.apps, container.settings.settings) { all, settings ->
            all.filter { it.key !in settings.hiddenApps }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val hiddenApps: StateFlow<List<AppInfo>> =
        combine(container.appRepository.apps, container.settings.settings) { all, settings ->
            all.filter { it.key in settings.hiddenApps }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Favourite slots for the home screen, resolved against all installed apps (hidden apps still show). */
    val favourites: StateFlow<List<FavouriteSlot>> =
        combine(container.appRepository.apps, container.settings.settings) { all, settings ->
            val byKey = all.associateBy { it.key }
            List(settings.favouriteCount) { i -> FavouriteSlot(i, settings.favouriteSlots[i]?.let(byKey::get)) }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Slot being filled while the picker is open. */
    private var pickTarget: PickTarget? = null

    /** Why the app picker is open, and where Back (or finishing) returns to. */
    sealed interface PickTarget {
        data class Favourite(val slot: Int) : PickTarget
        data class GestureApp(val gesture: Gesture) : PickTarget
    }

    val results: StateFlow<List<AppInfo>> =
        combine(apps, _query, container.launchCounts.counts) { apps, query, counts ->
            SearchEngine.search(apps, query, counts)
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val iconCache get() = container.iconCache

    /** Live Do Not Disturb status; follows changes made elsewhere while the home screen is visible (FR-043). */
    val dndStatus: StateFlow<DndStatus> = container.dnd.status
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), container.dnd.currentStatus())

    private val _dndStillOn = MutableStateFlow(false)

    /** True after a turn-off that left Do Not Disturb on because another mode keeps it on. */
    val dndStillOnElsewhere: StateFlow<Boolean> = _dndStillOn.asStateFlow()

    private val _dndExact = MutableStateFlow(container.dnd.timersAreExact)

    /** Whether timed Do Not Disturb will end on time; re-read when the home screen comes back. */
    val dndTimersExact: StateFlow<Boolean> = _dndExact.asStateFlow()

    fun dismissDndNotice() {
        _dndStillOn.value = false
    }

    fun toggleDnd() {
        viewModelScope.launch {
            _dndStillOn.value = container.dnd.toggle(settings.value.dndMode) == DndOutcome.StillOnElsewhere
        }
    }

    fun startDnd(mode: DndMode, option: DndTimerOption) {
        viewModelScope.launch {
            container.settings.setDndMode(mode)
            container.dnd.start(mode, option)
        }
    }

    fun turnOffDnd() {
        viewModelScope.launch { _dndStillOn.value = container.dnd.turnOff() == DndOutcome.StillOnElsewhere }
    }

    /** Applies or clears a stored timer; called at start-up and whenever the home screen comes back. */
    fun reconcileDnd() {
        _dndExact.value = container.dnd.timersAreExact
        viewModelScope.launch { container.dnd.reconcile() }
    }

    fun setDndMode(mode: DndMode) {
        viewModelScope.launch { container.settings.setDndMode(mode) }
    }

    fun setDndPlacement(placement: DndPlacement) {
        viewModelScope.launch { container.settings.setDndPlacement(placement) }
    }

    val widgetHost get() = container.widgetHost

    val widgetSlots: StateFlow<List<Int?>> = container.widgets.slots
        .stateIn(viewModelScope, SharingStarted.Eagerly, List(MAX_WIDGET_SLOTS) { null })

    val widgetHeights: StateFlow<List<Int?>> = container.widgets.heights
        .stateIn(viewModelScope, SharingStarted.Eagerly, List(MAX_WIDGET_SLOTS) { null })

    val widgetEntries: StateFlow<List<WidgetEntry>> = combine(widgetSlots, widgetHeights, container.settings.settings) { slots, heights, settings ->
        slots.mapIndexedNotNull { slot, id ->
            if (id == null) return@mapIndexedNotNull null
            val label = container.widgetHost.label(id) ?: return@mapIndexedNotNull null
            val spec = container.widgetHost.heightSpec(id, settings.widgetHeightCapPercent / 100f) ?: return@mapIndexedNotNull null
            WidgetEntry(
                slot, id, label, spec.minDp, spec.maxDp,
                (heights[slot] ?: spec.defaultDp).coerceIn(spec.minDp, spec.maxDp), spec.resizable,
            )
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /**
     * The widget being added. Kept in [SavedStateHandle] so the bind/configure flow also survives process death.
     * (If the whole task is removed mid-flow the allocated id leaks; the system reclaims it on reboot.)
     */
    val pendingWidget: PendingWidget?
        get() {
            val slot = savedState.get<Int>(KEY_PENDING_SLOT) ?: return null
            val id = savedState.get<Int>(KEY_PENDING_ID) ?: return null
            return PendingWidget(slot, id)
        }

    private fun setPending(pending: PendingWidget?) {
        savedState[KEY_PENDING_SLOT] = pending?.slot
        savedState[KEY_PENDING_ID] = pending?.widgetId
    }

    /** Slot the picker is filling; null = the first free one. */
    private var pickerTargetSlot: Int? = null

    init {
        reconcileDnd()
        // FR-033: drop slots whose provider was uninstalled.
        viewModelScope.launch {
            container.widgets.dropStale(
                isValid = { container.widgetHost.info(it) != null },
                onDropped = container.widgetHost::deleteId,
            )
        }
    }

    fun firstFreeWidgetSlot(): Int? = widgetSlots.value.indexOfFirst { it == null }.takeIf { it >= 0 }

    /** Opens the picker for a free slot, or for [replaceSlot] when replacing an existing widget (FR-032). */
    fun showWidgetPicker(replaceSlot: Int? = null) {
        val target = replaceSlot ?: firstFreeWidgetSlot() ?: return
        pickerTargetSlot = target
        _screen.value = Screen.WidgetPicker
    }

    fun beginWidget(widgetId: Int) {
        val slot = pickerTargetSlot ?: firstFreeWidgetSlot() ?: return
        setPending(PendingWidget(slot, widgetId))
    }

    fun commitWidget() {
        val pending = pendingWidget ?: return
        setPending(null)
        val replaced = widgetSlots.value.getOrNull(pending.slot)
        if (replaced != null && replaced != pending.widgetId) container.widgetHost.deleteId(replaced)
        viewModelScope.launch { container.widgets.setSlot(pending.slot, pending.widgetId) }
        showHome()
    }

    fun cancelWidget() {
        pendingWidget?.let { container.widgetHost.deleteId(it.widgetId) }
        setPending(null)
        showHome()
    }

    fun removeWidget(slot: Int) {
        val id = widgetSlots.value.getOrNull(slot) ?: return
        container.widgetHost.deleteId(id)
        viewModelScope.launch { container.widgets.setSlot(slot, null) }
    }

    fun setWidgetHeight(slot: Int, heightDp: Int) {
        viewModelScope.launch { container.widgets.setHeight(slot, heightDp) }
    }

    fun showHome() {
        pickTarget = null
        _screen.value = Screen.Home
        _query.value = ""
    }

    fun showSearch() {
        _query.value = ""
        _screen.value = Screen.Search
    }

    fun showDrawer() {
        _screen.value = Screen.Drawer
    }

    /** FR-013: opens the drawer in pick mode to fill or replace a favourite slot. */
    fun showPick(slot: Int) {
        pickTarget = PickTarget.Favourite(slot)
        _screen.value = Screen.Pick
    }

    /** FR-050: the picker for a gesture's "open app" action; finishing or backing out returns to Settings. */
    fun showGestureAppPick(gesture: Gesture) {
        pickTarget = PickTarget.GestureApp(gesture)
        _screen.value = Screen.Pick
    }

    fun pick(app: AppInfo) {
        when (val target = pickTarget) {
            is PickTarget.Favourite -> {
                viewModelScope.launch { container.settings.setFavourite(target.slot, app.key) }
                showHome()
            }
            is PickTarget.GestureApp -> {
                viewModelScope.launch { container.settings.setGesture(target.gesture, GestureAction.OpenApp(app.key)) }
                pickTarget = null
                _screen.value = Screen.Settings
            }
            null -> showHome()
        }
    }

    fun cancelPick() {
        if (pickTarget is PickTarget.GestureApp) {
            pickTarget = null
            _screen.value = Screen.Settings
        } else {
            showHome()
        }
    }

    /** Every installed app, hidden ones included: a gesture or favourite may point at one. */
    val allApps: StateFlow<List<AppInfo>> = container.appRepository.apps

    /** FR-050: runs the action the user gave [gesture]. An "open app" action for an app that is gone does nothing. */
    fun onGesture(gesture: Gesture) {
        when (val action = settings.value.gestures.getValue(gesture)) {
            GestureAction.None -> Unit
            GestureAction.OpenSearch -> showSearch()
            GestureAction.OpenDrawer -> showDrawer()
            is GestureAction.OpenApp -> allApps.value.firstOrNull { it.key == action.appKey }?.let(::launch)
        }
    }

    fun setGesture(gesture: Gesture, action: GestureAction) {
        viewModelScope.launch { container.settings.setGesture(gesture, action) }
    }

    fun setShowHomeButtons(show: Boolean) {
        viewModelScope.launch { container.settings.setShowHomeButtons(show) }
    }

    fun setAutoOpenKeyboard(auto: Boolean) {
        viewModelScope.launch { container.settings.setAutoOpenKeyboard(auto) }
    }

    fun setTypeface(choice: TypefaceChoice) {
        viewModelScope.launch { container.settings.setTypeface(choice) }
    }

    fun setClockScale(percent: Int) {
        viewModelScope.launch { container.settings.setClockScalePercent(percent) }
    }

    fun setTextScale(percent: Int) {
        viewModelScope.launch { container.settings.setTextScalePercent(percent) }
    }

    fun setIconStyle(mode: IconStyleMode) {
        viewModelScope.launch { container.settings.setIconStyle(mode) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { container.settings.setThemeMode(mode) }
    }

    fun setWidgetHeightCap(percent: Int) {
        viewModelScope.launch { container.settings.setWidgetHeightCapPercent(percent) }
    }

    // --- Settings export / import (FR-061)

    enum class BackupMessage { Exported, Imported, NotJson, NotAthenaBackup, NewerVersion, CouldNotRead, CouldNotWrite }

    /** FR-029: null = nothing to show, true = wallpaper set, false = it failed. */
    private val _wallpaperResult = MutableStateFlow<Boolean?>(null)
    val wallpaperResult: StateFlow<Boolean?> = _wallpaperResult.asStateFlow()

    fun setSolidWallpaper(argb: Int) {
        viewModelScope.launch { _wallpaperResult.value = container.wallpaper.setSolid(argb) }
    }

    fun dismissWallpaperResult() {
        _wallpaperResult.value = null
    }

    private val _backupMessage = MutableStateFlow<BackupMessage?>(null)
    val backupMessage: StateFlow<BackupMessage?> = _backupMessage.asStateFlow()

    private val _pendingImport = MutableStateFlow<AppSettings?>(null)

    /** A valid backup waiting for the user to confirm that it replaces the current settings. */
    val pendingImport: StateFlow<AppSettings?> = _pendingImport.asStateFlow()

    fun dismissBackupMessage() {
        _backupMessage.value = null
    }

    fun exportSettingsTo(uri: Uri) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val text = exportSettings(container.settings.settings.first())
                    container.appContext.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text.toByteArray()) }
                }.isSuccess
            }
            _backupMessage.value = if (ok) BackupMessage.Exported else BackupMessage.CouldNotWrite
        }
    }

    /** Reads and checks the file; nothing changes until [confirmImport]. */
    fun previewImport(uri: Uri) {
        viewModelScope.launch {
            val text = withContext(Dispatchers.IO) {
                runCatching { container.appContext.contentResolver.openInputStream(uri)!!.use { String(it.readBytes()) } }.getOrNull()
            }
            if (text == null) {
                _backupMessage.value = BackupMessage.CouldNotRead
                return@launch
            }
            when (val parsed = parseSettingsBackup(text)) {
                is BackupParse.Valid -> _pendingImport.value = parsed.settings
                is BackupParse.Invalid -> _backupMessage.value = when (parsed.reason) {
                    BackupParse.Reason.NotJson -> BackupMessage.NotJson
                    BackupParse.Reason.NotAthenaBackup -> BackupMessage.NotAthenaBackup
                    BackupParse.Reason.NewerVersion -> BackupMessage.NewerVersion
                }
            }
        }
    }

    fun confirmImport() {
        val settings = _pendingImport.value ?: return
        _pendingImport.value = null
        viewModelScope.launch {
            container.settings.replaceAll(settings)
            _backupMessage.value = BackupMessage.Imported
        }
    }

    fun cancelImport() {
        _pendingImport.value = null
    }

    fun removeFavourite(slot: Int) {
        viewModelScope.launch { container.settings.setFavourite(slot, null) }
    }

    fun setFavouriteCount(count: Int) {
        viewModelScope.launch { container.settings.setFavouriteCount(count) }
    }

    fun showSettings() {
        _screen.value = Screen.Settings
    }

    fun showLicences() {
        _screen.value = Screen.Licences
    }

    fun setHomeAlignment(alignment: HomeAlignment) {
        viewModelScope.launch { container.settings.setHomeAlignment(alignment) }
    }

    fun hide(app: AppInfo) {
        viewModelScope.launch { container.settings.setHidden(app.key, true) }
    }

    fun unhide(app: AppInfo) {
        viewModelScope.launch { container.settings.setHidden(app.key, false) }
    }

    fun openAppInfo(app: AppInfo) = container.appRepository.openAppInfo(app)

    fun uninstall(app: AppInfo) = container.appRepository.uninstall(app)

    fun setQuery(query: String) {
        _query.value = query
    }

    /** FR-024: apps only launch from an explicit tap on a row. */
    fun launch(app: AppInfo) {
        container.appRepository.launch(app)
        viewModelScope.launch { container.launchCounts.increment(app.key) }
        showHome()
    }

    private companion object {
        const val KEY_PENDING_SLOT = "pending_widget_slot"
        const val KEY_PENDING_ID = "pending_widget_id"
    }
}
