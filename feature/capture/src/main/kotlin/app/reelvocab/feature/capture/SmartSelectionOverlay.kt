package app.reelvocab.feature.capture

import android.graphics.Bitmap
import android.graphics.Rect
import android.graphics.RectF
import android.util.Log
import android.view.VibrationEffect
import android.os.Build
import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.reelvocab.core.designsystem.theme.ReelTheme
import app.reelvocab.core.designsystem.component.ReelButton
import app.reelvocab.core.designsystem.component.ReelButtonStyle

data class SelectionState(
    val startIndex: Int = 0,
    val endIndex: Int = 0,
    val highlightedIndex: Int = 0
) {
    val isActive: Boolean get() = startIndex <= endIndex && startIndex >= 0
    fun update(start: Int, end: Int): SelectionState = copy(startIndex = start.coerceAtLeast(0), endIndex = end.coerceAtLeast(start))
}

@Composable
fun SmartSelectionOverlay(
    bitmap: Bitmap,
    result: OcrResult,
    mode: WordCaptureMode,
    onCancel: () -> Unit,
    onWordTap: (CaptureWord) -> Unit,
    onConfirm: (List<CaptureWord>) -> Unit,
) {
    val colors = ReelTheme.colors
    val context = LocalContext.current
    
    val words = remember(result) {
        result.lines.flatMap { line -> 
            line.allWords.filter { it.bounds != null }
        }
    }
    
    var selection by remember(words) { mutableStateOf(SelectionState()) }
    
    Box(modifier = Modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()
            .pointerInput(words, selection) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val tapStartTime = System.currentTimeMillis()
                    
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        
                        if (!change.pressed) {
                            if (System.currentTimeMillis() - tapStartTime < 300) {
                                val imageRect = calculateImageRect(size, bitmap.width, bitmap.height)
                                findWordAt(down.position, words, imageRect)?.let { wordIndex ->
                                    val word = words[wordIndex]
                                    onWordTap(word)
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
            val imageRect = calculateImageRect(size, bitmap.width, bitmap.height)
            
            // Draw selection highlight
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
        
        // Floating Cancel/OK row
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 96.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                ReelButton(
                    text = "Cancel",
                    onClick = onCancel,
                    style = ReelButtonStyle.Secondary
                )
                if (mode == WordCaptureMode.SmartOk) {
                    ReelButton(
                        text = "OK",
                        onClick = { 
                            val selectedWords = words.subList(selection.startIndex, selection.endIndex + 1)
                            if (selectedWords.isNotEmpty()) {
                                onConfirm(selectedWords)
                            }
                        }
                    )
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
        if (rect.contains(position.x.toInt(), position.y.toInt())) return i
    }
    return null
}
