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

private fun ensureContrast(base: Color, background: Color, avoid: Color? = null): Color {
    val target = if (labContrast(Color.White, background) >= labContrast(Color.Black, background)) {
        Color.White
    } else {
        Color.Black
    }
    val resolved = if (labContrast(base, background) >= 4.5f) {
        base
    } else {
        (1..10).firstNotNullOfOrNull { step ->
            lerp(base, target, step / 10f).takeIf { labContrast(it, background) >= 4.5f }
        } ?: target
    }
    if (avoid == null || resolved != avoid) return resolved
    for (mix in listOf(0.25f, 0.18f, 0.12f, 0.08f, 0.04f, 0.02f)) {
        val candidate = lerp(target, base, mix)
        if (labContrast(candidate, background) >= 4.5f && candidate != avoid) return candidate
    }
    return target.copy(alpha = 0.99f)
}

fun labReelColors(lab: LabColors, dark: Boolean): ReelColors {
    val bg = lab.background
    val text = lab.text
    val overlayLight = if (dark) text else bg
    val overlayDark = if (dark) bg else text
    val error = ensureContrast(if (dark) Color(0xFFFF7A8A) else Color(0xFFC2384A), lab.surface)
    val reward = ensureContrast(if (dark) Color(0xFF7FD6A8) else Color(0xFF2D7B54), lab.surface, avoid = error)
    val overlayWarm = ensureContrast(Color(0xFFE0B84C), lab.surface)
    val accentDim = lerp(lab.accent, bg, 0.32f)
    val secondary = lab.accent2
    val highlight = if (dark) text.copy(alpha = 0.12f) else bg.copy(alpha = 0.72f)
    return ReelColors(
        base = bg,
        surface = lab.surface,
        elevated = lab.raised,
        strokeSubtle = lab.divider,
        textPrimary = text,
        textSecondary = lab.muted,
        textTertiary = lerp(text, bg, 0.45f),
        lumen = lab.accent,
        lumenDim = accentDim,
        pulse = secondary,
        ember = secondary,
        rose = error,
        green = reward,
        scrim = lerp(bg, Color.Black, 0.85f).copy(alpha = 0.6f),
        cropScrim = lerp(bg, Color.Black, 0.9f).copy(alpha = 0.9f),
        onAccent = lab.onAccent,
        cancelPill = lerp(lab.raised, lab.accent, 0.22f),
        surfaceHigh = lerp(lab.raised, lab.accent, 0.12f),
        highlight = highlight,
        auraGold = secondary,
        auraRose = error,
        auraViolet = lab.accent,
        auraTeal = lerp(lab.accent, secondary, 0.5f),
        accentGradientStart = lab.accent,
        accentGradientEnd = secondary,
        actionFill = lab.accent,
        onActionFill = lab.onAccent,
        navIndicator = text.copy(alpha = 0.08f),
        secondaryFill = text.copy(alpha = 0.12f),
        shadowTint = if (dark) Color.Black else lerp(lab.accent, bg, 0.4f),
        reeliAccent = lab.accent,
        reeliBody = lerp(lab.surface, lab.accent, 0.22f),
        reeliInk = overlayDark,
        reeliEye = overlayLight,
        orbTeal = lerp(lab.accent, bg, 0.15f),
        orbBlue = secondary,
        orbViolet = lerp(lab.accent, secondary, 0.5f),
        orbRose = error,
        orbGold = secondary,
        orbInk = overlayDark,
        orbAqua = lab.accent,
        orbHighlight = overlayLight,
        overlayLight = overlayLight,
        overlayDark = overlayDark,
        overlayMuted = lab.muted,
        overlayWarm = overlayWarm,
        overlayError = error,
        overlaySuccess = reward,
        noteSwatches = listOf(
            error,
            reward,
            lab.accent,
            secondary,
            lerp(lab.accent, text, 0.3f),
            lerp(secondary, text, 0.3f),
            lerp(error, text, 0.25f),
            lerp(reward, bg, 0.2f),
            lerp(lab.accent, bg, 0.2f),
            lab.muted,
        ),
        isDark = dark,
    )
}

fun comboReelColors(combo: Combo, dark: Boolean, follow: Boolean = true): ReelColors {
    val lab = labColors(combo.colors.map { Color(it) }, dark)
    val reel = labReelColors(lab, dark)
    return if (follow) reel else reel.copy(
        reeliAccent = Color(0xFF157F91),
        reeliBody = Color(0xFF2C3A44),
        reeliInk = Color(0xFF0F1A1D),
        reeliEye = Color(0xFFF2F7F9),
    )
}
