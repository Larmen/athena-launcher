package se.anders.athenalauncher.ui.settings

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import se.anders.athenalauncher.R
import se.anders.athenalauncher.data.apps.AppInfo
import se.anders.athenalauncher.data.apps.IconCache
import se.anders.athenalauncher.data.settings.DndPlacement
import se.anders.athenalauncher.data.settings.HomeAlignment
import se.anders.athenalauncher.data.settings.MAX_FAVOURITES
import se.anders.athenalauncher.data.settings.MAX_WIDGET_CAP_PERCENT
import se.anders.athenalauncher.data.settings.MIN_WIDGET_CAP_PERCENT
import se.anders.athenalauncher.data.settings.Settings
import se.anders.athenalauncher.data.settings.IconStyleMode
import se.anders.athenalauncher.data.settings.TypefaceChoice
import se.anders.athenalauncher.data.settings.MIN_TEXT_SCALE_PERCENT
import se.anders.athenalauncher.data.settings.MIN_CLOCK_SCALE_PERCENT
import se.anders.athenalauncher.data.settings.MAX_CLOCK_SCALE_PERCENT
import se.anders.athenalauncher.data.settings.MAX_TEXT_SCALE_PERCENT
import se.anders.athenalauncher.ui.theme.fontFamily
import se.anders.athenalauncher.ui.theme.sizeAdjust
import se.anders.athenalauncher.data.settings.ThemeMode
import se.anders.athenalauncher.domain.DndMode
import se.anders.athenalauncher.domain.DndStatus
import se.anders.athenalauncher.domain.Gesture
import se.anders.athenalauncher.domain.GestureAction
import se.anders.athenalauncher.ui.LauncherViewModel.BackupMessage
import se.anders.athenalauncher.ui.WidgetEntry
import se.anders.athenalauncher.ui.components.AppIcon
import se.anders.athenalauncher.ui.home.dndModeLabel
import se.anders.athenalauncher.ui.home.exactAlarmSettingsIntent

/** Everything the Settings screen shows. */
class SettingsState(
    val settings: Settings,
    val dndStatus: DndStatus,
    val dndTimersExact: Boolean,
    val hiddenApps: List<AppInfo>,
    val widgets: List<WidgetEntry>,
    val canAddWidget: Boolean,
    /** Label of the installed app with this key, or null if it is not installed. */
    val appLabel: (String) -> String?,
    val backupMessage: BackupMessage?,
    val importPending: Boolean,
    val wallpaperResult: Boolean?,
)

class SettingsCallbacks(
    val onFavouriteCountChange: (Int) -> Unit,
    val onAlignmentChange: (HomeAlignment) -> Unit,
    val onShowHomeButtonsChange: (Boolean) -> Unit,
    val onGestureChange: (Gesture, GestureAction) -> Unit,
    val onGestureChooseApp: (Gesture) -> Unit,
    val onAutoOpenKeyboardChange: (Boolean) -> Unit,
    val onThemeModeChange: (ThemeMode) -> Unit,
    val onIconStyleChange: (IconStyleMode) -> Unit,
    val onTypefaceChange: (TypefaceChoice) -> Unit,
    val onTextScaleChange: (Int) -> Unit,
    val onClockScaleChange: (Int) -> Unit,
    val onSetWallpaper: (argb: Int) -> Unit,
    val onDismissWallpaperResult: () -> Unit,
    val onDndModeChange: (DndMode) -> Unit,
    val onDndPlacementChange: (DndPlacement) -> Unit,
    val onWidgetCapChange: (Int) -> Unit,
    val onAddWidget: () -> Unit,
    val onReplaceWidget: (slot: Int) -> Unit,
    val onRemoveWidget: (slot: Int) -> Unit,
    val onWidgetHeightChange: (slot: Int, heightDp: Int) -> Unit,
    val onUnhide: (AppInfo) -> Unit,
    val onExport: () -> Unit,
    val onImport: () -> Unit,
    val onConfirmImport: () -> Unit,
    val onCancelImport: () -> Unit,
    val onDismissBackupMessage: () -> Unit,
    val onOpenLicences: () -> Unit,
    val onBack: () -> Unit,
)

