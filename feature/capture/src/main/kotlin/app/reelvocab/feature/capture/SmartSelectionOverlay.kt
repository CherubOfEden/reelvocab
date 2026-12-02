package app.reelvocab.feature.capture

import android.graphics.Bitmap
import android.graphics.HapticFeedbackConstants
import android.graphics.Rect
import android.graphics.RectF
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.Log
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size as UiSize
import androidx.compose.ui.geometry.Rect as ComposeRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.reelvocab.core.designsystem.theme.ReelTheme
import app.reelvocab.core.designsystem.component.ReelButton
import app.reelvocab.core.designsystem.component.ReelButtonStyle
import kotlin.math.max
import kotlin.math.min

data class SelectionState(
    val startIndex: Int = 0,
    val endIndex: Int = 0,
    val isDragging: Boolean = false,
    val draggingFromStart: Boolean = false
) {
    init {
        Log.d("SMARTCAP", "SelectionState(startIndex=$startIndex, endIndex=$endIndex)")
    }

    val isActive: Boolean get() = startIndex <= endIndex && startIndex >= 0 && endIndex >= startIndex
    fun update(start: Int, end: Int): SelectionState = copy(startIndex = start.coerceAtLeast(0), endIndex = end.coerceAtLeast(start))
    fun updateStart(newStart: Int): SelectionState = copy(startIndex = min(newStart, endIndex), endIndex = endIndex)
    fun updateEnd(newEnd: Int): SelectionState = copy(startIndex = startIndex, endIndex = max(newEnd, startIndex))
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
    val vibrator = context.getSystemService(android.content.Context.VIBRATOR_SERVICE) as Vibrator
    
    val words = remember(result) { result.lines.flatMap { it.allWords.filter { it.bounds != null } } }
    var selection by remember(words) { mutableStateOf(SelectionState()) }
    var showStartHandle by remember(words) { mutableStateOf(false) }
    var showEndHandle by remember(words) { mutableStateOf(false) }
    var longPressDetected by remember { mutableStateOf(false) }
    
    // Auto-select word nearest screen center on open
    LaunchedEffect(words) {
        // Find nearest word to screen center - will be set when canvas size is known
        // For now, start with first word selected
        if (words.isNotEmpty()) {
            selection = selection.update(0, 0)
            showStartHandle = true
            showEndHandle = true
        }
    }
    
    Log.d("SMARTCAP", "Overlay with ${words.size} words, mode=$mode, initial selection: ${selection.startIndex}-${selection.endIndex}")
    
    Box(modifier = Modifier.fillMaxSize()) {
        val imageRectHolder = remember(bitmap) { mutableStateOf<ComposeRect?>(null) }
        
        Canvas(modifier = Modifier
            .fillMaxSize()
            .pointerInput(words, selection) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val tapStartTime = System.currentTimeMillis()
                    
                    imageRectHolder.value?.let { imageRect ->
                        findWordAt(down.position, words, imageRect)?.let { wordIndex ->
                            val word = words[wordIndex]
                            
                            // Check if long-press for haptic and start dragging
                            val pressDuration = System.currentTimeMillis() - tapStartTime
                            
                            if (pressDuration >= 500L) {
                                // Long-press: haptic, select word, start draggable selection
                                vibrator.vibrate(VibrationEffect.createOneShot(20, VibrationEffect.DEFAULT_AMPLITUDE))
                                
                                // Set selection to just this word and enable dragging
                                selection = selection.update(wordIndex, wordIndex)
                                showStartHandle = true
                                showEndHandle = true
                                longPressDetected = true
                            }
                            
                            // Simple tap (< 300ms, no long press)
                            if (pressDuration < 300 && !longPressDetected) {
                                onWordTap(word)
                                selection = selection.update(wordIndex, wordIndex)
                                showStartHandle = true
                                showEndHandle = true
                            }
                        }
                    }
                    
                    // Handle drag for extending selection
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            longPressDetected = false
                            break
                        }
                        change.consume()
                        
                        // Hit-test at finger position shifted UP by 24dp
                        val shiftedPosition = Offset(down.position.x, down.position.y - 24.dp.toPx())
                        
                        imageRectHolder.value?.let { imageRect ->
                            findWordAt(shiftedPosition, words, imageRect)?.let { wordIndex ->
                                if (longPressDetected) {
                                    val newStart = min(selection.startIndex, wordIndex)
                                    val newEnd = max(selection.endIndex, wordIndex)
                                    selection = selection.update(newStart, newEnd)
                                }
                            }
                        }
                    }
                }
            }
        ) {
            // Size in Canvas is IntSize, we need to convert to Size
            val canvasSize = Size(size.width, size.height)
            imageRectHolder.value = calculateImageRect(canvasSize, bitmap.width, bitmap.height)
            val imageRect = imageRectHolder.value!!
            
            // Calculate handle positions
            var startHandlePos by remember { mutableStateOf<Offset?>(null) }
            var endHandlePos by remember { mutableStateOf<Offset?>(null) }
            
            if (selection.isActive && words.isNotEmpty()) {
                val startWord = words.getOrNull(selection.startIndex)
                val endWord = words.getOrNull(selection.endIndex)
                
                startWord.bounds?.let { bounds ->
                    val rect = boundsToPx(bounds, imageRect)
                    startHandlePos = Offset(rect.left.toFloat(), rect.bottom.toFloat())
                }
                endWord.bounds?.let { bounds ->
                    val rect = boundsToPx(bounds, imageRect)
                    endHandlePos = Offset(rect.right.toFloat(), rect.bottom.toFloat())
                }
            }
            
            // Draw selection highlight
            if (selection.isActive) {
                for (i in selection.startIndex..selection.endIndex) {
                    if (i in words.indices) {
                        words[i].bounds?.let { bounds ->
                            val rect = boundsToPx(bounds, imageRect)
                            drawRect(
                                color = colors.accent.copy(alpha = 0.35f),
                                topLeft = Offset(rect.left.toFloat(), rect.top.toFloat()),
                                size = UiSize(rect.width().toFloat(), rect.height().toFloat())
                            )
                            drawRect(
                                color = colors.accent,
                                topLeft = Offset(rect.left.toFloat(), rect.top.toFloat()),
                                size = UiSize(rect.width().toFloat(), rect.height().toFloat()),
                                style = Stroke(width = 2.dp.toPx())
                            )
                        }
                    }
                }
            }
            
            // Draw teardrop handles (brown/bronze colored circles)
            val handleRadius = 10.dp.toPx()
            
            startHandlePos?.let { pos ->
                drawCircle(
                    color = colors.accent,
                    radius = handleRadius,
                    center = pos
                )
            }
            endHandlePos?.let { pos ->
                drawCircle(
                    color = colors.accent,
                    radius = handleRadius,
                    center = pos
                )
            }
        }
        
        Box(modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 96.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                ReelButton(text = "Cancel", onClick = onCancel, style = ReelButtonStyle.Secondary)
                if (mode == WordCaptureMode.SmartOk) {
                    ReelButton(text = "OK", onClick = { 
                        val selectedWords = words.subList(selection.startIndex, selection.endIndex + 1)
                        if (selectedWords.isNotEmpty()) {
                            onConfirm(selectedWords)
                        }
                    })
                }
            }
        }
    }
}

private fun calculateImageRect(container: UiSize, imageWidth: Int, imageHeight: Int): ComposeRect {
    val scale = minOf(container.width / imageWidth.toFloat(), container.height / imageHeight.toFloat())
    val w = imageWidth * scale
    val h = imageHeight * scale
    val offsetX = (container.width - w) / 2f
    val offsetY = (container.height - h) / 2f
    return ComposeRect(offsetX, offsetY, offsetX + w, offsetY + h)
}

private fun boundsToPx(bounds: RectF, imageRect: ComposeRect): android.graphics.Rect {
    return android.graphics.Rect(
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
        if (rect.contains(position.x.toInt(), position.y.toInt())) return i
    }
    return null
}