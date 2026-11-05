package se.anders.athenalauncher.ui.home

import android.appwidget.AppWidgetHostView
import android.os.Bundle
import android.util.SizeF
import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import se.anders.athenalauncher.R
import se.anders.athenalauncher.data.widgets.WidgetHostController

/**
 * Hosts one AppWidget (FR-030). Height is the user's choice or the widget's default, within the provider's
 * limits and capped at [maxHeight] (FR-032, FR-034); the real size is reported to the widget (plan §3.3).
 * Long-press opens Replace/Remove: the widget would otherwise swallow it, so it is intercepted first.
 */
@Composable
fun WidgetSlot(
    widgetId: Int,
    controller: WidgetHostController,
    heightDp: Int?,
    maxHeight: Dp,
    capFraction: Float = 0.4f,
    onReplace: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spec = remember(widgetId, capFraction) { controller.heightSpec(widgetId, capFraction) } ?: return
    val density = LocalDensity.current
    val height = (heightDp ?: spec.defaultDp).coerceIn(spec.minDp, spec.maxDp).dp.coerceAtMost(maxHeight)
    var size by remember { mutableStateOf(IntSize.Zero) }
    var menuOpen by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxWidth().height(height).interceptLongPress { menuOpen = true }) {
        AndroidView(
            factory = { context -> controller.createView(context, widgetId) ?: View(context) },
            modifier = Modifier.fillMaxWidth().height(height).onSizeChanged { size = it },
            update = { view ->
                if (view is AppWidgetHostView && size != IntSize.Zero) {
                    val w = with(density) { size.width.toDp().value }
                    val h = with(density) { size.height.toDp().value }
                    view.updateAppWidgetSize(Bundle(), listOf(SizeF(w, h)))
                }
            },
        )
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.menu_replace)) },
                onClick = { menuOpen = false; onReplace() },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.menu_remove)) },
                onClick = { menuOpen = false; onRemove() },
            )
        }
    }
}
