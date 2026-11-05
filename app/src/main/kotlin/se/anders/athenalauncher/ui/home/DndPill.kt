package se.anders.athenalauncher.ui.home

import android.content.Intent
import android.provider.Settings
import android.text.format.DateFormat
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import se.anders.athenalauncher.R
import se.anders.athenalauncher.data.settings.DndPlacement
import se.anders.athenalauncher.domain.DndMode
import se.anders.athenalauncher.domain.DndStatus
import se.anders.athenalauncher.domain.DndTimerOption

/** Everything the home screen needs to draw the DND control. */
class DndUiState(
    val status: DndStatus,
    /** The mode a tap turns on. */
    val selectedMode: DndMode,
    val placement: DndPlacement,
    /** When a timed Do Not Disturb ends, epoch millis; 0 = no timer. */
    val timerEnd: Long,
    /** Athena's turn-off left Do Not Disturb on because something else keeps it on. */
    val stillOnElsewhere: Boolean = false,
    /** Timers end on time (exact-alarm access granted). */
    val timersExact: Boolean = true,
)

class DndActions(
    val onToggle: () -> Unit,
    val onStart: (DndMode, DndTimerOption) -> Unit,
    val onTurnOff: () -> Unit,
    val onDismissNotice: () -> Unit = {},
)

@Composable
fun dndModeLabel(mode: DndMode): String = stringResource(
    when (mode) {
        DndMode.Priority -> R.string.dnd_mode_priority
        DndMode.Alarms -> R.string.dnd_mode_alarms
        DndMode.Silence -> R.string.dnd_mode_silence
    },
)

@Composable
private fun timerLabel(option: DndTimerOption): String = stringResource(
    when (option) {
        DndTimerOption.Minutes30 -> R.string.dnd_timer_30_min
        DndTimerOption.Hour1 -> R.string.dnd_timer_1_hour
        DndTimerOption.TomorrowMorning -> R.string.dnd_timer_tomorrow
        DndTimerOption.UntilOff -> R.string.dnd_timer_until_off
    },
)

/**
 * FR-040: a small pill that is outlined when off, filled when on, and says what to do when access is missing.
 * Tap toggles (FR-041), long-press opens the mode/timer dialog (FR-042); without access both explain why (FR-044).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DndPill(state: DndUiState, actions: DndActions, modifier: Modifier = Modifier) {
    var showAccessDialog by remember { mutableStateOf(false) }
    var showOptionsDialog by remember { mutableStateOf(false) }
    val status = state.status

    val label = when {
        !status.hasAccess -> stringResource(R.string.dnd_pill_needs_access)
        status.mode == null -> stringResource(R.string.dnd_pill_off)
        else -> stringResource(R.string.dnd_pill_on, dndModeLabel(status.mode)) + timerSuffix(state.timerEnd)
    }
    val on = status.isOn
    val background = MaterialTheme.colorScheme.background
    val foreground = MaterialTheme.colorScheme.onBackground
    val shape = RoundedCornerShape(50)

    Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        color = if (on) background else foreground.copy(alpha = if (status.hasAccess) 1f else 0.6f),
        modifier = modifier
            .heightIn(min = 48.dp)
            .then(if (on) Modifier.background(foreground, shape) else Modifier.border(1.dp, foreground.copy(alpha = 0.5f), shape))
            .combinedClickable(
                role = Role.Button,
                onClick = { if (status.hasAccess) actions.onToggle() else showAccessDialog = true },
                onLongClick = { if (status.hasAccess) showOptionsDialog = true else showAccessDialog = true },
            )
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .semantics { contentDescription = label },
    )

    if (showAccessDialog) DndAccessDialog(onDismiss = { showAccessDialog = false })
    if (state.stillOnElsewhere) DndElsewhereDialog(onDismiss = actions.onDismissNotice)
    if (showOptionsDialog) {
        DndOptionsDialog(
            state = state,
            onDismiss = { showOptionsDialog = false },
            onStart = { mode, option -> showOptionsDialog = false; actions.onStart(mode, option) },
            onTurnOff = { showOptionsDialog = false; actions.onTurnOff() },
        )
    }
}

@Composable
private fun timerSuffix(timerEnd: Long): String {
    if (timerEnd <= 0) return ""
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val pattern = DateFormat.getBestDateTimePattern(locale, if (DateFormat.is24HourFormat(context)) "Hm" else "hm")
    val time = DateTimeFormatter.ofPattern(pattern, locale).format(Instant.ofEpochMilli(timerEnd).atZone(ZoneId.systemDefault()))
    return stringResource(R.string.dnd_pill_until, time)
}

/** FR-044: says why access is needed and opens the system page where the user grants it. */
@Composable
fun DndAccessDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dnd_access_title)) },
        text = { Text(stringResource(R.string.dnd_access_body)) },
        confirmButton = {
            TextButton(onClick = {
                onDismiss()
                context.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
            }) { Text(stringResource(R.string.dnd_access_open_settings)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.dnd_not_now)) } },
    )
}

