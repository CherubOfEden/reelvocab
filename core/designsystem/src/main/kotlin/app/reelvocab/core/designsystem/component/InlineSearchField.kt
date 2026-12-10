package app.reelvocab.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import app.reelvocab.core.designsystem.icon.ReelIcons
import app.reelvocab.core.designsystem.theme.ReelTheme

/**
 * Minimal single-line search input: no boxed outline, just a thin underline, with a
 * trailing search icon that doubles as the "go" action. It is meant for live filtering,
 * so there is no clear button — emptying the text restores the full list on its own.
 */
@Composable
fun ReelInlineSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    goDescription: String,
    modifier: Modifier = Modifier,
    onGo: () -> Unit = {},
) {
    val colors = ReelTheme.colors
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .weight(1f)
                .padding(vertical = ReelTheme.spacing.xs)
                .drawBehind {
                    val strokeWidth = 1.dp.toPx()
                    drawLine(
                        color = colors.strokeSubtle,
                        start = Offset(0f, size.height - strokeWidth / 2f),
                        end = Offset(size.width, size.height - strokeWidth / 2f),
                        strokeWidth = strokeWidth,
                    )
                },
            singleLine = true,
            textStyle = ReelTheme.type.bodyM.copy(color = colors.textPrimary),
            cursorBrush = SolidColor(colors.accent),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onGo() }),
            decorationBox = { innerTextField ->
                Box {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = ReelTheme.type.bodyM,
                            color = colors.textTertiary,
                        )
                    }
                    innerTextField()
                }
            },
        )
        IconButton(onClick = onGo) {
            Icon(
                imageVector = ReelIcons.Search,
                contentDescription = goDescription,
                tint = colors.textSecondary,
            )
        }
    }
}
