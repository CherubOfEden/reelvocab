package app.reelvocab.feature.media.editor2

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.reelvocab.core.designsystem.theme.ReelTheme
import app.reelvocab.feature.media.editor2.model.Project
import app.reelvocab.feature.media.editor2.model.TimelineFunctions

@Composable
fun TimelineView(
    state: TimelineState,
    modifier: Modifier = Modifier,
    project: Project = Project("", 0, 0, 0, emptyList(), emptyList())
) {
    val colors = ReelTheme.colors
    val density = LocalDensity.current

    Column(modifier = modifier.fillMaxWidth()) {
        // Ruler - scrollable
        val rulerModifier = Modifier
            .height(24.dp)
            .fillMaxWidth()
            .background(colors.elevated)
            .pointerInput(Unit) {
                detectDragGestures { _, dragAmount ->
                    state.scrollOffset -= dragAmount.x
                }
            }

        Box(modifier = rulerModifier) {
            val visibleWidth = with(density) { 328f } // Approximate width in dp
            RulerCanvas(
                scrollOffset = state.scrollOffset,
                visibleWidth = visibleWidth,
                totalDurationMs = project.timelineDurationMs,
                pxPerSecond = state.pxPerSecond
            )
        }

        // Frame Timeline - scrollable with content
        Box(
            modifier = Modifier
                .height(80.dp) // Increased height for text lanes
                .fillMaxWidth()
                .background(colors.surface)
                .pointerInput(Unit) {
                    detectDragGestures { _, dragAmount ->
                        state.scrollOffset -= dragAmount.x
                    }
                }
        ) {
            TimelineCanvas(
                scrollOffset = state.scrollOffset,
                project = project,
                pxPerSecond = state.pxPerSecond,
                clipColor = colors.elevated
            )
        }
    }
}

@Composable
private fun RulerCanvas(
    scrollOffset: Float,
    visibleWidth: Float,
    totalDurationMs: Long,
    pxPerSecond: Float
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val width = size.width
        val height = size.height

        // Label interval: at least 56dp between labels
        val labelInterval = when {
            pxPerSecond >= 64f -> 1000f // 1s at 64dp/s
            pxPerSecond >= 24f -> 5000f  // 5s at 24dp/s
            pxPerSecond >= 10f -> 10000f // 10s at 10dp/s
            pxPerSecond >= 4f -> 30000f  // 30s at 4dp/s
            pxPerSecond >= 2f -> 60000f  // 1min at 2dp/s
            else -> 60000f
        }

        // Calculate visible range in ms
        val visibleStartMs = (scrollOffset / pxPerSecond) * 1000
        val visibleEndMs = ((scrollOffset + width) / pxPerSecond) * 1000

        val tickStart = (visibleStartMs / labelInterval).toInt() * labelInterval.toInt()
        val tickEnd = ((visibleEndMs / labelInterval) + 2).toInt() * labelInterval.toInt()

        for (tickMs in tickStart..tickEnd step labelInterval.toInt()) {
            val x = (tickMs / 1000f) * pxPerSecond - scrollOffset
            if (x in -20f..width + 20f) {
                // Draw tick line
                drawLine(
                    color = Color.Gray,
                    start = Offset(x, height * 0.7f),
                    end = Offset(x, height),
                    strokeWidth = 1.dp.toPx()
                )

                // Draw label using drawContext
                val label = formatTime(tickMs.toLong())
                drawIntoCanvas { canvas ->
                    canvas.nativeCanvas.drawText(
                        label,
                        x,
                        height - 4.dp.toPx(),
                        android.graphics.Paint().apply {
                            textSize = (10.sp).toPx()
                            isAntiAlias = true
                            color = android.graphics.Color.GRAY
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun TimelineCanvas(
    scrollOffset: Float,
    project: Project,
    pxPerSecond: Float,
    clipColor: Color
) {
    val textStripColor = ReelTheme.colors.goldDim.copy(alpha = 0.35f)
    val laneAssignments = TimelineFunctions.assignLanes(project.texts)
    
    Canvas(modifier = Modifier.fillMaxSize()) {
        val width = size.width
        val height = size.height

        // Draw clips from project
        translate(-scrollOffset, 0f) {
            val clipHeight = 40f
            var accumulatedMs = 0L

            for (clip in project.clips) {
                val x = (accumulatedMs / 1000f) * pxPerSecond
                if (x - 100f < width && x < width + 100f) {
                    drawRect(
                        color = clipColor,
                        topLeft = Offset(x, (height - clipHeight) / 2 - 10f),
                        size = androidx.compose.ui.geometry.Size(100f, clipHeight)
                    )
                }
                accumulatedMs += clip.durationMs
            }

            // Draw text strips
            val stripHeight = 20f
            for (text in project.texts) {
                val lane = laneAssignments[text.id] ?: 0
                val x = (text.startMs / 1000f) * pxPerSecond
                val stripWidth = ((text.endMs - text.startMs) / 1000f) * pxPerSecond
                val y = (height - stripHeight) / 2 + 30f + (lane * (stripHeight + 5f))

                if (x + stripWidth > 0 && x < width) {
                    drawRect(
                        color = textStripColor,
                        topLeft = Offset(x, y),
                        size = androidx.compose.ui.geometry.Size(stripWidth, stripHeight)
                    )
                }
            }
        }
    }
}

private fun formatTime(ms: Long): String {
    val totalSeconds = (ms / 1000).toInt()
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60

    return if (hours > 0) {
        String.format("%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format("%d:%02d", minutes, seconds)
    }
}