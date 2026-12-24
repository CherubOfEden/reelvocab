package app.reelvocab.core.designsystem.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

@Composable
fun Modifier.reelSurface(level: Int, shape: Shape, fill: Color? = null): Modifier {
    val colors = ReelTheme.colors
    val resolved = level.coerceIn(0, 3)
    val surfaceFill = when (resolved) {
        0 -> colors.base
        1, 2 -> colors.surface
        else -> colors.surfaceHigh
    }
    val resolvedFill = fill ?: surfaceFill
    var modifier = this
    if (!colors.isDark && resolved == 2) {
        modifier = modifier.shadow(
            elevation = 10.dp,
            shape = shape,
            clip = false,
            ambientColor = colors.textPrimary.copy(alpha = 0.18f),
            spotColor = colors.textPrimary.copy(alpha = 0.22f),
        )
    }
    if (!colors.isDark && resolved == 3) {
        modifier = modifier.shadow(
            elevation = 24.dp,
            shape = shape,
            clip = false,
            ambientColor = colors.textPrimary.copy(alpha = 0.18f),
            spotColor = colors.textPrimary.copy(alpha = 0.22f),
        )
    }
    modifier = modifier
        .clip(shape)
        .background(resolvedFill, shape)
    if (colors.isDark && resolved == 2) {
        val glow = colors.gold.copy(alpha = 0.10f)
        val fade = colors.gold.copy(alpha = 0f)
        modifier = modifier.drawBehind {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(glow, fade),
                    center = Offset(0f, 0f),
                    radius = size.maxDimension * 0.75f,
                ),
            )
        }
    }
    if (resolved == 1 || resolved == 2) {
        modifier = modifier.border(
            width = 1.dp,
            brush = Brush.verticalGradient(listOf(colors.highlight, colors.strokeSubtle)),
            shape = shape,
        )
    }
    return modifier
}

object ReelBrushes {
    val accent: Brush
        @Composable
        @ReadOnlyComposable
        get() {
            val colors = ReelTheme.colors
            return Brush.linearGradient(
                listOf(colors.accentGradientStart, colors.accentGradientEnd),
            )
        }

    val aura: Brush
        @Composable
        @ReadOnlyComposable
        get() {
            val colors = ReelTheme.colors
            return Brush.sweepGradient(
                listOf(
                    colors.auraGold.copy(alpha = 0.35f),
                    colors.auraRose.copy(alpha = 0.35f),
                    colors.auraViolet.copy(alpha = 0.35f),
                    colors.auraTeal.copy(alpha = 0.35f),
                ),
            )
        }
}
