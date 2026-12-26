package app.reelvocab.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.reelvocab.core.designsystem.theme.ReelArgb
import kotlin.math.PI

enum class OrbState { Idle, Listening, Thinking, Sleeping, Success }

@Immutable
data class OrbPalette(
    val teal: Color,
    val violet: Color,
    val blue: Color,
    val rose: Color,
    val gold: Color,
    val ink: Color,
)

val DefaultOrbPalette = OrbPalette(
    teal = Color(ReelArgb.OrbTeal),
    violet = Color(ReelArgb.OrbViolet),
    blue = Color(ReelArgb.OrbBlue),
    rose = Color(ReelArgb.OrbRose),
    gold = Color(ReelArgb.OrbGold),
    ink = Color(ReelArgb.OrbInk),
)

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
    palette: OrbPalette = DefaultOrbPalette,
) {
    Box(modifier = modifier.size(size))
}
