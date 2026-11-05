package se.anders.athenalauncher

import android.content.ComponentName
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import androidx.test.platform.app.InstrumentationRegistry
import se.anders.athenalauncher.data.widgets.WidgetHostController

/** Helpers shared by the widget tests. */
object WidgetTestSupport {
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()

    /** Our test-only provider, declared in the androidTest manifest. */
    val testProvider: ComponentName
        get() = ComponentName(instrumentation.context.packageName, "se.anders.athenalauncher.TestWidgetProvider")

    /**
     * Binds [widgetId] to [provider] the way a user's consent would allow. `cmd appwidget grantbind` does not exist
     * on current Android builds, so the shell's BIND_APPWIDGET permission is adopted for just this call.
     * Nothing about the app's real widget permissions is changed.
     */
    fun bindWithShellPermission(
        controller: WidgetHostController,
        widgetId: Int,
        provider: ComponentName = testProvider,
    ): Boolean {
        val automation = instrumentation.uiAutomation
        automation.adoptShellPermissionIdentity(android.Manifest.permission.BIND_APPWIDGET)
        try {
            return controller.bindIfAllowed(widgetId, provider)
        } finally {
            automation.dropShellPermissionIdentity()
        }
    }
}

/**
 * Injects real touch events through UiAutomation. Compose's own `performTouchInput` fails on Android 17
 * (it reflects on `InputManager.getInstance`, which no longer exists), so these tests send the events themselves.
 */
object TouchInjector {
    private val automation get() = InstrumentationRegistry.getInstrumentation().uiAutomation

    private fun send(action: Int, downTime: Long, x: Float, y: Float) {
        val event = MotionEvent.obtain(downTime, SystemClock.uptimeMillis(), action, x, y, 0)
        event.source = InputDevice.SOURCE_TOUCHSCREEN
        automation.injectInputEvent(event, true)
        event.recycle()
    }

    fun tap(x: Float, y: Float) {
        val downTime = SystemClock.uptimeMillis()
        send(MotionEvent.ACTION_DOWN, downTime, x, y)
        send(MotionEvent.ACTION_UP, downTime, x, y)
    }

    fun longPress(x: Float, y: Float, holdMillis: Long = 800) {
        val downTime = SystemClock.uptimeMillis()
        send(MotionEvent.ACTION_DOWN, downTime, x, y)
        Thread.sleep(holdMillis)
        send(MotionEvent.ACTION_UP, downTime, x, y)
    }

    /** A drag from ([x], [y]) by ([dx], [dy]) in small steps, like a finger. */
    fun swipe(x: Float, y: Float, dx: Float, dy: Float, steps: Int = 10) {
        val downTime = SystemClock.uptimeMillis()
        send(MotionEvent.ACTION_DOWN, downTime, x, y)
        for (i in 1..steps) {
            send(MotionEvent.ACTION_MOVE, downTime, x + dx * i / steps, y + dy * i / steps)
            Thread.sleep(10)
        }
        send(MotionEvent.ACTION_UP, downTime, x + dx, y + dy)
    }

    fun swipeUp(x: Float, y: Float, distance: Float = 300f, steps: Int = 10) {
        val downTime = SystemClock.uptimeMillis()
        send(MotionEvent.ACTION_DOWN, downTime, x, y)
        for (i in 1..steps) {
            send(MotionEvent.ACTION_MOVE, downTime, x, y - distance * i / steps)
            Thread.sleep(10)
        }
        send(MotionEvent.ACTION_UP, downTime, x, y - distance)
    }
}
