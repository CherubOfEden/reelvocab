package app.reelvocab.feature.media.editor2

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.reelvocab.core.designsystem.theme.ReelTheme
import app.reelvocab.feature.media.editor2.PreviewMath

@Composable
fun Editor2Screen(
    onBack: () -> Unit,
    uri: String,
    contentW: Int,
    contentH: Int,
) {
    val colors = ReelTheme.colors
    val boxSize = PreviewMath.calculatePreviewBox(contentW, contentH, 328f, 424f)

    Column(modifier = Modifier.fillMaxSize().background(colors.base)) {
        // 1. Top bar
        Box(modifier = Modifier.height(48.dp).fillMaxWidth().background(colors.surface)) {
            Text("Editor v2", modifier = Modifier.align(Alignment.Center), color = colors.textPrimary)
        }

        // 2. Preview Area with aspect-ratio-fitting PreviewBox
        Box(
            modifier = Modifier.weight(1f).fillMaxWidth().background(Color.Black).border(1.dp, Color.Red),
            contentAlignment = Alignment.Center
        ) {
            PlayerInBox(
                uri = uri,
                contentW = contentW,
                contentH = contentH,
                boxWidth = boxSize.width.toFloat(),
                boxHeight = boxSize.height.toFloat(),
            )
        }

        // 3. Control row: undo/redo (left), play/pause (center), full-view (right)
        Box(modifier = Modifier.height(48.dp).fillMaxWidth().background(colors.surface).border(1.dp, Color.Blue)) {
            Text("⏪ Undo  ⏸️ Play/Pause  ⏯️ Full", modifier = Modifier.align(Alignment.Center), color = colors.textPrimary)
        }

        // 4. Duration ruler
        Box(modifier = Modifier.height(24.dp).fillMaxWidth().background(colors.elevated).border(1.dp, Color.Yellow)) {
            Text("⏱ 0:00 / 1:30", modifier = Modifier.align(Alignment.Center), color = colors.textSecondary)
        }

        // 5. Frame timeline
        Box(modifier = Modifier.height(56.dp).fillMaxWidth().background(colors.surface).border(1.dp, Color.Cyan)) {
            Text("🕒 Frame Timeline", modifier = Modifier.align(Alignment.Center), color = colors.textPrimary)
        }

        // 6. Text lanes
        Box(modifier = Modifier.height(32.dp).fillMaxWidth().background(colors.elevated).border(1.dp, Color.Magenta)) {
            Text("📝 Text Lanes", modifier = Modifier.align(Alignment.Center), color = colors.textSecondary)
        }

        // 7. Tool row: scissors, text, canvas, Save
        Box(modifier = Modifier.height(72.dp).fillMaxWidth().background(colors.surface).border(1.dp, Color.White)) {
            Text("✂️  📝  🎨  💾", modifier = Modifier.align(Alignment.Center), color = colors.textPrimary)
        }
    }
}