package app.reelvocab.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import app.reelvocab.core.designsystem.theme.ReelTheme

@Composable
fun ListRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: (@Composable () -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    minHeight: Dp? = null,
    titleMaxLines: Int = 1,
    subtitleMaxLines: Int = 1,
) {
    val colors = ReelTheme.colors
    val spacing = ReelTheme.spacing
    val rowMinHeight = minHeight ?: if (subtitle != null) {
        spacing.listRowHeightWithSubtitle
    } else {
        spacing.listRowHeight
    }
    val tileShape = RoundedCornerShape(ReelTheme.radius.tile)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = rowMinHeight)
            .then(
                if (onClick != null) {
                    Modifier.reelPress().clickable(onClick = onClick)
                } else {
                    Modifier
                },
            )
            .padding(horizontal = spacing.cardPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.cardGap),
    ) {
        if (icon != null) {
            Box(
                modifier = Modifier
                    .size(spacing.tile)
                    .clip(tileShape)
                    .background(colors.elevated)
                    .border(spacing.hairline, colors.strokeSubtle, tileShape),
                contentAlignment = Alignment.Center,
            ) {
                CompositionLocalProvider(LocalContentColor provides colors.textSecondary) {
                    icon()
                }
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = ReelTheme.type.bodyL,
                color = colors.textPrimary,
                maxLines = titleMaxLines,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = ReelTheme.type.label,
                    color = colors.textTertiary,
                    maxLines = subtitleMaxLines,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (trailing != null) {
            CompositionLocalProvider(LocalContentColor provides colors.textSecondary) {
                trailing()
            }
        }
    }
}
