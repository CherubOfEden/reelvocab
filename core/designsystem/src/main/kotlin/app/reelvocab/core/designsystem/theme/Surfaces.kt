package app.reelvocab.core.designsystem.theme

import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

@Composable
fun Modifier.reelSurface(level: Int, shape: Shape, fill: Color? = null): Modifier {
    val colors = ReelTheme.colors
    val resolved = level.coerceIn(0, 3)
    return when (resolved) {
        0 -> this
        1, 2 -> glass(shape = shape, dark = colors.isDark, level = resolved)
        else -> {
            val tint = if (colors.isDark) {
                Color(ReelArgb.GlassBlack).copy(alpha = 0.45f)
            } else {
                Color(ReelArgb.GlassTintLight).copy(alpha = 0.20f)
            }
            this
                .shadow(
                    elevation = 24.dp,
                    shape = shape,
                    clip = false,
                    ambientColor = tint,
                    spotColor = tint,
                )
                .clip(shape)
                .background(fill ?: colors.surfaceHigh, shape)
        }
    }
}

fun Modifier.glassBar(dark: Boolean): Modifier {
    val fill = if (dark) Color(ReelArgb.DarkGlassBar) else Color(ReelArgb.LightGlassBar)
    return this
        .background(fill)
        .drawBehind {
            val h = minOf(56.dp.toPx(), size.height)
            drawRect(
                brush = Brush.verticalGradient(
                    0f to Color(ReelArgb.GlassWhite).copy(alpha = if (dark) 0.09f else 0.55f),
                    1f to Color.Transparent,
                    startY = 0f, endY = h,
                ),
                size = Size(size.width, h),
            )
        }
}

fun Modifier.glass(shape: Shape, dark: Boolean, level: Int = 1): Modifier =
    this.clip(shape).background(if (dark) DeepDarkSurface else DeepLightSurface)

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
