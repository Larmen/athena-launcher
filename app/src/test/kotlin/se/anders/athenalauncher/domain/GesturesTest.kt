package se.anders.athenalauncher.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GesturesTest {
    // --- classifySwipe (FR-050)

    private val min = 100f

    @Test fun clearSwipesInEachDirection() {
        assertEquals(Gesture.SwipeRight, classifySwipe(200f, 10f, min))
        assertEquals(Gesture.SwipeLeft, classifySwipe(-200f, -10f, min))
        assertEquals(Gesture.SwipeDown, classifySwipe(10f, 200f, min))
        assertEquals(Gesture.SwipeUp, classifySwipe(-10f, -200f, min))
    }

    @Test fun tooShortIsNotASwipe() {
        assertNull(classifySwipe(99f, 0f, min))
        assertNull(classifySwipe(0f, -50f, min))
        assertNull(classifySwipe(0f, 0f, min))
    }

    @Test fun exactlyTheMinimumCounts() = assertEquals(Gesture.SwipeLeft, classifySwipe(-100f, 0f, min))

    @Test fun diagonalDragsAreIgnored() {
        assertNull(classifySwipe(150f, 150f, min))
        assertNull(classifySwipe(200f, 140f, min)) // 200 < 1.5 * 140
    }

    @Test fun anAxisWithEnoughMarginWins() = assertEquals(Gesture.SwipeRight, classifySwipe(210f, 140f, min)) // 210 >= 1.5 * 140

    // --- DoubleTapDetector

    @Test fun twoQuickTapsInTheSamePlaceAreADoubleTap() {
        val d = DoubleTapDetector(timeoutMillis = 300, slopPx = 40f)
        assertFalse(d.onTap(1000, 100f, 100f))
        assertTrue(d.onTap(1200, 110f, 95f))
    }

    @Test fun aSlowSecondTapIsANewFirstTap() {
        val d = DoubleTapDetector(300, 40f)
        assertFalse(d.onTap(1000, 100f, 100f))
        assertFalse(d.onTap(1400, 100f, 100f))
        assertTrue("the slow tap became the first of a new pair", d.onTap(1600, 100f, 100f))
    }

    @Test fun tapsFarApartAreNotADoubleTap() {
        val d = DoubleTapDetector(300, 40f)
        assertFalse(d.onTap(1000, 100f, 100f))
        assertFalse(d.onTap(1100, 400f, 100f))
    }

    @Test fun aThirdTapStartsOver() {
        val d = DoubleTapDetector(300, 40f)
        d.onTap(1000, 0f, 0f)
        assertTrue(d.onTap(1100, 0f, 0f))
        assertFalse(d.onTap(1200, 0f, 0f))
    }

    @Test fun resetForgetsAPendingFirstTap() {
        val d = DoubleTapDetector(300, 40f)
        d.onTap(1000, 0f, 0f)
        d.reset()
        assertFalse(d.onTap(1100, 0f, 0f))
    }

    @Test fun theVeryFirstTapAtTimeZeroIsHandled() {
        val d = DoubleTapDetector(300, 40f)
        assertFalse(d.onTap(0, 0f, 0f))
        assertTrue(d.onTap(100, 0f, 0f))
    }

    // --- action encoding

    @Test fun actionsRoundTrip() {
        listOf(GestureAction.None, GestureAction.OpenSearch, GestureAction.OpenDrawer, GestureAction.OpenApp("a/b#0"))
            .forEach { assertEquals(it, GestureActions.decode(GestureActions.encode(it))) }
    }

    @Test fun appKeysWithOddCharactersSurvive() {
        val key = "com.x/com.x.Main\$Alias#10"
        assertEquals(GestureAction.OpenApp(key), GestureActions.decode(GestureActions.encode(GestureAction.OpenApp(key))))
    }

    @Test fun unknownOrEmptyEncodingsDecodeToNull() {
        assertNull(GestureActions.decode(null))
        assertNull(GestureActions.decode(""))
        assertNull(GestureActions.decode("shade"))
        assertNull(GestureActions.decode("app:"))
    }

    @Test fun everyGestureHasADefault() {
        assertEquals(Gesture.entries.toSet(), GestureActions.defaults.keys)
        assertEquals(GestureAction.OpenDrawer, GestureActions.defaults[Gesture.SwipeUp])
        assertEquals(GestureAction.OpenSearch, GestureActions.defaults[Gesture.SwipeDown])
        assertEquals(GestureAction.None, GestureActions.defaults[Gesture.DoubleTap])
    }
}
