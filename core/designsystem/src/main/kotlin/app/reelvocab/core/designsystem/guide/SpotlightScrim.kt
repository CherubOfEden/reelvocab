package app.reelvocab.core.designsystem.guide

import androidx.compose.runtime.Immutable

@Immutable
data class ScrimRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    val width: Float get() = (right - left).coerceAtLeast(0f)
    val height: Float get() = (bottom - top).coerceAtLeast(0f)
    val area: Float get() = width * height
    val isEmpty: Boolean get() = width <= 0f || height <= 0f
    val centerX: Float get() = (left + right) / 2f
    val centerY: Float get() = (top + bottom) / 2f

    fun inflate(by: Float): ScrimRect = ScrimRect(
        left = left - by,
        top = top - by,
        right = right + by,
        bottom = bottom + by,
    )

    fun translate(dx: Float, dy: Float): ScrimRect = ScrimRect(
        left = left + dx,
        top = top + dy,
        right = right + dx,
        bottom = bottom + dy,
    )
}

data class ScrimRects(
    val top: ScrimRect,
    val bottom: ScrimRect,
    val left: ScrimRect,
    val right: ScrimRect,
)

fun cutoutBounds(
    target: ScrimRect,
    shape: GuideTargetShape,
    roundedPadding: Float,
    circleExtraRadius: Float,
): ScrimRect = when (shape) {
    GuideTargetShape.Circle -> {
        val radius = maxOf(target.width, target.height) / 2f + circleExtraRadius.coerceAtLeast(0f)
        ScrimRect(
            left = target.centerX - radius,
            top = target.centerY - radius,
            right = target.centerX + radius,
            bottom = target.centerY + radius,
        )
    }
    GuideTargetShape.RoundedRect -> target.inflate(roundedPadding.coerceAtLeast(0f))
}

fun computeScrimRects(
    root: ScrimRect,
    target: ScrimRect,
    shape: GuideTargetShape,
    roundedPadding: Float,
    circleExtraRadius: Float,
): ScrimRects = computeScrimRects(
    root = root,
    hole = cutoutBounds(target, shape, roundedPadding, circleExtraRadius),
)

fun computeScrimRects(root: ScrimRect, hole: ScrimRect): ScrimRects {
    val holeLeft = hole.left.coerceIn(root.left, root.right)
    val holeTop = hole.top.coerceIn(root.top, root.bottom)
    val holeRight = hole.right.coerceIn(root.left, root.right)
    val holeBottom = hole.bottom.coerceIn(root.top, root.bottom)

    return ScrimRects(
        top = ScrimRect(
            left = root.left,
            top = root.top,
            right = root.right,
            bottom = holeTop,
        ),
        bottom = ScrimRect(
            left = root.left,
            top = holeBottom,
            right = root.right,
            bottom = root.bottom,
        ),
        left = ScrimRect(
            left = root.left,
            top = holeTop,
            right = holeLeft,
            bottom = holeBottom,
        ),
        right = ScrimRect(
            left = holeRight,
            top = holeTop,
            right = root.right,
            bottom = holeBottom,
        ),
    )
}
