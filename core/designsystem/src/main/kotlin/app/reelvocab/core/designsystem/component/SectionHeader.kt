package app.reelvocab.core.designsystem.component

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.reelvocab.core.designsystem.theme.ReelTheme
import java.util.Locale

@Composable
fun SectionHeader(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text.uppercase(Locale.getDefault()),
        style = ReelTheme.type.sectionLabel.copy(
            fontSize = 12.sp,
            lineHeight = 16.sp,
        ),
        color = ReelTheme.colors.textTertiary,
        modifier = modifier.padding(bottom = 8.dp),
    )
}
