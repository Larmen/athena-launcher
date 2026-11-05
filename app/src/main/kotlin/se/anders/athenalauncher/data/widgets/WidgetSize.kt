package se.anders.athenalauncher.data.widgets

import android.appwidget.AppWidgetProviderInfo

/** A widget's size in home-screen grid cells, as a provider declares it (FR-031). */
data class GridSize(val columns: Int, val rows: Int) {
    override fun toString() = "$columns×$rows"
}

/**
 * Cells needed for [sizeDp]. Android's rule of thumb is a cell of about 70 dp minus 30 dp of
 * padding, so n cells are about 70n − 30 dp.
 */
internal fun cellsForDp(sizeDp: Int): Int = ((sizeDp + 30 + 69) / 70).coerceAtLeast(1)

/** Uses the provider's own target cell size when it declares one, else derives it from its minimum size. */
internal fun gridSizeOf(targetCols: Int, targetRows: Int, minWidthDp: Int, minHeightDp: Int): GridSize =
    GridSize(
        columns = if (targetCols > 0) targetCols else cellsForDp(minWidthDp),
        rows = if (targetRows > 0) targetRows else cellsForDp(minHeightDp),
    )

fun AppWidgetProviderInfo.gridSize(density: Float): GridSize = gridSizeOf(
    targetCols = targetCellWidth,
    targetRows = targetCellHeight,
    minWidthDp = Math.ceil(minWidth / density.toDouble()).toInt(),
    minHeightDp = Math.ceil(minHeight / density.toDouble()).toInt(),
)
