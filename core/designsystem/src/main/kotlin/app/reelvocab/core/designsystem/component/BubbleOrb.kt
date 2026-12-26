package app.reelvocab.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.reelvocab.core.designsystem.theme.ReelTheme

enum class OrbState { Idle, Listening, Thinking, Sleeping, Success }

private const val ORB_TIME_CYCLE_MS = 3_600_000
private const val ORB_RADIUS_FIT = 1.50f
private const val STATIC_SUCCESS_TIME = 0.25f
private const val ORB_BODY_TEAL_ALPHA = 0.50f
private const val ORB_BODY_VIOLET_ALPHA = 0.55f
private const val ORB_BODY_ROSE_ALPHA = 0.60f
private const val ORB_HIGHLIGHT_HEIGHT_RATIO = 0.40f
private const val ORB_HIGHLIGHT_ROTATION = -30f
private const val ORB_MOVING_DRAW_ALPHA = 0.50f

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

    Canvas(
        modifier = modifier
            .size(size)
            .drawWithCache {
                val center = Offset(this.size.width / 2f, this.size.height / 2f)
                val radius = this.size.minDimension / 2f / ORB_RADIUS_FIT
                val diameter = radius * 2f
                val sphereRect = Rect(
                    left = center.x - radius,
                    top = center.y - radius,
                    right = center.x + radius,
                    bottom = center.y + radius,
                )
                val sphereClip = Path().apply { addOval(sphereRect) }

                val shadowRadius = radius * if (darkTheme) {
                    ORB_DARK_SHADOW_RADIUS_MULTIPLIER
                } else {
                    ORB_LIGHT_SHADOW_RADIUS_MULTIPLIER
                }
                val shadowCenter = Offset(
                    center.x,
                    center.y + if (darkTheme) 0f else ORB_LIGHT_SHADOW_OFFSET_DP.dp.toPx(),
                )
                val shadowColor = colors.auraViolet.copy(
                    alpha = if (darkTheme) ORB_DARK_SHADOW_ALPHA else ORB_LIGHT_SHADOW_ALPHA,
                )
                val shadowBrush = Brush.radialGradient(
                    colors = listOf(shadowColor, shadowColor.copy(alpha = 0f)),
                    center = shadowCenter,
                    radius = shadowRadius,
                )

                val bodyCenter = Offset(
                    sphereRect.left + diameter * 0.35f,
                    sphereRect.top + diameter * 0.30f,
                )
                val bodyCenterAlpha = if (darkTheme) 0.28f else 0.90f
                val bodyBrush = Brush.radialGradient(
                    0f to Color.White.copy(alpha = bodyCenterAlpha),
                    0.35f to colors.auraTeal.copy(alpha = ORB_BODY_TEAL_ALPHA),
                    0.70f to colors.auraViolet.copy(alpha = ORB_BODY_VIOLET_ALPHA),
                    1f to colors.auraRose.copy(alpha = ORB_BODY_ROSE_ALPHA),
                    center = bodyCenter,
                    radius = radius * 1.4f,
                )
                val bodyBaseColor = Color.White.copy(alpha = ORB_LIGHT_BODY_BASE_ALPHA)

                val auraSweep = listOf(
                    colors.auraGold.copy(alpha = ORB_MOVING_COLOR_ALPHA),
                    colors.auraRose.copy(alpha = ORB_MOVING_COLOR_ALPHA),
                    colors.auraViolet.copy(alpha = ORB_MOVING_COLOR_ALPHA),
                    colors.auraTeal.copy(alpha = ORB_MOVING_COLOR_ALPHA),
                    colors.auraGold.copy(alpha = ORB_MOVING_COLOR_ALPHA),
                )
                val movingBrush = Brush.sweepGradient(
                    colors = auraSweep,
                    center = center,
                )
                val featherPx = ORB_MOVING_COLOR_FEATHER_DP.dp.toPx()
                val maskInner = ((radius - featherPx) / radius).coerceIn(0f, 0.99f)
                val movingMaskBrush = Brush.radialGradient(
                    0f to Color.White,
                    maskInner to Color.White,
                    1f to Color.Transparent,
                    center = center,
                    radius = radius,
                )
                val movingLayerPaint = Paint()

                val depthEdge = if (darkTheme) {
                    Color.Black.copy(alpha = ORB_DEPTH_DARK_ALPHA)
                } else {
                    colors.auraViolet.copy(alpha = ORB_DEPTH_LIGHT_ALPHA)
                }
                val depthBrush = Brush.radialGradient(
                    0.70f to Color.Transparent,
                    1f to depthEdge,
                    center = center,
                    radius = radius,
                )

                val highlightCenter = Offset(
                    center.x - radius * 0.35f,
                    center.y - radius * 0.38f,
                )
                val highlightRadius = radius * ORB_HIGHLIGHT_RADIUS_FRACTION
                val highlightBrush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = ORB_HIGHLIGHT_ALPHA),
                        Color.Transparent,
                    ),
                    center = highlightCenter,
                    radius = highlightRadius,
                )

                val rimBrush = Brush.sweepGradient(
                    colors = listOf(
                        colors.auraGold.copy(alpha = ORB_RIM_ALPHA),
                        colors.auraRose.copy(alpha = ORB_RIM_ALPHA),
                        colors.auraViolet.copy(alpha = ORB_RIM_ALPHA),
                        colors.auraTeal.copy(alpha = ORB_RIM_ALPHA),
                        colors.auraGold.copy(alpha = ORB_RIM_ALPHA),
                    ),
                    center = center,
                )
                val rimStyle = Stroke(width = ORB_RIM_WIDTH_DP.dp.toPx())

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
                    val idleGlow = if (darkTheme) {
                        ORB_IDLE_GLOW_ALPHA
                    } else {
                        ORB_LIGHT_IDLE_GLOW_ALPHA
                    }
                    val orbAlpha = (glowAlpha / idleGlow).coerceIn(0f, 1f)

                    scale(scaleValue, scaleValue, pivot = center) {
                        drawCircle(
                            brush = shadowBrush,
                            radius = shadowRadius,
                            center = shadowCenter,
                            alpha = orbAlpha,
                        )
                        if (!darkTheme) {
                            drawCircle(
                                color = bodyBaseColor,
                                radius = radius,
                                center = center,
                                alpha = orbAlpha,
                            )
                        }
                        drawCircle(
                            brush = bodyBrush,
                            radius = radius,
                            center = center,
                            alpha = orbAlpha,
                        )
                        clipPath(sphereClip) {
                            drawIntoCanvas { canvas ->
                                canvas.saveLayer(sphereRect, movingLayerPaint)
                                rotate(degrees = rimRotation, pivot = center) {
                                    drawCircle(
                                        brush = movingBrush,
                                        radius = radius,
                                        center = center,
                                        alpha = ORB_MOVING_DRAW_ALPHA * orbAlpha,
                                    )
                                    drawCircle(
                                        brush = movingBrush,
                                        radius = radius,
                                        center = center,
                                        alpha = ORB_MOVING_DRAW_ALPHA * orbAlpha,
                                    )
                                }
                                drawCircle(
                                    brush = movingMaskBrush,
                                    radius = radius,
                                    center = center,
                                    blendMode = BlendMode.DstIn,
                                )
                                canvas.restore()
                            }
                            drawCircle(
                                brush = depthBrush,
                                radius = radius,
                                center = center,
                                alpha = orbAlpha,
                            )
                        }
                        rotate(degrees = ORB_HIGHLIGHT_ROTATION, pivot = highlightCenter) {
                            scale(
                                scaleX = 1f,
                                scaleY = ORB_HIGHLIGHT_HEIGHT_RATIO,
                                pivot = highlightCenter,
                            ) {
                                drawCircle(
                                    brush = highlightBrush,
                                    radius = highlightRadius,
                                    center = highlightCenter,
                                    alpha = orbAlpha,
                                )
                            }
                        }
                        rotate(degrees = rimRotation, pivot = center) {
                            drawCircle(
                                brush = rimBrush,
                                radius = radius,
                                center = center,
                                alpha = orbAlpha,
                                style = rimStyle,
                            )
                        }
                    }
                }
            },
        onDraw = {},
    )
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
