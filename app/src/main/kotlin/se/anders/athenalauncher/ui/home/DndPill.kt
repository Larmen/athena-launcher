package se.anders.athenalauncher.ui.home

import android.content.Intent
import android.provider.Settings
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import se.anders.athenalauncher.R
import se.anders.athenalauncher.data.settings.DndPlacement
import se.anders.athenalauncher.domain.DndMode
import se.anders.athenalauncher.domain.DndStatus

/** Everything the home screen needs to draw the DND control. */
class DndUiState(
    val status: DndStatus,
    /** The mode a tap turns on. */
    val selectedMode: DndMode,
    val placement: DndPlacement,
    /** Athena's turn-off left Do Not Disturb on because something else keeps it on. */
    val stillOnElsewhere: Boolean = false,
)

class DndActions(
    val onToggle: () -> Unit,
    val onStart: (DndMode) -> Unit,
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

/**
 * FR-040: a small pill that is outlined when off, filled when on, and says what to do when access is missing.
 * Tap toggles (FR-041), long-press opens the mode dialog (FR-042); without access both explain why (FR-044).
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
        else -> stringResource(R.string.dnd_pill_on, dndModeLabel(status.mode))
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
            onStart = { mode -> showOptionsDialog = false; actions.onStart(mode) },
            onTurnOff = { showOptionsDialog = false; actions.onTurnOff() },
        )
    }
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

/** FR-042: pick the mode, then turn it on (or switch it off). */
@Composable
private fun DndOptionsDialog(
    state: DndUiState,
    onDismiss: () -> Unit,
    onStart: (DndMode) -> Unit,
    onTurnOff: () -> Unit,
) {
    var mode by remember { mutableStateOf(state.status.mode ?: state.selectedMode) }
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
            }
        },
        confirmButton = {
            TextButton(onClick = { onStart(mode) }) {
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
