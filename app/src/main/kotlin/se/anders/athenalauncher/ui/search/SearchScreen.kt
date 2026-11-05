package se.anders.athenalauncher.ui.search

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import se.anders.athenalauncher.R
import se.anders.athenalauncher.data.apps.AppInfo
import se.anders.athenalauncher.data.apps.IconCache
import se.anders.athenalauncher.ui.components.AppActions
import se.anders.athenalauncher.ui.components.AppRow

/**
 * US2: results update per keystroke, keyboard opens automatically (FR-023). Nothing launches
 * automatically: the IME search action does nothing, apps open only on tap (FR-024).
 */
@Composable
fun SearchScreen(
    query: String,
    onQueryChange: (String) -> Unit,
    results: List<AppInfo>,
    iconCache: IconCache,
    onLaunch: (AppInfo) -> Unit,
    actions: AppActions,
    onBack: () -> Unit,
    autoOpenKeyboard: Boolean = true,
) {
    BackHandler(onBack = onBack)
    val searchLabel = stringResource(R.string.a11y_search_field)
    val focusRequester = remember { FocusRequester() }
    // FR-023 (setting): the keyboard opens by itself unless the user turned that off.
    LaunchedEffect(Unit) { if (autoOpenKeyboard) focusRequester.requestFocus() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .imePadding(),
    ) {
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            textStyle = MaterialTheme.typography.headlineSmall.copy(color = MaterialTheme.colorScheme.onBackground),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.onBackground),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { /* intentionally nothing: no auto-launch */ }),
            decorationBox = { inner ->
                Box {
                    if (query.isEmpty()) {
                        Text(
                            text = stringResource(R.string.search_hint),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                        )
                    }
                    inner()
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp, vertical = 24.dp)
                .focusRequester(focusRequester)
                .semantics { contentDescription = searchLabel },
        )
        if (query.isNotBlank() && results.isEmpty()) {
            Text(
                text = stringResource(R.string.search_no_results),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                modifier = Modifier.padding(horizontal = 32.dp),
            )
        }
        LazyColumn {
            items(results, key = { it.key }) { app ->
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
}
