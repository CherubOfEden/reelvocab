package app.reelvocab.core.designsystem.theme

import androidx.compose.ui.graphics.Color
import kotlin.math.pow

fun contrastRatio(foreground: Color, background: Color): Double {
    val lighter = maxOf(luminance(foreground), luminance(background))
    val darker = minOf(luminance(foreground), luminance(background))
    return (lighter + 0.05) / (darker + 0.05)
}

private fun luminance(color: Color): Double {
    val r = channel(color.red.toDouble())
    val g = channel(color.green.toDouble())
    val b = channel(color.blue.toDouble())
    return 0.2126 * r + 0.7152 * g + 0.0722 * b
}

private fun channel(raw: Double): Double =
    if (raw <= 0.04045) raw / 12.92 else ((raw + 0.055) / 1.055).pow(2.4)
