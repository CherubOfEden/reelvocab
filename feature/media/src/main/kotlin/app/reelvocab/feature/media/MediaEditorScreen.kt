package app.reelvocab.feature.media

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FillViewport
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.weight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color

@Composable
fun MediaEditorScreen() {
    var showControls by remember { mutableStateOf(true) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(color = Color.Black)
    ) {
        // Preview area - takes most of the height, adapts to width
        Box(
            modifier = Modifier
                .fillMaxWidth(weight(1f))
                .weight(4f)
                .fillMaxHeight(1f)
                .background(Color.DarkGray)
        ) {
            // Preview placeholder - PlayerView added in later step
            androidx.compose.foundation.layout.Box(
                modifier = Modifier.fillMaxSize().background(Color.DarkGray)
            )
        }

        // Controls - always below preview, stretches full width
        if (showControls) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(weight(1f))
                    .weight(1f)
                    .height(80.dp)
                    .background(Color.DarkGray)
                    .padding(8.dp)
            ) {
                androidx.compose.material3.Text(
                    text = "Controls — Step S1: Adaptive Column Layout",
                    style = androidx.compose.ui.text.style.TextStyle(
                        color = Color.White
                    )
                )
            }
        }
    }
}