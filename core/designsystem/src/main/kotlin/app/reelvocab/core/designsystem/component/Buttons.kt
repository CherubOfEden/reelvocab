package app.reelvocab.core.designsystem.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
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
    val shape = RoundedCornerShape(ReelTheme.radius.input)
    val size = modifier
        .heightIn(min = ReelTheme.spacing.controlHeight)
        .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier)
    val active = enabled && !loading
    val contentPadding = PaddingValues(horizontal = ReelTheme.spacing.xl)
    val flatElevation = ButtonDefaults.buttonElevation(
        defaultElevation = 0.dp,
        pressedElevation = 0.dp,
        focusedElevation = 0.dp,
        hoveredElevation = 0.dp,
        disabledElevation = 0.dp,
    )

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
            modifier = size,
            enabled = active,
            shape = shape,
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.accent,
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
            modifier = size,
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
    FilterChip(
        selected = selected,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        label = { Text(text = text, style = ReelTheme.type.bodyM) },
        shape = RoundedCornerShape(ReelTheme.radius.chip),
        leadingIcon = leading,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = colors.elevated,
            labelColor = colors.textSecondary,
            iconColor = colors.textSecondary,
            disabledContainerColor = colors.elevated,
            disabledLabelColor = colors.textTertiary,
            disabledLeadingIconColor = colors.textTertiary,
            selectedContainerColor = if (colors.isDark) {
                colors.accent.copy(alpha = 0.16f)
            } else {
                colors.elevated
            },
            selectedLabelColor = colors.accent,
            selectedLeadingIconColor = colors.accent,
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = enabled,
            selected = selected,
            borderColor = colors.strokeSubtle,
            selectedBorderColor = colors.accent.copy(alpha = 0.5f),
            disabledBorderColor = colors.strokeSubtle,
            disabledSelectedBorderColor = colors.accentMuted,
            borderWidth = ReelTheme.spacing.hairline,
            selectedBorderWidth = ReelTheme.spacing.hairline,
        ),
    )
}