/** FR-060: every setting, grouped. */
@Composable
fun SettingsScreen(state: SettingsState, callbacks: SettingsCallbacks, iconCache: IconCache) {
    BackHandler(onBack = callbacks.onBack)
    val settings = state.settings
    var gestureDialog by remember { mutableStateOf<Gesture?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding(),
        contentPadding = PaddingValues(horizontal = 32.dp, vertical = 24.dp),
    ) {
        item {
            Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineMedium)
            Section(R.string.settings_section_home)
            StepperRow(
                label = stringResource(R.string.settings_favourites),
                value = settings.favouriteCount.toString(),
                canDecrease = settings.favouriteCount > 0,
                canIncrease = settings.favouriteCount < MAX_FAVOURITES,
                onChange = { callbacks.onFavouriteCountChange(settings.favouriteCount + it) },
            )
            Label(R.string.settings_alignment)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = settings.homeAlignment == HomeAlignment.Start,
                    onClick = { callbacks.onAlignmentChange(HomeAlignment.Start) },
                    label = { Text(stringResource(R.string.settings_align_start)) },
                )
                FilterChip(
                    selected = settings.homeAlignment == HomeAlignment.Center,
                    onClick = { callbacks.onAlignmentChange(HomeAlignment.Center) },
                    label = { Text(stringResource(R.string.settings_align_center)) },
                )
            }
            val clockScale = settings.clockScalePercent
            StepperRow(
                label = stringResource(R.string.settings_clock_size, clockScale),
                value = null,
                canDecrease = clockScale > MIN_CLOCK_SCALE_PERCENT,
                canIncrease = clockScale < MAX_CLOCK_SCALE_PERCENT,
                onChange = { callbacks.onClockScaleChange(clockScale + it * CLOCK_SCALE_STEP) },
            )
            SwitchRow(stringResource(R.string.settings_show_buttons), settings.showHomeButtons, callbacks.onShowHomeButtonsChange)

            Section(R.string.settings_section_gestures)
            Gesture.entries.forEach { gesture ->
                GestureRow(
                    label = gestureLabel(gesture),
                    value = gestureActionLabel(settings.gestures.getValue(gesture), state.appLabel),
                    onClick = { gestureDialog = gesture },
                )
            }

            Section(R.string.settings_section_search)
            SwitchRow(stringResource(R.string.settings_auto_keyboard), settings.autoOpenKeyboard, callbacks.onAutoOpenKeyboardChange)

            Section(R.string.settings_section_appearance)
            Label(R.string.settings_theme)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = settings.themeMode == mode,
                        onClick = { callbacks.onThemeModeChange(mode) },
                        label = {
                            Text(
                                stringResource(
                                    when (mode) {
                                        ThemeMode.System -> R.string.settings_theme_system
                                        ThemeMode.Light -> R.string.settings_theme_light
                                        ThemeMode.Dark -> R.string.settings_theme_dark
                                    },
                                ),
                            )
                        },
                    )
                }
            }

            Label(R.string.settings_icons)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconStyleMode.entries.forEach { mode ->
                    FilterChip(
                        selected = settings.iconStyle == mode,
                        onClick = { callbacks.onIconStyleChange(mode) },
                        label = {
                            Text(
                                stringResource(
                                    when (mode) {
                                        IconStyleMode.Original -> R.string.settings_icons_original
                                        IconStyleMode.Themed -> R.string.settings_icons_themed
                                        IconStyleMode.Grayscale -> R.string.settings_icons_grayscale
                                    },
                                ),
                            )
                        },
                    )
                }
            }

            Label(R.string.settings_typeface)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TypefaceChoice.entries.forEach { choice ->
                    FilterChip(
                        selected = settings.typeface == choice,
                        onClick = { callbacks.onTypefaceChange(choice) },
                        label = {
                            // Each name is drawn in its own font so the choice previews itself.
                            Text(
                                stringResource(
                                    when (choice) {
                                        TypefaceChoice.System -> R.string.settings_typeface_system
                                        TypefaceChoice.Condensed -> R.string.settings_typeface_condensed
                                        TypefaceChoice.Serif -> R.string.settings_typeface_serif
                                        TypefaceChoice.Monospace -> R.string.settings_typeface_monospace
                                        TypefaceChoice.Cursive -> R.string.settings_typeface_cursive
                                        TypefaceChoice.Casual -> R.string.settings_typeface_casual
                                        TypefaceChoice.Vt323 -> R.string.settings_typeface_vt323
                                        TypefaceChoice.PlexMono -> R.string.settings_typeface_plex_mono
                                        TypefaceChoice.SpaceMono -> R.string.settings_typeface_space_mono
                                        TypefaceChoice.JetBrainsMono -> R.string.settings_typeface_jetbrains_mono
                                        TypefaceChoice.Inter -> R.string.settings_typeface_inter
                                        TypefaceChoice.Atkinson -> R.string.settings_typeface_atkinson
                                    },
                                ),
                                fontFamily = choice.fontFamily(),
                                // The theme already scales text for the selected font; this keeps each name at its own size.
                                fontSize = 14.sp * (choice.sizeAdjust() / settings.typeface.sizeAdjust()),
                            )
                        },
                    )
                }
            }
            val textScale = settings.textScalePercent
            StepperRow(
                label = stringResource(R.string.settings_text_size, textScale),
                value = null,
                canDecrease = textScale > MIN_TEXT_SCALE_PERCENT,
                canIncrease = textScale < MAX_TEXT_SCALE_PERCENT,
                onChange = { callbacks.onTextScaleChange(textScale + it * TEXT_SCALE_STEP) },
            )

            // FR-029: a solid wallpaper in the theme's colour hides the system's go-home flash.
            val themeColor = MaterialTheme.colorScheme.background
            val isDarkTheme = themeColor.luminance() < 0.5f
            var confirmWallpaper by remember { mutableStateOf(false) }
            TextButton(onClick = { confirmWallpaper = true }) {
                Text(stringResource(if (isDarkTheme) R.string.settings_wallpaper_black else R.string.settings_wallpaper_white))
            }
            Muted(R.string.settings_wallpaper_hint)
            if (confirmWallpaper) {
                AlertDialog(
                    onDismissRequest = { confirmWallpaper = false },
                    title = { Text(stringResource(R.string.wallpaper_confirm_title)) },
                    text = { Text(stringResource(R.string.wallpaper_confirm_body)) },
                    confirmButton = {
                        TextButton(onClick = { confirmWallpaper = false; callbacks.onSetWallpaper(themeColor.toArgb()) }) {
                            Text(stringResource(R.string.wallpaper_confirm_ok))
                        }
                    },
                    dismissButton = { TextButton(onClick = { confirmWallpaper = false }) { Text(stringResource(R.string.backup_import_cancel)) } },
                )
            }
            state.wallpaperResult?.let { ok ->
                AlertDialog(
                    onDismissRequest = callbacks.onDismissWallpaperResult,
                    text = { Text(stringResource(if (ok) R.string.wallpaper_done else R.string.wallpaper_failed)) },
                    confirmButton = { TextButton(onClick = callbacks.onDismissWallpaperResult) { Text(stringResource(R.string.backup_ok)) } },
                )
            }

            Section(R.string.settings_dnd)
            Label(R.string.settings_dnd_mode)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DndMode.entries.forEach { mode ->
                    FilterChip(
                        selected = settings.dndMode == mode,
                        onClick = { callbacks.onDndModeChange(mode) },
                        label = { Text(dndModeLabel(mode)) },
                    )
                }
            }
            Label(R.string.settings_dnd_placement)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = settings.dndPlacement == DndPlacement.Top,
                    onClick = { callbacks.onDndPlacementChange(DndPlacement.Top) },
                    label = { Text(stringResource(R.string.settings_dnd_top)) },
                )
                FilterChip(
                    selected = settings.dndPlacement == DndPlacement.Bottom,
                    onClick = { callbacks.onDndPlacementChange(DndPlacement.Bottom) },
                    label = { Text(stringResource(R.string.settings_dnd_bottom)) },
                )
            }
            val context = LocalContext.current
            StatusRow(
                text = stringResource(if (state.dndStatus.hasAccess) R.string.settings_dnd_access_granted else R.string.settings_dnd_access_needed),
                actionLabel = if (state.dndStatus.hasAccess) null else stringResource(R.string.settings_dnd_grant),
                onAction = { context.startActivity(Intent(android.provider.Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)) },
            )
            StatusRow(
                text = stringResource(if (state.dndTimersExact) R.string.settings_dnd_timer_exact else R.string.settings_dnd_timer_approx),
                actionLabel = if (state.dndTimersExact) null else stringResource(R.string.dnd_exact_allow),
                onAction = { runCatching { context.startActivity(exactAlarmSettingsIntent(context.packageName)) } },
            )

            Section(R.string.settings_widgets)
            val cap = settings.widgetHeightCapPercent
            StepperRow(
                label = stringResource(R.string.settings_widget_cap, cap),
                value = null,
                canDecrease = cap > MIN_WIDGET_CAP_PERCENT,
                canIncrease = cap < MAX_WIDGET_CAP_PERCENT,
                onChange = { callbacks.onWidgetCapChange(cap + it * WIDGET_CAP_STEP) },
            )
            if (state.widgets.isEmpty()) Muted(R.string.settings_no_widgets)
            state.widgets.forEach { widget ->
                Row(modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(widget.label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    TextButton(onClick = { callbacks.onReplaceWidget(widget.slot) }) { Text(stringResource(R.string.menu_replace)) }
                    TextButton(onClick = { callbacks.onRemoveWidget(widget.slot) }) { Text(stringResource(R.string.settings_remove)) }
                }
                if (widget.resizable) {
                    var pending by remember(widget.widgetId, widget.heightDp) { mutableFloatStateOf(widget.heightDp.toFloat()) }
                    Text(
                        stringResource(R.string.settings_widget_height, pending.toInt()),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                    )
                    Slider(
                        value = pending,
                        onValueChange = { pending = it },
                        onValueChangeFinished = { callbacks.onWidgetHeightChange(widget.slot, pending.toInt()) },
                        valueRange = widget.minHeightDp.toFloat()..widget.maxHeightDp.toFloat(),
                    )
                }
            }
            if (state.canAddWidget) TextButton(onClick = callbacks.onAddWidget) { Text(stringResource(R.string.menu_add_widget)) }

            Section(R.string.settings_hidden_apps)
            if (state.hiddenApps.isEmpty()) Muted(R.string.settings_no_hidden_apps)
        }
        items(state.hiddenApps, key = { it.key }) { app ->
            Row(modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                AppIcon(app, iconCache, size = 40.dp)
                Spacer(Modifier.width(16.dp))
                Text(app.label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                TextButton(onClick = { callbacks.onUnhide(app) }) { Text(stringResource(R.string.settings_unhide)) }
            }
        }
        item {
            Section(R.string.settings_section_backup)
            Muted(R.string.settings_backup_hint)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = callbacks.onExport) { Text(stringResource(R.string.settings_export)) }
                TextButton(onClick = callbacks.onImport) { Text(stringResource(R.string.settings_import)) }
            }

            Section(R.string.settings_section_about)
            TextButton(onClick = callbacks.onOpenLicences) { Text(stringResource(R.string.settings_licences)) }
        }
    }

    gestureDialog?.let { gesture ->
        GestureActionDialog(
            gesture = gesture,
            current = settings.gestures.getValue(gesture),
            appLabel = state.appLabel,
            onPick = { callbacks.onGestureChange(gesture, it); gestureDialog = null },
            onChooseApp = { callbacks.onGestureChooseApp(gesture); gestureDialog = null },
            onDismiss = { gestureDialog = null },
        )
    }
    if (state.importPending) {
        AlertDialog(
            onDismissRequest = callbacks.onCancelImport,
            title = { Text(stringResource(R.string.backup_import_title)) },
            text = { Text(stringResource(R.string.backup_import_body)) },
            confirmButton = { TextButton(onClick = callbacks.onConfirmImport) { Text(stringResource(R.string.backup_import_confirm)) } },
            dismissButton = { TextButton(onClick = callbacks.onCancelImport) { Text(stringResource(R.string.backup_import_cancel)) } },
        )
    }
    state.backupMessage?.let { message ->
        AlertDialog(
            onDismissRequest = callbacks.onDismissBackupMessage,
            text = { Text(stringResource(backupMessageText(message))) },
            confirmButton = { TextButton(onClick = callbacks.onDismissBackupMessage) { Text(stringResource(R.string.backup_ok)) } },
        )
    }
}

