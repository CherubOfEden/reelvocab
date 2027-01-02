package app.reelvocab.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.reelvocab.core.designsystem.theme.ReelTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class OrbState { Idle, Listening, Thinking, Sleeping, Success }

@Immutable
data class OrbPalette(
    val teal: Color,
    val violet: Color,
    val blue: Color,
    val rose: Color,
    val gold: Color,
    val ink: Color,
    val highlight: Color,
)

val DefaultOrbPalette: OrbPalette
    @Composable get() {
        val colors = ReelTheme.colors
        return OrbPalette(
            teal = colors.orbTeal,
            violet = colors.orbViolet,
            blue = colors.orbBlue,
            rose = colors.orbRose,
            gold = colors.orbGold,
            ink = colors.orbInk,
            highlight = colors.orbHighlight,
        )
    }

@Immutable
data class OrbDynamics(
    val speed: Float,
    val energy: Float,
    val dim: Float,
)

fun orbDynamics(state: OrbState, level: Float): OrbDynamics {
    val l = if (level.isFinite()) level.coerceIn(0f, 1f) else 0f
    return when (state) {
        OrbState.Idle -> OrbDynamics(speed = 1.4f, energy = 0.35f, dim = 1f)
        OrbState.Listening -> OrbDynamics(
            speed = 2.2f,
            energy = 0.55f + 0.45f * l,
            dim = 1f,
        )
        OrbState.Thinking -> OrbDynamics(speed = 3.6f, energy = 0.90f, dim = 1f)
        OrbState.Sleeping -> OrbDynamics(speed = 0.5f, energy = 0.12f, dim = 0.45f)
        OrbState.Success -> OrbDynamics(speed = 2.0f, energy = 0.70f, dim = 1f)
    }
}

@Immutable
data class Blob(
    val color: Int,
    val baseDeg: Float,
    val driftDeg: Float,
    val freq: Float,
    val phase: Float,
    val size: Float,
    val sizeVar: Float,
    val sizeFreq: Float,
    val alpha: Float,
    val stretch: Float,
)

internal val Blobs = listOf(
    Blob(0, 150f, 22f, 0.043f, 0.10f, 0.60f, 0.10f, 0.061f, 0.62f, 1.5f),
    Blob(1, 35f, 26f, 0.037f, 0.55f, 0.62f, 0.10f, 0.053f, 0.58f, 1.5f),
    Blob(2, 100f, 30f, 0.029f, 0.80f, 0.55f, 0.12f, 0.047f, 0.45f, 1.3f),
    Blob(3, -42f, 14f, 0.051f, 0.33f, 0.30f, 0.06f, 0.071f, 0.55f, 2.0f),
    Blob(4, 205f, 18f, 0.057f, 0.21f, 0.34f, 0.08f, 0.083f, 0.28f, 2.2f),
    Blob(5, 70f, 24f, 0.067f, 0.47f, 0.30f, 0.06f, 0.091f, 0.30f, 2.4f),
)

internal const val TAU = (2.0 * PI).toFloat()

@Composable
fun BubbleOrb(
    state: OrbState,
    level: Float = 0f,
    size: Dp = 96.dp,
    modifier: Modifier = Modifier,
    animate: Boolean = true,
    palette: OrbPalette? = null,
) {
    val resolvedPalette = palette ?: DefaultOrbPalette
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val dyn = orbDynamics(state, level)
    val speed = animateFloatAsState(dyn.speed, tween(700), label = "orbSpeed")
    val energy = animateFloatAsState(dyn.energy, spring(stiffness = Spring.StiffnessLow), label = "orbEnergy")
    val dim = animateFloatAsState(dyn.dim, tween(500), label = "orbDim")
    val lvl = animateFloatAsState(level.coerceIn(0f, 1f), spring(stiffness = Spring.StiffnessMediumLow), label = "orbLevel")
    val pulse = remember { Animatable(0f) }
    val clock = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(state) {
        if (state == OrbState.Success) {
            pulse.snapTo(1f)
            pulse.animateTo(0f, tween(900))
        }
    }
    LaunchedEffect(animate) {
        if (!animate) return@LaunchedEffect
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                if (last != 0L) {
                    val dt = ((now - last) / 1_000_000_000f).coerceAtMost(0.1f)
                    clock.floatValue += dt * speed.value
                }
                last = now
            }
        }
    }
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(
            Modifier
                .requiredSize(size * 1.6f)
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen },
        ) {
            drawOrb(clock.floatValue, energy.value, dim.value, lvl.value, pulse.value, resolvedPalette, dark)
        }
    }
}

private fun DrawScope.drawOrb(
    t: Float, e: Float, dim: Float, level: Float, pulse: Float, pal: OrbPalette, dark: Boolean,
) {
    val c = center
    val r = size.minDimension / 3.2f * (1f + 0.012f * e * sin(TAU * 0.16f * t)) * (1f + 0.04f * pulse)
    drawRim(c, r, t, e, dim, level, pulse, pal, dark)
    drawBackdrop(c, r, t, e, dim, pulse, pal, dark)
}

