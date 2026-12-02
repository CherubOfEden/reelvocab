package app.reelvocab.feature.capture

import android.graphics.Bitmap
import android.graphics.HapticFeedbackConstants
import android.graphics.Rect
import android.graphics.RectF
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.Log
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size as UiSize
import androidx.compose.ui.geometry.Rect as ComposeRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.reelvocab.core.designsystem.theme.ReelTheme
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

data class SelectionState(
    val startIndex: Int = 0,
    val endIndex: Int = 0,
    val isDraggingStart: Boolean = false,
    val isDraggingEnd: Boolean = false
) {
    init {
        Log.d("SMARTCAP", "SelectionState(startIndex=$startIndex, endIndex=$endIndex)")
    }

    val isActive: Boolean get() = startIndex >= 0 && endIndex >= startIndex
    fun update(start: Int, end: Int): SelectionState = copy(startIndex = start.coerceAtLeast(0), endIndex = end.coerceAtLeast(start))
}

@Composable
fun SmartSelectionOverlay(
    bitmap: Bitmap,
    result: OcrResult,
    mode: WordCaptureMode,
    isSmartOk: Boolean,
    viewWidth: Float,
    viewHeight: Float,
    onCancel: () -> Unit,
    onWordTap: (CaptureWord) -> Unit,
    onConfirm: (List<CaptureWord>) -> Unit,
) {
    val colors = ReelTheme.colors
    val context = LocalContext.current
    val vibrator = context.getSystemService(android.content.Context.VIBRATOR_SERVICE) as Vibrator
    
    val words = remember(result, viewWidth, viewHeight) {
        val allWords = result.lines.flatMap { it.allWords.filter { it.bounds != null } }
        // Sort by bounding box center Y then X for proper reading order
        allWords.sortedBy { word -> 
            val bounds = word.bounds ?: return@sorted 0f
            bounds.centerY() to bounds.centerX()
        }
    }
    
    var selection by remember(words) { mutableStateOf(SelectionState()) }
    var draggingStart by remember { mutableStateOf(false) }
    var draggingEnd by remember { mutableStateOf(false) }
    
    // Calculate scale from bitmap to view
    val scaleX = viewWidth / bitmap.width
    val scaleY = viewHeight / bitmap.height
    
    // Find word nearest screen center
    LaunchedEffect(words, viewWidth, viewHeight) {
        val centerX = viewWidth / 2f
        val centerY = viewHeight / 2f
        var nearestIndex = 0
        var nearestDist = Float.MAX_VALUE
        
        for (i in words.indices) {
            val word = words[i]
            val bounds = word.bounds ?: continue
            val wordCenterX = (bounds.left + bounds.right) / 2 * scaleX
            val wordCenterY = (bounds.top + bounds.bottom) / 2 * scaleY
            val dist = kotlin.math.sqrt((wordCenterX - centerX).pow(2) + (wordCenterY - centerY).pow(2))
            if (dist < nearestDist) {
                nearestDist = dist
                nearestIndex = i
            }
        }
        
        if (words.isNotEmpty()) {
            selection = SelectionState(nearestIndex, nearestIndex)
            Log.d("SMARTCAP", "Auto-selected word $nearestIndex: '${words[nearestIndex].text}'")
        }
    }
    
    Log.d("SMARTCAP", "mode=$mode (${if (isSmartOk) "OK" else "COPY"}), words=${words.size}, view=${viewWidth.toInt()}x${viewHeight.toInt()}")
    
    Box(modifier = Modifier.fillMaxSize()) {
        val imageRectHolder = remember(bitmap) { mutableStateOf<ComposeRect?>(null) }
        
        val image = remember(bitmap) { 
            if (bitmap.isRecycled) return@remember null
            bitmap.asImageBitmap() 
        }
        
        image?.let { img ->
            Image(
                bitmap = img,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.FillBounds
            )
        }
        
        Canvas(modifier = Modifier
            .fillMaxSize()
            .pointerInput(words, selection, isSmartOk, draggingStart, draggingEnd, viewWidth, viewHeight, scaleX, scaleY) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val tapStartTime = System.currentTimeMillis()
                    
                    imageRectHolder.value?.let { imageRect ->
                        findWordAt(down.position, words, imageRect)?.let { wordIndex ->
                            val word = words[wordIndex]
                            
                            // Smart Copy: tap selects word (no drag)
                            if (!isSmartOk) {
                                val pressDuration = System.currentTimeMillis() - tapStartTime
                                if (pressDuration < 300) {
                                    onWordTap(word)
                                    selection = SelectionState(wordIndex, wordIndex)
                                }
                            }
                            
                            // Smart OK: long-press starts drag, otherwise tap
                            if (isSmartOk) {
                                val pressDuration = System.currentTimeMillis() - tapStartTime
                                
                                if (pressDuration >= 500L) {
                                    // Long-press: haptic, start dragging
                                    vibrator.vibrate(VibrationEffect.createOneShot(20, VibrationEffect.DEFAULT_AMPLITUDE))
                                    selection = SelectionState(wordIndex, wordIndex)
                                    draggingStart = true
                                    draggingEnd = true
                                }
                            }
                        }
                    }
                    
                    // Handle drag for extending selection (Smart OK only)
                    if (isSmartOk) {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                draggingStart = false
                                draggingEnd = false
                                break
                            }
                            change.consume()
                            
                            // Hit-test at finger position shifted UP by 24dp
                            val shiftedPosition = Offset(down.position.x, down.position.y - 24.dp.toPx())
                            imageRectHolder.value?.let { imageRect ->
                                findWordAt(shiftedPosition, words, imageRect)?.let { wordIndex ->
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
            imageRectHolder.value = ComposeRect(0f, 0f, viewWidth, viewHeight)
            val imageRect = imageRectHolder.value!!
            
            // Calculate handle positions
            var startHandlePos: Offset? = null
            var endHandlePos: Offset? = null
            
            if (isSmartOk && selection.isActive) {
                words.getOrNull(selection.startIndex)?.bounds?.let { bounds ->
                    val rect = boundsToPx(bounds, imageRect)
                    startHandlePos = Offset(rect.left.toFloat(), rect.bottom.toFloat())
                }
                words.getOrNull(selection.endIndex)?.bounds?.let { bounds ->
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
            
            // Draw teardrop handles (Smart OK only)
            val handleRadius = 10.dp.toPx()
            
            startHandlePos?.let { pos ->
                drawCircle(color = colors.accent, radius = handleRadius, center = pos)
            }
            endHandlePos?.let { pos ->
                drawCircle(color = colors.accent, radius = handleRadius, center = pos)
            }
        }
        
        // Small floating pills (96dp above bottom)
        Box(modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 96.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .background(Color(copy(0xFF404040.toInt())), RoundedCornerShape(16.dp))
                        .border(1.dp, colors.accent, RoundedCornerShape(16.dp))
                        .padding(horizontal = 16.dp, vertical = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Cancel",
                        color = Color.White,
                        fontSize = 13.sp
                    )
                }
                
                if (isSmartOk) {
                    val selectedWords = words.subList(selection.startIndex, selection.endIndex + 1)
                    if (selectedWords.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .background(colors.accent, RoundedCornerShape(16.dp))
                                .padding(horizontal = 16.dp, vertical = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "OK",
                                color = Color.White,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }
        }
    }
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