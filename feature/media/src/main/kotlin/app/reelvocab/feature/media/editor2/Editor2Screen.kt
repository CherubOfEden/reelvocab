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

@Composable
fun Editor2Screen(
    onBack: () -> Unit,
) {
    val colors = ReelTheme.colors

    Column(modifier = Modifier.fillMaxSize().background(colors.base)) {
        // 1. Top bar
        Box(modifier = Modifier.height(48.dp).fillMaxWidth().background(colors.surface)) {
            Text("Editor v2", modifier = Modifier.align(Alignment.Center), color = colors.textPrimary)
        }

        // 2. Preview Area (Area weight 1, PreviewBox inside)
        Box(
            modifier = Modifier.weight(1f).fillMaxWidth().background(Color.DarkGray).border(1.dp, Color.Red),
            contentAlignment = Alignment.Center
        ) {
            // PreviewBox (Area: content aspect ratio, fit inside area - margin)
            Box(modifier = Modifier.fillMaxSize(0.8f).background(Color.Black).border(1.dp, Color.Green)) {
                Text("Preview Box (Content)", modifier = Modifier.align(Alignment.Center), color = Color.White)
            }
        }

        // 3. Control row
        Box(modifier = Modifier.height(48.dp).fillMaxWidth().background(colors.surface).border(1.dp, Color.Blue)) {
            Text("Undo/Redo | Play/Pause | FullView", modifier = Modifier.align(Alignment.Center), color = colors.textPrimary)
        }

        // 4. Ruler
        Box(modifier = Modifier.height(24.dp).fillMaxWidth().background(colors.elevated).border(1.dp, Color.Yellow)) {
            Text("Duration Ruler", modifier = Modifier.align(Alignment.Center), color = colors.textSecondary)
        }

        // 5. Frame timeline
        Box(modifier = Modifier.height(64.dp).fillMaxWidth().background(colors.surface).border(1.dp, Color.Cyan)) {
            Text("Frame Timeline", modifier = Modifier.align(Alignment.Center), color = colors.textPrimary)
        }

        // 6. Text lanes
        Box(modifier = Modifier.height(32.dp).fillMaxWidth().background(colors.elevated).border(1.dp, Color.Magenta)) {
            Text("Text Lanes", modifier = Modifier.align(Alignment.Center), color = colors.textSecondary)
        }

        // 7. Tool row
        Box(modifier = Modifier.height(72.dp).fillMaxWidth().background(colors.surface).border(1.dp, Color.White)) {
            Text("Tools Row", modifier = Modifier.align(Alignment.Center), color = colors.textPrimary)
        }
    }
}
