package app.reelvocab.core.designsystem.component

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.reelvocab.core.designsystem.theme.ReelTheme

@Composable
fun Skeleton(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(ReelTheme.radius.tile),
) {
    val colors = ReelTheme.colors
    val motion = ReelTheme.motion
    val progress = rememberSkeletonProgress(motion.skeletonMs)
    Box(
        modifier = modifier
            .clip(shape)
            .background(colors.elevated)
            .drawBehind {
                if (progress <= 0f) return@drawBehind
                val band = size.width * 0.42f
                val x = -band + (size.width + band) * progress
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(colors.elevated, colors.surfaceHigh, colors.elevated),
                        start = Offset(x, 0f),
                        end = Offset(x + band, size.height),
                    ),
                )
            },
    )
}

@Composable
private fun rememberSkeletonProgress(durationMs: Int): Float {
    val progress = if (durationMs > 0) {
        val transition = rememberInfiniteTransition(label = "skeleton")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = durationMs, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "skeletonSweep",
        )
        value
    } else {
        0f
    }
    return progress
}

@Composable
fun SkeletonList(
    modifier: Modifier = Modifier,
    rows: Int = 3,
    rowHeight: Dp = 72.dp,
) {
    val spacing = ReelTheme.spacing
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.m),
    ) {
        repeat(rows) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(rowHeight),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.m),
            ) {
                Skeleton(
                    modifier = Modifier.size(spacing.tile),
                    shape = RoundedCornerShape(ReelTheme.radius.input),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    Skeleton(
                        modifier = Modifier
                            .fillMaxWidth(0.55f)
                            .height(16.dp),
                    )
                    Skeleton(
                        modifier = Modifier
                            .fillMaxWidth(0.85f)
                            .height(12.dp),
                    )
                }
            }
        }
    }
}
