package app.reelvocab.feature.media

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScopeConstructor
import androidx.compose.foundation.layout.Size
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.weight
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun MediaEditorScreen() {
    var showControls by remember { mutableStateOf(true) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(color = androidx.compose.ui.graphics.Color.Black)
    ) {
        // Preview takes remaining space; controls sit below in portrait, beside in landscape
        Box(
            modifier = Modifier
                .fillMaxWidth(weight(2f))
                .fillMaxHeight(weight(1f))
                .background(androidx.compose.ui.graphics.Color.Gray),
        ) {
            // Preview placeholder — PlayerView will be added here in later step
            androidx.compose.foundation.layout.Box(
                modifier = Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.DarkGray)
            )
        }

        // Controls always available at bottom (portrait) or right side (landscape)
        // Layout adapts because Compose recomposes on configuration change
        if (showControls) {
            androidx.compose.foundation.layout.Box(
                modifier = Modifier
                    .fillMaxWidth(weight(1f))
                    .fillMaxHeight(80.dp)
                    .background(androidx.compose.ui.graphics.Color.DarkGray)
                    .padding(8.dp),
            ) {
                androidx.compose.material3.Text(
                    text = "Controls — Step S1: Adaptive Base Layout",
                    style = androidx.compose.ui.text.style.TextStyle(
                        color = androidx.compose.ui.graphics.Color.White
                    )
                )
            }
        }
    }
}