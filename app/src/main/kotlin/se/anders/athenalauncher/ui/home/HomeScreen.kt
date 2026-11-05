package se.anders.athenalauncher.ui.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import se.anders.athenalauncher.R
import se.anders.athenalauncher.data.apps.AppInfo
import se.anders.athenalauncher.data.apps.IconCache
import se.anders.athenalauncher.data.settings.DndPlacement
import se.anders.athenalauncher.data.settings.HomeAlignment
import se.anders.athenalauncher.domain.Gesture
import se.anders.athenalauncher.data.widgets.WidgetHostController
import se.anders.athenalauncher.ui.components.AppActions

/**
 * Home: clock, favourites, and Search/All apps buttons (until gestures arrive in Phase 6).
 * Widgets (T4.5) and the DND pill (T5.2) land here. Long-press on empty space opens the home menu (FR-013).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    alignment: HomeAlignment,
    favourites: List<FavouriteSlot>,
    iconCache: IconCache,
    actions: AppActions,
    onLaunch: (AppInfo) -> Unit,
    onPickFavourite: (slot: Int) -> Unit,
    onRemoveFavourite: (slot: Int) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenDrawer: () -> Unit,
    onOpenSettings: () -> Unit,
    dnd: DndUiState,
    dndActions: DndActions,
    widgetSlots: List<Int?>,
    widgetHeights: List<Int?>,
    onReplaceWidget: (slot: Int) -> Unit,
    onRemoveWidget: (slot: Int) -> Unit,
    widgetHost: WidgetHostController,
    canAddWidget: Boolean,
    onAddWidget: () -> Unit,
    showButtons: Boolean,
    widgetCapPercent: Int,
    clockScalePercent: Int = 100,
    onGesture: (Gesture) -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    // Widgets scroll and handle their own touches, so swipes that start on one are not home gestures (plan §3.5).
    val widgetBounds = remember { mutableStateMapOf<Int, Rect>() }
    var origin by remember { mutableStateOf(Offset.Zero) }
    LaunchedEffect(widgetSlots) { widgetBounds.keys.retainAll { widgetSlots.getOrNull(it) != null } }
    // FR-014: solid white background for now (wallpaper support is deferred).
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
                onLongClickLabel = stringResource(R.string.a11y_home_menu),
                onLongClick = { menuOpen = true },
            )
            .onGloballyPositioned { origin = it.positionInWindow() }
            // After the clickable above: see homeGestures for why the order matters.
            .homeGestures(
                excluded = { widgetBounds.values.toList() },
                origin = { origin },
                onGesture = onGesture,
            )
            .safeDrawingPadding(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            val clockPadding = Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 48.dp)
            val clockAlignment = if (alignment == HomeAlignment.Center) Alignment.CenterHorizontally else Alignment.Start
            if (dnd.placement == DndPlacement.Top) {
                // FR-040: the control sits right under the clock and date. Beside a full-size time it does not fit.
                Column(modifier = clockPadding, horizontalAlignment = clockAlignment) {
                    ClockHeader(horizontalAlignment = clockAlignment, scalePercent = clockScalePercent)
                    DndPill(dnd, dndActions, Modifier.padding(top = 12.dp))
                }
            } else {
                ClockHeader(modifier = clockPadding, horizontalAlignment = clockAlignment, scalePercent = clockScalePercent)
            }
            // FR-034: the widgets together may use at most ~40 % of the screen height.
            val placedCount = widgetSlots.count { it != null }
            val maxPerWidget = (LocalConfiguration.current.screenHeightDp * widgetCapPercent / 100f / placedCount.coerceAtLeast(1)).dp
            widgetSlots.forEachIndexed { slot, id ->
                if (id != null) {
                    WidgetSlot(
                        widgetId = id,
                        controller = widgetHost,
                        heightDp = widgetHeights.getOrNull(slot),
                        maxHeight = maxPerWidget,
                        capFraction = widgetCapPercent / 100f,
                        onReplace = { onReplaceWidget(slot) },
                        onRemove = { onRemoveWidget(slot) },
                        modifier = Modifier
                            .padding(horizontal = 24.dp, vertical = 4.dp)
                            .onGloballyPositioned { widgetBounds[slot] = it.boundsInWindow() },
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            FavouritesList(
                slots = favourites,
                alignment = alignment,
                iconCache = iconCache,
                actions = actions,
                onLaunch = onLaunch,
                onPick = onPickFavourite,
                onRemove = onRemoveFavourite,
            )
            // The buttons are the way in without gestures, so they stay unless the user hides them (FR-060).
            if (showButtons || dnd.placement == DndPlacement.Bottom) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 24.dp),
                    horizontalArrangement = if (showButtons) Arrangement.SpaceBetween else Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (showButtons) {
                        TextButton(onClick = onOpenSearch) {
                            Text(stringResource(R.string.home_search), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                        }
                    }
                    if (dnd.placement == DndPlacement.Bottom) DndPill(dnd, dndActions)
                    if (showButtons) {
                        TextButton(onClick = onOpenDrawer) {
                            Text(stringResource(R.string.home_all_apps), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                        }
                    }
                }
            } else {
                Spacer(Modifier.height(24.dp))
            }
        }
        Box(modifier = Modifier.align(Alignment.Center)) {
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                if (canAddWidget) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.menu_add_widget)) },
                        onClick = { menuOpen = false; onAddWidget() },
                    )
                }
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.home_menu_settings)) },
                    onClick = { menuOpen = false; onOpenSettings() },
                )
            }
        }
    }
}
