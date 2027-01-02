package app.reelvocab.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

val DeepDarkSurface = Color(0xFF222B32)
val DeepLightSurface = Color(0xFFFFFFFF)

val ReeliAccent = Color(0xFF157F91)
val ReeliBody = Color(0xFF2C3A44)
val ReeliInk = Color(0xFF0F1A1D)
val ReeliEye = Color(0xFFF2F7F9)

internal object ReelArgb {
    const val DarkBase: Long = 0xFF192127
    const val DarkSurface: Long = 0xFF222B32
    const val DarkElevated: Long = 0xFF222B32
    const val DarkStroke: Long = 0xFF2E3941
    const val DarkTextPrimary: Long = 0xFFE9EEF1
    const val DarkTextSecondary: Long = 0xFF9AA8B1
    const val DarkTextTertiary: Long = 0xFF8A94AE
    const val DarkLumen: Long = 0xFF5FBFB3
    const val DarkLumenDim: Long = 0xFF2FA89B
    const val DarkPulse: Long = 0xFF9DB4C6
    const val DarkEmber: Long = 0xFFD9A76A
    const val DarkRose: Long = 0xFFFF7A8A
    const val DarkGreen: Long = 0xFF7FD6A8
    const val DarkGold: Long = DarkLumen
    const val DarkGoldDim: Long = DarkLumenDim
    const val DarkTeal: Long = DarkPulse
    const val DarkOnAccent: Long = 0xFF0F1A1D
    const val DarkCancelPill: Long = 0xFF3A4465
    const val DarkSurfaceHigh: Long = 0xFF2E3860
    const val DarkHighlight: Long = 0x14FFFFFF

    const val LightBase: Long = 0xFFEEF1F3
    const val LightSurface: Long = 0xFFFFFFFF
    const val LightElevated: Long = 0xFFFFFFFF
    const val LightStroke: Long = 0xFFDCE2E6
    const val LightTextPrimary: Long = 0xFF17232B
    const val LightTextSecondary: Long = 0xFF55646E
    const val LightTextTertiary: Long = 0xFF626E87
    const val LightLumen: Long = 0xFF256A64
    const val LightLumenDim: Long = 0xFF0B97A8
    const val LightPulse: Long = 0xFF4A6478
    const val LightEmber: Long = 0xFF855A22
    const val LightRose: Long = 0xFFC2384A
    const val LightGreen: Long = 0xFF2D7B54
    const val LightGold: Long = LightLumen
    const val LightGoldDim: Long = LightLumenDim
    const val LightTeal: Long = LightPulse
    const val LightOnAccent: Long = 0xFFFFFFFF
    const val LightCancelPill: Long = 0xFFDDE5F4
    const val LightSurfaceHigh: Long = 0xFFFFFFFF
    const val LightHighlight: Long = 0xB3FFFFFF

    const val DarkScrim: Long = 0x99000000
    const val LightScrim: Long = 0x99000000
    const val CropScrim: Long = 0xE6000000
    const val AuraGold: Long = DarkEmber
    const val AuraRose: Long = DarkRose
    const val AuraViolet: Long = DarkPulse
    const val AuraTeal: Long = DarkLumenDim
    const val OrbTeal: Long = 0xFF3FD0C4
    const val OrbRose: Long = 0xFFFF8FB4
    const val OrbGold: Long = 0xFFF2C48D
    const val OrbInk: Long = 0xFF080C18
    const val DarkAccentGradientStart: Long = DarkLumen
    const val DarkAccentGradientEnd: Long = 0xFF3FB6E6
    const val LightAccentGradientStart: Long = LightLumen
    const val LightAccentGradientEnd: Long = 0xFF098292
    const val DarkAuroraTop: Long = 0xFF121A2B
    const val DarkAuroraMid: Long = 0xFF1B2340
    const val DarkAuroraBottom: Long = 0xFF2B2347
    const val LightAuroraTop: Long = 0xFFE9F2FC
    const val LightAuroraMid: Long = 0xFFF4F1FF
    const val LightAuroraBottom: Long = 0xFFFDF3EC
    const val GlassWhite: Long = 0xFFFFFFFF
    const val GlassBlack: Long = 0xFF000000
    const val GlassTintLight: Long = 0xFF6A58E6
    const val GlassGlowDark: Long = 0xFF4FE3D2
    const val DarkSecondaryFill: Long = 0x1FFFFFFF
    const val LightSecondaryFill: Long = 0x1414213A
    const val DarkGlassBar: Long = 0x0FFFFFFF
    const val LightGlassBar: Long = 0x99FFFFFF

