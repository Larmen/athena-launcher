package se.anders.athenalauncher.ui.licences

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import se.anders.athenalauncher.R
import se.anders.athenalauncher.data.licences.Licence
import se.anders.athenalauncher.data.licences.Licences
import se.anders.athenalauncher.data.licences.reflow

/** FR-062: what is inside the app and under which licence; tap an entry for the full text. */
@Composable
fun LicencesScreen(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    var openName by rememberSaveable { mutableStateOf<String?>(null) }
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding(),
        contentPadding = PaddingValues(horizontal = 32.dp, vertical = 24.dp),
    ) {
        item {
            Text(stringResource(R.string.licences_title), style = MaterialTheme.typography.headlineMedium)
            Text(
                stringResource(R.string.licences_intro),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                modifier = Modifier.padding(top = 8.dp, bottom = 16.dp),
            )
        }
        items(Licences.all, key = { it.name }) { licence ->
            val open = openName == licence.name
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clickable(role = Role.Button) { openName = if (open) null else licence.name }
                    .padding(vertical = 12.dp),
            ) {
                Text(licence.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    "${licence.copyright} · ${licence.licenceName}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                )
                if (open) LicenceText(licence)
            }
        }
    }
}

@Composable
private fun LicenceText(licence: Licence) {
    val context = LocalContext.current
    val text by produceState<String?>(null, licence) {
        value = withContext(Dispatchers.IO) {
            runCatching { context.assets.open("licenses/${licence.assetFile}").bufferedReader().use { reflow(it.readText()) } }
                .getOrNull()
        }
    }
    Text(
        text = text ?: "",
        style = MaterialTheme.typography.bodySmall,
        modifier = Modifier.padding(top = 12.dp),
    )
}
