package se.anders.athenalauncher.data.widgets

import android.appwidget.AppWidgetHostView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import se.anders.athenalauncher.WidgetTestSupport

@RunWith(AndroidJUnit4::class)
class WidgetHostControllerTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val provider = WidgetTestSupport.testProvider
    private lateinit var controller: WidgetHostController
    private val allocated = mutableListOf<Int>()

    @Before fun setUp() {
        controller = WidgetHostController(context)
    }

    @After fun tearDown() {
        allocated.forEach(controller::deleteId)
    }

    private fun allocate(): Int = controller.allocateId().also { allocated += it }

    private fun allocateBound(): Int {
        val id = allocate()
        assertTrue("bind", WidgetTestSupport.bindWithShellPermission(controller, id))
        return id
    }

    @Test fun providerWithoutLauncherActivityIsVisibleToTheHost() {
        // A bare receiver, like many system widgets. Package visibility can hide these.
        assertTrue(controller.providers().any { it.provider == provider })
    }

    @Test fun bindingNeedsConsentWithoutThePermission() {
        val id = allocate()
        assertFalse(controller.bindIfAllowed(id, provider))
    }

    @Test fun bindsAndExposesProviderInfo() {
        val id = allocateBound()
        assertEquals(provider, controller.info(id)?.provider)
        assertEquals("Athena test widget", controller.label(id))
    }

    @Test fun createsAHostViewForABoundWidget() {
        val id = allocateBound()
        var view: AppWidgetHostView? = null
        instrumentation.runOnMainSync { view = controller.createView(context, id) }
        assertNotNull(view)
        assertEquals(provider, view?.appWidgetInfo?.provider)
        assertEquals(id, view?.appWidgetId)
    }

    @Test fun deletedWidgetNoLongerHasInfoOrView() {
        val id = allocateBound()
        controller.deleteId(id)
        assertNull(controller.info(id))
        assertNull(controller.heightSpec(id))
        var view: AppWidgetHostView? = null
        instrumentation.runOnMainSync { view = controller.createView(context, id) }
        assertNull(view)
    }

    @Test fun heightSpecFollowsProviderLimitsAndTheScreenCap() {
        val id = allocateBound()
        val spec = controller.heightSpec(id)!!
        // Provider: minHeight 110dp, minResizeHeight 40dp, maxResizeHeight 400dp, vertical resize allowed.
        assertTrue("min ${spec.minDp}", spec.minDp in 40..41)
        assertTrue("default ${spec.defaultDp}", spec.defaultDp in 110..111)
        assertTrue(spec.resizable)
        val capDp = (context.resources.displayMetrics.let { it.heightPixels / it.density } * 0.4f).toInt()
        assertEquals(minOf(400, capDp), spec.maxDp)
        assertTrue(spec.minDp <= spec.defaultDp && spec.defaultDp <= spec.maxDp)
    }
}
