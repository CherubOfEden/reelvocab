package app.reelvocab.feature.capture

import android.graphics.Bitmap
import android.graphics.RectF
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.awaitPointerEvent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect as ComposeRect
import androidx.compose.ui.geometry.Size as UiSize
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import app.reelvocab.core.designsystem.theme.ReelTheme
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

data class SelectionState(
    val startIndex: Int = 0,
    val endIndex: Int = 0
) {
    val isActive: Boolean get() = startIndex >= 0 && endIndex >= startIndex
    fun update(start: Int, end: Int): SelectionState = copy(startIndex = start.coerceAtLeast(0), endIndex = end.coerceAtLeast(start))
}

@Composable
fun SmartCaptureOverlay(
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
    
    var viewSize by remember { mutableStateOf(IntSize.Zero) }
    
    val words = remember(result) {
        val allWords = result.lines.flatMap { it.allWords.filter { it.bounds != null } }
        allWords.sortedWith(compareBy({ it.bounds?.centerY() ?: 0f }, { it.bounds?.centerX() ?: 0f }))
    }
    
    var selection by remember(words) { mutableStateOf(SelectionState()) }
    var lastTouchPos by remember { mutableStateOf<Offset?>(null) }
    var lastTouchResult by remember { mutableStateOf("none") }
    
    // Scale and positioning calculations based on actual viewSize and bitmap size
    val viewWidth = if (viewSize.width > 0) viewSize.width.toFloat() else 1f
    val viewHeight = if (viewSize.height > 0) viewSize.height.toFloat() else 1f
    
    val scaleX = viewWidth / bitmap.width
    val scaleY = viewHeight / bitmap.height
    
    // Auto-select center word initially
    LaunchedEffect(words, viewSize) {
        if (viewSize.width > 0 && words.isNotEmpty()) {
            val centerX = viewWidth / 2f
            val centerY = viewHeight / 2f
            var nearestIndex = 0
            var nearestDist = Float.MAX_VALUE
            
            for (i in words.indices) {
                val bounds = words[i].bounds ?: continue
                val wordCenterX = (bounds.left + bounds.right) / 2f * scaleX
                val wordCenterY = (bounds.top + bounds.bottom) / 2f * scaleY
                val dist = sqrt((wordCenterX - centerX).pow(2) + (wordCenterY - centerY).pow(2))
                if (dist < nearestDist) {
                    nearestDist = dist
                    nearestIndex = i
                }
            }
            selection = SelectionState(nearestIndex, nearestIndex)
            Log.d("SMARTCAP", "Auto-selected word $nearestIndex: '${words[nearestIndex].text}'")
        }
    }
    
    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { viewSize = it }
    ) {
        val image = remember(bitmap) {
            if (bitmap.isRecycled) null else bitmap.asImageBitmap()
        }
        
        image?.let { img ->
            Image(
                bitmap = img,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.FillBounds
            )
        }
        
        // Unified Canvas for selection highlight, debug overlays, and handles
        Canvas(modifier = Modifier
            .fillMaxSize()
            .pointerInput(words, isSmartOk, viewWidth, viewHeight, scaleX, scaleY) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val touchPos = down.position
                    lastTouchPos = touchPos
                    
                    val imageRect = ComposeRect(0f, 0f, viewWidth, viewHeight)
                    val hitIndex = findWordAt(touchPos, words, scaleX, scaleY, imageRect)
                    
                    lastTouchResult = if (hitIndex != null) words[hitIndex].text else "none"
                    Toast.makeText(context, "touch ${touchPos.x.toInt()},${touchPos.y.toInt()} -> $lastTouchResult", Toast.LENGTH_SHORT).show()
                    Log.d("SMARTCAP", "touch ${touchPos.x},${touchPos.y} -> $lastTouchResult")
                    
                    if (hitIndex != null) {
                        val word = words[hitIndex]
                        if (!isSmartOk) {
                            // Smart Copy: tap selects word immediately
                            selection = SelectionState(hitIndex, hitIndex)
                            onWordTap(word)
                        } else {
                            // Smart OK: tap selects word, long press / drag extends
                            selection = SelectionState(hitIndex, hitIndex)
                        }
                    }
                    
                    if (isSmartOk) {
                        // Drag handling for Smart OK
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            change.consume()
                            
                            val shiftedPos = Offset(change.position.x, change.position.y - 24.dp.toPx())
                            val imageRectCurrent = ComposeRect(0f, 0f, viewWidth, viewHeight)
                            findWordAt(shiftedPos, words, scaleX, scaleY, imageRectCurrent)?.let { wordIndex ->
                                val newStart = min(selection.startIndex, wordIndex)
                                val newEnd = max(selection.endIndex, wordIndex)
                                selection = selection.update(newStart, newEnd)
                            }
                        }
                    }
                }
            }
        ) {
            val imageRect = ComposeRect(0f, 0f, size.width, size.height)
            
            // 1. Draw Debug Red Outlines for every word's screen box
            for (word in words) {
                word.bounds?.let { bounds ->
                    val rect = boundsToPx(bounds, scaleX, scaleY, imageRect)
                    drawRect(
                        color = Color.Red.copy(alpha = 0.5f),
                        topLeft = Offset(rect.left.toFloat(), rect.top.toFloat()),
                        size = UiSize(rect.width().toFloat(), rect.height().toFloat()),
                        style = Stroke(width = 1.dp.toPx())
                    )
                }
            }
            
            // 2. Draw Selection Highlight
            if (selection.isActive) {
                for (i in selection.startIndex..selection.endIndex) {
                    if (i in words.indices) {
                        words[i].bounds?.let { bounds ->
                            val rect = boundsToPx(bounds, scaleX, scaleY, imageRect)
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
            
            // 3. Draw Smart OK Teardrop Handles
            if (isSmartOk && selection.isActive) {
                val handleRadius = 10.dp.toPx()
                words.getOrNull(selection.startIndex)?.bounds?.let { bounds ->
                    val rect = boundsToPx(bounds, scaleX, scaleY, imageRect)
                    drawCircle(color = colors.accent, radius = handleRadius, center = Offset(rect.left.toFloat(), rect.bottom.toFloat()))
                }
                words.getOrNull(selection.endIndex)?.bounds?.let { bounds ->
                    val rect = boundsToPx(bounds, scaleX, scaleY, imageRect)
                    drawCircle(color = colors.accent, radius = handleRadius, center = Offset(rect.right.toFloat(), rect.bottom.toFloat()))
                }
            }
            
            // 4. Draw Green Dot at last touch position
            lastTouchPos?.let { pos ->
                drawCircle(color = Color.Green, radius = 6.dp.toPx(), center = pos)
            }
        }
        
        // Floating Pills as Real Clickable Composables with zIndex(1f)
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 96.dp)
                .zIndex(1f)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                // Cancel Pill
                Box(
                    modifier = Modifier
                        .height(36.dp)
                        .background(colors.cancelPill, RoundedCornerShape(18.dp))
                        .border(1.dp, colors.accent, RoundedCornerShape(18.dp))
                        .clickable {
                            Log.d("SMARTCAP", "Cancel clicked")
                            onCancel()
                        }
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Cancel",
                        color = Color.White,
                        fontSize = 13.sp
                    )
                }
                
                // OK Pill (Smart OK only)
                if (isSmartOk) {
                    val selectedWords = words.subList(selection.startIndex, selection.endIndex + 1)
                    if (selectedWords.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .height(36.dp)
                                .background(colors.accent, RoundedCornerShape(18.dp))
                                .clickable {
                                    Log.d("SMARTCAP", "OK clicked: ${selectedWords.joinToString(" ") { it.text }}")
                                    onConfirm(selectedWords)
                                }
                                .padding(horizontal = 16.dp),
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

private fun boundsToPx(bounds: RectF, scaleX: Float, scaleY: Float, imageRect: ComposeRect): android.graphics.Rect {
    return android.graphics.Rect(
        (imageRect.left + bounds.left * scaleX).toInt(),
        (imageRect.top + bounds.top * scaleY).toInt(),
        (imageRect.left + bounds.right * scaleX).toInt(),
        (imageRect.top + bounds.bottom * scaleY).toInt(),
    )
}

private fun findWordAt(position: Offset, words: List<CaptureWord>, scaleX: Float, scaleY: Float, imageRect: ComposeRect): Int? {
    // (a) Inflated box check (6dp inflation)
    val inflationPx = 6 * 3 // approximate px
    for (i in words.indices) {
        val word = words[i]
        val bounds = word.bounds ?: continue
        val rect = boundsToPx(bounds, scaleX, scaleY, imageRect)
        val inflated = android.graphics.Rect(
            rect.left - inflationPx,
            rect.top - inflationPx,
            rect.right + inflationPx,
            rect.bottom + inflationPx
        )
        if (inflated.contains(position.x.toInt(), position.y.toInt())) {
            return i
        }
    }
    
    // (b) Nearest word center within 28dp (vertical weight double)
    var closestIndex: Int? = null
    var minScore = Float.MAX_VALUE
    val thresholdPx = 28 * 3
    
    for (i in words.indices) {
        val word = words[i]
        val bounds = word.bounds ?: continue
        val rect = boundsToPx(bounds, scaleX, scaleY, imageRect)
        val centerX = rect.centerX().toFloat()
        val centerY = rect.centerY().toFloat()
        
        val dx = kotlin.math.abs(position.x - centerX)
        val dy = kotlin.math.abs(position.y - centerY) * 2f // vertical weight double
        val score = sqrt(dx * dx + dy * dy)
        
        if (score < thresholdPx && score < minScore) {
            minScore = score
            closestIndex = i
        }
    }
    
    return closestIndex
}
