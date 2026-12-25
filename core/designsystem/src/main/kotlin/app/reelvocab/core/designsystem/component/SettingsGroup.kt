package app.reelvocab.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.reelvocab.core.designsystem.icon.ReelIcon
import app.reelvocab.core.designsystem.icon.ReelIcons
import app.reelvocab.core.designsystem.theme.ReelTheme

@Immutable
data class SettingsGroupItem(
    val title: String,
    val value: String? = null,
    val onClick: (() -> Unit)? = null,
)

@Composable
fun SettingsGroup(
    rows: List<SettingsGroupItem>,
    modifier: Modifier = Modifier,
) {
    val colors = ReelTheme.colors
    val spacing = ReelTheme.spacing
    CardSurface(
        modifier = modifier,
        contentPadding = PaddingValues(0.dp),
    ) {
        rows.forEachIndexed { index, row ->
            ListRow(
                title = row.title,
                onClick = row.onClick,
                trailing = if (row.value != null || row.onClick != null) {
                    {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
                        ) {
                            if (row.value != null) {
                                Text(
                                    text = row.value,
                                    style = ReelTheme.type.bodyM,
                                    color = colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (row.onClick != null) {
                                ReelIcon(
                                    imageVector = ReelIcons.ChevronRight,
                                    contentDescription = null,
                                    tint = colors.textTertiary,
                                    modifier = Modifier.size(spacing.iconS),
                                )
                            }
                        }
                    }
                } else {
                    null
                },
            )
            if (index < rows.lastIndex) {
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = spacing.cardPadding),
                    thickness = spacing.hairline,
                    color = colors.divider,
                )
            }
        }
    }
}
