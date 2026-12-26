package app.reelvocab.core.designsystem.component

import kotlin.math.PI
import kotlin.math.sin

data class OrbParams(
    val scale: Float,
    val rimRotation: Float,
    val glowAlpha: Float,
    val glowColourMix: Float,
)

internal const val ORB_IDLE_GLOW_ALPHA = 0.20f
internal const val ORB_LIGHT_IDLE_GLOW_ALPHA = 0.45f
internal const val ORB_DARK_SHADOW_ALPHA = 0.22f
internal const val ORB_DARK_SHADOW_RADIUS_MULTIPLIER = 1.40f
internal const val ORB_LIGHT_SHADOW_ALPHA = 0.30f
internal const val ORB_LIGHT_SHADOW_OFFSET_DP = 6f
internal const val ORB_LIGHT_SHADOW_RADIUS_MULTIPLIER = 1.30f
internal const val ORB_LIGHT_BODY_BASE_ALPHA = 0.70f
internal const val ORB_MOVING_COLOR_ALPHA = 0.35f
internal const val ORB_MOVING_COLOR_FEATHER_DP = 6f
internal const val ORB_DEPTH_DARK_ALPHA = 0.30f
internal const val ORB_DEPTH_LIGHT_ALPHA = 0.25f
internal const val ORB_HIGHLIGHT_ALPHA = 0.45f
internal const val ORB_HIGHLIGHT_RADIUS_FRACTION = 0.20f
internal const val ORB_RIM_ALPHA = 0.55f
internal const val ORB_RIM_WIDTH_DP = 1.5f
internal const val ORB_CYCLE_SECONDS = 3600f
internal const val ORB_STATE_FADE_MS = 300

private const val ORB_SUCCESS_PULSE_SECONDS = 0.50f
private const val ORB_SUCCESS_GLOW_ALPHA = 0.40f
private const val ORB_LIGHT_SUCCESS_GLOW_ALPHA = 0.90f
private const val TWO_PI = (2.0 * PI).toFloat()

fun orbParams(
    state: OrbState,
    level: Float,
    timeSeconds: Float,
    isDark: Boolean = true,
): OrbParams = OrbParams(
    scale = orbScale(state, level, timeSeconds),
    rimRotation = orbRimRotation(state, timeSeconds),
    glowAlpha = orbGlowAlpha(state, level, timeSeconds, isDark),
    glowColourMix = orbGlowColourMix(state, timeSeconds),
)

internal fun orbScale(state: OrbState, level: Float, timeSeconds: Float): Float {
    val t = safeTime(timeSeconds)
    val clampedLevel = safeLevel(level)
    return when (state) {
        OrbState.Idle -> 1f + 0.03f * sin(TWO_PI * t / 6f)
        OrbState.Listening -> 0.94f + 0.12f * clampedLevel
        OrbState.Thinking -> 1f
        OrbState.Sleeping -> 1f + 0.03f * sin(TWO_PI * t / 12f)
        OrbState.Success -> 1f + 0.03f * sin(TWO_PI * t / 6f)
    }
}

internal fun orbRimRotation(state: OrbState, timeSeconds: Float): Float {
    val t = safeTime(timeSeconds)
    val period = when (state) {
        OrbState.Idle -> 40f
        OrbState.Listening -> 10f
        OrbState.Thinking -> 3f
        OrbState.Sleeping -> 180f
        OrbState.Success -> 40f
    }
    return wrapDegrees(t / period * 360f)
}

internal fun orbGlowAlpha(
    state: OrbState,
    level: Float,
    timeSeconds: Float,
    isDark: Boolean = true,
): Float {
    val t = safeTime(timeSeconds)
    val clampedLevel = safeLevel(level)
    val idleGlow = if (isDark) ORB_IDLE_GLOW_ALPHA else ORB_LIGHT_IDLE_GLOW_ALPHA
    return when (state) {
        OrbState.Idle -> idleGlow
        OrbState.Listening -> idleGlow + 0.10f * clampedLevel
        OrbState.Thinking -> idleGlow
        OrbState.Sleeping -> idleGlow * 0.60f
        OrbState.Success -> successGlowAlpha(t, isDark)
    }
}

internal fun orbGlowColourMix(state: OrbState, timeSeconds: Float): Float {
    val t = safeTime(timeSeconds)
    return when (state) {
        OrbState.Thinking -> 0.5f + 0.5f * sin(TWO_PI * t / 4f)
        else -> 0f
    }
}

private fun successGlowAlpha(timeSeconds: Float, isDark: Boolean): Float {
    val idleGlow = if (isDark) ORB_IDLE_GLOW_ALPHA else ORB_LIGHT_IDLE_GLOW_ALPHA
    val peakGlow = if (isDark) ORB_SUCCESS_GLOW_ALPHA else ORB_LIGHT_SUCCESS_GLOW_ALPHA
    if (timeSeconds >= ORB_SUCCESS_PULSE_SECONDS) return idleGlow
    val progress = timeSeconds / ORB_SUCCESS_PULSE_SECONDS
    val pulse = sin(PI * progress).toFloat().coerceIn(0f, 1f)
    return idleGlow + (peakGlow - idleGlow) * pulse
}

private fun safeTime(timeSeconds: Float): Float =
    if (timeSeconds.isFinite()) timeSeconds.coerceAtLeast(0f) else 0f

private fun safeLevel(level: Float): Float =
    if (level.isFinite()) level.coerceIn(0f, 1f) else 0f

private fun wrapDegrees(value: Float): Float {
    val wrapped = value % 360f
    return if (wrapped < 0f) wrapped + 360f else wrapped
}
