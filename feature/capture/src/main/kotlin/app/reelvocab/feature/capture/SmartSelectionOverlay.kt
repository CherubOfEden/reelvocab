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
import kotlin.math.abs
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
fun SmartOkOverlay(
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
    
    // Use view dimensions directly since bounds are normalized (0-1)
    val actualViewWidth = if (viewSize.width > 0) viewSize.width.toFloat() else viewWidth
    val actualViewHeight = if (viewSize.height > 0) viewSize.height.toFloat() else viewHeight
    
    // Scale factors: viewWidth directly since bounds are normalized (0-1)
    val scaleW = actualViewWidth
    val scaleH = actualViewHeight
    
    // Auto-select center word initially
    LaunchedEffect(words, viewSize) {
        if (viewSize.width > 0 && words.isNotEmpty()) {
            val centerX = actualViewWidth / 2f
            val centerY = actualViewHeight / 2f
            var nearestIndex = 0
            var nearestDist = Float.MAX_VALUE
            
            for (i in words.indices) {
                val bounds = words[i].bounds ?: continue
                val wordCenterX = (bounds.left + bounds.right) / 2f * scaleW
                val wordCenterY = (bounds.top + bounds.bottom) / 2f * scaleH
                val dist = kotlin.math.sqrt((wordCenterX - centerX).pow(2) + (wordCenterY - centerY).pow(2))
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
            .pointerInput(words, isSmartOk, actualViewWidth, actualViewHeight) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val touchPos = down.position
                    lastTouchPos = touchPos
                    
                    val hitIndex = findWordAt(touchPos, words, scaleW, scaleH)
                    
                    lastTouchResult = if (hitIndex != null) words[hitIndex].text else "none"
                    if (SmartCapConfig.SMARTCAP_DEBUG) {
                        Toast.makeText(context, "touch ${touchPos.x.toInt()},${touchPos.y.toInt()} -> $lastTouchResult", Toast.LENGTH_SHORT).show()
                    }
                    Log.d("SMARTCAP", "touch ${touchPos.x},${touchPos.y} -> $lastTouchResult")
                    
                    if (hitIndex != null) {
                        val word = words[hitIndex]
                        if (!isSmartOk) {
                            // Smart Copy: tap selects word immediately
                            selection = SelectionState(hitIndex, hitIndex)
                            onWordTap(word)
                        } else {
                            // Smart OK: tap selects word
                            selection = SelectionState(hitIndex, hitIndex)
                        }
                    }
                    
                    // Drag handling for Smart OK handles
                    if (isSmartOk) {
                        var dragStartHandle: String? = null // "start" or "end"
                        var dragOffset = Offset.Zero
                        
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            change.consume()
                            
                            val pos = change.position
                            val handleRadius = 24.dp.toPx() // Touch target size
                            
                            // Identify if dragging a handle
                            val startHandlePos = words.getOrNull(selection.startIndex)?.bounds?.let { 
                                val r = boundsToPx(it, actualViewWidth, actualViewHeight); Offset(r.left.toFloat(), r.bottom.toFloat())
                            }
                            val endHandlePos = words.getOrNull(selection.endIndex)?.bounds?.let {
                                val r = boundsToPx(it, actualViewWidth, actualViewHeight); Offset(r.right.toFloat(), r.bottom.toFloat())
                            }
                            
                            if (dragStartHandle == null) {
                                if (startHandlePos != null && (pos - startHandlePos).getDistance() < handleRadius) dragStartHandle = "start"
                                else if (endHandlePos != null && (pos - endHandlePos).getDistance() < handleRadius) dragStartHandle = "end"
                                else continue // No handle grabbed
                                
                                val handlePos = if (dragStartHandle == "start") startHandlePos!! else endHandlePos!!
                                dragOffset = pos - handlePos
                            }
                            
                            val target = pos - dragOffset - Offset(0f, 12.dp.toPx())
                            
                            // Group words by line (Y position) and pick closest line and word with 4dp x hysteresis
                            val bestWordIndex = words.groupBy { 
                                (boundsToPx(it.bounds!!, actualViewWidth, actualViewHeight).centerY() / 20).toInt()
                            }.minByOrNull { (_, lineWords) ->
                                val lineY = lineWords.first().bounds!!.centerY() * actualViewHeight
                                abs(target.y - lineY)
                            }?.value?.minByOrNull { word ->
                                val wordCenterX = (word.bounds!!.left + word.bounds!!.right) / 2f * actualViewWidth
                                abs(target.x - wordCenterX)
                            }?.let { words.indexOf(it) }
                            
                            bestWordIndex?.let { wordIndex ->
                                if (dragStartHandle == "start") {
                                    selection = selection.update(wordIndex.coerceAtMost(selection.endIndex), selection.endIndex)
                                } else {
                                    selection = selection.update(selection.startIndex, wordIndex.coerceAtLeast(selection.startIndex))
                                }
                            }
                        }
                    }
                }
            }
        ) {
            // Debug Red Outlines (only if SMARTCAP_DEBUG is true)
            if (SmartCapConfig.SMARTCAP_DEBUG) {
                for (word in words) {
                    word.bounds?.let { bounds ->
                        val rect = boundsToPx(bounds, actualViewWidth, actualViewHeight)
                        drawRect(
                            color = Color.Red.copy(alpha = 0.5f),
                            topLeft = Offset(rect.left.toFloat(), rect.top.toFloat()),
                            size = UiSize(rect.width().toFloat(), rect.height().toFloat()),
                            style = Stroke(width = 1.dp.toPx())
                        )
                    }
                }
            }
            
            // 2. Draw Selection Highlight (Bronze ~35% alpha, continuous per line across selected words)
            if (selection.isActive) {
                // Group words by line index or centerY approx
                val selectedWords = (selection.startIndex..selection.endIndex).mapNotNull { words.getOrNull(it) }
                val lineGroups = selectedWords.groupBy { word ->
                    val r = boundsToPx(word.bounds!!, actualViewWidth, actualViewHeight)
                    r.centerY()
                }
                // Even simpler: group by line index if available, or cluster by vertical center (tolerance ~ 10px)
                val linesMap = mutableMapOf<Int, MutableList<CaptureWord>>()
                for (i in selection.startIndex..selection.endIndex) {
                    val word = words.getOrNull(i) ?: continue
                    val rect = boundsToPx(word.bounds!!, actualViewWidth, actualViewHeight)
                    val lineKey = (rect.centerY() / 20).toInt() // 20px bucket for line grouping
                    linesMap.getOrPut(lineKey) { mutableListOf() }.add(word)
                }

                for ((_, lineWords) in linesMap) {
                    if (lineWords.isEmpty()) continue
                    val firstRect = boundsToPx(lineWords.first().bounds!!, actualViewWidth, actualViewHeight)
                    val lastRect = boundsToPx(lineWords.last().bounds!!, actualViewWidth, actualViewHeight)
                    
                    val left = firstRect.left.toFloat()
                    val right = lastRect.right.toFloat()
                    val top = lineWords.minOf { boundsToPx(it.bounds!!, actualViewWidth, actualViewHeight).top }.toFloat()
                    val bottom = lineWords.maxOf { boundsToPx(it.bounds!!, actualViewWidth, actualViewHeight).bottom }.toFloat()

                    drawRect(
                        color = colors.accent.copy(alpha = 0.35f),
                        topLeft = Offset(left, top),
                        size = UiSize(right - left, bottom - top)
                    )
                }
            }
            
            // 3. Draw Smart OK Teardrop Handles (Classic Android selection handle: circle + square corner quadrant)
            if (isSmartOk && selection.isActive) {
                val radius = 9.dp.toPx()
                
                // Start handle at bottom-left of first selected word, body below and to LEFT
                words.getOrNull(selection.startIndex)?.bounds?.let { bounds ->
                    val rect = boundsToPx(bounds, actualViewWidth, actualViewHeight)
                    val tipX = rect.left.toFloat()
                    val tipY = rect.bottom.toFloat()
                    val center = Offset(tipX - radius, tipY + radius)
                    
                    drawCircle(color = colors.accent, radius = radius, center = center)
                    // Square filling the corner quadrant at the tip (top-right of handle shape)
                    drawRect(
                        color = colors.accent,
                        topLeft = Offset(tipX, tipY),
                        size = UiSize(radius, radius)
                    )
                }
                
                // End handle at bottom-right of last selected word, body below and to RIGHT
                words.getOrNull(selection.endIndex)?.bounds?.let { bounds ->
                    val rect = boundsToPx(bounds, actualViewWidth, actualViewHeight)
                    val tipX = rect.right.toFloat()
                    val tipY = rect.bottom.toFloat()
                    val center = Offset(tipX + radius, tipY + radius)
                    
                    drawCircle(color = colors.accent, radius = radius, center = center)
                    // Square filling the corner quadrant at the tip (top-left of handle shape)
                    drawRect(
                        color = colors.accent,
                        topLeft = Offset(tipX - radius, tipY),
                        size = UiSize(radius, radius)
                    )
                }
            }
            
            // 4. Draw Green Dot at last touch position (only if SMARTCAP_DEBUG is true)
            if (SmartCapConfig.SMARTCAP_DEBUG) {
                lastTouchPos?.let { pos ->
                    drawCircle(color = Color.Green, radius = 6.dp.toPx(), center = pos)
                }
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
                                        Log.d("SMARTCAP", "OK clicked")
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

private fun boundsToPx(bounds: RectF, viewWidth: Float, viewHeight: Float): android.graphics.Rect {
    return android.graphics.Rect(
        kotlin.math.round(bounds.left * viewWidth).toInt(),
        kotlin.math.round(bounds.top * viewHeight).toInt(),
        kotlin.math.round(bounds.right * viewWidth).toInt(),
        kotlin.math.round(bounds.bottom * viewHeight).toInt(),
    )
}

private fun findWordAt(position: Offset, words: List<CaptureWord>, viewWidth: Float, viewHeight: Float): Int? {
    // (a) Inflated box check (8dp inflation for Smart Copy, 6dp for OK - using 8dp for consistency)
    val dilationPx = 8 * 3
    for (i in words.indices) {
        val word = words[i]
        val bounds = word.bounds ?: continue
        val rect = boundsToPx(bounds, viewWidth, viewHeight)
        val inflated = android.graphics.Rect(
            rect.left - dilationPx,
            rect.top - dilationPx,
            rect.right + dilationPx,
            rect.bottom + dilationPx
        )
        if (inflated.contains(position.x.toInt(), position.y.toInt())) {
            return i
        }
    }
    
    // (b) Nearest word center within 36dp (vertical weight double)
    var closestIndex: Int? = null
    var minScore = Float.MAX_VALUE
    val thresholdPx = 36 * 3
    
    for (i in words.indices) {
        val word = words[i]
        val bounds = word.bounds ?: continue
        val rect = boundsToPx(bounds, viewWidth, viewHeight)
        val centerX = rect.centerX().toFloat()
        val centerY = rect.centerY().toFloat()
        
        val dx = abs(position.x - centerX)
        val dy = abs(position.y - centerY) * 2f // vertical weight double
        val score = sqrt(dx * dx + dy * dy)
        
        if (score < thresholdPx && score < minScore) {
            minScore = score
            closestIndex = i
        }
    }
    
    return closestIndex
}