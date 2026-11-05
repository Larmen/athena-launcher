package se.anders.athenalauncher.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import se.anders.athenalauncher.R
import se.anders.athenalauncher.data.apps.AppInfo
import se.anders.athenalauncher.data.apps.IconCache

/**
 * Shared row for search results and the drawer: icon + label, launches on tap only.
 * Long-press opens the app menu: App info, Uninstall, Hide (FR-012).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppRow(
    app: AppInfo,
    iconCache: IconCache,
    onClick: () -> Unit,
    onAppInfo: () -> Unit,
    onUninstall: () -> Unit,
    onHide: () -> Unit,
    modifier: Modifier = Modifier,
    extraMenu: List<MenuEntry> = emptyList(),
    centered: Boolean = false,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .combinedClickable(
                    role = Role.Button,
                    onLongClickLabel = stringResource(R.string.a11y_more_options),
                    onClick = onClick,
                    onLongClick = { menuOpen = true },
                )
                .padding(horizontal = 32.dp),
            horizontalArrangement = if (centered) Arrangement.Center else Arrangement.Start,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppIcon(app, iconCache, size = 40.dp)
            Spacer(Modifier.width(16.dp))
            Text(
                text = app.label,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            extraMenu.forEach { entry ->
                DropdownMenuItem(
                    text = { Text(entry.label) },
                    onClick = { menuOpen = false; entry.onClick() },
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.menu_app_info)) },
                onClick = { menuOpen = false; onAppInfo() },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.menu_uninstall)) },
                onClick = { menuOpen = false; onUninstall() },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.menu_hide)) },
                onClick = { menuOpen = false; onHide() },
            )
        }
    }
}

/** Loads the icon off the main thread; shows blank space until it is ready (FR-025). */
@Composable
fun AppIcon(app: AppInfo, iconCache: IconCache, size: Dp, modifier: Modifier = Modifier) {
    val sizePx = with(LocalDensity.current) { size.roundToPx() }
    val styleId = iconCache.styleId
    val bitmap: ImageBitmap? by produceState(iconCache.peek(app, sizePx), app.key, sizePx, styleId) {
        // Re-runs when the icon style changes; keep showing the old icon until the new one is ready.
        value = iconCache.peek(app, sizePx) ?: withContext(Dispatchers.Default) { iconCache.load(app, sizePx) } ?: value
    }
    val image = bitmap
    if (image != null) {
        Image(bitmap = image, contentDescription = null, modifier = modifier.size(size))
    } else {
        Spacer(modifier.size(size))
    }
}
