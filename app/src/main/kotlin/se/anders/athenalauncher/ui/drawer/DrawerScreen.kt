package se.anders.athenalauncher.ui.drawer

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import se.anders.athenalauncher.data.apps.AppInfo
import se.anders.athenalauncher.data.apps.IconCache
import se.anders.athenalauncher.ui.components.AppActions
import se.anders.athenalauncher.ui.components.AppRow

/** FR-022: scrollable alphabetical list of all apps, using the same row as search. */
@Composable
fun DrawerScreen(
    apps: List<AppInfo>,
    iconCache: IconCache,
    onLaunch: (AppInfo) -> Unit,
    actions: AppActions,
    onBack: () -> Unit,
    title: String? = null,
) {
    BackHandler(onBack = onBack)
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding(),
    ) {
        if (title != null) {
            item {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = 32.dp, vertical = 24.dp),
                )
            }
        }
        items(apps, key = { it.key }) { app ->
            AppRow(
                    app = app,
                    iconCache = iconCache,
                    onClick = { onLaunch(app) },
                    onAppInfo = { actions.onAppInfo(app) },
                    onUninstall = { actions.onUninstall(app) },
                    onHide = { actions.onHide(app) },
                )
        }
    }
}
