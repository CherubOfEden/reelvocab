First: merge pull request #40 (N2b Part 1, pure logic, CI green). Then: git checkout main && git pull && git checkout -b feature/aurora.
AUR Part 1 of 3 [APK]: palette and living background. One short line per answer with file:line. Do not plan at length.
1. In Palette.kt keep every existing token NAME and change the VALUES; add the new names Lumen, Pulse, Ember and keep the old names (gold, teal, rose) as aliases pointing at them.
Dark ("Dusk"): Base #161D33, Surface #212A45, Elevated #2A3354, Stroke #2E3652, TextPrimary #F2F5FB, TextSecondary #B7C0D6, TextTertiary #8A94AE, Lumen #4FE3D2, LumenDim #2FA89B, Pulse #8C7BFF, Ember #FFC27A, Rose #FF7A8A, Green #7FD6A8, OnAccent #07211F.
Light ("Dawn"): Base #EEF3FB, Surface #F9FBFF, Elevated #FFFFFF, Stroke #D5DEEF, TextPrimary #14213A, TextSecondary #4C5A78, TextTertiary #6B7893, Lumen #0A7F75, LumenDim #0B97A8, Pulse #6A58E6, Ember #E08A2B, Rose #C2384A, Green #2E7D55, OnAccent #FFFFFF.
Accent gradient: start Lumen, end #3FB6E6 in dark and #0B97A8 in light. Keep Orb tokens unchanged.
2. Run the contrast tests. If a pair fails 4.5:1, adjust only that value slightly and tell me which.
3. Create core/designsystem/component/AuroraBackground.kt with the code below. Move its colour literals into Palette.kt as AuroraTop, AuroraMid, AuroraBottom (dark and light) and reference them. Wire animate to the Reduce motion setting.
4. Gallery: add a section that shows AuroraBackground in dark and light side by side with a sample card over each (use the current surface for now).
Do NOT apply the background to the app yet and do not remove any borders (Part 2).
BEGIN CODE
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
    val clock = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(animate) {
        if (!animate) return@LaunchedEffect
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                if (last != 0L) clock.floatValue += ((now - last) / 1_000_000_000f).coerceAtMost(0.1f)
                last = now
            }
        }
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                val w = size.width
                val h = size.height
                val top = if (dark) Color(0xFF121A2B) else Color(0xFFE9F2FC)
                val mid = if (dark) Color(0xFF1B2340) else Color(0xFFF4F1FF)
                val bottom = if (dark) Color(0xFF2B2347) else Color(0xFFFDF3EC)
                drawRect(Brush.verticalGradient(0f to top, 0.55f to mid, 1f to bottom))
                val t = clock.floatValue
                val ember = Color(0xFFFFC27A)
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
                val cool = if (dark) Color(0xFF4FE3D2) else Color(0xFF8C7BFF)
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
END CODE
5. Commit, push, wait for CI green, APK BLOCK. Test card: every tab in dark and light (the colours change everywhere; layouts must not break), the gallery Aurora section, font scale 1.3.
Then stop and say "Say next for AUR Part 2".
