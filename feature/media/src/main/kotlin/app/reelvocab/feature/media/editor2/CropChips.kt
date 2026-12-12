package app.reelvocab.feature.media.editor2

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.reelvocab.core.designsystem.theme.ReelTheme
import kotlin.math.abs

@Composable
fun CropChips(
    modifier: Modifier = Modifier,
    selectedRatio: Float,
    onSelect: (ratio: Float) -> Unit
) {
    val colors = ReelTheme.colors

    Row(
        modifier = modifier
            .background(colors.surface)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        aspectRatios().forEachIndexed { index, (label, ratio) ->
            val isSelected = 
                if (ratio == 0f) selectedRatio == 0f
                else abs(selectedRatio - ratio) < 0.01f

            Text(
                text = label,
                color = if (isSelected) colors.gold else colors.textSecondary,
                modifier = Modifier
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .clickable { onSelect(ratio) }
            )
        }
    }
}

/**
 * Get the canonical aspect ratios for the chips.
 */
private fun aspectRatios(): List<Pair<String, Float>> = listOf(
    "Original" to 0f, // 0 means freehand (use original)
    "1:1" to 1f,
    "4:5" to 0.8f,
    "3:4" to 0.75f,
    "9:16" to 0.5625f,
    "16:9" to 1.7778f,
    "2:1" to 2f,
    "1:2" to 0.5f
)