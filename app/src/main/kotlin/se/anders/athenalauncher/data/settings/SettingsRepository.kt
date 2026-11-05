package se.anders.athenalauncher.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import se.anders.athenalauncher.domain.DndMode
import se.anders.athenalauncher.domain.Gesture
import se.anders.athenalauncher.domain.GestureAction
import se.anders.athenalauncher.domain.GestureActions

private val Context.settingsStore: DataStore<Preferences> by preferencesDataStore("settings")

enum class HomeAlignment { Start, Center }

/** FR-014 / FR-060: follow the system by default; the user can force light or dark. */
enum class ThemeMode { System, Light, Dark }

/** FR-027: one of the system's built-in font families. */
enum class TypefaceChoice {
    System, Condensed, Serif, Monospace, Cursive, Casual,

    /** Bundled open-licence fonts (FR-027); their licences are listed in [se.anders.athenalauncher.data.licences.Licences]. */
    Vt323, PlexMono, SpaceMono, JetBrainsMono, Inter, Atkinson,
}

/** FR-026: how app icons are drawn. */
enum class IconStyleMode { Original, Themed, Grayscale }

/** Where the Do Not Disturb control sits on the home screen (FR-040). */
enum class DndPlacement { Top, Bottom }

const val MAX_FAVOURITES = 8
const val DEFAULT_FAVOURITES = 5

/** FR-034 / FR-060: the widgets together may use this share of the screen height. */
/** FR-028: text size on top of the system font size. */
const val DEFAULT_TEXT_SCALE_PERCENT = 100
const val MIN_TEXT_SCALE_PERCENT = 80
const val MAX_TEXT_SCALE_PERCENT = 140
const val DEFAULT_CLOCK_SCALE_PERCENT = 100
const val MIN_CLOCK_SCALE_PERCENT = 50
const val MAX_CLOCK_SCALE_PERCENT = 150

const val DEFAULT_WIDGET_CAP_PERCENT = 40
const val MIN_WIDGET_CAP_PERCENT = 30
const val MAX_WIDGET_CAP_PERCENT = 60

data class Settings(
    val homeAlignment: HomeAlignment = HomeAlignment.Start,
    /** How many favourite slots the home screen shows (FR-010). */
    val favouriteCount: Int = DEFAULT_FAVOURITES,
    /** Slot index → [se.anders.athenalauncher.data.apps.AppInfo.key]; null = empty slot. Always [MAX_FAVOURITES] long. */
    val favouriteSlots: List<String?> = List(MAX_FAVOURITES) { null },
    /** The mode a tap on the DND control turns on (FR-041). */
    val dndMode: DndMode = DndMode.Priority,
    val dndPlacement: DndPlacement = DndPlacement.Top,
    /** When a timed Do Not Disturb ends, epoch millis; 0 = no timer (FR-042). */
    val dndTimerEnd: Long = 0L,
    /** App keys hidden from search and the drawer (FR-012, US6). */
    val hiddenApps: Set<String> = emptySet(),
    /** Action per gesture (FR-050). Always has an entry for every gesture. */
    val gestures: Map<Gesture, GestureAction> = GestureActions.defaults,
    /** The Search and All apps buttons on home. They stay by default: they are the way in without gestures. */
    val showHomeButtons: Boolean = true,
    /** FR-023: open the keyboard as soon as search opens. */
    val autoOpenKeyboard: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.System,
    val iconStyle: IconStyleMode = IconStyleMode.Original,
    val typeface: TypefaceChoice = TypefaceChoice.System,
    val textScalePercent: Int = DEFAULT_TEXT_SCALE_PERCENT,
    val clockScalePercent: Int = DEFAULT_CLOCK_SCALE_PERCENT,
    val widgetHeightCapPercent: Int = DEFAULT_WIDGET_CAP_PERCENT,
)

private const val SLOT_SEPARATOR = "\n"

/** Slots are stored in one string; app keys never contain a newline. Empty entries are empty slots. */
fun encodeSlots(slots: List<String?>): String = slots.joinToString(SLOT_SEPARATOR) { it.orEmpty() }

fun decodeSlots(encoded: String?): List<String?> {
    val parsed = encoded?.split(SLOT_SEPARATOR).orEmpty().map { it.ifEmpty { null } }
    return List(MAX_FAVOURITES) { parsed.getOrNull(it) }
}

