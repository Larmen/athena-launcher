package se.anders.athenalauncher

import android.accessibilityservice.AccessibilityServiceInfo
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry

/**
 * Minimal harness for Compose UI tests on Android 17, where the Compose test rule fails to start.
 * It hosts content in a plain [ComponentActivity]; touches go in through [TouchInjector] and the
 * accessibility tree is used to find and click views and menu items.
 */
class ComposeScenario : AutoCloseable {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val scenario = ActivityScenario.launch(ComponentActivity::class.java)
    private lateinit var activity: ComponentActivity

    init {
        scenario.onActivity { activity = it }
    }

    fun setContent(content: @Composable () -> Unit) {
        instrumentation.runOnMainSync { activity.setContent(content = content) }
        settle()
    }

    /** Waits for layout and for injected input to be processed. */
    fun settle() {
        instrumentation.waitForIdleSync()
        Thread.sleep(300)
        instrumentation.waitForIdleSync()
    }

    /** Where the activity's window starts on screen, to turn window coordinates into screen coordinates. */
    fun windowOrigin(): Pair<Int, Int> {
        var origin = 0 to 0
        instrumentation.runOnMainSync {
            val xy = IntArray(2).also { activity.window.decorView.getLocationOnScreen(it) }
            origin = xy[0] to xy[1]
        }
        return origin
    }

    override fun close() = scenario.close()
}

/** Reads and clicks views through the accessibility tree, including popup windows such as dropdown menus. */
object AccessibilityQuery {
    private val automation get() = InstrumentationRegistry.getInstrumentation().uiAutomation

    private fun enableAllWindows() {
        automation.serviceInfo = automation.serviceInfo.apply {
            flags = flags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
        }
    }

    /** Compose does not implement findAccessibilityNodeInfosByText, so the tree is walked by hand. */
    private fun search(node: AccessibilityNodeInfo?, text: String, clickableAncestor: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (node == null) return null
        val target = if (node.isClickable) node else clickableAncestor
        if (node.text?.toString() == text) return target ?: node
        for (i in 0 until node.childCount) {
            search(node.getChild(i), text, target)?.let { return it }
        }
        return null
    }

    /** The node showing [text], or its nearest clickable ancestor so it can be clicked. */
    fun findText(text: String, timeoutMillis: Long = 3000): AccessibilityNodeInfo? {
        enableAllWindows()
        val deadline = System.currentTimeMillis() + timeoutMillis
        while (System.currentTimeMillis() < deadline) {
            automation.windows.forEach { window -> search(window.root, text, null)?.let { return it } }
            Thread.sleep(100)
        }
        return null
    }

    /** Every window and its visible texts, for failure messages. */
    fun dump(): String {
        enableAllWindows()
        fun texts(node: AccessibilityNodeInfo?, out: MutableList<String>) {
            if (node == null) return
            listOfNotNull(node.text?.toString(), node.contentDescription?.toString()).forEach { out += it }
            for (i in 0 until node.childCount) texts(node.getChild(i), out)
        }
        return automation.windows.joinToString("; ") { w ->
            val out = mutableListOf<String>()
            texts(w.root, out)
            "window(type=${w.type}, layer=${w.layer}, texts=$out)"
        }
    }

    fun click(text: String): Boolean = findText(text)?.performAction(AccessibilityNodeInfo.ACTION_CLICK) ?: false
}

fun waitUntil(timeoutMillis: Long = 3000, condition: () -> Boolean): Boolean {
    val deadline = System.currentTimeMillis() + timeoutMillis
    while (System.currentTimeMillis() < deadline) {
        if (condition()) return true
        Thread.sleep(50)
    }
    return condition()
}
