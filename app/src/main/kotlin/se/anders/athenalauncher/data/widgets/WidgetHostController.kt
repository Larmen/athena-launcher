package se.anders.athenalauncher.data.widgets

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent

/** Thin wrapper around [AppWidgetHost] / [AppWidgetManager] (plan §3.3). */
class WidgetHostController(context: Context) {
    private val appContext = context.applicationContext
    val host = AppWidgetHost(appContext, HOST_ID)
    private val manager = AppWidgetManager.getInstance(appContext)

    /** Call from onStart/onStop so hosted widgets receive updates only while visible. */
    fun startListening() {
        try {
            host.startListening()
        } catch (_: RuntimeException) {
            // Seen on some devices when the widget service is unavailable; widgets simply won't update.
        }
    }

    fun stopListening() {
        try {
            host.stopListening()
        } catch (_: RuntimeException) {
        }
    }

    fun providers(): List<AppWidgetProviderInfo> = manager.installedProviders

    fun info(widgetId: Int): AppWidgetProviderInfo? = manager.getAppWidgetInfo(widgetId)

    fun label(widgetId: Int): String? = info(widgetId)?.loadLabel(appContext.packageManager)

    /** Vertical size limits for a placed widget, in dp (FR-032, FR-034). */
    class HeightSpec(val minDp: Int, val maxDp: Int, val defaultDp: Int, val resizable: Boolean)

    /** [capFraction] is the share of the screen height the widgets may use together (FR-034, a setting). */
    fun heightSpec(widgetId: Int, capFraction: Float = MAX_HEIGHT_FRACTION): HeightSpec? {
        val info = info(widgetId) ?: return null
        val metrics = appContext.resources.displayMetrics
        val density = metrics.density
        val capDp = (metrics.heightPixels / density * capFraction).toInt()
        fun dp(px: Int) = Math.ceil(px / density.toDouble()).toInt()
        val minPx = if (info.minResizeHeight > 0) info.minResizeHeight else info.minHeight
        val resizable = info.resizeMode and AppWidgetProviderInfo.RESIZE_VERTICAL != 0
        // The declared minimum is the least a widget can work in. Launchers give even a 1-row widget about a cell,
        // and some draw nothing at the bare minimum (a 4x1 player showed only a grey strip), so never go below one cell.
        val default = maxOf(dp(info.minHeight), CELL_HEIGHT_DP).coerceAtMost(capDp)
        val min = if (resizable) dp(minPx).coerceIn(1, default) else default
        val max = if (resizable) (if (info.maxResizeHeight > 0) dp(info.maxResizeHeight) else capDp).coerceIn(default, capDp) else default
        return HeightSpec(min, max, default, resizable && max > min)
    }

    fun allocateId(): Int = host.allocateAppWidgetId()

    fun deleteId(widgetId: Int) = host.deleteAppWidgetId(widgetId)

    /** True if the widget could be bound without asking the user. */
    fun bindIfAllowed(widgetId: Int, provider: ComponentName): Boolean =
        manager.bindAppWidgetIdIfAllowed(widgetId, provider)

    /** System consent screen shown when [bindIfAllowed] returns false. */
    fun bindIntent(widgetId: Int, provider: ComponentName): Intent =
        Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, provider)

    fun createView(context: Context, widgetId: Int): AppWidgetHostView? {
        val info = info(widgetId) ?: return null
        return host.createView(context, widgetId, info)
    }

    private companion object {
        const val HOST_ID = 1024
        const val MAX_HEIGHT_FRACTION = 0.4f

        /** About the height a launcher gives one grid row; the least we give any widget. */
        const val CELL_HEIGHT_DP = 72
    }
}
