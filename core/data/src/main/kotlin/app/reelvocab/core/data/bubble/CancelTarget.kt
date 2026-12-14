package app.reelvocab.core.data.bubble

import kotlin.math.hypot

/**
 * Pure hit test for the drag-to-cancel target.
 *
 * Returns true when the bubble center lies within [radius] of the target center.
 * A negative radius is treated as "no target" and always returns false.
 */
fun isOverTarget(
    bubbleCenterX: Float,
    bubbleCenterY: Float,
    targetCenterX: Float,
    targetCenterY: Float,
    radius: Float,
): Boolean {
    if (radius < 0f) return false
    val dx = bubbleCenterX - targetCenterX
    val dy = bubbleCenterY - targetCenterY
    return hypot(dx, dy) <= radius
}
