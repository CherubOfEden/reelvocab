package app.reelvocab.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

val ReeliAccent = Color(0xFF28C2DA)
val ReeliBody = Color(0xFF2C3A44)
val ReeliInk = Color(0xFF0F1A1D)
val ReeliEye = Color(0xFFF2F7F9)

internal object ReelArgb {
    const val DarkBase: Long = 0xFF0E0D0B
    const val DarkSurface: Long = 0xFF151310
    const val DarkElevated: Long = 0xFF1D1A16
    const val DarkStroke: Long = 0xFF302A23
    const val DarkTextPrimary: Long = 0xFFF3EDE3
    const val DarkTextSecondary: Long = 0xFFB8AD9E
    const val DarkTextTertiary: Long = 0xFF8C8173
    const val DarkGold: Long = 0xFFB08A5A
    const val DarkGoldDim: Long = 0xFF7E6344
    const val DarkTeal: Long = 0xFF7C8870
    const val DarkRose: Long = 0xFFC87173
    const val DarkGreen: Long = 0xFF7F9B78
    const val DarkOnAccent: Long = 0xFF16120C
    const val DarkCancelPill: Long = 0xFF404040
    const val DarkSurfaceHigh: Long = 0xFF25211B
    const val DarkHighlight: Long = 0x14FFFFFF

    const val LightBase: Long = 0xFFF5F0E7
    const val LightSurface: Long = 0xFFFBF7F0
    const val LightElevated: Long = 0xFFFFFCF6
    const val LightStroke: Long = 0xFFDED3C3
    const val LightTextPrimary: Long = 0xFF211E1A
    const val LightTextSecondary: Long = 0xFF625B51
    const val LightTextTertiary: Long = 0xFF6E655A
    const val LightGold: Long = 0xFF7E5F3A
    const val LightGoldDim: Long = 0xFF9A7B52
    const val LightTeal: Long = 0xFF5F6D57
    const val LightRose: Long = 0xFFA34B50
    const val LightGreen: Long = 0xFF4E7455
    const val LightOnAccent: Long = 0xFFFFFDF8
    const val LightCancelPill: Long = 0xFFE0E0E0
    const val LightSurfaceHigh: Long = 0xFFFFFFFF
    const val LightHighlight: Long = 0xB3FFFFFF

    const val DarkScrim: Long = 0x99000000
    const val LightScrim: Long = 0x99000000
    const val CropScrim: Long = 0xE6000000
    const val Bronze: Long = 0xFFCD7F32
    const val AuraGold: Long = 0xFFB08A5A
    const val AuraRose: Long = 0xFFC87173
    const val AuraViolet: Long = 0xFF8C7BB5
    const val AuraTeal: Long = 0xFF6FA8A0
    const val OrbTeal: Long = 0xFF3FD0C4
    const val OrbViolet: Long = 0xFF8B7BFF
    const val OrbBlue: Long = 0xFF4A90FF
    const val OrbRose: Long = 0xFFFF8FB4
    const val OrbGold: Long = 0xFFF2C48D
    const val OrbInk: Long = 0xFF080C18
    const val DarkAccentGradientStart: Long = 0xFFC49A66
    const val DarkAccentGradientEnd: Long = 0xFFA17A4D
    const val LightAccentGradientStart: Long = 0xFF8A6842
    const val LightAccentGradientEnd: Long = 0xFF6F5331
}

@Immutable
data class ReelColors(
    val base: Color,
    val surface: Color,
    val elevated: Color,
    val strokeSubtle: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val gold: Color,
    val goldDim: Color,
    val teal: Color,
    val rose: Color,
    val green: Color,
    val scrim: Color,
    val cropScrim: Color,
    val onAccent: Color,
    val cancelPill: Color,
    val surfaceHigh: Color,
    val highlight: Color,
    val auraGold: Color,
    val auraRose: Color,
    val auraViolet: Color,
    val auraTeal: Color,
    val accentGradientStart: Color,
    val accentGradientEnd: Color,
    val isDark: Boolean,
) {
    val accent: Color get() = gold
    val accentMuted: Color get() = goldDim
    val secondary: Color get() = teal
    val divider: Color get() = strokeSubtle
    val error: Color get() = rose
    val success: Color get() = green
}

val ReelDarkColors = ReelColors(
    base = Color(ReelArgb.DarkBase),
    surface = Color(ReelArgb.DarkSurface),
    elevated = Color(ReelArgb.DarkElevated),
    strokeSubtle = Color(ReelArgb.DarkStroke),
    textPrimary = Color(ReelArgb.DarkTextPrimary),
    textSecondary = Color(ReelArgb.DarkTextSecondary),
    textTertiary = Color(ReelArgb.DarkTextTertiary),
    gold = Color(ReelArgb.DarkGold),
    goldDim = Color(ReelArgb.DarkGoldDim),
    teal = Color(ReelArgb.DarkTeal),
    rose = Color(ReelArgb.DarkRose),
    green = Color(ReelArgb.DarkGreen),
    scrim = Color(ReelArgb.DarkScrim),
    cropScrim = Color(ReelArgb.CropScrim),
    onAccent = Color(ReelArgb.DarkOnAccent),
    cancelPill = Color(ReelArgb.DarkCancelPill),
    surfaceHigh = Color(ReelArgb.DarkSurfaceHigh),
    highlight = Color(ReelArgb.DarkHighlight),
    auraGold = Color(ReelArgb.AuraGold),
    auraRose = Color(ReelArgb.AuraRose),
    auraViolet = Color(ReelArgb.AuraViolet),
    auraTeal = Color(ReelArgb.AuraTeal),
    accentGradientStart = Color(ReelArgb.DarkAccentGradientStart),
    accentGradientEnd = Color(ReelArgb.DarkAccentGradientEnd),
    isDark = true,
)

val ReelLightColors = ReelColors(
    base = Color(ReelArgb.LightBase),
    surface = Color(ReelArgb.LightSurface),
    elevated = Color(ReelArgb.LightElevated),
    strokeSubtle = Color(ReelArgb.LightStroke),
    textPrimary = Color(ReelArgb.LightTextPrimary),
    textSecondary = Color(ReelArgb.LightTextSecondary),
    textTertiary = Color(ReelArgb.LightTextTertiary),
    gold = Color(ReelArgb.LightGold),
    goldDim = Color(ReelArgb.LightGoldDim),
    teal = Color(ReelArgb.LightTeal),
    rose = Color(ReelArgb.LightRose),
    green = Color(ReelArgb.LightGreen),
    scrim = Color(ReelArgb.LightScrim),
    cropScrim = Color(ReelArgb.CropScrim),
    onAccent = Color(ReelArgb.LightOnAccent),
    cancelPill = Color(ReelArgb.LightCancelPill),
    surfaceHigh = Color(ReelArgb.LightSurfaceHigh),
    highlight = Color(ReelArgb.LightHighlight),
    auraGold = Color(ReelArgb.AuraGold),
    auraRose = Color(ReelArgb.AuraRose),
    auraViolet = Color(ReelArgb.AuraViolet),
    auraTeal = Color(ReelArgb.AuraTeal),
    accentGradientStart = Color(ReelArgb.LightAccentGradientStart),
    accentGradientEnd = Color(ReelArgb.LightAccentGradientEnd),
    isDark = false,
)
