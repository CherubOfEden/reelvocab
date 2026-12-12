package app.reelvocab.feature.media.editor2

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import app.reelvocab.core.designsystem.theme.ReelTheme

@Composable
fun TimelineView(
    state: TimelineState,
    modifier: Modifier = Modifier
) {
    val colors = ReelTheme.colors

    Column(modifier = modifier.fillMaxWidth()) {
        // Ruler
        Box(
            modifier = Modifier
                .height(24.dp)
                .fillMaxWidth()
                .background(colors.elevated)
                .pointerInput(state) {
                    detectHorizontalDragGestures { change, dragAmount ->
                        change.consume()
                        state.scrollOffset -= dragAmount
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val pxPerSecond = state.pxPerSecond
                // Simple tick implementation for now
                val tickInterval = pxPerSecond // 1 second
                for (i in 0..(size.width / tickInterval).toInt()) {
                    val x = i * tickInterval - state.scrollOffset
                    if (x in 0f..size.width) {
                        drawLine(
                            color = Color.Gray,
                            start = Offset(x, size.height * 0.5f),
                            end = Offset(x, size.height),
                            strokeWidth = 1.dp.toPx()
                        )
                    }
                }
            }
        }

        // Frame Timeline
        Box(
            modifier = Modifier
                .height(64.dp)
                .fillMaxWidth()
                .background(colors.surface)
                .pointerInput(state) {
                    detectHorizontalDragGestures { change, dragAmount ->
                        change.consume()
                        state.scrollOffset -= dragAmount
                    }
                }
        ) {
            // Thumbnails placeholder
            Text("Frame Timeline", color = colors.textPrimary)
        }
    }
}