private const val WIDGET_CAP_STEP = 10
private const val TEXT_SCALE_STEP = 10
private const val CLOCK_SCALE_STEP = 10

private fun backupMessageText(message: BackupMessage): Int = when (message) {
    BackupMessage.Exported -> R.string.backup_exported
    BackupMessage.Imported -> R.string.backup_imported
    BackupMessage.NotJson -> R.string.backup_not_json
    BackupMessage.NotAthenaBackup -> R.string.backup_not_athena
    BackupMessage.NewerVersion -> R.string.backup_newer_version
    BackupMessage.CouldNotRead -> R.string.backup_could_not_read
    BackupMessage.CouldNotWrite -> R.string.backup_could_not_write
}

@Composable
private fun gestureLabel(gesture: Gesture): String = stringResource(
    when (gesture) {
        Gesture.SwipeUp -> R.string.gesture_swipe_up
        Gesture.SwipeDown -> R.string.gesture_swipe_down
        Gesture.SwipeLeft -> R.string.gesture_swipe_left
        Gesture.SwipeRight -> R.string.gesture_swipe_right
        Gesture.DoubleTap -> R.string.gesture_double_tap
    },
)

@Composable
private fun gestureActionLabel(action: GestureAction, appLabel: (String) -> String?): String = when (action) {
    GestureAction.None -> stringResource(R.string.gesture_action_none)
    GestureAction.OpenSearch -> stringResource(R.string.gesture_action_search)
    GestureAction.OpenDrawer -> stringResource(R.string.gesture_action_drawer)
    is GestureAction.OpenApp -> appLabel(action.appKey)?.let { stringResource(R.string.gesture_action_app, it) }
        ?: stringResource(R.string.gesture_action_app_missing)
}

