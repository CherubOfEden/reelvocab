package app.reelvocab.core.designsystem.component

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import app.reelvocab.core.designsystem.theme.ReelTheme
import app.reelvocab.core.designsystem.theme.reelSurface

@Composable
fun ReelMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (!expanded) return
    val colors = ReelTheme.colors
    val shape = RoundedCornerShape(ReelTheme.radius.cardSmall)
    val density = LocalDensity.current
    val gapPx = with(density) { ReelTheme.spacing.xxs.roundToPx() }
    val edgePx = with(density) { ReelTheme.spacing.s.roundToPx() }
    val positionProvider = remember(density, gapPx, edgePx) {
        ReelMenuPositionProvider(gapPx = gapPx, edgePx = edgePx)
    }
    Popup(
        popupPositionProvider = positionProvider,
        onDismissRequest = onDismissRequest,
        properties = PopupProperties(focusable = true),
    ) {
        CompositionLocalProvider(LocalContentColor provides colors.textPrimary) {
            Column(
                modifier = modifier
                    .widthIn(min = 180.dp, max = 280.dp)
                    .heightIn(max = 320.dp)
                    .reelSurface(level = 2, shape = shape, fill = colors.surfaceHigh)
                    .verticalScroll(rememberScrollState()),
                content = content,
            )
        }
    }
}

@Composable
fun ReelMenuItem(
    text: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: @Composable (() -> Unit)? = null,
    enabled: Boolean = true,
) {
    val colors = ReelTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = ReelTheme.spacing.minTouchTarget)
            .reelPress(enabled = enabled)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                enabled = enabled,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingIcon != null) {
            CompositionLocalProvider(LocalContentColor provides colors.textSecondary) {
                Box(
                    modifier = Modifier.size(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    leadingIcon()
                }
            }
            Spacer(Modifier.width(ReelTheme.spacing.s))
        }
        CompositionLocalProvider(
            LocalContentColor provides if (enabled) colors.textPrimary else colors.textTertiary,
        ) {
            ProvideTextStyle(ReelTheme.type.bodyM) {
                Column(modifier = Modifier.weight(1f)) {
                    text()
                }
            }
        }
    }
}

private class ReelMenuPositionProvider(
    private val gapPx: Int,
    private val edgePx: Int,
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val menuWidth = popupContentSize.width
        val menuHeight = popupContentSize.height
        val preferredX = if (anchorBounds.center.x > windowSize.width / 2) {
            anchorBounds.right - menuWidth
        } else {
            anchorBounds.left
        }
        val maxX = (windowSize.width - menuWidth - edgePx).coerceAtLeast(edgePx)
        val x = preferredX.coerceIn(edgePx, maxX)
        val belowY = anchorBounds.bottom + gapPx
        val aboveY = anchorBounds.top - gapPx - menuHeight
        val maxY = (windowSize.height - menuHeight - edgePx).coerceAtLeast(edgePx)
        val y = when {
            belowY <= maxY -> belowY
            aboveY >= edgePx -> aboveY
            else -> belowY.coerceIn(edgePx, maxY)
        }
        return IntOffset(x, y)
    }
}
