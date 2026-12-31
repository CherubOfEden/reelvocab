package app.reelvocab.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import app.reelvocab.core.designsystem.theme.ReelArgb
import app.reelvocab.core.designsystem.theme.ReelTheme
import kotlin.math.PI
import kotlin.math.sin

private val Tau = (2.0 * PI).toFloat()

@Composable
fun AuroraBackground(
    dark: Boolean,
    modifier: Modifier = Modifier,
    animate: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val reduceMotion = ReelTheme.motion.standardMs == 0
    val running = animate && !reduceMotion
    val clock = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        var last = 0L
        var frame = 0
        while (true) {
            withFrameNanos { now ->
                if (frame % 2 == 0) {
                    if (last != 0L) clock.floatValue += ((now - last) / 1_000_000_000f).coerceAtMost(0.1f)
                    last = now
                }
                frame++
            }
        }
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                val w = size.width
                val h = size.height
                val top = Color(if (dark) ReelArgb.DarkAuroraTop else ReelArgb.LightAuroraTop)
                val mid = Color(if (dark) ReelArgb.DarkAuroraMid else ReelArgb.LightAuroraMid)
                val bottom = Color(if (dark) ReelArgb.DarkAuroraBottom else ReelArgb.LightAuroraBottom)
                drawRect(Brush.verticalGradient(0f to top, 0.55f to mid, 1f to bottom))
                val t = clock.floatValue
                val ember = Color(ReelArgb.DarkEmber)
                val ex = w * (0.12f + 0.08f * sin(Tau * t / 47f))
                val ey = h * (0.93f + 0.03f * sin(Tau * t / 31f + 1f))
                val er = w * 0.95f
                drawCircle(
                    brush = Brush.radialGradient(
                        0f to ember.copy(alpha = if (dark) 0.20f else 0.32f), 1f to Color.Transparent,
                        center = Offset(ex, ey), radius = er,
                    ),
                    radius = er, center = Offset(ex, ey),
                )
                val cool = Color(if (dark) ReelArgb.DarkLumen else ReelArgb.DarkPulse)
                val cx = w * (0.9f + 0.05f * sin(Tau * t / 53f + 2f))
                val cy = h * (0.05f + 0.03f * sin(Tau * t / 37f))
                val cr = w * 0.8f
                drawCircle(
                    brush = Brush.radialGradient(
                        0f to cool.copy(alpha = if (dark) 0.10f else 0.16f), 1f to Color.Transparent,
                        center = Offset(cx, cy), radius = cr,
                    ),
                    radius = cr, center = Offset(cx, cy),
                )
            },
        content = content,
    )
}
