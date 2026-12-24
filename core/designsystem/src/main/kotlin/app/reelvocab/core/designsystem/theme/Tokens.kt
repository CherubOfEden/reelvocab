package app.reelvocab.core.designsystem.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
data class ReelSpacing(
    val xxs: Dp = 4.dp,
    val xs: Dp = 6.dp,
    val s: Dp = 10.dp,
    val m: Dp = 14.dp,
    val l: Dp = 20.dp,
    val xl: Dp = 24.dp,
    val xxl: Dp = 32.dp,
    val xxxl: Dp = 40.dp,
    val huge: Dp = 56.dp,
    val giant: Dp = 64.dp,
    val colossal: Dp = 80.dp,
    val screenH: Dp = 24.dp,
    val screenBottom: Dp = 44.dp,
    val minTouchTarget: Dp = 48.dp,
    val iconS: Dp = 18.dp,
    val iconM: Dp = 20.dp,
    val iconL: Dp = 24.dp,
    val tile: Dp = 36.dp,
    val listRowHeight: Dp = 56.dp,
    val listRowHeightWithSubtitle: Dp = 64.dp,
    val cardPadding: Dp = 16.dp,
    val cardGap: Dp = 12.dp,
    val sectionGap: Dp = 20.dp,
    val bottomBarHeight: Dp = 84.dp,
    val controlHeight: Dp = 52.dp,
    val fabSize: Dp = 56.dp,
    val hairline: Dp = 1.dp,
    val thumbZoneStartFraction: Float = 0.4f,
)

@Immutable
data class ReelRadius(
    val card: Dp = 20.dp,
    val cardSmall: Dp = 14.dp,
    val chip: Dp = 999.dp,
    val input: Dp = 14.dp,
    val sheet: Dp = 24.dp,
    val sheetTop: Dp = 28.dp,
    val button: Dp = 999.dp,
    val tile: Dp = 12.dp,
)

val DefaultReelSpacing = ReelSpacing()
val DefaultReelRadius = ReelRadius()

val ReelShapes = Shapes(
    extraSmall = RoundedCornerShape(DefaultReelRadius.chip),
    small = RoundedCornerShape(DefaultReelRadius.input),
    medium = RoundedCornerShape(DefaultReelRadius.card),
    large = RoundedCornerShape(DefaultReelRadius.sheet),
    extraLarge = RoundedCornerShape(DefaultReelRadius.sheetTop),
)
