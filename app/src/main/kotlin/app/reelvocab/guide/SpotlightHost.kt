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
import app.reelvocab.core.data.guide.guideSteps
import app.reelvocab.core.designsystem.component.BubbleOrb
import app.reelvocab.core.designsystem.component.ReelButton
import app.reelvocab.core.designsystem.component.ReelButtonStyle
import app.reelvocab.core.designsystem.component.OrbState
import app.reelvocab.core.designsystem.guide.GuideTargetId
import app.reelvocab.core.designsystem.guide.GuideTargetRegistry
import app.reelvocab.core.designsystem.guide.GuideTargetShape
import app.reelvocab.core.designsystem.guide.ScrimRect
import app.reelvocab.core.designsystem.guide.computeScrimRects
import app.reelvocab.core.designsystem.guide.cutoutBounds
import app.reelvocab.core.designsystem.theme.ReelTheme
import kotlin.math.roundToInt

private const val SCRIM_ALPHA = 0.82f
private val HOLE_PADDING = 8.dp
private val CIRCLE_EXTRA_RADIUS = 6.dp
private val HOLE_CORNER = 24.dp

@Composable
fun SpotlightHost(
    state: GuideUiState,
    targetRegistry: GuideTargetRegistry,
    onNext: () -> Unit,
    onSkip: () -> Unit,
    onEnableReminder: () -> Unit,
    onRemindersDismiss: () -> Unit,
    reminderMessage: String? = null,
    reminderActionLabel: String? = null,
    onOpenReminderSettings: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    BackHandler(enabled = state.active) { onSkip() }

    if (!state.active) return

    val colors = ReelTheme.colors
    val motion = ReelTheme.motion
    val reduceMotion = motion.standardMs == 0
    val density = LocalDensity.current
    val step = state.step
    val targetId = step.targetId()
    val target = if (targetId != null) targetRegistry[targetId] else null
    val shape = target?.shape ?: GuideTargetShape.RoundedRect

    var rootBounds by remember { mutableStateOf(ScrimRect(0f, 0f, 0f, 0f)) }
    val paddingPx = with(density) { HOLE_PADDING.toPx() }
    val circleExtraPx = with(density) { CIRCLE_EXTRA_RADIUS.toPx() }
    val cornerPx = with(density) { HOLE_CORNER.toPx() }

    val localTarget = target?.rect?.let { rect ->
        ScrimRect(
            left = rect.left - rootBounds.left,
            top = rect.top - rootBounds.top,
            right = rect.right - rootBounds.left,
            bottom = rect.bottom - rootBounds.top,
        )
    }
    val root = ScrimRect(0f, 0f, rootBounds.width, rootBounds.height)
    val cutout = if (step == GuideStep.Final || localTarget == null) {
        null
    } else {
        cutoutBounds(
            target = localTarget,
            shape = shape,
            roundedPadding = paddingPx,
            circleExtraRadius = circleExtraPx,
        )
    }
    val hole = cutout ?: ScrimRect(0f, 0f, 0f, 0f)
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

    val visibleSteps = guideSteps()
    val stepNumber = visibleSteps.indexOf(step).let { if (it >= 0) it + 1 else 1 }
    val stepCount = visibleSteps.size
    val stepText = stringResource(step.textRes())
    val stepLabel = stringResource(
        R.string.guide_step_of,
        stepNumber,
        stepCount,
    )
    val cardLabel = stringResource(
        R.string.guide_step_a11y,
        stepNumber,
        stepCount,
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
            if (cutout != null) {
                if (shape == GuideTargetShape.Circle) {
                    drawCircle(
                        color = Color.Transparent,
                        radius = cutout.width / 2f,
                        center = Offset(cutout.centerX, cutout.centerY),
                        blendMode = BlendMode.Clear,
                    )
                } else {
                    drawRoundRect(
                        color = Color.Transparent,
                        topLeft = Offset(cutout.left, cutout.top),
                        size = Size(cutout.width, cutout.height),
                        cornerRadius = CornerRadius(cornerPx, cornerPx),
                        blendMode = BlendMode.Clear,
                    )
                }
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
            if (step == GuideStep.Final) {
                BubbleOrb(
                    state = OrbState.Success,
                    size = 72.dp,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                    animate = !reduceMotion,
                )
                Spacer(Modifier.height(ReelTheme.spacing.s))
            }
            Text(
                text = stepLabel,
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
            if (step == GuideStep.Reminders) {
                if (!reminderMessage.isNullOrBlank()) {
                    Spacer(Modifier.height(ReelTheme.spacing.s))
                    Text(
                        text = reminderMessage,
                        style = ReelTheme.type.bodyM,
                        color = colors.textSecondary,
                    )
                    if (!reminderActionLabel.isNullOrBlank()) {
                        Spacer(Modifier.height(ReelTheme.spacing.s))
                        ReelButton(
                            text = reminderActionLabel,
                            onClick = onOpenReminderSettings,
                            style = ReelButtonStyle.Secondary,
                            singleLine = true,
                        )
                    }
                    Spacer(Modifier.height(ReelTheme.spacing.s))
                }
                ReelButton(
                    text = stringResource(R.string.guide_step_reminders_enable),
                    onClick = onEnableReminder,
                    singleLine = true,
                )
                Spacer(Modifier.height(ReelTheme.spacing.s))
                ReelButton(
                    text = stringResource(R.string.guide_step_reminders_not_now),
                    onClick = onRemindersDismiss,
                    style = ReelButtonStyle.Ghost,
                    singleLine = true,
                )
                Spacer(Modifier.height(ReelTheme.spacing.s))
            } else if (step.showNext()) {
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
    GuideStep.Bubble -> GuideTargetId.BUBBLE
    GuideStep.Alarm -> GuideTargetId.ALARM
    GuideStep.Bell -> GuideTargetId.BELL
    GuideStep.Reminders, GuideStep.Final -> null
}

private fun GuideStep.showNext(): Boolean = when (this) {
    GuideStep.Alarm, GuideStep.Bell -> true
    GuideStep.Bubble, GuideStep.Reminders, GuideStep.Final -> false
}

private fun GuideStep.textRes(): Int = when (this) {
    GuideStep.Bubble -> R.string.guide_step_bubble
    GuideStep.Alarm -> R.string.guide_step_alarm
    GuideStep.Bell -> R.string.guide_step_bell
    GuideStep.Reminders -> R.string.guide_step_reminders
    GuideStep.Final -> R.string.guide_step_final
}
