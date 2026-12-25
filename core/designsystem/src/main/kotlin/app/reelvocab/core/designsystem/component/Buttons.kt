package app.reelvocab.core.designsystem.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.reelvocab.core.designsystem.theme.ReelBrushes
import app.reelvocab.core.designsystem.theme.ReelTheme

enum class ReelButtonStyle { Primary, Secondary, Ghost, Destructive }

@Composable
fun ReelButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: ReelButtonStyle = ReelButtonStyle.Primary,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    loading: Boolean = false,
    fillWidth: Boolean = true,
    singleLine: Boolean = false,
) {
    val colors = ReelTheme.colors
    val shape = RoundedCornerShape(ReelTheme.radius.button)
    val active = enabled && !loading
    val size = modifier
        .heightIn(min = ReelTheme.spacing.minTouchTarget)
        .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier)
        .reelPress(enabled = active)
    val contentPadding = PaddingValues(horizontal = ReelTheme.spacing.xl)
    val flatElevation = ButtonDefaults.buttonElevation(
        defaultElevation = 0.dp,
        pressedElevation = 0.dp,
        focusedElevation = 0.dp,
        hoveredElevation = 0.dp,
        disabledElevation = 0.dp,
    )
    val accentBrush = ReelBrushes.accent

    val content: @Composable RowScope.() -> Unit = {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = LocalContentColor.current,
            )
        } else {
            if (leadingIcon != null) {
                Icon(leadingIcon, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(ReelTheme.spacing.s))
            }
            Text(
                text = text,
                style = ReelTheme.type.bodyL.copy(fontWeight = FontWeight.SemiBold),
                maxLines = if (singleLine) 1 else Int.MAX_VALUE,
                softWrap = !singleLine,
                overflow = TextOverflow.Clip,
            )
        }
    }

    when (style) {
        ReelButtonStyle.Primary -> Button(
            onClick = onClick,
            modifier = if (active) size.background(accentBrush, shape) else size,
            enabled = active,
            shape = shape,
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.accent.copy(alpha = 0f),
                contentColor = colors.onAccent,
                disabledContainerColor = colors.accentMuted,
                disabledContentColor = colors.onAccent.copy(alpha = 0.5f),
            ),
            elevation = flatElevation,
            contentPadding = contentPadding,
            content = content,
        )

        ReelButtonStyle.Secondary -> OutlinedButton(
            onClick = onClick,
            modifier = size.background(colors.surfaceHigh, shape),
            enabled = active,
            shape = shape,
            border = BorderStroke(ReelTheme.spacing.hairline, colors.strokeSubtle),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = colors.textPrimary,
                disabledContentColor = colors.textTertiary,
            ),
            contentPadding = contentPadding,
            content = content,
        )

        ReelButtonStyle.Ghost -> TextButton(
            onClick = onClick,
            modifier = size,
            enabled = active,
            shape = shape,
            colors = ButtonDefaults.textButtonColors(
                contentColor = colors.secondary,
                disabledContentColor = colors.textTertiary,
            ),
            contentPadding = contentPadding,
            content = content,
        )

        ReelButtonStyle.Destructive -> Button(
            onClick = onClick,
            modifier = size,
            enabled = active,
            shape = shape,
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.error,
                contentColor = colors.onAccent,
                disabledContainerColor = colors.error.copy(alpha = 0.4f),
                disabledContentColor = colors.onAccent.copy(alpha = 0.5f),
            ),
            elevation = flatElevation,
            contentPadding = contentPadding,
            content = content,
        )
    }
}

@Composable
fun ReelChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    leadingPainter: Painter? = null,
    leadingIconSize: Dp = 16.dp,
) {
    val colors = ReelTheme.colors
    val haptics = ReelTheme.haptics
    val painter = leadingPainter
    val vector = leadingIcon
    val leading: (@Composable () -> Unit)? = when {
        painter != null -> {
            {
                Icon(
                    painter = painter,
                    contentDescription = null,
                    modifier = Modifier.size(leadingIconSize),
                )
            }
        }
        vector != null -> {
            {
                Icon(
                    imageVector = vector,
                    contentDescription = null,
                    modifier = Modifier.size(leadingIconSize),
                )
            }
        }
        else -> null
    }
    val container = when {
        !enabled -> colors.elevated
        selected && colors.isDark -> colors.accent.copy(alpha = 0.16f)
        selected -> colors.elevated
        else -> colors.elevated
    }
    val labelColor = when {
        !enabled -> colors.textTertiary
        selected -> colors.accent
        else -> colors.textSecondary
    }
    val borderColor = when {
        !enabled -> colors.strokeSubtle
        selected -> colors.accent.copy(alpha = 0.5f)
        else -> colors.strokeSubtle
    }
    Surface(
        onClick = {
            haptics.tick()
            onClick()
        },
        enabled = enabled,
        modifier = modifier.heightIn(min = 32.dp).reelPress(enabled = enabled),
        shape = RoundedCornerShape(ReelTheme.radius.chip),
        color = container,
        contentColor = labelColor,
        border = BorderStroke(ReelTheme.spacing.hairline, borderColor),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leading != null) {
                leading()
                Spacer(Modifier.width(ReelTheme.spacing.xs))
            }
            Text(
                text = text,
                style = ReelTheme.type.bodyM,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
