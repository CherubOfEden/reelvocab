package app.reelvocab.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.matchParentSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.reelvocab.core.designsystem.theme.ReelDarkColors
import app.reelvocab.core.designsystem.theme.ReelTheme

enum class OrbState { Idle, Listening, Thinking, Sleeping, Success }

private const val ORB_TIME_CYCLE_MS = 3_600_000
private const val ORB_RADIUS_FIT = 1.40f
private const val STATIC_SUCCESS_TIME = 0.25f

@Composable
fun BubbleOrb(
    state: OrbState,
    level: Float = 0f,
    size: Dp = 96.dp,
    modifier: Modifier = Modifier,
) {
    val colors = ReelTheme.colors
    val motion = ReelTheme.motion
    val reduced = motion.standardMs == 0
    val darkTheme = colors.isDark
    val lifecycleOwner = LocalLifecycleOwner.current
    var visible by remember(lifecycleOwner) {
        mutableStateOf(
            lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED),
        )
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, _ ->
            visible = lifecycleOwner.lifecycle.currentState
                .isAtLeast(Lifecycle.State.RESUMED)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val timeState: State<Float> = if (visible && !reduced) {
        val transition = rememberInfiniteTransition(label = "bubbleOrb")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = ORB_TIME_CYCLE_MS,
                    easing = LinearEasing,
                ),
                repeatMode = RepeatMode.Restart,
            ),
            label = "bubbleOrbTime",
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    val levelState: State<Float> = animateFloatAsState(
        targetValue = if (level.isFinite()) level.coerceIn(0f, 1f) else 0f,
        animationSpec = if (reduced || !visible) snap() else motion.pressSpec,
        label = "bubbleOrbLevel",
    )

    var displayedState by remember { mutableStateOf(state) }
    var fromState by remember { mutableStateOf(state) }
    var successStartTime by remember { mutableFloatStateOf(0f) }
    val stateBlend = remember { Animatable(1f) }
    LaunchedEffect(state) {
        if (state == OrbState.Success) {
            successStartTime = timeState.value * ORB_CYCLE_SECONDS
        }
        if (state != displayedState) {
            fromState = displayedState
            displayedState = state
            stateBlend.snapTo(0f)
            stateBlend.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = ORB_STATE_FADE_MS,
                    easing = motion.standardEasing,
                ),
            )
        }
    }

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        if (!darkTheme) {
            Spacer(
                modifier = Modifier
                    .size((size.value / ORB_RADIUS_FIT).dp)
                    .offset(y = ORB_LIGHT_SHADOW_OFFSET_DP.dp)
                    .shadow(
                        elevation = ORB_LIGHT_SHADOW_BLUR_DP.dp,
                        shape = CircleShape,
                        clip = false,
                        ambientColor = colors.auraViolet.copy(alpha = ORB_LIGHT_SHADOW_ALPHA),
                        spotColor = colors.auraViolet.copy(alpha = ORB_LIGHT_SHADOW_ALPHA),
                    ),
            )
        }
        Spacer(
            modifier = Modifier
                .matchParentSize()
                .drawWithCache {
                    val center = Offset(this.size.width / 2f, this.size.height / 2f)
                    val radius = this.size.minDimension / 2f / ORB_RADIUS_FIT
                    val glowRadiusMultiplier = if (darkTheme) {
                        ORB_GLOW_RADIUS_MULTIPLIER
                    } else {
                        ORB_LIGHT_GLOW_RADIUS_MULTIPLIER
                    }
                    val glowRadius = radius * glowRadiusMultiplier

                val goldGlow = Brush.radialGradient(
                    colors = listOf(colors.auraGold, Color.Transparent),
                    center = center,
                    radius = glowRadius,
                )
                val violetGlow = Brush.radialGradient(
                    colors = listOf(colors.auraViolet, Color.Transparent),
                    center = center,
                    radius = glowRadius,
                )
                val sphereBrush = Brush.radialGradient(
                    colors = listOf(ReelDarkColors.elevated, ReelDarkColors.base),
                    center = Offset(
                        center.x - radius * 0.28f,
                        center.y - radius * 0.28f,
                    ),
                    radius = radius * 1.35f,
                )
                val rimBrush = Brush.sweepGradient(
                    colors = listOf(
                        colors.auraGold.copy(alpha = 0.60f),
                        colors.auraRose.copy(alpha = 0.50f),
                        colors.auraViolet.copy(alpha = 0.60f),
                        colors.auraTeal.copy(alpha = 0.40f),
                        colors.auraGold.copy(alpha = 0.60f),
                    ),
                    center = center,
                )
                val rimStyle = Stroke(
                    width = radius * 0.10f,
                    cap = StrokeCap.Round,
                )
                val highlightColor = colors.highlight.copy(alpha = 0.16f)
                val highlightInset = radius * 0.18f
                val highlightTopLeft = Offset(
                    center.x - radius + highlightInset,
                    center.y - radius + highlightInset,
                )
                val highlightSize = Size(
                    (radius - highlightInset) * 2f,
                    (radius - highlightInset) * 2f,
                )
                val highlightStyle = Stroke(
                    width = radius * 0.12f,
                    cap = StrokeCap.Round,
                )
                val reflectionCenter = Offset(center.x, center.y + radius * 0.58f)
                val reflectionRadius = radius * 0.58f
                val reflectionBrush = Brush.radialGradient(
                    colors = listOf(
                        colors.auraTeal.copy(alpha = 0.10f),
                        Color.Transparent,
                    ),
                    center = reflectionCenter,
                    radius = reflectionRadius,
                )
                val sphereClip = Path().apply {
                    addOval(
                        Rect(
                            left = center.x - radius,
                            top = center.y - radius,
                            right = center.x + radius,
                            bottom = center.y + radius,
                        ),
                    )
                }

                onDrawBehind {
                    val globalTime = timeState.value * ORB_CYCLE_SECONDS
                    val levelValue = levelState.value.coerceIn(0f, 1f)
                    val blend = stateBlend.value.coerceIn(0f, 1f)
                    val current = displayedState
                    val previous = fromState
                    val currentTime = orbStateTime(
                        state = current,
                        globalTime = globalTime,
                        reduced = reduced,
                        successStartTime = successStartTime,
                    )
                    val previousTime = orbStateTime(
                        state = previous,
                        globalTime = globalTime,
                        reduced = reduced,
                        successStartTime = successStartTime,
                    )
                    val scaleValue = lerpOrb(
                        orbScale(previous, levelValue, previousTime),
                        orbScale(current, levelValue, currentTime),
                        blend,
                    )
                    val rimRotation = lerpOrb(
                        orbRimRotation(previous, previousTime),
                        orbRimRotation(current, currentTime),
                        blend,
                    )
                    val glowAlpha = lerpOrb(
                        orbGlowAlpha(previous, levelValue, previousTime, darkTheme),
                        orbGlowAlpha(current, levelValue, currentTime, darkTheme),
                        blend,
                    )
                    val glowMix = lerpOrb(
                        orbGlowColourMix(previous, previousTime),
                        orbGlowColourMix(current, currentTime),
                        blend,
                    ).coerceIn(0f, 1f)
                    val idleGlow = if (darkTheme) {
                        ORB_IDLE_GLOW_ALPHA
                    } else {
                        ORB_LIGHT_IDLE_GLOW_ALPHA
                    }
                    val orbAlpha = (glowAlpha / idleGlow).coerceIn(0f, 1f)
                    val rimAlpha = if (darkTheme) {
                        orbAlpha
                    } else {
                        (ORB_LIGHT_RIM_ALPHA * orbAlpha).coerceIn(0f, 1f)
                    }
                    val goldAlpha = (glowAlpha * (1f - glowMix)).coerceIn(0f, 1f)
                    val violetAlpha = (glowAlpha * glowMix).coerceIn(0f, 1f)

                    scale(scaleValue, scaleValue, pivot = center) {
                        drawCircle(
                            brush = goldGlow,
                            radius = glowRadius,
                            center = center,
                            alpha = goldAlpha,
                        )
                        drawCircle(
                            brush = violetGlow,
                            radius = glowRadius,
                            center = center,
                            alpha = violetAlpha,
                        )
                        drawCircle(
                            brush = sphereBrush,
                            radius = radius,
                            center = center,
                            alpha = orbAlpha,
                        )
                        rotate(degrees = rimRotation, pivot = center) {
                            drawCircle(
                                brush = rimBrush,
                                radius = radius * 0.93f,
                                center = center,
                                alpha = rimAlpha,
                                style = rimStyle,
                            )
                        }
                        drawArc(
                            color = highlightColor,
                            startAngle = 205f,
                            sweepAngle = 70f,
                            useCenter = false,
                            topLeft = highlightTopLeft,
                            size = highlightSize,
                            alpha = orbAlpha,
                            style = highlightStyle,
                        )
                        clipPath(sphereClip) {
                            drawCircle(
                                brush = reflectionBrush,
                                radius = reflectionRadius,
                                center = reflectionCenter,
                                alpha = orbAlpha,
                            )
                        }
                    }
                }
                },
        )
    }
}

private fun orbStateTime(
    state: OrbState,
    globalTime: Float,
    reduced: Boolean,
    successStartTime: Float,
): Float {
    if (reduced) {
        return if (state == OrbState.Success) STATIC_SUCCESS_TIME else 0f
    }
    if (state != OrbState.Success) return globalTime
    val elapsed = globalTime - successStartTime
    val wrapped = elapsed % ORB_CYCLE_SECONDS
    return if (wrapped < 0f) wrapped + ORB_CYCLE_SECONDS else wrapped
}

private fun lerpOrb(from: Float, to: Float, fraction: Float): Float =
    from + (to - from) * fraction
