package app.reelvocab.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.reelvocab.core.designsystem.theme.ReelTheme

/**
 * Minimal text tab: no box or filled pill. The selected state is shown by an accent
 * underline, keeping header areas light and compact.
 */
@Composable
fun ReelUnderlineTab(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ReelTheme.colors
    val haptics = ReelTheme.haptics
    Column(
        modifier = modifier
            .reelPress()
            .clickable {
                haptics.tick()
                onClick()
            }
            .padding(horizontal = ReelTheme.spacing.s, vertical = ReelTheme.spacing.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = text,
            style = ReelTheme.type.bodyM,
            color = if (selected) colors.accent else colors.textSecondary,
            maxLines = 1,
        )
        Spacer(Modifier.height(ReelTheme.spacing.xxs))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp),
        ) {
            if (selected) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(colors.accent),
                )
            }
        }
    }
}
