package se.anders.athenalauncher.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import se.anders.athenalauncher.ComposeScenario
import se.anders.athenalauncher.TouchInjector
import se.anders.athenalauncher.waitUntil

/** The behaviour that lets a widget's long-press open our menu instead of the widget's own action. */
@RunWith(AndroidJUnit4::class)
class InterceptLongPressTest {
    private lateinit var scenario: ComposeScenario

    @Volatile private var longPresses = 0
    @Volatile private var childClicks = 0
    @Volatile private var centre = 0f to 0f

    @Before fun setUp() {
        scenario = ComposeScenario()
        scenario.setContent {
            Box(
                Modifier
                    .onGloballyPositioned { centre = it.boundsInWindow().center.x to it.boundsInWindow().center.y }
                    .size(200.dp)
                    .interceptLongPress { longPresses++ },
            ) {
                // Stands in for a widget: it acts on taps.
                Box(Modifier.fillMaxSize().clickable { childClicks++ })
            }
        }
    }

    @After fun tearDown() = scenario.close()

    private fun screenCentre(): Pair<Float, Float> {
        val (ox, oy) = scenario.windowOrigin()
        return (ox + centre.first) to (oy + centre.second)
    }

    @Test fun longPressFiresOnceAndTheChildDoesNotGetTheClick() {
        val (x, y) = screenCentre()
        TouchInjector.longPress(x, y)
        scenario.settle()
        assertEquals(1, longPresses)
        assertEquals(0, childClicks)
    }

    @Test fun aTapStillReachesTheChild() {
        val (x, y) = screenCentre()
        TouchInjector.tap(x, y)
        waitUntil { childClicks > 0 }
        scenario.settle()
        assertEquals(0, longPresses)
        assertEquals(1, childClicks)
    }

    @Test fun aDragIsNeitherALongPressNorAClick() {
        val (x, y) = screenCentre()
        TouchInjector.swipeUp(x, y)
        scenario.settle()
        assertEquals(0, longPresses)
        assertEquals(0, childClicks)
    }

    @Test fun aSecondLongPressFiresAgain() {
        val (x, y) = screenCentre()
        TouchInjector.longPress(x, y)
        TouchInjector.longPress(x, y)
        scenario.settle()
        assertEquals(2, longPresses)
        assertEquals(0, childClicks)
    }
}
