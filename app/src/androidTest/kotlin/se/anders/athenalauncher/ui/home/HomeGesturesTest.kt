package se.anders.athenalauncher.ui.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.util.concurrent.CopyOnWriteArrayList
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import se.anders.athenalauncher.ComposeScenario
import se.anders.athenalauncher.TouchInjector
import se.anders.athenalauncher.domain.Gesture
import se.anders.athenalauncher.waitUntil

/**
 * The gesture modifier set up the way the home screen uses it: after a clickable that also handles long-press,
 * with an excluded region (a widget) and a child that handles taps. Real touches are injected.
 */
@OptIn(ExperimentalFoundationApi::class)
@RunWith(AndroidJUnit4::class)
class HomeGesturesTest {
    private lateinit var scenario: ComposeScenario
    private val gestures = CopyOnWriteArrayList<Gesture>()
    @Volatile private var rootClicks = 0
    @Volatile private var longPresses = 0
    @Volatile private var childClicks = 0
    @Volatile private var origin = Offset.Zero
    @Volatile private var widget = Rect.Zero
    @Volatile private var button = Rect.Zero
    @Volatile private var rootSize = Offset.Zero

    @Before fun setUp() {
        scenario = ComposeScenario()
        scenario.setContent {
            Box(
                Modifier
                    .fillMaxSize()
                    .combinedClickable(onClick = { rootClicks++ }, onLongClick = { longPresses++ })
                    .onGloballyPositioned {
                        origin = it.positionInWindow()
                        rootSize = Offset(it.size.width.toFloat(), it.size.height.toFloat())
                    }
                    .homeGestures(excluded = { listOf(widget) }, origin = { origin }, onGesture = { gestures += it }),
            ) {
                // Stands in for a widget: swipes that start here belong to it.
                Box(
                    Modifier
                        .padding(top = 80.dp)
                        .fillMaxWidth()
                        .height(120.dp)
                        .background(Color.LightGray)
                        .onGloballyPositioned { widget = it.boundsInWindow() },
                )
                // Stands in for a favourite or button: it acts on taps.
                Box(
                    Modifier
                        .padding(top = 400.dp)
                        .size(160.dp)
                        .background(Color.Gray)
                        .combinedClickable(onClick = { childClicks++ })
                        .onGloballyPositioned { button = it.boundsInWindow() },
                )
            }
        }
        waitUntil { widget != Rect.Zero && button != Rect.Zero }
    }

    @After fun tearDown() = scenario.close()

    private fun screen(window: Offset): Offset {
        val (ox, oy) = scenario.windowOrigin()
        return Offset(ox + window.x, oy + window.y)
    }

    /** An empty spot well below the button, in screen coordinates. */
    private fun empty() = screen(Offset(rootSize.x / 2, button.bottom + 300f))

    private fun settleGestures() = scenario.settle()

    @Test fun swipesInAllFourDirectionsAreReported() {
        val c = empty()
        TouchInjector.swipe(c.x, c.y, dx = 0f, dy = -300f); settleGestures()
        TouchInjector.swipe(c.x, c.y, dx = 0f, dy = 300f); settleGestures()
        TouchInjector.swipe(c.x, c.y, dx = -300f, dy = 0f); settleGestures()
        TouchInjector.swipe(c.x, c.y, dx = 300f, dy = 0f); settleGestures()
        assertEquals(listOf(Gesture.SwipeUp, Gesture.SwipeDown, Gesture.SwipeLeft, Gesture.SwipeRight), gestures.toList())
    }

    @Test fun aShortDragOrADiagonalIsNotASwipe() {
        val c = empty()
        TouchInjector.swipe(c.x, c.y, dx = 0f, dy = -60f); settleGestures()
        TouchInjector.swipe(c.x, c.y, dx = 250f, dy = 250f); settleGestures()
        assertTrue(gestures.isEmpty())
    }

    @Test fun twoQuickTapsAreADoubleTapEvenThoughTheHomeScreenHasItsOwnClickHandler() {
        val c = empty()
        TouchInjector.tap(c.x, c.y)
        TouchInjector.tap(c.x, c.y)
        assertTrue("double-tap reported", waitUntil { gestures.contains(Gesture.DoubleTap) })
        assertEquals(listOf(Gesture.DoubleTap), gestures.toList())
        assertEquals("the clicks still reached the home click handler", 2, rootClicks)
    }

    @Test fun oneTapIsNotADoubleTapAndTwoSlowOnesAreNot() {
        val c = empty()
        TouchInjector.tap(c.x, c.y); settleGestures()
        Thread.sleep(700)
        TouchInjector.tap(c.x, c.y); settleGestures()
        assertTrue(gestures.isEmpty())
    }

    @Test fun aLongPressStillOpensTheMenuAndIsNotAGesture() {
        val c = empty()
        TouchInjector.longPress(c.x, c.y); settleGestures()
        assertEquals(1, longPresses)
        assertTrue(gestures.isEmpty())
    }

    @Test fun swipesThatStartOnAWidgetBelongToTheWidget() {
        val c = screen(Offset(widget.center.x, widget.center.y))
        TouchInjector.swipe(c.x, c.y, dx = -300f, dy = 0f); settleGestures()
        TouchInjector.swipe(c.x, c.y, dx = 0f, dy = 150f); settleGestures()
        assertTrue(gestures.isEmpty())
    }

    @Test fun aTapOnAChildStillWorksAndDoesNotCountTowardsADoubleTap() {
        val c = screen(Offset(button.center.x, button.center.y))
        TouchInjector.tap(c.x, c.y)
        TouchInjector.tap(c.x, c.y)
        assertTrue(waitUntil { childClicks == 2 })
        settleGestures()
        assertTrue("taps the child handled are not double-taps", gestures.isEmpty())
    }

    @Test fun aSwipeCanStartOnAChild() {
        val c = screen(Offset(button.center.x, button.center.y))
        TouchInjector.swipe(c.x, c.y, dx = 0f, dy = -300f); settleGestures()
        assertEquals(listOf(Gesture.SwipeUp), gestures.toList())
        assertEquals(0, childClicks)
    }

    @Test fun afterAnExcludedTouchTheNextOneIsFreshAndGestureTapsDoNotLeakAcrossIt() {
        val w = screen(Offset(widget.center.x, widget.center.y))
        val c = empty()
        TouchInjector.tap(c.x, c.y)
        TouchInjector.tap(w.x, w.y) // an excluded tap resets a pending first tap
        TouchInjector.tap(c.x, c.y)
        settleGestures()
        assertTrue(gestures.isEmpty())
    }
}
