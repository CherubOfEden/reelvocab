package app.reelvocab.core.designsystem.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

data class LabColors(
    val background: Color, val surface: Color, val raised: Color, val divider: Color,
    val text: Color, val muted: Color, val accent: Color, val onAccent: Color, val accent2: Color,
)

fun labContrast(a: Color, b: Color): Float {
    val x = a.luminance()
    val y = b.luminance()
    return (maxOf(x, y) + 0.05f) / (minOf(x, y) + 0.05f)
}

fun labColors(colors: List<Color>, dark: Boolean): LabColors {
    val s = colors.sortedBy { it.luminance() }
    val bg = if (dark) s.first() else s.last()
    val text = if (dark) s.last() else s.first()
    val mids = s.drop(1).dropLast(1).sortedByDescending { labContrast(it, bg) }
    val accent = mids.firstOrNull() ?: text
    val onAccent = listOf(s.first(), s.last()).maxBy { labContrast(it, accent) }
    return LabColors(
        bg, lerp(bg, text, 0.06f), lerp(bg, text, 0.10f), lerp(bg, text, 0.16f),
        text, lerp(text, bg, 0.25f), accent, onAccent, mids.getOrNull(1) ?: accent,
    )
}
