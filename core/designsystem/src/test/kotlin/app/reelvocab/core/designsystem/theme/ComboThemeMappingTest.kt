package app.reelvocab.core.designsystem.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ComboThemeMappingTest {

    @Test
    fun comboColorsBuildEveryRoleForBothModes() {
        val combos = Combos
        assertTrue(combos.isNotEmpty())
        for (combo in combos) {
            for (dark in listOf(true, false)) {
                val lab = labColors(combo.colors.map { Color(it) }, dark)
                val colors = comboReelColors(combo, dark)
                assertEquals(lab.background, colors.base)
                assertEquals(lab.surface, colors.surface)
                assertEquals(lab.raised, colors.elevated)
                assertEquals(lab.accent, colors.accent)
                assertEquals(lab.accent2, colors.secondary)
                assertEquals(lab.text, colors.textPrimary)
                assertEquals(lab.onAccent, colors.onAccent)
                assertEquals(dark, colors.isDark)
                assertEquals(10, colors.noteSwatches.size)
                assertTrue(colors.overlayLight != colors.overlayDark)
                assertTrue(colors.error != colors.success)
                assertTrue(colors.orbTeal != colors.orbTeal.copy(alpha = 0f))
            }
        }
    }

    @Test
    fun comboErrorAndRewardMeetContrastOnSurface() {
        for (combo in Combos) {
            val dark = comboReelColors(combo, true)
            val light = comboReelColors(combo, false)
            assertTrue(labContrast(dark.error, dark.surface) >= 4.5f)
            assertTrue(labContrast(dark.success, dark.surface) >= 4.5f)
            assertTrue(labContrast(light.error, light.surface) >= 4.5f)
            assertTrue(labContrast(light.success, light.surface) >= 4.5f)
        }
    }

    @Test
    fun noComboDefaultsRemainUnchanged() {
        assertEquals(Color(0xFFFF7A8A), ReelDarkColors.error)
        assertEquals(Color(0xFF7FD6A8), ReelDarkColors.success)
        assertEquals(Color(0xFF157F91), ReelDarkColors.actionFill)
        assertEquals(Color.White, ReelDarkColors.overlayLight)
        assertEquals(Color.Black, ReelDarkColors.overlayDark)
        assertEquals(10, ReelDarkColors.noteSwatches.size)
        assertEquals(10, ReelLightColors.noteSwatches.size)
    }
}
