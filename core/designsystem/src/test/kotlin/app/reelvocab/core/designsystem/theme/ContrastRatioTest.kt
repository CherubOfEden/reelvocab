package app.reelvocab.core.designsystem.theme

import org.junit.Assert.assertTrue
import org.junit.Test

class ContrastRatioTest {

    @Test
    fun darkTextPairsMeetAa() {
        val colors = ReelDarkColors
        assertPair("dark primary on base", colors.textPrimary, colors.base)
        assertPair("dark primary on surface", colors.textPrimary, colors.surface)
        assertPair("dark primary on surfaceHigh", colors.textPrimary, colors.surfaceHigh)
        assertPair("dark secondary on base", colors.textSecondary, colors.base)
        assertPair("dark secondary on surface", colors.textSecondary, colors.surface)
        assertPair("dark secondary on surfaceHigh", colors.textSecondary, colors.surfaceHigh)
    }

    @Test
    fun lightTextPairsMeetAa() {
        val colors = ReelLightColors
        assertPair("light primary on base", colors.textPrimary, colors.base)
        assertPair("light primary on surface", colors.textPrimary, colors.surface)
        assertPair("light primary on surfaceHigh", colors.textPrimary, colors.surfaceHigh)
        assertPair("light secondary on base", colors.textSecondary, colors.base)
        assertPair("light secondary on surface", colors.textSecondary, colors.surface)
        assertPair("light secondary on surfaceHigh", colors.textSecondary, colors.surfaceHigh)
    }

    @Test
    fun onAccentMeetsAaOnBothGradientEnds() {
        val dark = ReelDarkColors
        assertPair("dark onAccent on gradient start", dark.onAccent, dark.accentGradientStart)
        assertPair("dark onAccent on gradient end", dark.onAccent, dark.accentGradientEnd)
        val light = ReelLightColors
        assertPair("light onAccent on gradient start", light.onAccent, light.accentGradientStart)
        assertPair("light onAccent on gradient end", light.onAccent, light.accentGradientEnd)
    }

    private fun assertPair(name: String, foreground: androidx.compose.ui.graphics.Color, background: androidx.compose.ui.graphics.Color) {
        val ratio = contrastRatio(foreground, background)
        assertTrue(
            "$name contrast ${"%.2f".format(ratio)}:1 is below 4.5:1",
            ratio >= 4.5,
        )
    }
}
