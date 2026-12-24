package app.reelvocab.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.reelvocab.R
import app.reelvocab.core.designsystem.component.ReelButton
import app.reelvocab.core.designsystem.component.ReelButtonStyle
import app.reelvocab.core.designsystem.icon.ReelIcons
import app.reelvocab.core.designsystem.theme.ReelTheme
import kotlinx.serialization.Serializable

@Serializable
data class InfoPageRoute(val page: String)

data class InfoSection(
    val heading: String? = null,
    val body: String,
)

@Composable
fun InfoPage(
    title: String,
    sections: List<InfoSection>,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    debugActionLabel: String? = null,
    onDebugAction: (() -> Unit)? = null,
) {
    val colors = ReelTheme.colors
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = ReelTheme.spacing.screenH,
            end = ReelTheme.spacing.screenH,
            top = ReelTheme.spacing.s,
            bottom = ReelTheme.spacing.screenBottom,
        ),
        verticalArrangement = Arrangement.spacedBy(ReelTheme.spacing.m),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = ReelIcons.ArrowLeft,
                        contentDescription = stringResource(R.string.common_back),
                        tint = colors.textSecondary,
                    )
                }
                Text(
                    text = title,
                    style = ReelTheme.type.titleL,
                    color = colors.textPrimary,
                    modifier = Modifier.padding(start = ReelTheme.spacing.xs),
                )
            }
        }
        if (actionLabel != null && onAction != null) {
            item {
                ReelButton(
                    text = actionLabel,
                    onClick = onAction,
                    singleLine = true,
                )
            }
        }
        items(sections) { section ->
            Column {
                if (section.heading != null) {
                    Text(
                        text = section.heading,
                        style = ReelTheme.type.titleM,
                        color = colors.textPrimary,
                    )
                    Spacer(Modifier.height(ReelTheme.spacing.xs))
                }
                Text(
                    text = section.body,
                    style = ReelTheme.type.bodyM,
                    color = colors.textSecondary,
                )
            }
        }
        if (debugActionLabel != null && onDebugAction != null) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(ReelTheme.spacing.s)) {
                    Text(
                        text = stringResource(R.string.debug_section_title),
                        style = ReelTheme.type.titleM,
                        color = colors.textPrimary,
                    )
                    ReelButton(
                        text = debugActionLabel,
                        onClick = onDebugAction,
                        style = ReelButtonStyle.Secondary,
                        singleLine = true,
                    )
                }
            }
        }
    }
}
