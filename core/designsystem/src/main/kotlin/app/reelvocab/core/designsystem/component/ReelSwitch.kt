package app.reelvocab.core.designsystem.component

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.reelvocab.core.designsystem.theme.ReelBrushes
import app.reelvocab.core.designsystem.theme.ReelTheme

@Composable
fun ReelSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = ReelTheme.colors
    val spacing = ReelTheme.spacing
    val motion = ReelTheme.motion
    val haptics = ReelTheme.haptics
    val trackShape = RoundedCornerShape(ReelTheme.radius.chip)
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 18.dp else 0.dp,
        animationSpec = tween(
            durationMillis = motion.fastMs,
            easing = motion.standardEasing,
        ),
        label = "reelSwitchThumb",
    )
    Box(
        modifier = modifier
            .size(width = 44.dp, height = 26.dp)
            .clip(trackShape)
            .then(
                if (checked) {
                    Modifier.background(ReelBrushes.accent)
                } else {
                    Modifier
                        .background(colors.elevated)
                        .border(spacing.hairline, colors.strokeSubtle, trackShape)
                },
            )
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = {
                    haptics.tick()
                    onCheckedChange(it)
                },
            )
            .padding(3.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(20.dp)
                .clip(CircleShape)
                .background(if (checked) colors.onAccent else colors.surfaceHigh)
                .then(
                    if (!checked) {
                        Modifier.border(spacing.hairline, colors.strokeSubtle, CircleShape)
                    } else {
                        Modifier
                    },
                ),
        )
    }
}
