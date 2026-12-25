package app.reelvocab.core.designsystem.theme

import kotlin.math.roundToInt

fun countUpValue(from: Int, to: Int, progress: Float): Int {
    val clamped = progress.coerceIn(0f, 1f)
    if (from == to) return to
    return (from + (to - from) * clamped).roundToInt()
}