/** Explains that timers may end late and offers the system page that fixes it (just in time, optional). */
@Composable
private fun ExactAlarmHint() {
    val context = LocalContext.current
    Column(modifier = Modifier.padding(top = 8.dp)) {
        Text(
            stringResource(R.string.dnd_exact_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(onClick = { runCatching { context.startActivity(exactAlarmSettingsIntent(context.packageName)) } }) {
            Text(stringResource(R.string.dnd_exact_allow))
        }
    }
}

/** The system page where the user allows Athena to schedule exact alarms. */
fun exactAlarmSettingsIntent(packageName: String): Intent =
    Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, android.net.Uri.parse("package:$packageName"))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

/** Shown when Athena cannot end a Do Not Disturb that another mode keeps on. */
@Composable
fun DndElsewhereDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dnd_elsewhere_title)) },
        text = { Text(stringResource(R.string.dnd_elsewhere_body)) },
        confirmButton = {
            TextButton(onClick = {
                onDismiss()
                // The page that lists Do Not Disturb modes; fall back silently if this device does not have it.
                runCatching { context.startActivity(Intent(DND_SETTINGS_ACTION).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }) { Text(stringResource(R.string.dnd_elsewhere_open_settings)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.dnd_elsewhere_ok)) } },
    )
}

private const val DND_SETTINGS_ACTION = "android.settings.ZEN_MODE_SETTINGS"

/** FR-042: pick the mode and how long it should last. */
@Composable
private fun DndOptionsDialog(
    state: DndUiState,
    onDismiss: () -> Unit,
    onStart: (DndMode, DndTimerOption) -> Unit,
    onTurnOff: () -> Unit,
) {
    var mode by remember { mutableStateOf(state.status.mode ?: state.selectedMode) }
    var option by remember { mutableStateOf(DndTimerOption.UntilOff) }
    val isOn = state.status.isOn

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (isOn) R.string.dnd_dialog_title_on else R.string.dnd_dialog_title)) },
        text = {
            Column {
                Text(stringResource(R.string.dnd_dialog_mode), style = MaterialTheme.typography.titleSmall)
                DndMode.entries.forEach { entry ->
                    ChoiceRow(dndModeLabel(entry), selected = mode == entry) { mode = entry }
                }
                Text(
                    stringResource(R.string.dnd_dialog_timer),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(top = 12.dp),
                )
                DndTimerOption.entries.forEach { entry ->
                    ChoiceRow(timerLabel(entry), selected = option == entry) { option = entry }
                }
                if (option != DndTimerOption.UntilOff && !state.timersExact) ExactAlarmHint()
            }
        },
        confirmButton = {
            TextButton(onClick = { onStart(mode, option) }) {
                Text(stringResource(if (isOn) R.string.dnd_dialog_apply else R.string.dnd_dialog_start))
            }
        },
        dismissButton = {
            if (isOn) {
                TextButton(onClick = onTurnOff) { Text(stringResource(R.string.dnd_dialog_turn_off)) }
            } else {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.dnd_dialog_cancel)) }
            }
        },
    )
}

@Composable
private fun ChoiceRow(text: String, selected: Boolean, onSelect: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(text, modifier = Modifier.padding(start = 12.dp))
    }
}
