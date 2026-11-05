package se.anders.athenalauncher.domain

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** The home-screen gestures that can be given an action (FR-050). Swipe up was added to the spec's list. */
enum class Gesture { SwipeUp, SwipeDown, SwipeLeft, SwipeRight, DoubleTap }

/** What a gesture does. There is deliberately no "notification shade" or "lock screen" (plan §3.5). */
sealed interface GestureAction {
    data object None : GestureAction
    data object OpenSearch : GestureAction
    data object OpenDrawer : GestureAction
    data class OpenApp(val appKey: String) : GestureAction
}

object GestureActions {
    /** Out of the box: swipe up opens the drawer and swipe down opens search; the rest do nothing. */
    val defaults: Map<Gesture, GestureAction> = mapOf(
        Gesture.SwipeUp to GestureAction.OpenDrawer,
        Gesture.SwipeDown to GestureAction.OpenSearch,
        Gesture.SwipeLeft to GestureAction.None,
        Gesture.SwipeRight to GestureAction.None,
        Gesture.DoubleTap to GestureAction.None,
    )

    private const val APP_PREFIX = "app:"

    fun encode(action: GestureAction): String = when (action) {
        GestureAction.None -> "none"
        GestureAction.OpenSearch -> "search"
        GestureAction.OpenDrawer -> "drawer"
        is GestureAction.OpenApp -> APP_PREFIX + action.appKey
    }

    /** Null for anything unrecognised, so callers can fall back to the default. */
    fun decode(encoded: String?): GestureAction? = when {
        encoded == null -> null
        encoded == "none" -> GestureAction.None
        encoded == "search" -> GestureAction.OpenSearch
        encoded == "drawer" -> GestureAction.OpenDrawer
        encoded.startsWith(APP_PREFIX) && encoded.length > APP_PREFIX.length -> GestureAction.OpenApp(encoded.removePrefix(APP_PREFIX))
        else -> null
    }
}

/**
 * A finger that moved by ([dx], [dy]) pixels is a swipe when it travelled at least [minDistancePx] along one axis and
 * clearly more along that axis than the other (1.5×), so diagonal drags and wobbles are ignored.
 */
fun classifySwipe(dx: Float, dy: Float, minDistancePx: Float): Gesture? {
    val ax = abs(dx)
    val ay = abs(dy)
    val major = max(ax, ay)
    val minor = min(ax, ay)
    if (major < minDistancePx || major < minor * SWIPE_AXIS_RATIO) return null
    return if (ax > ay) {
        if (dx > 0) Gesture.SwipeRight else Gesture.SwipeLeft
    } else {
        if (dy > 0) Gesture.SwipeDown else Gesture.SwipeUp
    }
}

private const val SWIPE_AXIS_RATIO = 1.5f

/** Recognises two quick taps close together (FR-050). Taps are fed in order; times are in milliseconds. */
class DoubleTapDetector(private val timeoutMillis: Long, private val slopPx: Float) {
    private var lastTime = Long.MIN_VALUE
    private var lastX = 0f
    private var lastY = 0f

    /** True when this tap completes a double-tap; the detector then starts over so a third tap is a new first tap. */
    fun onTap(timeMillis: Long, x: Float, y: Float): Boolean {
        val isSecond = lastTime != Long.MIN_VALUE &&
            timeMillis - lastTime <= timeoutMillis &&
            abs(x - lastX) <= slopPx && abs(y - lastY) <= slopPx
        if (isSecond) {
            lastTime = Long.MIN_VALUE
        } else {
            lastTime = timeMillis
            lastX = x
            lastY = y
        }
        return isSecond
    }

    /** Forget a pending first tap, e.g. after a swipe or a long press. */
    fun reset() {
        lastTime = Long.MIN_VALUE
    }
}
