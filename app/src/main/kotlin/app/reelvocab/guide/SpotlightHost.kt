package app.reelvocab.guide

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.reelvocab.R
import app.reelvocab.core.data.guide.GuideStep
import app.reelvocab.core.designsystem.component.ReelButton
import app.reelvocab.core.designsystem.component.ReelButtonStyle
import app.reelvocab.core.designsystem.guide.GuideTargetId
import app.reelvocab.core.designsystem.guide.GuideTargetRegistry
import app.reelvocab.core.designsystem.guide.ScrimRect
import app.reelvocab.core.designsystem.guide.computeScrimRects
import app.reelvocab.core.designsystem.theme.ReelTheme
import kotlin.math.roundToInt

private const val SCRIM_ALPHA = 0.82f
private val HOLE_PADDING = 8.dp
private val HOLE_CORNER = 24.dp

@Composable
fun SpotlightHost(
    state: GuideUiState,
    targetRegistry: GuideTargetRegistry,
    onNext: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(enabled = state.active) { onSkip() }

    if (!state.active) return

    val colors = ReelTheme.colors
    val motion = ReelTheme.motion
    val density = LocalDensity.current
    val step = state.step
    val targetId = step.targetId()
    val targetBounds = if (targetId != null) targetRegistry[targetId] else null

    var rootBounds by remember { mutableStateOf(ScrimRect(0f, 0f, 0f, 0f)) }
    val paddingPx = with(density) { HOLE_PADDING.toPx() }
    val cornerPx = with(density) { HOLE_CORNER.toPx() }

    val localTarget = targetBounds?.let { rect ->
        ScrimRect(
            left = rect.left - rootBounds.left,
            top = rect.top - rootBounds.top,
            right = rect.right - rootBounds.left,
            bottom = rect.bottom - rootBounds.top,
        )
    }
    val paddedTarget = localTarget?.inflate(paddingPx)
    val root = ScrimRect(0f, 0f, rootBounds.width, rootBounds.height)
    val hole = if (step == GuideStep.FirstCapture || paddedTarget == null) {
        ScrimRect(0f, 0f, 0f, 0f)
    } else {
        paddedTarget
    }
    val panels = computeScrimRects(root, hole)

    val cardAlpha = remember { Animatable(1f) }
    LaunchedEffect(step) {
        if (motion.fastMs == 0) {
            cardAlpha.snapTo(1f)
        } else {
            cardAlpha.snapTo(0f)
            cardAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(motion.fastMs, easing = motion.standardEasing),
            )
        }
    }

    val stepText = stringResource(step.textRes())
    val stepCount = stringResource(
        R.string.guide_step_of,
        step.ordinal + 1,
        GuideStep.entries.size,
    )
    val cardLabel = stringResource(
        R.string.guide_step_a11y,
        step.ordinal + 1,
        GuideStep.entries.size,
        stepText,
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coordinates ->
                val bounds = coordinates.boundsInRoot()
                rootBounds = ScrimRect(bounds.left, bounds.top, bounds.right, bounds.bottom)
            },
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen),
        ) {
            drawRect(color = colors.scrim.copy(alpha = SCRIM_ALPHA))
            if (step != GuideStep.FirstCapture && paddedTarget != null) {
                drawRoundRect(
                    color = Color.Transparent,
                    topLeft = Offset(paddedTarget.left, paddedTarget.top),
                    size = Size(paddedTarget.width, paddedTarget.height),
                    cornerRadius = CornerRadius(cornerPx, cornerPx),
                    blendMode = BlendMode.Clear,
                )
            }
        }

        ScrimPanel(panels.top)
        ScrimPanel(panels.bottom)
        ScrimPanel(panels.left)
        ScrimPanel(panels.right)

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(
                    start = ReelTheme.spacing.screenH,
                    end = ReelTheme.spacing.screenH,
                    bottom = ReelTheme.spacing.l,
                )
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .graphicsLayer { alpha = cardAlpha.value }
                .clip(RoundedCornerShape(ReelTheme.radius.sheet))
                .background(colors.elevated)
                .border(
                    width = ReelTheme.spacing.hairline,
                    color = colors.strokeSubtle,
                    shape = RoundedCornerShape(ReelTheme.radius.sheet),
                )
                .padding(ReelTheme.spacing.l)
                .semantics {
                    liveRegion = LiveRegionMode.Polite
                    contentDescription = cardLabel
                },
        ) {
            Text(
                text = stepCount,
                style = ReelTheme.type.sectionLabel,
                color = colors.accent,
            )
            Spacer(Modifier.height(ReelTheme.spacing.xs))
            Text(
                text = stepText,
                style = ReelTheme.type.bodyL,
                color = colors.textPrimary,
            )
            Spacer(Modifier.height(ReelTheme.spacing.l))
            if (step.showNext()) {
                ReelButton(
                    text = stringResource(R.string.guide_next),
                    onClick = onNext,
                    singleLine = true,
                )
                Spacer(Modifier.height(ReelTheme.spacing.s))
            }
            ReelButton(
                text = stringResource(R.string.guide_skip),
                onClick = onSkip,
                style = ReelButtonStyle.Ghost,
                singleLine = true,
            )
        }
    }
}

@Composable
private fun ScrimPanel(rect: ScrimRect) {
    if (rect.isEmpty) return
    val density = LocalDensity.current
    val width = with(density) { rect.width.toDp() }
    val height = with(density) { rect.height.toDp() }
    Box(
        modifier = Modifier
            .offset { IntOffset(rect.left.roundToInt(), rect.top.roundToInt()) }
            .size(width = width, height = height)
            .blockTouches(),
    )
}

private fun Modifier.blockTouches(): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent()
            event.changes.forEach { it.consume() }
        }
    }
}

private fun GuideStep.targetId(): GuideTargetId? = when (this) {
    GuideStep.Menu -> GuideTargetId.MENU
    GuideStep.Bubble -> GuideTargetId.BUBBLE
    GuideStep.Alarm -> GuideTargetId.ALARM
    GuideStep.Bell -> GuideTargetId.BELL
    GuideStep.FirstCapture -> null
}

private fun GuideStep.showNext(): Boolean = when (this) {
    GuideStep.Menu, GuideStep.Alarm, GuideStep.Bell -> true
    GuideStep.Bubble, GuideStep.FirstCapture -> false
}

private fun GuideStep.textRes(): Int = when (this) {
    GuideStep.Menu -> R.string.guide_step_menu
    GuideStep.Bubble -> R.string.guide_step_bubble
    GuideStep.Alarm -> R.string.guide_step_alarm
    GuideStep.Bell -> R.string.guide_step_bell
    GuideStep.FirstCapture -> R.string.guide_step_capture
}
