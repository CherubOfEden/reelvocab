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
import androidx.compose.foundation.gestures.AwaitPointerEventScope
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.reelvocab.core.designsystem.theme.ReelTheme
import app.reelvocab.core.designsystem.component.ReelButton
import app.reelvocab.core.designsystem.component.ReelButtonStyle
import app.reelvocab.core.designsystem.icon.ReelIcons

data class SelectionState(
    val startIndex: Int = 0,
    val endIndex: Int = 0,
    val highlightedIndex: Int = 0
) {
    init {
        Log.d("SMARTCAP", "SelectionState(startIndex=$startIndex, endIndex=$endIndex)")
    }

    val isActive: Boolean get() = startIndex <= endIndex && startIndex >= 0
    
    fun update(start: Int, end: Int): SelectionState = copy(startIndex = start.coerceAtLeast(0), endIndex = end.coerceAtLeast(start))
    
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
    var isDraggingHandle by remember { mutableStateOf(false) }
    var pressedHandle by remember { mutableStateOf<HandleType?>(null) }
    
    LaunchedEffect(selection) {
        Log.d("SMARTCAP", "selection updated: ${selection.startIndex}..${selection.endIndex}")
    }
    
    Box(modifier = Modifier.fillMaxSize()) {
        // Main canvas with image and selection
        Canvas(modifier = Modifier.fillMaxSize()
            .pointerInput(words, selection) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val tapStartTime = System.currentTimeMillis()
                    
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        
                        if (!change.pressed) {
                            // Check if it was a tap
                            val duration = System.currentTimeMillis() - tapStartTime
                            if (duration < 300 && !isDraggingHandle) {
                                val imageRect = ComposeRect(0f, 0f, size.width.toFloat(), size.height.toFloat())
                                findWordAt(down.position, words, imageRect)?.let { wordIndex ->
                                    val word = words[wordIndex]
                                    Log.d("SMARTCAP", "tap word: ${word.text}")
                                    onWordTap(word)
                                    if (mode == WordCaptureMode.SmartOk) {
                                        // Extend selection or set as single word
                                        selection = if (selection.startIndex == wordIndex && selection.endIndex == wordIndex) {
                                            wordIndex..wordIndex
                                            selection.update(wordIndex, wordIndex)
                                        } else {
                                            selection.update(wordIndex, wordIndex)
                                        }
                                    } else {
                                        selection = selection.update(wordIndex, wordIndex)
                                    }
                                }
                            }
                            break
                        }
                        change.consume()
                    }
                }
            }
            .pointerInput(words, selection) {
                detectDragGesturesAfterLongPress(
                    onLongPress = { pos ->
                        val imageRect = ComposeRect(0f, 0f, size.width.toFloat(), size.height.toFloat())
                        val wordIndex = findWordAt(pos, words, imageRect)
                        if (wordIndex != null) {
                            words[wordIndex].let { word ->
                                Log.d("SMARTCAP", "long-press: ${word.text}")
                                val vib = context.getSystemService(Context.VIBRATOR_SERVICE) as android.os.Vibrator
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                    vib.vibrate(VibrationEffect.createOneShot(20L, VibrationEffect.DEFAULT_AMPLITUDE))
                                }
                                onWordTap(word)
                                if (mode == WordCaptureMode.SmartOk) {
                                    selection = selection.update(wordIndex, wordIndex)
                                }
                            }
                        }
                    },
                    onDragStart = { pos ->
                        val imageRect = ComposeRect(0f, 0f, size.width.toFloat(), size.height.toFloat())
                        val wordIndex = findWordAt(pos, words, imageRect)
                        if (wordIndex != null) {
                            if (wordIndex < selection.startIndex) {
                                pressedHandle = HandleType.START
                                isDraggingHandle = true
                            } else if (wordIndex > selection.endIndex) {
                                pressedHandle = HandleType.END
                                isDraggingHandle = true
                            }
                        }
                    },
                    onDrag = { change, dragAmount ->
                        if (isDraggingHandle && pressedHandle != null) {
                            val newPos = change.position + dragAmount
                            val imageRect = ComposeRect(0f, 0f, size.width.toFloat(), size.height.toFloat())
                            val wordIndex = findWordAt(newPos, words, imageRect)
                            if (wordIndex != null) {
                                when (pressedHandle) {
                                    HandleType.START -> {
                                        if (wordIndex <= selection.endIndex) {
                                            selection = selection.update(wordIndex, selection.endIndex)
                                        }
                                    }
                                    HandleType.END -> {
                                        if (wordIndex >= selection.startIndex) {
                                            selection = selection.update(selection.startIndex, wordIndex)
                                        }
                                    }
                                }
                            }
                        }
                    },
                    onDragEnd = {
                        isDraggingHandle = false
                        pressedHandle = null
                        val selectedWords = words.subList(selection.startIndex, selection.endIndex + 1)
                        if (selectedWords.isNotEmpty()) {
                            Log.d("SMARTCAP", "drag end selection: ${selectedWords.joinToString(" ") { it.text }}")
                        }
                    }
                )
            }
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
            
            // Draw selection highlight
            selection.apply {
                if (indexInSelection != null && indexInSelection in words.indices) {
                    words[indexInSelection].bounds?.let { bounds ->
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
        
        // Teardrop handles (visible when selection active)
        if (selection.isActive) {
            val handleRadius = 24f
            val handleOffset = 12f // offset below rect
            
            // Start handle
            if (selection.startIndex in words.indices) {
                words[selection.startIndex].bounds?.let { bounds ->
                    val rect = boundsToPx(bounds, 
                        when {
                            bitmap.width <= size.width && bitmap.height <= size.height -> 
                                ComposeRect((size.width - bitmap.width) / 2f, (size.height - bitmap.height) / 2f, (size.width + bitmap.width) / 2f, (size.height + bitmap.height) / 2f)
                            else -> {
                                val scale = minOf(size.width / bitmap.width.toFloat(), size.height / bitmap.height.toFloat())
                                ComposeRect((size.width - bitmap.width * scale) / 2f, (size.height - bitmap.height * scale) / 2f, (size.width + bitmap.width * scale) / 2f, (size.height + bitmap.height * scale) / 2f)
                        }
                        )
                    Canvas(modifier = Modifier
                        .size(48.dp)
                        .align(Alignment.Center)
                        .offset { IntOffset(((rect.left + rect.width() / 2 - 24).toInt()), (rect.bottom + handleOffset.toInt())) }
                    ) {
                        drawCircle(color = colors.accent, radius = handleRadius)
                        // Create teardrop: circle + triangle pointer
                        drawPath(
                            color = colors.accent,
                            path = android.graphics.Path().apply {
                                moveTo(0f, handleRadius)
                                lineTo(-handleRadius, handleRadius * 2)
                                lineTo(handleRadius, handleRadius * 2)
                                close()
                            }.toComposePath()
                        )
                    }
                }
            }
            
            // End handle
            if (selection.endIndex in words.indices) {
                words[selection.endIndex].bounds?.let { bounds ->
                    val rect = boundsToPx(bounds, imageRect)
                    Canvas(modifier = Modifier
                        .size(48.dp)
                        .align(Alignment.Center)
                        .offset { IntOffset(((rect.right + rect.width() / 2 - 24).toInt()), (rect.bottom + handleOffset.toInt())) }
                    ) {
                        drawCircle(color = colors.accent, radius = handleRadius)
                        drawPath(
                            color = colors.accent,
                            path = android.graphics.Path().apply {
                                moveTo(0f, handleRadius)
                                lineTo(-handleRadius, handleRadius * 2)
                                lineTo(handleRadius, handleRadius * 2)
                                close()
                            }.toComposePath()
                        )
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

enum class HandleType { START, END }

private val SelectionState.indexInSelection: Int get() = highlightedIndex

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

private fun android.graphics.Path.toComposePath(): android.graphics.Path {
    return this
}