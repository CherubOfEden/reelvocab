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
internal const val ORB_CYCLE_SECONDS = 3600f
internal const val ORB_STATE_FADE_MS = 300

private const val ORB_SUCCESS_PULSE_SECONDS = 0.50f
private const val ORB_SUCCESS_GLOW_ALPHA = 0.40f
private const val TWO_PI = (2.0 * PI).toFloat()

fun orbParams(state: OrbState, level: Float, timeSeconds: Float): OrbParams = OrbParams(
    scale = orbScale(state, level, timeSeconds),
    rimRotation = orbRimRotation(state, timeSeconds),
    glowAlpha = orbGlowAlpha(state, level, timeSeconds),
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

internal fun orbGlowAlpha(state: OrbState, level: Float, timeSeconds: Float): Float {
    val t = safeTime(timeSeconds)
    val clampedLevel = safeLevel(level)
    return when (state) {
        OrbState.Idle -> ORB_IDLE_GLOW_ALPHA
        OrbState.Listening -> ORB_IDLE_GLOW_ALPHA + 0.10f * clampedLevel
        OrbState.Thinking -> ORB_IDLE_GLOW_ALPHA
        OrbState.Sleeping -> ORB_IDLE_GLOW_ALPHA * 0.60f
        OrbState.Success -> successGlowAlpha(t)
    }
}

internal fun orbGlowColourMix(state: OrbState, timeSeconds: Float): Float {
    val t = safeTime(timeSeconds)
    return when (state) {
        OrbState.Thinking -> 0.5f + 0.5f * sin(TWO_PI * t / 4f)
        else -> 0f
    }
}

private fun successGlowAlpha(timeSeconds: Float): Float {
    if (timeSeconds >= ORB_SUCCESS_PULSE_SECONDS) return ORB_IDLE_GLOW_ALPHA
    val progress = timeSeconds / ORB_SUCCESS_PULSE_SECONDS
    val pulse = sin(PI * progress).toFloat().coerceIn(0f, 1f)
    return ORB_IDLE_GLOW_ALPHA +
        (ORB_SUCCESS_GLOW_ALPHA - ORB_IDLE_GLOW_ALPHA) * pulse
}

private fun safeTime(timeSeconds: Float): Float =
    if (timeSeconds.isFinite()) timeSeconds.coerceAtLeast(0f) else 0f

private fun safeLevel(level: Float): Float =
    if (level.isFinite()) level.coerceIn(0f, 1f) else 0f

private fun wrapDegrees(value: Float): Float {
    val wrapped = value % 360f
    return if (wrapped < 0f) wrapped + 360f else wrapped
}