    const val ActionFillDark: Long = 0xFF157F91
    const val ActionFillLight: Long = 0xFF157F91
    const val OrbAqua: Long = 0xFF4FE3D2
    const val OrbBlue: Long = 0xFF4AA8FF
    const val OrbViolet: Long = 0xFF8C7BFF
}

private val DefaultNoteSwatches = listOf(
    Color(0xFFE53935), Color(0xFFFB8C00), Color(0xFFFDD835), Color(0xFF43A047), Color(0xFF00897B),
    Color(0xFF1E88E5), Color(0xFF3949AB), Color(0xFF8E24AA), Color(0xFFD81B60), Color(0xFF757575),
)

@Immutable
data class ReelColors(
    val base: Color,
    val surface: Color,
    val elevated: Color,
    val strokeSubtle: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val lumen: Color,
    val lumenDim: Color,
    val pulse: Color,
    val ember: Color,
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
    val actionFill: Color,
    val onActionFill: Color,
    val navIndicator: Color,
    val secondaryFill: Color,
    val shadowTint: Color,
    val reeliAccent: Color,
    val reeliBody: Color,
    val reeliInk: Color,
    val reeliEye: Color,
    val orbTeal: Color,
    val orbBlue: Color,
    val orbViolet: Color,
    val orbRose: Color,
    val orbGold: Color,
    val orbInk: Color,
    val orbAqua: Color,
    val orbHighlight: Color,
    val overlayLight: Color,
    val overlayDark: Color,
    val overlayMuted: Color,
    val overlayWarm: Color,
    val overlayError: Color,
    val overlaySuccess: Color,
    val noteSwatches: List<Color>,
    val isDark: Boolean,
) {
    val gold: Color get() = lumen
    val goldDim: Color get() = lumenDim
    val teal: Color get() = pulse
    val accent: Color get() = lumen
    val accentMuted: Color get() = lumenDim
    val secondary: Color get() = pulse
    val divider: Color get() = strokeSubtle
    val error: Color get() = rose
    val success: Color get() = green
}

val OrbAqua = Color(ReelArgb.OrbAqua)
val OrbBlue = Color(ReelArgb.OrbBlue)
val OrbViolet = Color(ReelArgb.OrbViolet)

val ReelDarkColors = ReelColors(
    base = Color(ReelArgb.DarkBase),
    surface = Color(ReelArgb.DarkSurface),
    elevated = Color(ReelArgb.DarkElevated),
    strokeSubtle = Color(ReelArgb.DarkStroke),
    textPrimary = Color(ReelArgb.DarkTextPrimary),
    textSecondary = Color(ReelArgb.DarkTextSecondary),
    textTertiary = Color(ReelArgb.DarkTextTertiary),
    lumen = Color(ReelArgb.DarkLumen),
    lumenDim = Color(ReelArgb.DarkLumenDim),
    pulse = Color(ReelArgb.DarkPulse),
    ember = Color(ReelArgb.DarkEmber),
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
    actionFill = Color(ReelArgb.ActionFillDark),
    onActionFill = Color(0xFFFFFAF4),
    navIndicator = Color(0x14FFFFFF),
    secondaryFill = Color(ReelArgb.DarkSecondaryFill),
    shadowTint = Color(ReelArgb.GlassBlack),
    reeliAccent = ReeliAccent,
    reeliBody = ReeliBody,
    reeliInk = ReeliInk,
    reeliEye = ReeliEye,
    orbTeal = Color(ReelArgb.OrbTeal),
    orbBlue = Color(ReelArgb.OrbBlue),
    orbViolet = Color(ReelArgb.OrbViolet),
    orbRose = Color(ReelArgb.OrbRose),
    orbGold = Color(ReelArgb.OrbGold),
    orbInk = Color(ReelArgb.OrbInk),
    orbAqua = Color(ReelArgb.OrbAqua),
    orbHighlight = Color.White,
    overlayLight = Color.White,
    overlayDark = Color.Black,
    overlayMuted = Color.Gray,
    overlayWarm = Color.Yellow,
    overlayError = Color.Red,
    overlaySuccess = Color.Green,
    noteSwatches = DefaultNoteSwatches,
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
    lumen = Color(ReelArgb.LightLumen),
    lumenDim = Color(ReelArgb.LightLumenDim),
    pulse = Color(ReelArgb.LightPulse),
    ember = Color(ReelArgb.LightEmber),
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
    actionFill = Color(ReelArgb.ActionFillLight),
    onActionFill = Color(0xFFFFFAF4),
    navIndicator = Color(0x1414213A),
    secondaryFill = Color(ReelArgb.LightSecondaryFill),
    shadowTint = Color(ReelArgb.GlassTintLight),
    reeliAccent = ReeliAccent,
    reeliBody = ReeliBody,
    reeliInk = ReeliInk,
    reeliEye = ReeliEye,
    orbTeal = Color(ReelArgb.OrbTeal),
    orbBlue = Color(ReelArgb.OrbBlue),
    orbViolet = Color(ReelArgb.OrbViolet),
    orbRose = Color(ReelArgb.OrbRose),
    orbGold = Color(ReelArgb.OrbGold),
    orbInk = Color(ReelArgb.OrbInk),
    orbAqua = Color(ReelArgb.OrbAqua),
    orbHighlight = Color.White,
    overlayLight = Color.White,
    overlayDark = Color.Black,
    overlayMuted = Color.Gray,
    overlayWarm = Color.Yellow,
    overlayError = Color.Red,
    overlaySuccess = Color.Green,
    noteSwatches = DefaultNoteSwatches,
    isDark = false,
)

