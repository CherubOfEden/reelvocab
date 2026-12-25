package app.reelvocab.core.designsystem.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import app.reelvocab.core.designsystem.theme.ReelTheme

@Composable
fun FlipCard(
    flipped: Boolean,
    modifier: Modifier = Modifier,
    front: @Composable () -> Unit,
    back: @Composable () -> Unit,
) {
    val motion = ReelTheme.motion
    val density = LocalDensity.current.density
    val rotation by animateFloatAsState(
        targetValue = if (flipped) 180f else 0f,
        animationSpec = if (motion.flipMs <= 0 || motion.standardMs == 0) {
            snap()
        } else {
            tween(durationMillis = motion.flipMs, easing = motion.standardEasing)
        },
        label = "flipCardRotation",
    )
    val showBack = rotation >= 90f
    Box(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                rotationY = rotation
                cameraDistance = 12f * density
            },
    ) {
        if (showBack) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        rotationY = 180f
                        cameraDistance = 12f * density
                    },
            ) {
                back()
            }
        } else {
            Box(modifier = Modifier.fillMaxWidth()) {
                front()
            }
        }
    }
}
