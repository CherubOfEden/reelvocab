package app.reelvocab.core.designsystem.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import app.reelvocab.core.designsystem.theme.ReelTheme

@Composable
fun Modifier.reelPress(enabled: Boolean = true): Modifier {
    val motion = ReelTheme.motion
    val reduced = motion.standardMs == 0 || motion.pressScale == 1f
    val active = enabled && !reduced
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (active && pressed) motion.pressScale else 1f,
        animationSpec = if (reduced) snap() else motion.pressSpec,
        label = "reelPressScale",
    )
    val pressModifier = if (active) {
        Modifier.pointerInput(enabled) {
            awaitEachGesture {
                val down = awaitFirstDown(
                    requireUnconsumed = false,
                    pass = PointerEventPass.Initial,
                )
                pressed = true
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) break
                }
                pressed = false
            }
        }
    } else {
        Modifier
    }
    return this
        .then(pressModifier)
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
}