data class Combo(val id: String, val name: String, val colors: List<Long>)

val Combos = listOf(
    Combo("2a", "Aubergine, Mauve", listOf(0xFF4A1F35, 0xFF9E6B7C)),
    Combo("2b", "Greige, Charcoal", listOf(0xFFA89788, 0xFF22252A)),
    Combo("2c", "Navy, Ivory", listOf(0xFF0F2147, 0xFFF6F0E1)),
    Combo("2d", "Forest, Obsidian", listOf(0xFF14472A, 0xFF121212)),
    Combo("2e", "Champagne, Black", listOf(0xFFE3C39D, 0xFF141414)),
    Combo("2f", "Steel Blue, Ivory", listOf(0xFF3E6784, 0xFFF4EFE3)),
    Combo("2g", "Sage, Pearl", listOf(0xFF8FA872, 0xFFF5F2EA)),
    Combo("2h", "Midnight, Alabaster", listOf(0xFF17304F, 0xFFF3EFE6)),
    Combo("2i", "Charcoal, Cream", listOf(0xFF3A3A3A, 0xFFF5E6C8)),
    Combo("2j", "Plum, Ivory", listOf(0xFF5A1F45, 0xFFF5EEDF)),
    Combo("3a", "Slate, Ice, Cyan", listOf(0xFF192127, 0xFFE9EEF1, 0xFF157F91)),
    Combo("3b", "Navy, Ivory, Cyan", listOf(0xFF0F2147, 0xFFF6F0E1, 0xFF157F91)),
    Combo("3c", "Forest, Ivory, Gold", listOf(0xFF12301F, 0xFFF4EFE3, 0xFFC9A45C)),
    Combo("3d", "Plum, Ivory, Mauve", listOf(0xFF3B152C, 0xFFF5EEDF, 0xFFB97D92)),
    Combo("3e", "Black, Champagne, Bronze", listOf(0xFF141414, 0xFFF0DCC0, 0xFFA47E4F)),
    Combo("4a", "Navy, Ivory, Cyan, Gold", listOf(0xFF0F2147, 0xFFF6F0E1, 0xFF2BA3B5, 0xFFC9A45C)),
    Combo("4b", "Charcoal, Cream, Sage, Steel", listOf(0xFF22252A, 0xFFF5E6C8, 0xFF8FA872, 0xFF5B86A5)),
    Combo("4c", "Plum, Pearl, Mauve, Champagne", listOf(0xFF2E1024, 0xFFF5F2EA, 0xFFB97D92, 0xFFE3C39D)),
    Combo("4d", "Forest, Ivory, Sage, Gold", listOf(0xFF102A1C, 0xFFF4EFE3, 0xFF8FA872, 0xFFD2AE66)),
    Combo("4e", "Obsidian, Ice, Cyan, Coral", listOf(0xFF121212, 0xFFE9EEF1, 0xFF28A9BF, 0xFFE07A5F)),
)

