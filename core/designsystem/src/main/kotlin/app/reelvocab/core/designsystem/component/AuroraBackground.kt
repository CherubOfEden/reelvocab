package app.reelvocab.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.reelvocab.core.designsystem.theme.ReelDarkColors
import app.reelvocab.core.designsystem.theme.ReelLightColors

@Composable
fun AuroraBackground(
    dark: Boolean,
    modifier: Modifier = Modifier,
    animate: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(if (dark) ReelDarkColors.base else ReelLightColors.base),
        content = content,
    )
}
