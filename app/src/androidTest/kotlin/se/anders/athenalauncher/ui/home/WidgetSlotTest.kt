package se.anders.athenalauncher.ui.home

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import se.anders.athenalauncher.AccessibilityQuery
import se.anders.athenalauncher.ComposeScenario
import se.anders.athenalauncher.TouchInjector
import se.anders.athenalauncher.WidgetTestSupport
import se.anders.athenalauncher.data.widgets.WidgetHostController
import se.anders.athenalauncher.waitUntil

/** Hosts a real (test) widget inside the Compose slot. */
@RunWith(AndroidJUnit4::class)
class WidgetSlotTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var controller: WidgetHostController
    private var scenario: ComposeScenario? = null
    private var widgetId = -1

    @Volatile private var bounds = floatArrayOf(0f, 0f, 0f, 0f) // left, top, right, bottom in window px
    @Volatile private var replaced = 0
    @Volatile private var removed = 0

    @Before fun setUp() {
        controller = WidgetHostController(context)
        widgetId = controller.allocateId()
        assertTrue(WidgetTestSupport.bindWithShellPermission(controller, widgetId))
    }

    @After fun tearDown() {
        scenario?.close()
        controller.deleteId(widgetId)
    }

    private fun show(heightDp: Int?, maxHeight: Dp = 400.dp) {
        scenario = ComposeScenario().also {
            it.setContent {
                WidgetSlot(
                    widgetId = widgetId,
                    controller = controller,
                    heightDp = heightDp,
                    maxHeight = maxHeight,
                    onReplace = { replaced++ },
                    onRemove = { removed++ },
                    modifier = Modifier.onGloballyPositioned {
                        val b = it.boundsInWindow()
                        bounds = floatArrayOf(b.left, b.top, b.right, b.bottom)
                    },
                )
            }
        }
        waitUntil { bounds[3] > 0f }
    }

    private fun heightDp(): Float = (bounds[3] - bounds[1]) / context.resources.displayMetrics.density

    private fun longPressSlot() {
        val (ox, oy) = scenario!!.windowOrigin()
        TouchInjector.longPress(ox + (bounds[0] + bounds[2]) / 2, oy + (bounds[1] + bounds[3]) / 2)
        scenario!!.settle()
    }

    @Test fun usesTheWidgetsDefaultHeightWhenNoneIsChosen() {
        show(heightDp = null)
        assertEquals(controller.heightSpec(widgetId)!!.defaultDp.toFloat(), heightDp(), 1f)
    }

    @Test fun usesTheChosenHeight() {
        show(heightDp = 200)
        assertEquals(200f, heightDp(), 1f)
    }

    @Test fun chosenHeightIsClampedToTheProvidersLimits() {
        show(heightDp = 5)
        assertEquals(controller.heightSpec(widgetId)!!.minDp.toFloat(), heightDp(), 1f)
    }

    @Test fun neverExceedsTheHomeScreenCap() {
        show(heightDp = 390, maxHeight = 90.dp)
        assertEquals(90f, heightDp(), 1f)
    }

    @Test fun longPressOpensTheMenuAndReplaceIsReported() {
        show(heightDp = 200)
        longPressSlot()
        assertNotNull("Remove should be shown too. Windows: ${AccessibilityQuery.dump()}", AccessibilityQuery.findText("Remove", 500))
        assertTrue(AccessibilityQuery.click("Replace"))
        assertTrue(waitUntil { replaced == 1 })
        assertEquals(0, removed)
    }

    @Test fun removeIsReported() {
        show(heightDp = 200)
        longPressSlot()
        assertTrue(AccessibilityQuery.click("Remove"))
        assertTrue(waitUntil { removed == 1 })
        assertEquals(0, replaced)
    }
}
