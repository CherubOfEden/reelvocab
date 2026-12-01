package app.reelvocab.feature.capture

import android.graphics.Bitmap
import android.graphics.Point
import android.graphics.Rect
import android.graphics.RectF
import android.util.Log
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitPointerEvent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalSeparator
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.reelvocab.core.designsystem.icon.ReelIcons
import app.reelvocab.core.designsystem.theme.ReelTheme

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
    
    fun extend(direction: Int): SelectionState {
        val newEnd = (endIndex + direction).coerceIn(startIndex, 999999)
        return copy(endIndex = newEnd)
    }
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
    var draggingStart by remember { mutableStateOf(-1) }
    
    Box(
        modifier = Modifier.fillMaxSize()
    ) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Fit
        )
        
        Canvas(
            modifier = Modifier.fillMaxSize()
        ) {
            val imageRect = when {
                bitmap.width <= size.width && bitmap.height <= size.height -> {
                    // Bitmap fits within canvas - center it
                    val offsetX = (size.width - bitmap.width) / 2f
                    val offsetY = (size.height - bitmap.height) / 2f
                    ComposeRect(offsetX, offsetY, offsetX + bitmap.width.toFloat(), offsetY + bitmap.height.toFloat())
                }
                else -> {
                    // Bitmap scaled to fit
                    val scale = minOf(size.width / bitmap.width.toFloat(), size.height / bitmap.height.toFloat())
                    val w = bitmap.width * scale
                    val h = bitmap.height * scale
                    val offsetX = (size.width - w) / 2f
                    val offsetY = (size.height - h) / 2f
                    Log.d("SMARTCAP", "Image rect: offset=($offsetX, $offsetY), size=width=$w, height=$h")
                    ComposeRect(offsetX, offsetY, offsetX + w, offsetY + h)
                }
            }
            
            // Calculate screen dimensions for coordinate conversion
            val screenW = size.width.toInt()
            val screenH = size.height.toInt()
            
            // Draw word bounding boxes (muted bronze highlight)
            selection.apply {
                if (indexInSelection != null && indexInSelection in words.indices) {
                    val word = words[indexInSelection]
                    word.bounds?.let { bounds ->
                        val rect = boundsToPx(bounds, imageRect)
                        drawRect(
                            color = colors.accent.copy(alpha = 0.22f),
                            topLeft = rect.topLeft,
                            size = rect.size
                        )
                        drawRect(
                            color = colors.accent,
                            topLeft = rect.topLeft,
                            size = rect.size,
                            style = Stroke(width = 2.dp.toPx())
                        )
                    }
                }
                
                // Highlight all selected words
                for (i in startIndex.coerceAtMost(endIndex) .. endIndex.coerceAtMost(words.lastIndex)) {
                    if (i < words.size) {
                        val word = words[i]
                        word.bounds?.let { bounds ->
                            val rect = boundsToPx(bounds, imageRect)
                            drawRect(
                                color = colors.accent.copy(alpha = 0.15f),
                                topLeft = rect.topLeft,
                                size = rect.size
                            )
                        }
                    }
                }
            }
        }
        
        // Handle area below the canvas
        val handleHeight = 60.dp
        val cancelButtonWidth = 80.dp
        
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Transparent)
                .pointerInput(words, imageRect) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        val tapStartTime = this@awaitEachGesture
                        var dragOffset = Offset.Zero
                        
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            
                            if (change.pressed) {
                                dragOffset = change.position
                                val wordIndex = findWordAt(dragOffset, words, imageRect)
                                if (wordIndex != null) {
                                    selection = selection.copy(highlightedIndex = wordIndex)
                                }
                            }
                            
                            if (!change.pressed) {
                                // Tap detected
                                val duration = (tapStartTime - System.currentTimeMillis()).absoluteValue
                                if (duration < 100) {
                                    val wordIndex = selection.highlightedIndex
                                    if (wordIndex >= 0 && wordIndex < words.size) {
                                        // Tap on word - update selection
                                        val word = words[wordIndex]
                                        val newStart = minOf(selection.startIndex, wordIndex)
                                        val newEnd = maxOf(selection.endIndex, wordIndex)
                                        selection = selection.update(newStart, newEnd)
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
                // Overlay highlight
                selection.apply {
                    for (i in startIndex..endIndex) {
                        if (i < words.size) {
                            words[i].bounds?.let { bounds ->
                                val rect = boundsToPx(bounds, imageRect)
                                drawRect(
                                    color = colors.accent.copy(alpha = 0.35f),
                                    topLeft = rect.topLeft,
                                    size = rect.size
                                )
                                drawRect(
                                    color = colors.accent,
                                    topLeft = rect.topLeft,
                                    size = rect.size,
                                    style = Stroke(width = 2.dp.toPx())
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private val SelectionState.indexInSelection: Int get() = highlightedIndex

private fun boundsToPx(bounds: RectF, imageRect: ComposeRect): android.graphics.Rect {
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