private fun DrawScope.glowBlob(
    center: Offset, radius: Float, color: Color, alpha: Float, tangentDeg: Float, stretch: Float,
) {
    if (alpha < 0.004f || radius <= 0f) return
    withTransform({
        rotate(tangentDeg, pivot = center)
        scale(stretch, 1f, pivot = center)
    }) {
        drawCircle(
            brush = Brush.radialGradient(
                0f to color.copy(alpha = alpha), 1f to Color.Transparent,
                center = center, radius = radius,
            ),
            radius = radius, center = center, blendMode = BlendMode.Plus,
        )
    }
}

private fun DrawScope.drawRim(
    c: Offset, r: Float, t: Float, e: Float, dim: Float, level: Float, pulse: Float, pal: OrbPalette, dark: Boolean,
) {
    val gain = if (dark) 1f else 1.3f
    val colors = arrayOf(pal.teal, pal.violet, pal.blue, lerp(pal.highlight, pal.gold, 0.35f), pal.rose, pal.teal)
    // Light patches slide along the rim at unrelated speeds (no rotation).
    for (b in Blobs) {
        val drift = b.driftDeg * (0.6f + 0.8f * e)
        val deg = b.baseDeg + drift * sin(TAU * (b.freq * t + b.phase))
        val a = Math.toRadians(deg.toDouble()).toFloat()
        val rho = r * (0.95f + 0.025f * sin(TAU * (b.freq * 1.7f * t + b.phase * 2f)))
        val bc = c + Offset(cos(a), sin(a)) * rho
        val rad = r * (b.size + b.sizeVar * sin(TAU * (b.sizeFreq * t + b.phase * 3f))) * (1f + 0.25f * level)
        val hi = b.color == 3
        val alpha = (b.alpha * (0.55f + 0.75f * e) * dim * gain * (1f + (if (hi) 0.8f else 0.4f) * pulse)).coerceIn(0f, 1f)
        glowBlob(bc, rad, colors[b.color], alpha, deg + 90f, b.stretch)
    }
    // Off-centre hole erases the interior and leaves a crescent rim that breathes.
    val ha = Math.toRadians((-35f + 20f * sin(TAU * 0.031f * t)).toDouble()).toFloat()
    val o = Offset(cos(ha), sin(ha)) * (r * (0.085f + 0.02f * sin(TAU * 0.043f * t + 1f)))
    val holeR = r * 0.90f
    drawCircle(
        brush = Brush.radialGradient(
            0f to Color.Black, 0.72f to Color.Black, 1f to Color.Transparent,
            center = c + o, radius = holeR,
        ),
        radius = holeR, center = c + o, blendMode = BlendMode.DstOut,
    )
    // Soft circular clip: everything outside the sphere is removed.
    drawRect(
        brush = Brush.radialGradient(
            0f to Color.Black, 0.985f to Color.Black, 1f to Color.Transparent,
            center = c, radius = r,
        ),
        blendMode = BlendMode.DstIn,
    )
}

private fun DrawScope.drawBackdrop(
    c: Offset, r: Float, t: Float, e: Float, dim: Float, pulse: Float, pal: OrbPalette, dark: Boolean,
) {
    if (dark) {
        drawCircle(
            brush = Brush.radialGradient(
                0f to Color.Transparent, 0.6f to Color.Transparent, 1f to pal.ink.copy(alpha = 0.34f * dim),
                center = c, radius = r,
            ),
            radius = r, center = c, blendMode = BlendMode.DstOver,
        )
    } else {
        drawCircle(
            brush = Brush.radialGradient(
                0f to pal.highlight.copy(alpha = 0.55f * dim), 1f to pal.violet.copy(alpha = 0.10f * dim),
                center = c + Offset(-0.25f * r, -0.3f * r), radius = r * 1.3f,
            ),
            radius = r, center = c, blendMode = BlendMode.DstOver,
        )
    }
    val ga = 0.21f * (0.6f + e) * dim * (1f + pulse)
    val g1 = c + Offset(r * (-0.22f + 0.06f * sin(TAU * 0.05f * t)), r * (0.60f + 0.05f * sin(TAU * 0.037f * t + 1f)))
    drawCircle(
        brush = Brush.radialGradient(0f to pal.teal.copy(alpha = ga), 1f to Color.Transparent, center = g1, radius = r),
        radius = r, center = g1, blendMode = BlendMode.DstOver,
    )
    val g2 = c + Offset(r * (0.45f + 0.05f * sin(TAU * 0.041f * t + 2f)), r * 0.5f)
    drawCircle(
        brush = Brush.radialGradient(0f to pal.violet.copy(alpha = ga * 0.8f), 1f to Color.Transparent, center = g2, radius = r * 0.9f),
        radius = r * 0.9f, center = g2, blendMode = BlendMode.DstOver,
    )
}
