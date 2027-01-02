package app.reelvocab.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.*
import app.reelvocab.core.designsystem.theme.*
import kotlin.math.*

enum class ReeliMood { Idle, Listening, Thinking, Happy, Sleep }

@Composable
fun Reeli(mood: ReeliMood, animate: Boolean, modifier: Modifier = Modifier) {
    var t by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(animate) {
        if (!animate) return@LaunchedEffect
        val start = withFrameNanos { it }
        while (true) withFrameNanos { t = (it - start) / 1e9f }
    }
    val colors = ReelTheme.colors
    Canvas(modifier) {
        scale(size.minDimension / 100f, pivot = Offset.Zero) {
            val bob = sin(t * if (mood == ReeliMood.Sleep) 1.2f else 2.4f) * 1.8f
            translate(top = bob) {
                ears(colors, mood, t)
                body(colors)
                clapper(colors, mood, t)
                face(colors, mood, t)
            }
        }
    }
}

private fun DrawScope.ears(colors: ReelColors, mood: ReeliMood, t: Float) {
    val spin = when (mood) {
        ReeliMood.Listening -> t * 220f
        ReeliMood.Thinking -> t * 90f
        else -> 0f
    }
    listOf(11f, 89f).forEach { x ->
        val c = Offset(x, 64f)
        drawCircle(colors.reeliAccent, 9f, c)
        rotate(spin, c) {
            for (i in 0..2) {
                val a = i * 2f * PI.toFloat() / 3f
                drawCircle(colors.reeliInk, 2.2f, Offset(c.x + 5f * cos(a), c.y + 5f * sin(a)))
            }
        }
    }
}

private fun DrawScope.body(colors: ReelColors) {
    val corner = CornerRadius(14f, 14f)
    drawRoundRect(colors.reeliBody, Offset(15f, 39f), Size(70f, 51f), corner)
    drawRoundRect(colors.reeliAccent, Offset(15f, 39f), Size(70f, 51f), corner, style = Stroke(2f))
}

private fun DrawScope.clapper(colors: ReelColors, mood: ReeliMood, t: Float) {
    val open = when (mood) {
        ReeliMood.Happy -> 24f * abs(sin(t * 8f))
        ReeliMood.Listening -> 12f
        ReeliMood.Sleep -> 0f
        else -> 6f
    }
    rotate(-open, Offset(17f, 36f)) {
        drawRoundRect(colors.reeliAccent, Offset(15f, 25f), Size(70f, 11f), CornerRadius(3f, 3f))
        clipRect(17f, 25f, 83f, 36f) {
            for (i in 0..4) {
                val x = 22f + i * 14f
                drawLine(colors.reeliInk, Offset(x, 38f), Offset(x + 8f, 23f), 5f)
            }
        }
    }
}

private fun DrawScope.face(colors: ReelColors, mood: ReeliMood, t: Float) {
    val blink = if (t % 3.6f > 3.45f) 0.15f else 1f
    val lookX = if (mood == ReeliMood.Thinking) 2.5f * cos(t * 3f) else 0f
    val lookY = if (mood == ReeliMood.Thinking) 2.5f * sin(t * 3f) else 0f
    val line = Stroke(2.5f, cap = StrokeCap.Round)
    listOf(36f, 64f).forEach { x ->
        when (mood) {
            ReeliMood.Sleep -> drawArc(colors.reeliEye, 20f, 140f, false, Offset(x - 7f, 54f), Size(14f, 9f), style = line)
            ReeliMood.Happy -> drawArc(colors.reeliEye, 200f, 140f, false, Offset(x - 7f, 56f), Size(14f, 11f), style = line)
            else -> {
                val r = if (mood == ReeliMood.Listening) 9f else 8f
                drawOval(colors.reeliEye, Offset(x - r, 60f - r * blink), Size(r * 2f, r * 2f * blink))
                if (blink == 1f) {
                    drawCircle(colors.reeliInk, 4f, Offset(x + lookX, 61f + lookY))
                    drawCircle(colors.reeliEye, 1.3f, Offset(x + lookX + 1.5f, 59.5f + lookY))
                }
            }
        }
    }
    if (mood == ReeliMood.Listening) {
        drawCircle(colors.reeliEye, 3f, Offset(50f, 77f))
    } else {
        drawArc(colors.reeliEye, 25f, 130f, false, Offset(42f, 68f), Size(16f, 12f), style = line)
    }
}