/** User preferences, stored locally in DataStore (spec §6). More settings arrive with T6.3. */
class SettingsRepository(private val store: DataStore<Preferences>) {
    constructor(context: Context) : this(context.applicationContext.settingsStore)

    val settings: Flow<Settings> = store.data.map { prefs ->
        Settings(
            homeAlignment = prefs[ALIGNMENT]?.let { name -> HomeAlignment.entries.firstOrNull { it.name == name } }
                ?: HomeAlignment.Start,
            favouriteCount = (prefs[FAVOURITE_COUNT] ?: DEFAULT_FAVOURITES).coerceIn(0, MAX_FAVOURITES),
            favouriteSlots = decodeSlots(prefs[FAVOURITE_SLOTS]),
            dndMode = prefs[DND_MODE]?.let { name -> DndMode.entries.firstOrNull { it.name == name } } ?: DndMode.Priority,
            dndPlacement = prefs[DND_PLACEMENT]?.let { name -> DndPlacement.entries.firstOrNull { it.name == name } }
                ?: DndPlacement.Top,
            dndTimerEnd = prefs[DND_TIMER_END] ?: 0L,
            hiddenApps = prefs[HIDDEN] ?: emptySet(),
            gestures = Gesture.entries.associateWith { gesture ->
                GestureActions.decode(prefs[gestureKey(gesture)]) ?: GestureActions.defaults.getValue(gesture)
            },
            showHomeButtons = prefs[SHOW_BUTTONS] ?: true,
            autoOpenKeyboard = prefs[AUTO_KEYBOARD] ?: true,
            typeface = prefs[TYPEFACE]?.let { name -> TypefaceChoice.entries.firstOrNull { it.name == name } } ?: TypefaceChoice.System,
            textScalePercent = (prefs[TEXT_SCALE] ?: DEFAULT_TEXT_SCALE_PERCENT).coerceIn(MIN_TEXT_SCALE_PERCENT, MAX_TEXT_SCALE_PERCENT),
            clockScalePercent = (prefs[CLOCK_SCALE] ?: DEFAULT_CLOCK_SCALE_PERCENT).coerceIn(MIN_CLOCK_SCALE_PERCENT, MAX_CLOCK_SCALE_PERCENT),
            iconStyle = prefs[ICON_STYLE]?.let { name -> IconStyleMode.entries.firstOrNull { it.name == name } } ?: IconStyleMode.Original,
            themeMode = prefs[THEME]?.let { name -> ThemeMode.entries.firstOrNull { it.name == name } } ?: ThemeMode.System,
            widgetHeightCapPercent = (prefs[WIDGET_CAP] ?: DEFAULT_WIDGET_CAP_PERCENT)
                .coerceIn(MIN_WIDGET_CAP_PERCENT, MAX_WIDGET_CAP_PERCENT),
        )
    }

    suspend fun setHomeAlignment(alignment: HomeAlignment) {
        store.edit { it[ALIGNMENT] = alignment.name }
    }

    /** Lowering the count keeps the assignments of the hidden slots, so raising it again restores them. */
    suspend fun setFavouriteCount(count: Int) {
        store.edit { it[FAVOURITE_COUNT] = count.coerceIn(0, MAX_FAVOURITES) }
    }

    suspend fun setFavourite(slot: Int, appKey: String?) {
        if (slot !in 0 until MAX_FAVOURITES) return
        store.edit { prefs ->
            val slots = decodeSlots(prefs[FAVOURITE_SLOTS]).toMutableList()
            slots[slot] = appKey
            prefs[FAVOURITE_SLOTS] = encodeSlots(slots)
        }
    }

    suspend fun setDndMode(mode: DndMode) {
        store.edit { it[DND_MODE] = mode.name }
    }

    suspend fun setDndPlacement(placement: DndPlacement) {
        store.edit { it[DND_PLACEMENT] = placement.name }
    }

    suspend fun setDndTimerEnd(endMillis: Long) {
        store.edit { it[DND_TIMER_END] = endMillis }
    }

    suspend fun setGesture(gesture: Gesture, action: GestureAction) {
        store.edit { it[gestureKey(gesture)] = GestureActions.encode(action) }
    }

    suspend fun setShowHomeButtons(show: Boolean) {
        store.edit { it[SHOW_BUTTONS] = show }
    }

