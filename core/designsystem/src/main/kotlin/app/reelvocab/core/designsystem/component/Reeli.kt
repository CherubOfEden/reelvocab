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
fun Reeli(mood: ReeliMood, animate: Boolean, modifier: Modifier = Modifier, showZzz: Boolean = true) {
    var t by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(animate) {
        if (!animate) return@LaunchedEffect
        val start = withFrameNanos { it }
        while (true) withFrameNanos { t = (it - start) / 1e9f }
    }
    Canvas(modifier) {
        scale(size.minDimension / 100f, pivot = Offset.Zero) {
            val bob = sin(t * if (mood == ReeliMood.Sleep) 1.2f else 2.4f) * 1.8f
            translate(top = bob) {
                ears(mood, t)
                body()
                clapper(mood, t)
                face(mood, t)
            }
            if (mood == ReeliMood.Sleep && showZzz) zzz(t)
        }
    }
}

private fun DrawScope.ears(mood: ReeliMood, t: Float) {
    val spin = when (mood) {
        ReeliMood.Listening -> t * 220f
        ReeliMood.Thinking -> t * 90f
        else -> 0f
    }
    listOf(11f, 89f).forEach { x ->
        val c = Offset(x, 64f)
        drawCircle(ReeliAccent, 9f, c)
        rotate(spin, c) {
            for (i in 0..2) {
                val a = i * 2f * PI.toFloat() / 3f
                drawCircle(ReeliInk, 2.2f, Offset(c.x + 5f * cos(a), c.y + 5f * sin(a)))
            }
        }
    }
}

private fun DrawScope.body() {
    val corner = CornerRadius(14f, 14f)
    drawRoundRect(ReeliBody, Offset(15f, 39f), Size(70f, 51f), corner)
    drawRoundRect(ReeliAccent, Offset(15f, 39f), Size(70f, 51f), corner, style = Stroke(2f))
}

private fun DrawScope.clapper(mood: ReeliMood, t: Float) {
    val open = when (mood) {
        ReeliMood.Happy -> 24f * abs(sin(t * 8f))
        ReeliMood.Listening -> 12f
        ReeliMood.Sleep -> 0f
        else -> 6f
    }
    rotate(-open, Offset(17f, 36f)) {
        drawRoundRect(ReeliAccent, Offset(15f, 25f), Size(70f, 11f), CornerRadius(3f, 3f))
        clipRect(17f, 25f, 83f, 36f) {
            for (i in 0..4) {
                val x = 22f + i * 14f
                drawLine(ReeliInk, Offset(x, 38f), Offset(x + 8f, 23f), 5f)
            }
        }
    }
}

private fun DrawScope.face(mood: ReeliMood, t: Float) {
    val blink = if (t % 3.6f > 3.45f) 0.15f else 1f
    val lookX = if (mood == ReeliMood.Thinking) 2.5f * cos(t * 3f) else 0f
    val lookY = if (mood == ReeliMood.Thinking) 2.5f * sin(t * 3f) else 0f
    val line = Stroke(2.5f, cap = StrokeCap.Round)
    listOf(36f, 64f).forEach { x ->
        when (mood) {
            ReeliMood.Sleep -> drawArc(ReeliEye, 20f, 140f, false, Offset(x - 7f, 54f), Size(14f, 9f), style = line)
            ReeliMood.Happy -> drawArc(ReeliEye, 200f, 140f, false, Offset(x - 7f, 56f), Size(14f, 11f), style = line)
            else -> {
                val r = if (mood == ReeliMood.Listening) 9f else 8f
                drawOval(ReeliEye, Offset(x - r, 60f - r * blink), Size(r * 2f, r * 2f * blink))
                if (blink == 1f) {
                    drawCircle(ReeliInk, 4f, Offset(x + lookX, 61f + lookY))
                    drawCircle(ReeliEye, 1.3f, Offset(x + lookX + 1.5f, 59.5f + lookY))
                }
            }
        }
    }
    if (mood == ReeliMood.Listening) {
        drawCircle(ReeliEye, 3f, Offset(50f, 77f))
    } else {
        drawArc(ReeliEye, 25f, 130f, false, Offset(42f, 68f), Size(16f, 12f), style = line)
    }
}

private fun DrawScope.zzz(t: Float) {
    for (i in 0..2) {
        val p = (t * 0.4f + i / 3f) % 1f
        val s = 5f + 6f * p
        val x = 66f + 22f * p
        val y = 22f - 20f * p
        val color = ReeliAccent.copy(alpha = sin(p * PI.toFloat()))
        drawLine(color, Offset(x, y), Offset(x + s, y), 2.2f, StrokeCap.Round)
        drawLine(color, Offset(x + s, y), Offset(x, y + s), 2.2f, StrokeCap.Round)
        drawLine(color, Offset(x, y + s), Offset(x + s, y + s), 2.2f, StrokeCap.Round)
    }
}
