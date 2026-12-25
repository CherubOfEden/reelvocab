package app.reelvocab.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import app.reelvocab.core.designsystem.theme.ReelTheme
import app.reelvocab.core.designsystem.theme.countUpValue

@Composable
fun rememberCountUpValue(value: Int): Int {
    val motion = ReelTheme.motion
    var from by remember { mutableIntStateOf(value) }
    var target by remember { mutableIntStateOf(value) }
    val progress = remember { Animatable(1f) }
    LaunchedEffect(value) {
        if (value == target) return@LaunchedEffect
        from = countUpValue(from, target, progress.value)
        target = value
        if (motion.countUpMs <= 0) {
            progress.snapTo(1f)
        } else {
            progress.snapTo(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = motion.countUpMs,
                    easing = motion.countUpEasing,
                ),
            )
        }
    }
    return countUpValue(from, target, progress.value)
}

@Composable
fun CountUpText(
    value: Int,
    modifier: Modifier = Modifier,
    style: TextStyle = ReelTheme.type.bodyM,
    color: Color = ReelTheme.colors.textPrimary,
) {
    Text(
        text = rememberCountUpValue(value).toString(),
        modifier = modifier,
        style = style,
        color = color,
    )
}
