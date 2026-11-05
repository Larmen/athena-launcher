package se.anders.athenalauncher.ui.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import se.anders.athenalauncher.R
import se.anders.athenalauncher.data.apps.AppInfo
import se.anders.athenalauncher.data.apps.IconCache
import se.anders.athenalauncher.data.settings.HomeAlignment
import se.anders.athenalauncher.ui.components.AppActions
import se.anders.athenalauncher.ui.components.AppRow
import se.anders.athenalauncher.ui.components.MenuEntry

/** One favourite slot; [app] is null when the slot is empty or its app is gone (FR-010). */
data class FavouriteSlot(val index: Int, val app: AppInfo?)

/** FR-010 / FR-012 / FR-013: favourites as icon + label rows with a Replace/Remove long-press menu. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FavouritesList(
    slots: List<FavouriteSlot>,
    alignment: HomeAlignment,
    iconCache: IconCache,
    actions: AppActions,
    onLaunch: (AppInfo) -> Unit,
    onPick: (slot: Int) -> Unit,
    onRemove: (slot: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val centered = alignment == HomeAlignment.Center
    val replace = stringResource(R.string.menu_replace)
    val remove = stringResource(R.string.menu_remove)
    Column(modifier = modifier) {
        slots.forEach { slot ->
            val app = slot.app
            if (app != null) {
                AppRow(
                    app = app,
                    iconCache = iconCache,
                    onClick = { onLaunch(app) },
                    onAppInfo = { actions.onAppInfo(app) },
                    onUninstall = { actions.onUninstall(app) },
                    onHide = { actions.onHide(app) },
                    centered = centered,
                    extraMenu = listOf(
                        MenuEntry(replace) { onPick(slot.index) },
                        MenuEntry(remove) { onRemove(slot.index) },
                    ),
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .combinedClickable(role = Role.Button, onClick = { onPick(slot.index) })
                        .padding(horizontal = 32.dp),
                    horizontalArrangement = if (centered) Arrangement.Center else Arrangement.Start,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.home_choose_app),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                    )
                }
            }
        }
    }
}
