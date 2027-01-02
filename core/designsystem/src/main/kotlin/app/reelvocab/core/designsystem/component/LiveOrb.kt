package app.reelvocab.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import app.reelvocab.core.designsystem.theme.ReelTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun LiveOrb(on: Boolean, animate: Boolean, modifier: Modifier = Modifier) {
    var t by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(on, animate) {
        if (!animate) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) {
            withFrameNanos { now ->
                t += (now - last) / 1e9f * (if (on) 1.3f else 0.45f)
                last = now
            }
        }
    }
    val colors = ReelTheme.colors
    Canvas(modifier) {
        val c = center
        val r = size.minDimension / 2f
        val a = if (on) 1f else 0.65f
        val breathe = 1f + 0.06f * sin(t * 2.2f)
        drawCircle(
            Brush.radialGradient(
                0.4f to colors.orbAqua.copy(alpha = 0.55f * a), 1f to Color.Transparent,
                center = c, radius = r * breathe,
            ),
            r * breathe, c,
        )
        val base = r * 0.74f * breathe
        val path = Path()
        for (i in 0..72) {
            val g = i / 72f * 2f * PI.toFloat()
            val w = 1f + 0.06f * sin(3f * g + t * 1.8f) + 0.04f * sin(2f * g - t * 2.4f)
            val x = c.x + base * w * cos(g)
            val y = c.y + base * w * sin(g)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        drawPath(
            path,
            Brush.radialGradient(
                0f to colors.orbViolet.copy(alpha = 0.25f * a),
                0.65f to colors.orbBlue.copy(alpha = 0.55f * a),
                1f to colors.orbAqua.copy(alpha = a),
                center = c, radius = base * 1.1f,
            ),
        )
        rotate(t * 75f, c) {
            drawPath(
                path,
                Brush.sweepGradient(
                    listOf(colors.orbAqua, colors.orbBlue, colors.orbViolet, colors.orbAqua),
                    c,
                ),
                alpha = a,
                style = Stroke(width = r * 0.11f),
            )
        }
        drawCircle(colors.orbHighlight.copy(alpha = 0.8f * a), r * 0.1f, Offset(c.x - base * 0.38f, c.y - base * 0.42f))
    }
}
