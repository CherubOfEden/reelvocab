AUR 3b [APK]: calm fills, living orb, finish the header. Stay on feature/aurora. Do not plan at length. Do not merge. Commit and push after each step. One short line per step with file:line.

1. No bright teal as a fill anywhere. In Palette.kt add ActionFillDark = Color(0xFF2C4A52), ActionFillLight = Color(0xFF2E5A66). Use them for all filled primary buttons and the notification badge, with text #E9EEF1 (dark) and #FFFFFF (light). The selected bottom tab pill becomes white 8% (dark) or ink 8% (light). Teal stays only on small text, icons and accent bars.

2. Accessibility: set TokenContrastTest back to 4.5. In the light theme set primary to #256A64 and reward to #855A22. If a pair still fails, report it instead of lowering the test.

3. If you removed monospace from code text in MarkdownTransformation.kt, restore it. The Jost rule is for interface text only.

4. In Palette.kt add OrbAqua = Color(0xFF4FE3D2), OrbBlue = Color(0xFF4AA8FF), OrbViolet = Color(0xFF8C7BFF). Create core/designsystem/.../component/LiveOrb.kt with the code below, typed exactly. Fix only compile errors.

5. In HomeHeader.kt use LiveOrb(on = bubble is running, animate = !reduceMotion, Modifier.size(40.dp)) inside a 48dp circular clickable box with no background, shadow or border (there is a faint square behind the current orb). Tap does exactly what the old bubble icon did, including permissions. Content description "Turn capture bubble on/off" to match the state. Update the first-run guide target.

6. APK BLOCK, then stop.

BEGIN CODE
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
import app.reelvocab.core.designsystem.theme.OrbAqua
import app.reelvocab.core.designsystem.theme.OrbBlue
import app.reelvocab.core.designsystem.theme.OrbViolet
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
    Canvas(modifier) {
        val c = center
        val r = size.minDimension / 2f
        val a = if (on) 1f else 0.65f
        val breathe = 1f + 0.06f * sin(t * 2.2f)
        drawCircle(
            Brush.radialGradient(
                0.4f to OrbAqua.copy(alpha = 0.55f * a), 1f to Color.Transparent,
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
                0f to OrbViolet.copy(alpha = 0.25f * a),
                0.65f to OrbBlue.copy(alpha = 0.55f * a),
                1f to OrbAqua.copy(alpha = a),
                center = c, radius = base * 1.1f,
            ),
        )
        rotate(t * 75f, c) {
            drawPath(
                path,
                Brush.sweepGradient(listOf(OrbAqua, OrbBlue, OrbViolet, OrbAqua), c),
                alpha = a,
                style = Stroke(width = r * 0.11f),
            )
        }
        drawCircle(Color.White.copy(alpha = 0.8f * a), r * 0.1f, Offset(c.x - base * 0.38f, c.y - base * 0.42f))
    }
}
END CODE
