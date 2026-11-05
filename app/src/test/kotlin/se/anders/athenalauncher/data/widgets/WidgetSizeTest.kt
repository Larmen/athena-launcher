package se.anders.athenalauncher.data.widgets

import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetSizeTest {
    @Test fun cellsFollowSeventyMinusThirty() {
        assertEquals(1, cellsForDp(40))
        assertEquals(2, cellsForDp(110))
        assertEquals(3, cellsForDp(180))
        assertEquals(4, cellsForDp(250))
        assertEquals(3, cellsForDp(111))
        assertEquals(1, cellsForDp(0))
    }

    @Test fun declaredTargetWins() {
        assertEquals(GridSize(4, 2), gridSizeOf(4, 2, 40, 40))
    }

    @Test fun fallsBackToMinimumSize() {
        assertEquals(GridSize(4, 1), gridSizeOf(0, 0, 250, 40))
        assertEquals("4×2", gridSizeOf(0, 0, 250, 110).toString())
    }
}