/** FR-050: choose what a gesture does; "Open an app" continues in the app picker. */
@Composable
private fun GestureActionDialog(
    gesture: Gesture,
    current: GestureAction,
    appLabel: (String) -> String?,
    onPick: (GestureAction) -> Unit,
    onChooseApp: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(gestureLabel(gesture)) },
        text = {
            Column {
                ChoiceRow(stringResource(R.string.gesture_action_none), current == GestureAction.None) { onPick(GestureAction.None) }
                ChoiceRow(stringResource(R.string.gesture_action_search), current == GestureAction.OpenSearch) { onPick(GestureAction.OpenSearch) }
                ChoiceRow(stringResource(R.string.gesture_action_drawer), current == GestureAction.OpenDrawer) { onPick(GestureAction.OpenDrawer) }
                val appText = (current as? GestureAction.OpenApp)?.let { action ->
                    appLabel(action.appKey)?.let { stringResource(R.string.gesture_action_app, it) }
                } ?: stringResource(R.string.gesture_action_app_choose)
                ChoiceRow(appText, current is GestureAction.OpenApp, onChooseApp)
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.dnd_dialog_cancel)) } },
    )
}

@Composable
private fun ChoiceRow(text: String, selected: Boolean, onSelect: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(selected = selected, role = Role.RadioButton, onClick = onSelect),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(text, modifier = Modifier.padding(start = 12.dp))
    }
}

@Composable
private fun Section(titleRes: Int) {
    Spacer(Modifier.height(32.dp))
    Text(stringResource(titleRes), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun Label(textRes: Int) {
    Text(stringResource(textRes), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
}

@Composable
private fun Muted(textRes: Int) {
    Text(stringResource(textRes), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f))
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.Switch) { onChange(!checked) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun GestureRow(label: String, value: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f))
    }
}

@Composable
private fun StatusRow(text: String, actionLabel: String?, onAction: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        if (actionLabel != null) TextButton(onClick = onAction) { Text(actionLabel) }
    }
}

/** A − value + control; [value] is null when the label already shows the number. */
@Composable
private fun StepperRow(label: String, value: String?, canDecrease: Boolean, canIncrease: Boolean, onChange: (Int) -> Unit) {
    Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 4.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = { onChange(-1) }, enabled = canDecrease) { Text("−", style = MaterialTheme.typography.headlineSmall) }
        if (value != null) {
            Text(value, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.width(32.dp), textAlign = TextAlign.Center)
        }
        TextButton(onClick = { onChange(1) }, enabled = canIncrease) { Text("+", style = MaterialTheme.typography.headlineSmall) }
    }
}
