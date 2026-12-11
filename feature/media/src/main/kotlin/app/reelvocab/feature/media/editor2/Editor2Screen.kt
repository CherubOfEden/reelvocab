package app.reelvocab.feature.media.editor2

import androidx.compose.foundation.background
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

        // 2. Preview Area
        Box(modifier = Modifier.weight(1f).fillMaxWidth().background(Color.Black)) {
            Text("Preview", modifier = Modifier.align(Alignment.Center), color = Color.White)
        }

        // 3. Control row
        Box(modifier = Modifier.height(48.dp).fillMaxWidth().background(colors.surface)) {
            Text("Controls", modifier = Modifier.align(Alignment.Center), color = colors.textPrimary)
        }

        // 4. Ruler
        Box(modifier = Modifier.height(24.dp).fillMaxWidth().background(colors.elevated)) {
            Text("Ruler", modifier = Modifier.align(Alignment.Center), color = colors.textSecondary)
        }

        // 5. Frame timeline
        Box(modifier = Modifier.height(64.dp).fillMaxWidth().background(colors.surface)) {
            Text("Timeline", modifier = Modifier.align(Alignment.Center), color = colors.textPrimary)
        }

        // 6. Text lanes
        Box(modifier = Modifier.height(32.dp).fillMaxWidth().background(colors.elevated)) {
            Text("Text Lanes", modifier = Modifier.align(Alignment.Center), color = colors.textSecondary)
        }

        // 7. Tool row
        Box(modifier = Modifier.height(72.dp).fillMaxWidth().background(colors.surface)) {
            Text("Tools", modifier = Modifier.align(Alignment.Center), color = colors.textPrimary)
        }
    }
}
