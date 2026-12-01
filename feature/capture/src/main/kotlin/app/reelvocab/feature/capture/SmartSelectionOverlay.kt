package app.reelvocab.feature.capture

import android.graphics.Bitmap
import android.graphics.Rect
import android.graphics.RectF
import android.util.Log
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Rect as ComposeRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import app.reelvocab.core.designsystem.theme.ReelTheme

data class SelectionState(
    val startIndex: Int = 0,
    val endIndex: Int = 0,
    val highlightedIndex: Int = 0
) {
    val isActive: Boolean get() = startIndex <= endIndex
    
    fun update(start: Int, end: Int): SelectionState = copy(startIndex = start, endIndex = end)
}

@Composable
fun SmartSelectionOverlay(
    bitmap: Bitmap,
    result: OcrResult,
    mode: WordCaptureMode,
    onCancel: () -> Unit,
) {
    val colors = ReelTheme.colors
    
    val words = remember(result) {
        result.lines.flatMap { line -> 
            line.allWords.filter { it.bounds != null }
        }
    }
    
    var selection by remember(words) { mutableStateOf(SelectionState()) }
    
    Box(
        modifier = Modifier.fillMaxSize()
            .pointerInput(words) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val tapStartTime = System.currentTimeMillis()
                    
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        
                        if (!change.pressed) {
                            val duration = System.currentTimeMillis() - tapStartTime
                            if (duration < 300) {
                                val imageRect = ComposeRect(0f, 0f, size.width.toFloat(), size.height.toFloat())
                                val wordIndex = findWordAt(down.position, words, imageRect)
                                if (wordIndex != null) {
                                    selection = selection.update(wordIndex, wordIndex)
                                }
                            }
                            break
                        }
                        change.consume()
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val imageRect = calculateImageRect(size, bitmap.width, bitmap.height)
            
            // Draw Handles
            if (selection.isActive) {
                selection.apply {
                    // Start Handle
                    words[startIndex].bounds?.let { bounds ->
                        val rect = boundsToPx(bounds, imageRect)
                        drawCircle(color = colors.accent, radius = 24f, center = Offset(rect.left.toFloat(), rect.bottom.toFloat() + 24f))
                    }
                    // End Handle
                    words[endIndex].bounds?.let { bounds ->
                        val rect = boundsToPx(bounds, imageRect)
                        drawCircle(color = colors.accent, radius = 24f, center = Offset(rect.right.toFloat(), rect.bottom.toFloat() + 24f))
                    }
                }
            }
            
            // Selection Highlight
            selection.apply {
                for (i in startIndex..endIndex) {
                    if (i in words.indices) {
                        words[i].bounds?.let { bounds ->
                            val rect = boundsToPx(bounds, imageRect)
                            drawRect(
                                color = colors.accent.copy(alpha = 0.35f),
                                topLeft = Offset(rect.left.toFloat(), rect.top.toFloat()),
                                size = Size(rect.width().toFloat(), rect.height().toFloat())
                            )
                            drawRect(
                                color = colors.accent,
                                topLeft = Offset(rect.left.toFloat(), rect.top.toFloat()),
                                size = Size(rect.width().toFloat(), rect.height().toFloat()),
                                style = Stroke(width = 2.dp.toPx())
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun calculateImageRect(container: Size, imageWidth: Int, imageHeight: Int): ComposeRect {
    val scale = minOf(container.width / imageWidth.toFloat(), container.height / imageHeight.toFloat())
    val w = imageWidth * scale
    val h = imageHeight * scale
    val offsetX = (container.width - w) / 2f
    val offsetY = (container.height - h) / 2f
    return ComposeRect(offsetX, offsetY, offsetX + w, offsetY + h)
}

private fun boundsToPx(bounds: RectF, imageRect: ComposeRect): Rect {
    return Rect(
        (imageRect.left + bounds.left * imageRect.width).toInt(),
        (imageRect.top + bounds.top * imageRect.height).toInt(),
        (imageRect.left + bounds.right * imageRect.width).toInt(),
        (imageRect.top + bounds.bottom * imageRect.height).toInt(),
    )
}

private fun findWordAt(position: Offset, words: List<CaptureWord>, imageRect: ComposeRect): Int? {
    for (i in words.indices) {
        val word = words[i]
        val bounds = word.bounds ?: continue
        val rect = boundsToPx(bounds, imageRect)
        if (rect.contains(position.x.toInt(), position.y.toInt())) {
            return i
        }
    }
    return null
}
