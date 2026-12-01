package app.reelvocab.feature.capture

import android.graphics.Bitmap
import android.graphics.Rect
import android.graphics.RectF
import android.util.Log
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.ui.geometry.Rect as ComposeRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.reelvocab.core.designsystem.theme.ReelTheme
import kotlin.math.absoluteValue

data class SelectionState(
    val startIndex: Int = 0,
    val endIndex: Int = 0,
    val highlightedIndex: Int = 0
) {
    init {
        Log.d("SMARTCAP", "SelectionState(startIndex=$startIndex, endIndex=$endIndex, highlightedIndex=$highlightedIndex)")
    }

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
    val context = LocalContext.current
    
    val words = remember(result) {
        result.lines.flatMap { line -> 
            line.allWords.filter { it.bounds != null }
        }
    }
    
    Log.d("SMARTCAP", "Display ${words.size} words for selection")
    
    if (words.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.surface.copy(alpha = 0.9f))
        ) {
            Text(
                text = "No selectable words found",
                color = colors.textSecondary,
                modifier = Modifier.align(Alignment.Center)
            )
        }
        return
    }
    
    var selection by remember(words) { mutableStateOf(SelectionState()) }
    
    Box(
        modifier = Modifier.fillMaxSize()
            .pointerInput(words) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val tapStartTime = System.currentTimeMillis()
                    var dragOffset = Offset.Zero
                    
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        
                        if (change.pressed) {
                            dragOffset = change.position
                        }
                        
                        if (!change.pressed) {
                            val duration = System.currentTimeMillis() - tapStartTime
                            if (duration < 300) {
                                // Tap detected - find word at position
                                // We approximate imageRect for tap testing
                                val imageRect = ComposeRect(0f, 0f, size.width.toFloat(), size.height.toFloat())
                                val wordIndex = findWordAt(dragOffset, words, imageRect)
                                if (wordIndex != null) {
                                    selection = selection.update(wordIndex, wordIndex)
                                    Log.d("SMARTCAP", "Tapped word index=$wordIndex text=${words[wordIndex].text}")
                                }
                            }
                            break
                        }
                        change.consume()
                    }
                }
            }
    ) {
        Canvas(
            modifier = Modifier.fillMaxSize()
        ) {
            val imageRect = when {
                bitmap.width <= size.width && bitmap.height <= size.height -> {
                    val offsetX = (size.width - bitmap.width) / 2f
                    val offsetY = (size.height - bitmap.height) / 2f
                    ComposeRect(offsetX, offsetY, offsetX + bitmap.width.toFloat(), offsetY + bitmap.height.toFloat())
                }
                else -> {
                    val scale = minOf(size.width / bitmap.width.toFloat(), size.height / bitmap.height.toFloat())
                    val w = bitmap.width * scale
                    val h = bitmap.height * scale
                    val offsetX = (size.width - w) / 2f
                    val offsetY = (size.height - h) / 2f
                    ComposeRect(offsetX, offsetY, offsetX + w, offsetY + h)
                }
            }
            
            // Highlight selected words
            selection.apply {
                for (i in startIndex..endIndex) {
                    if (i < words.size) {
                        words[i].bounds?.let { bounds ->
                            val rect = boundsToPx(bounds, imageRect)
                            drawRect(
                                color = colors.accent.copy(alpha = 0.35f),
                                topLeft = androidx.compose.ui.geometry.Offset(rect.left.toFloat(), rect.top.toFloat()),
                                size = androidx.compose.ui.geometry.Size(rect.width().toFloat(), rect.height().toFloat())
                            )
                            drawRect(
                                color = colors.accent,
                                topLeft = androidx.compose.ui.geometry.Offset(rect.left.toFloat(), rect.top.toFloat()),
                                size = androidx.compose.ui.geometry.Size(rect.width().toFloat(), rect.height().toFloat()),
                                style = Stroke(width = 2.dp.toPx())
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun boundsToPx(bounds: RectF, imageRect: ComposeRect): Rect {
    return Rect(
        (imageRect.left + bounds.left * imageRect.width()).toInt(),
        (imageRect.top + bounds.top * imageRect.height()).toInt(),
        (imageRect.left + bounds.right * imageRect.width()).toInt(),
        (imageRect.top + bounds.bottom * imageRect.height()).toInt(),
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