    suspend fun setAutoOpenKeyboard(auto: Boolean) {
        store.edit { it[AUTO_KEYBOARD] = auto }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        store.edit { it[THEME] = mode.name }
    }

    suspend fun setTypeface(choice: TypefaceChoice) {
        store.edit { it[TYPEFACE] = choice.name }
    }

    suspend fun setTextScalePercent(percent: Int) {
        store.edit { it[TEXT_SCALE] = percent.coerceIn(MIN_TEXT_SCALE_PERCENT, MAX_TEXT_SCALE_PERCENT) }
    }

    suspend fun setClockScalePercent(percent: Int) {
        store.edit { it[CLOCK_SCALE] = percent.coerceIn(MIN_CLOCK_SCALE_PERCENT, MAX_CLOCK_SCALE_PERCENT) }
    }

    suspend fun setIconStyle(mode: IconStyleMode) {
        store.edit { it[ICON_STYLE] = mode.name }
    }

    suspend fun setWidgetHeightCapPercent(percent: Int) {
        store.edit { it[WIDGET_CAP] = percent.coerceIn(MIN_WIDGET_CAP_PERCENT, MAX_WIDGET_CAP_PERCENT) }
    }

    /**
     * Replaces everything the user can configure with [new] in one write (settings import, FR-061). A running
     * Do Not Disturb timer is not a setting and is left alone.
     */
    suspend fun replaceAll(new: Settings) {
        store.edit { prefs ->
            prefs[ALIGNMENT] = new.homeAlignment.name
            prefs[FAVOURITE_COUNT] = new.favouriteCount.coerceIn(0, MAX_FAVOURITES)
            prefs[FAVOURITE_SLOTS] = encodeSlots(new.favouriteSlots)
            prefs[DND_MODE] = new.dndMode.name
            prefs[DND_PLACEMENT] = new.dndPlacement.name
            prefs[HIDDEN] = new.hiddenApps
            Gesture.entries.forEach { prefs[gestureKey(it)] = GestureActions.encode(new.gestures.getValue(it)) }
            prefs[SHOW_BUTTONS] = new.showHomeButtons
            prefs[AUTO_KEYBOARD] = new.autoOpenKeyboard
            prefs[THEME] = new.themeMode.name
            prefs[ICON_STYLE] = new.iconStyle.name
            prefs[TYPEFACE] = new.typeface.name
            prefs[TEXT_SCALE] = new.textScalePercent.coerceIn(MIN_TEXT_SCALE_PERCENT, MAX_TEXT_SCALE_PERCENT)
            prefs[CLOCK_SCALE] = new.clockScalePercent.coerceIn(MIN_CLOCK_SCALE_PERCENT, MAX_CLOCK_SCALE_PERCENT)
            prefs[WIDGET_CAP] = new.widgetHeightCapPercent.coerceIn(MIN_WIDGET_CAP_PERCENT, MAX_WIDGET_CAP_PERCENT)
        }
    }

    suspend fun setHidden(appKey: String, hidden: Boolean) {
        store.edit { prefs ->
            val current = prefs[HIDDEN] ?: emptySet()
            prefs[HIDDEN] = if (hidden) current + appKey else current - appKey
        }
    }

    private companion object {
        val ALIGNMENT = stringPreferencesKey("home_alignment")
        val FAVOURITE_COUNT = intPreferencesKey("favourite_count")
        val FAVOURITE_SLOTS = stringPreferencesKey("favourite_slots")
        val HIDDEN = stringSetPreferencesKey("hidden_apps")
        val DND_MODE = stringPreferencesKey("dnd_mode")
        val DND_PLACEMENT = stringPreferencesKey("dnd_placement")
        val DND_TIMER_END = longPreferencesKey("dnd_timer_end")
        val SHOW_BUTTONS = booleanPreferencesKey("show_home_buttons")
        val AUTO_KEYBOARD = booleanPreferencesKey("auto_open_keyboard")
        val THEME = stringPreferencesKey("theme_mode")
        val ICON_STYLE = stringPreferencesKey("icon_style")
        val TYPEFACE = stringPreferencesKey("typeface")
        val TEXT_SCALE = intPreferencesKey("text_scale_percent")
        val CLOCK_SCALE = intPreferencesKey("clock_scale_percent")
        val WIDGET_CAP = intPreferencesKey("widget_height_cap_percent")

        fun gestureKey(gesture: Gesture) = stringPreferencesKey("gesture_" + gesture.name)
    }
}
