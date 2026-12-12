package app.reelvocab.feature.media.editor2

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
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

    LazyRow(
        modifier = modifier
            .background(colors.surface)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(aspectRatios().size) { index ->
            val (label, ratio) = aspectRatios()[index]
            val isSelected = 
                if (ratio == 0f) selectedRatio == 0f
                else if (ratio == -1f) selectedRatio == -1f
                else abs(selectedRatio - ratio) < 0.01f

            Surface(
                onClick = { onSelect(ratio) },
                shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
                color = if (isSelected) colors.gold else colors.elevated,
                modifier = Modifier.height(32.dp)
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = if (isSelected) colors.base else colors.textPrimary,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}

/**
 * Get the canonical aspect ratios for the chips.
 */
private fun aspectRatios(): List<Pair<String, Float>> = listOf(
    "Free" to 0f,
    "Orig" to -1f, // -1 means use original video ratio
    "1:1" to 1f,
    "4:5" to 0.8f,
    "3:4" to 0.75f,
    "9:16" to 0.5625f,
    "16:9" to 1.7778f,
    "2:1" to 2f,
    "1:2" to 0.5f
)