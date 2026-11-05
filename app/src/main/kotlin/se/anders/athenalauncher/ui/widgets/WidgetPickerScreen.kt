package se.anders.athenalauncher.ui.widgets

import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import se.anders.athenalauncher.R
import se.anders.athenalauncher.data.widgets.GridSize
import se.anders.athenalauncher.data.widgets.WidgetHostController
import se.anders.athenalauncher.data.widgets.gridSize

private class PickerItem(
    val info: AppWidgetProviderInfo,
    val label: String,
    val appLabel: String,
    val preview: ImageBitmap?,
    val size: GridSize,
)

private const val PREVIEW_MAX_PX = 240

/** Provider preview scaled down so the whole list stays cheap; null when the provider has none. */
private fun loadPreview(context: Context, info: AppWidgetProviderInfo): ImageBitmap? {
    val drawable = info.loadPreviewImage(context, 0) ?: return null
    val w = drawable.intrinsicWidth.takeIf { it > 0 } ?: return null
    val h = drawable.intrinsicHeight.takeIf { it > 0 } ?: return null
    val scale = minOf(1f, PREVIEW_MAX_PX / maxOf(w, h).toFloat())
    return runCatching { drawable.toBitmap((w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1)).asImageBitmap() }
        .getOrNull()
}

private fun loadItems(context: Context, controller: WidgetHostController): List<PickerItem> {
    val pm = context.packageManager
    val density = context.resources.displayMetrics.density
    return controller.providers()
        .map { info ->
            val appLabel = runCatching { pm.getApplicationInfo(info.provider.packageName, 0).loadLabel(pm).toString() }
                .getOrDefault(info.provider.packageName)
            PickerItem(info, info.loadLabel(pm), appLabel, loadPreview(context, info), info.gridSize(density))
        }
        .sortedWith(compareBy({ it.appLabel.lowercase() }, { it.label.lowercase() }))
}

/** FR-031: our own picker, built from [WidgetHostController.providers]. */
@Composable
fun WidgetPickerScreen(
    controller: WidgetHostController,
    onPick: (AppWidgetProviderInfo) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val items by produceState<List<PickerItem>>(emptyList()) {
        value = withContext(Dispatchers.Default) { loadItems(context, controller) }
    }
    LazyColumn(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding()) {
        item {
            Text(
                text = stringResource(R.string.widget_picker_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(horizontal = 32.dp, vertical = 24.dp),
            )
        }
        items(items, key = { it.info.provider.flattenToString() }) { item ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onPick(item.info) }
                    .padding(horizontal = 32.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.size(96.dp), contentAlignment = Alignment.Center) {
                    item.preview?.let { Image(bitmap = it, contentDescription = null, modifier = Modifier.size(96.dp)) }
                }
                Spacer(Modifier.width(16.dp))
                Column {
                    Text(item.label, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                    Text(
                        "${item.size} · ${item.appLabel}",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                    )
                }
            }
        }
    }
}
