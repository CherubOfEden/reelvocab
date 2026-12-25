package app.reelvocab.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.reelvocab.core.designsystem.theme.ReelTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun GoalRing(
    reviewedToday: Int,
    goal: Int,
    modifier: Modifier = Modifier,
    diameter: Dp = 84.dp,
    celebrationToken: Int = 0,
    onCelebrationFinished: () -> Unit = {},
) {
    val colors = ReelTheme.colors
    val motion = ReelTheme.motion
    val haptics = ReelTheme.haptics
    val effectiveGoal = goal.coerceAtLeast(1)
    val progress = (reviewedToday.toFloat() / effectiveGoal).coerceIn(0f, 1f)
    val reached = reviewedToday >= effectiveGoal
    val celebration = remember { Animatable(0f) }

    LaunchedEffect(celebrationToken) {
        if (celebrationToken <= 0) return@LaunchedEffect
        haptics.goalReached()
        try {
            if (motion.celebrationMs <= 0 || motion.standardMs == 0) {
                celebration.snapTo(1f)
            } else {
                celebration.snapTo(0f)
                celebration.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = motion.celebrationMs,
                        easing = LinearEasing,
                    ),
                )
            }
        } finally {
            onCelebrationFinished()
        }
    }

    val celebrationProgress = celebration.value
    val pulse = if (celebrationProgress > 0f && celebrationProgress < 1f) {
        sin(celebrationProgress * PI).toFloat()
    } else {
        0f
    }
    val ringScale = 1f + pulse * 0.08f
    val shownReviewed = rememberCountUpValue(reviewedToday)

    Box(
        modifier = modifier.size(diameter),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = ringScale
                    scaleY = ringScale
                },
        ) {
            val stroke = 4.dp.toPx()
            val inset = stroke / 2f
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawArc(
                color = colors.strokeSubtle,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke),
            )
            if (progress > 0f) {
                drawArc(
                    color = colors.gold.copy(alpha = 0.26f),
                    startAngle = -90f,
                    sweepAngle = progress * 360f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = stroke * 2.4f, cap = StrokeCap.Round),
                )
                drawArc(
                    color = colors.gold,
                    startAngle = -90f,
                    sweepAngle = progress * 360f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
            }
            if (celebrationProgress > 0f && celebrationProgress < 1f) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val maxDistance = size.minDimension * 0.5f
                repeat(PARTICLE_COUNT) { index ->
                    val angle = (index.toFloat() / PARTICLE_COUNT) * (2f * PI.toFloat()) -
                        (PI.toFloat() / 2f)
                    val distance = maxDistance * (0.25f + 0.65f * celebrationProgress)
                    val particleRadius = 3.dp.toPx() * (1f - celebrationProgress * 0.55f)
                    val tint = when (index % 3) {
                        0 -> colors.gold
                        1 -> colors.secondary
                        else -> colors.accent
                    }
                    drawCircle(
                        color = tint.copy(alpha = (1f - celebrationProgress).coerceIn(0f, 1f)),
                        radius = particleRadius,
                        center = Offset(
                            x = center.x + cos(angle) * distance,
                            y = center.y + sin(angle) * distance,
                        ),
                    )
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = shownReviewed.toString(),
                style = ReelTheme.type.displayM.copy(fontSize = 28.sp, lineHeight = 30.sp),
                color = if (reached) colors.gold else colors.textPrimary,
            )
        }
    }
}

private const val PARTICLE_COUNT = 12
