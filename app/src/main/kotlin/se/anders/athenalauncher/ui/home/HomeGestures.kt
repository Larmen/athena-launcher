package se.anders.athenalauncher.ui.home

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import se.anders.athenalauncher.domain.DoubleTapDetector
import se.anders.athenalauncher.domain.Gesture
import se.anders.athenalauncher.domain.classifySwipe

/**
 * Reports the home gestures (FR-050): four swipe directions and a double-tap.
 *
 * It only watches and never consumes, so taps, long-presses and the menus keep working. Put it AFTER (inside) any
 * clickable on the same node: modifiers closer to the content see events first, and the clickable consumes the
 * release of a tap, which would otherwise hide every tap from this detector.
 *
 * A swipe may start anywhere, including on a favourite or a button (those consume the first event of a touch, so
 * that is not a reason to ignore it). A touch is ignored when it starts inside [excluded] (widgets, which scroll and
 * handle their own touches) or when a child takes over the movement. A tap that a child consumed (a button, a
 * favourite) does not count towards a double-tap.
 */
fun Modifier.homeGestures(
    /** Regions in window coordinates. */
    excluded: () -> List<Rect>,
    /** Where this node's top-left is in the window, to compare local touch positions with [excluded]. */
    origin: () -> Offset,
    onGesture: (Gesture) -> Unit,
): Modifier = pointerInput(onGesture) {
    val minSwipePx = SWIPE_MIN_DP.dp.toPx()
    val doubleTap = DoubleTapDetector(viewConfiguration.doubleTapTimeoutMillis, viewConfiguration.touchSlop * 2)
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val inWindow = down.position + origin()
        val ignore = excluded().any { it.contains(inWindow) }

        var last = down
        var cancelled = false
        var moveConsumed = false
        var upConsumed = false
        while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull { it.id == down.id }
            if (change == null) { cancelled = true; break }
            last = change
            if (!change.pressed) { upConsumed = change.isConsumed; break }
            if (change.isConsumed) moveConsumed = true
        }
        if (ignore || cancelled || moveConsumed) { doubleTap.reset(); return@awaitEachGesture }

        val dx = last.position.x - down.position.x
        val dy = last.position.y - down.position.y
        val swipe = classifySwipe(dx, dy, minSwipePx)
        when {
            swipe != null -> { doubleTap.reset(); onGesture(swipe) }
            dx * dx + dy * dy <= viewConfiguration.touchSlop * viewConfiguration.touchSlop && !upConsumed ->
                if (doubleTap.onTap(last.uptimeMillis, down.position.x, down.position.y)) onGesture(Gesture.DoubleTap)
            else -> doubleTap.reset()
        }
    }
}

private const val SWIPE_MIN_DP = 72