val RoleLabels = listOf("Background", "Cards", "Drawer and sheets", "Main text", "Soft text", "Divider lines", "Main button", "Text on button", "Accent: links, icons, word bars", "Selected tab", "Notification badge", "Badge number", "Streak and reward", "Delete and error")
val ReeliLabels = listOf("Reeli clapper, ears, outline", "Reeli face", "Reeli eyes and mouth", "Reeli stripes and pupils")
data class Advanced(val name: String, val dark: List<Long>, val light: List<Long>)
data class CustomTheme(val id: String, val name: String, val colors: List<Long>)
fun hex(s: String) = s.split(" ").map { 0xFF000000 or it.toLong(16) }
val AdvancedThemes = listOf(
    Advanced("Deep Slate Cyan",
        hex("192127 222B32 222B32 E9EEF1 9AA8B1 2E3941 157F91 FFFFFF 5FBFB3 2C343B 157F91 FFFFFF D9A76A E5737A"),
        hex("EEF1F3 FFFFFF FFFFFF 17232B 55646E DCE2E6 157F91 FFFFFF 256A64 E0E4E7 157F91 FFFFFF 855A22 B3261E")),
    Advanced("Midnight Navy",
        hex("0D1830 15223F 1B2A4A F3EFE6 A6B0C5 26365A C9A45C 14110A 8FC1E3 223254 C9A45C 14110A E3B866 F08080"),
        hex("F5F1E8 FFFFFF FFFFFF 13213D 55617A DFDACD 17376B FFFFFF 1F5C99 E6E1D4 17376B FFFFFF 7F5A14 B3261E")),
    Advanced("Forest Calm",
        hex("0F1B15 17261E 1D2F25 EEF2EA 9FB0A4 2A4033 8FB87A 0F1B15 A9CF95 223629 8FB87A 0F1B15 D9B56A E88378"),
        hex("F2F4EE FFFFFF FFFFFF 14261C 526158 DCE2D6 2E6B45 FFFFFF 2E6B45 E2E8DC 2E6B45 FFFFFF 80591A B3261E")),
    Advanced("Plum Evening",
        hex("1C1019 281824 321F2D F5EEE6 BBA8B5 432C3D C98AA3 1C1019 E0A8BD 3A2534 C98AA3 1C1019 E3C39D F0857D"),
        hex("F8F2F1 FFFFFF FFFFFF 2E1526 6E5A68 E8DCE2 7A2E5C FFFFFF 7A2E5C EFE3E9 7A2E5C FFFFFF 86591F B3261E")),
    Advanced("Charcoal Champagne",
        hex("161616 212121 292929 F2EADC ABA598 363636 E3C39D 171310 E3C39D 2E2E2E E3C39D 171310 D9A76A E8807A"),
        hex("F7F3EB FFFFFF FFFFFF 201E1B 625D55 E5DFD3 2B2926 F7F3EB 7A5423 EBE5D9 2B2926 F7F3EB 7A5423 B3261E")),
)

fun advancedToReelColors(advanced: Advanced, dark: Boolean, reeliFollowTheme: Boolean): ReelColors {
    val colors = if (dark) advanced.dark else advanced.light
    return ReelColors(
        base = Color(colors[0]),
        surface = Color(colors[1]),
        elevated = Color(colors[2]),
        strokeSubtle = Color(colors[5]),
        textPrimary = Color(colors[3]),
        textSecondary = Color(colors[4]),
        textTertiary = Color(colors[4]),
        lumen = Color(colors[8]),
        lumenDim = Color(colors[8]),
        pulse = Color(colors[8]),
        ember = Color(colors[12]),
        rose = Color(colors[13]),
        green = Color(colors[12]),
        scrim = Color(0x99000000),
        cropScrim = Color(0xE6000000),
        onAccent = Color(colors[7]),
        cancelPill = Color(colors[1]),
        surfaceHigh = Color(colors[2]),
        highlight = Color(0x14FFFFFF),
        auraGold = Color(colors[12]),
        auraRose = Color(colors[13]),
        auraViolet = Color(colors[8]),
        auraTeal = Color(colors[8]),
        accentGradientStart = Color(colors[8]),
        accentGradientEnd = Color(colors[8]),
        actionFill = Color(colors[6]),
        onActionFill = Color(colors[7]),
        navIndicator = Color(colors[9]),
        secondaryFill = Color(colors[6]),
        shadowTint = Color(colors[7]),
        reeliAccent = if (reeliFollowTheme) Color(colors[6]) else Color(0xFF157F91),
        reeliBody = if (reeliFollowTheme) Color(colors[6]) else Color(0xFF2C3A44),
        reeliInk = if (reeliFollowTheme) Color(colors[7]) else Color(0xFF0F1A1D),
        reeliEye = if (reeliFollowTheme) Color(colors[7]) else Color(0xFFF2F7F9),
        orbTeal = Color(colors[8]),
        orbBlue = Color(colors[8]),
        orbViolet = Color(colors[8]),
        orbRose = Color(colors[13]),
        orbGold = Color(colors[12]),
        orbInk = Color(colors[3]),
        orbAqua = Color(colors[8]),
        orbHighlight = Color(colors[7]),
        overlayLight = Color(colors[3]),
        overlayDark = Color(colors[0]),
        overlayMuted = Color(colors[4]),
        overlayWarm = Color(colors[12]),
        overlayError = Color(colors[13]),
        overlaySuccess = Color(colors[12]),
        noteSwatches = listOf(Color(colors[13]), Color(colors[12]), Color(colors[8])),
        isDark = dark,
    )
}
