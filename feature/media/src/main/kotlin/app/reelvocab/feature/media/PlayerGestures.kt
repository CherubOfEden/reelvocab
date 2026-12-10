package app.reelvocab.feature.media

import kotlin.math.roundToInt

/** Which half of the player a horizontal position falls in. */
enum class GestureZone { Left, Right }

object PlayerGestures {
    /** Width (dp) of the system-gesture edge areas that are ignored. */
    const val EDGE_DP = 24f

    /** Height (dp) of the top system-gesture area that is ignored. */
    const val TOP_DP = 48f

    /** Dragging up 60% of the height adds the full brightness range. */
    const val BRIGHTNESS_SENSITIVITY = 0.6f

    /** Dragging up 60% of the height spans the full volume range. */
    const val VOLUME_SENSITIVITY = 0.6f
}

/**
 * Left or right half for a horizontal position. The exact middle counts as Right.
 */
fun zoneFor(x: Float, width: Float): GestureZone {
    if (width <= 0f) return GestureZone.Right
    return if (x < width / 2f) GestureZone.Left else GestureZone.Right
}

/**
 * True when a horizontal position is in the middle third of the width.
 * Used for double-tap play/pause (left/right thirds keep skip).
 */
fun isMiddleThird(x: Float, width: Float): Boolean {
    if (width <= 0f) return false
    return x >= width / 3f && x <= width * 2f / 3f
}

/**
 * True when a touch starts inside a system-gesture area that must be ignored:
 * within 24dp of the left or right edge, or within the top 48dp.
 */
fun isEdgeStart(
    x: Float,
    y: Float,
    width: Float,
    height: Float,
    density: Float,
): Boolean {
    val edge = PlayerGestures.EDGE_DP * density
    val top = PlayerGestures.TOP_DP * density
    return x <= edge || x >= width - edge || y <= top
}

/**
 * Brightness (0..1) after a vertical drag. Dragging up (negative dy) raises
 * brightness; dragging up by 60% of the height adds 1.0 at the default
 * sensitivity. Result is clamped to 0..1.
 */
fun brightnessAfter(
    current: Float,
    dragDy: Float,
    heightPx: Float,
    sensitivity: Float = PlayerGestures.BRIGHTNESS_SENSITIVITY,
): Float {
    if (heightPx <= 0f || sensitivity <= 0f) return current.coerceIn(0f, 1f)
    val delta = (-dragDy) / (sensitivity * heightPx)
    return (current + delta).coerceIn(0f, 1f)
}

/**
 * Volume step (0..maxSteps) after a vertical drag. Dragging up (negative dy)
 * raises volume; dragging up by 60% of the height spans the whole range.
 * Result is clamped to 0..maxSteps.
 */
fun volumeStepsAfter(
    currentSteps: Int,
    dragDy: Float,
    heightPx: Float,
    maxSteps: Int,
): Int {
    if (maxSteps <= 0) return 0
    if (heightPx <= 0f) return currentSteps.coerceIn(0, maxSteps)
    val fraction = (-dragDy) / (PlayerGestures.VOLUME_SENSITIVITY * heightPx)
    val delta = (fraction * maxSteps).roundToInt()
    return (currentSteps + delta).coerceIn(0, maxSteps)
}

/**
 * Accumulates repeated skip taps on the same side within a short window so the
 * feedback can show a running total ("+10 s", "-20 s"). Resets after the window
 * or when the side changes.
 */
class SkipAccumulator(private val windowMs: Long = 700L) {
    data class SkipResult(val totalSeconds: Int, val zone: GestureZone)

    private var lastZone: GestureZone? = null
    private var lastTimeMs: Long = Long.MIN_VALUE
    private var total: Int = 0

    fun tap(zone: GestureZone, amountSeconds: Int, nowMs: Long): SkipResult {
        val amount = amountSeconds.coerceAtLeast(0)
        val withinWindow = lastZone == zone &&
            lastTimeMs != Long.MIN_VALUE &&
            nowMs >= lastTimeMs &&
            nowMs - lastTimeMs <= windowMs
        total = if (withinWindow) (total + amount) else amount
        lastZone = zone
        lastTimeMs = nowMs
        return SkipResult(total, zone)
    }

    fun reset() {
        lastZone = null
        lastTimeMs = Long.MIN_VALUE
        total = 0
    }
}
