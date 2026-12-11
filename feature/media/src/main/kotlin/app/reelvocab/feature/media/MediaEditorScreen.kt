package app.reelvocab.feature.media

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.MpConstraints
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text

@Composable
fun MediaEditorScreen() {
    var showControls by remember { mutableStateOf(true) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(color = Color.Black)
    ) {
        // Preview area takes 4/5 of height, fills width
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(200.dp)
                .background(Color.DarkGray)
        ) {
            // Preview placeholder - PlayerView added in later step
            androidx.compose.foundation.layout.Box(
                modifier = Modifier.fillMaxSize().background(Color.DarkGray)
            )
        }

        // Controls - always below preview, full width
        if (showControls) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(80.dp)
                    .background(Color.DarkGray)
                    .padding(8.dp)
            ) {
                val theme = MaterialTheme.current
                Text(
                    text = "Controls — Step S1: Adaptive Column Layout",
                    style = TextStyle(
                        color = theme.colorScheme.onSurface
                    )
                )
            }
        }
    }
}