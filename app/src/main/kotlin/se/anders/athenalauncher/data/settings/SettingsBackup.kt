package se.anders.athenalauncher.data.settings

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import se.anders.athenalauncher.domain.DndMode
import se.anders.athenalauncher.domain.Gesture
import se.anders.athenalauncher.domain.GestureAction
import se.anders.athenalauncher.domain.GestureActions

/**
 * Settings export/import (FR-061). The file is plain JSON the user keeps; nothing leaves the device (constitution §3).
 * It holds preferences only: not widgets (their ids belong to this device), launch counts or a running DND timer.
 * Favourites, hidden apps and "open app" gestures are stored as app keys, so they only match apps that exist on the
 * device you import to; the rest are quietly ignored by the screens that use them.
 */
@Serializable
data class SettingsBackup(
    /** Both are required when reading: a file that does not say it is ours is not ours. */
    val app: String? = null,
    val version: Int? = null,
    val homeAlignment: String? = null,
    val favouriteCount: Int? = null,
    val favouriteSlots: List<String?>? = null,
    val dndMode: String? = null,
    val dndPlacement: String? = null,
    val hiddenApps: List<String>? = null,
    val gestures: Map<String, String>? = null,
    val showHomeButtons: Boolean? = null,
    val autoOpenKeyboard: Boolean? = null,
    val themeMode: String? = null,
    val iconStyle: String? = null,
    val typeface: String? = null,
    val textScalePercent: Int? = null,
    val clockScalePercent: Int? = null,
    val widgetHeightCapPercent: Int? = null,
)

const val BACKUP_APP = "athena-launcher"
const val BACKUP_VERSION = 1

sealed interface BackupParse {
    data class Valid(val settings: Settings) : BackupParse
    data class Invalid(val reason: Reason) : BackupParse

    enum class Reason { NotJson, NotAthenaBackup, NewerVersion }
}

private val json = Json {
    prettyPrint = true
    encodeDefaults = true
    ignoreUnknownKeys = true // a newer or hand-edited file with extra fields still imports
}

fun exportSettings(settings: Settings): String = json.encodeToString(
    SettingsBackup.serializer(),
    SettingsBackup(
        app = BACKUP_APP,
        version = BACKUP_VERSION,
        homeAlignment = settings.homeAlignment.name,
        favouriteCount = settings.favouriteCount,
        favouriteSlots = settings.favouriteSlots,
        dndMode = settings.dndMode.name,
        dndPlacement = settings.dndPlacement.name,
        hiddenApps = settings.hiddenApps.sorted(),
        gestures = settings.gestures.mapKeys { it.key.name }.mapValues { GestureActions.encode(it.value) },
        showHomeButtons = settings.showHomeButtons,
        autoOpenKeyboard = settings.autoOpenKeyboard,
        themeMode = settings.themeMode.name,
        iconStyle = settings.iconStyle.name,
        typeface = settings.typeface.name,
        textScalePercent = settings.textScalePercent,
        clockScalePercent = settings.clockScalePercent,
        widgetHeightCapPercent = settings.widgetHeightCapPercent,
    ),
)

/**
 * Reads a backup. Anything missing or invalid in an otherwise valid file falls back to the default for that one
 * setting and numbers are clamped into their range, so a damaged or hand-edited file cannot break the launcher.
 */
fun parseSettingsBackup(text: String): BackupParse {
    val backup = try {
        json.decodeFromString(SettingsBackup.serializer(), text)
    } catch (_: SerializationException) {
        return BackupParse.Invalid(BackupParse.Reason.NotJson)
    } catch (_: IllegalArgumentException) {
        return BackupParse.Invalid(BackupParse.Reason.NotJson)
    }
    if (backup.app != BACKUP_APP) return BackupParse.Invalid(BackupParse.Reason.NotAthenaBackup)
    val version = backup.version ?: return BackupParse.Invalid(BackupParse.Reason.NotAthenaBackup)
    if (version > BACKUP_VERSION) return BackupParse.Invalid(BackupParse.Reason.NewerVersion)

    val defaults = Settings()
    return BackupParse.Valid(
        Settings(
            homeAlignment = HomeAlignment.entries.firstOrNull { it.name == backup.homeAlignment } ?: defaults.homeAlignment,
            favouriteCount = (backup.favouriteCount ?: defaults.favouriteCount).coerceIn(0, MAX_FAVOURITES),
            favouriteSlots = decodeSlots(backup.favouriteSlots?.let(::encodeSlots)),
            dndMode = DndMode.entries.firstOrNull { it.name == backup.dndMode } ?: defaults.dndMode,
            dndPlacement = DndPlacement.entries.firstOrNull { it.name == backup.dndPlacement } ?: defaults.dndPlacement,
            hiddenApps = backup.hiddenApps.orEmpty().filter { it.isNotBlank() }.toSet(),
            gestures = Gesture.entries.associateWith { gesture ->
                GestureActions.decode(backup.gestures?.get(gesture.name)) ?: GestureActions.defaults.getValue(gesture)
            },
            showHomeButtons = backup.showHomeButtons ?: defaults.showHomeButtons,
            autoOpenKeyboard = backup.autoOpenKeyboard ?: defaults.autoOpenKeyboard,
            themeMode = ThemeMode.entries.firstOrNull { it.name == backup.themeMode } ?: defaults.themeMode,
            typeface = TypefaceChoice.entries.firstOrNull { it.name == backup.typeface } ?: defaults.typeface,
            textScalePercent = (backup.textScalePercent ?: defaults.textScalePercent)
                .coerceIn(MIN_TEXT_SCALE_PERCENT, MAX_TEXT_SCALE_PERCENT),
            clockScalePercent = (backup.clockScalePercent ?: defaults.clockScalePercent)
                .coerceIn(MIN_CLOCK_SCALE_PERCENT, MAX_CLOCK_SCALE_PERCENT),
            iconStyle = IconStyleMode.entries.firstOrNull { it.name == backup.iconStyle } ?: defaults.iconStyle,
            widgetHeightCapPercent = (backup.widgetHeightCapPercent ?: defaults.widgetHeightCapPercent)
                .coerceIn(MIN_WIDGET_CAP_PERCENT, MAX_WIDGET_CAP_PERCENT),
        ),
    )
}
