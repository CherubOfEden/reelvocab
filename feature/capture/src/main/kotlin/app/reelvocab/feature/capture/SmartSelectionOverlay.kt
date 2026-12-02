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
import androidx.compose.foundation.gestures.awaitPointerEvent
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
                    
                    // STEP 2: Handle touch zone detection
                    // Handle touch zone: rectangle 48dp wide, centered on handle tip (24dp left/right), from tip down to bottom (32dp) + 16dp extra
                    val handlePadding = 24.dp.toPx()
                    val handleHeight = 32.dp.toPx()
                    val touchZoneExtra = 16.dp.toPx()
                    val touchZoneHeight = handleHeight + touchZoneExtra
                    
                    var activeHandle: String? = null // "start" or "end"
                    var dragOffset = Offset.Zero
                    
                    // Check if touch is inside a handle's touch zone
                    if (isSmartOk) {
                        val startHandleTip = words.getOrNull(selection.startIndex)?.bounds?.let { 
                            val r = boundsToPx(it, actualViewWidth, actualViewHeight)
                            Offset(r.left.toFloat(), r.bottom.toFloat())
                        }
                        val endHandleTip = words.getOrNull(selection.endIndex)?.bounds?.let {
                            val r = boundsToPx(it, actualViewWidth, actualViewHeight)
                            Offset(r.right.toFloat(), r.bottom.toFloat())
                        }
                        
                        val startTouchZone = startHandleTip?.let { tip ->
                            android.graphics.Rect(
                                (tip.x - handlePadding - 4).toInt(),
                                tip.y.toInt(),
                                (tip.x + handlePadding + 4).toInt(),
                                (tip.y + touchZoneHeight).toInt()
                            )
                        }
                        val endTouchZone = endHandleTip?.let { tip ->
                            android.graphics.Rect(
                                (tip.x - handlePadding - 4).toInt(),
                                tip.y.toInt(),
                                (tip.x + handlePadding + 4).toInt(),
                                (tip.y + touchZoneHeight).toInt()
                            )
                        }
                        
                        if (startTouchZone != null && touchPos.x.toInt() >= startTouchZone.left && touchPos.x.toInt() <= startTouchZone.right &&
                            touchPos.y.toInt() >= startTouchZone.top && touchPos.y.toInt() <= startTouchZone.bottom) {
                            activeHandle = "start"
                        } else if (endTouchZone != null && touchPos.x.toInt() >= endTouchZone.left && touchPos.x.toInt() <= endTouchZone.right &&
                                   touchPos.y.toInt() >= endTouchZone.top && touchPos.y.toInt() <= endTouchZone.bottom) {
                            activeHandle = "end"
                        }
                    }
                    
                    // STEP 3: Sliding vs Tapping classification
                    if (activeHandle != null) {
                        // Handle drag from STEP 2
                        val handleTip = if (activeHandle == "start") {
                            words.getOrNull(selection.startIndex)?.bounds?.let { 
                                val r = boundsToPx(it, actualViewWidth, actualViewHeight)
                                Offset(r.left.toFloat(), r.bottom.toFloat())
                            }
                        } else {
                            words.getOrNull(selection.endIndex)?.bounds?.let {
                                val r = boundsToPx(it, actualViewWidth, actualViewHeight)
                                Offset(r.right.toFloat(), r.bottom.toFloat())
                            }
                        }
                        
                        if (handleTip != null) {
                            dragOffset = touchPos - handleTip
                        }
                        
                        // Drag loop
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            change.consume()
                            
                            val pos = change.position
                            val handleTipPos = if (activeHandle == "start") {
                                words.getOrNull(selection.startIndex)?.bounds?.let { 
                                    val r = boundsToPx(it, actualViewWidth, actualViewHeight)
                                    Offset(r.left.toFloat(), r.bottom.toFloat())
                                }
                            } else {
                                words.getOrNull(selection.endIndex)?.bounds?.let {
                                    val r = boundsToPx(it, actualViewWidth, actualViewHeight)
                                    Offset(r.right.toFloat(), r.bottom.toFloat())
                                }
                            }
                            
                            val target = handleTipPos?.let { pos - dragOffset - Offset(0f, 12.dp.toPx()) }
                            
                            // STEP 2: Resolve word with two-step logic
                            target?.let { t ->
                                val bestWordIndex = words.groupBy { 
                                    (boundsToPx(it.bounds!!, actualViewWidth, actualViewHeight).centerY() / 20).toInt()
                                }.minByOrNull { (_, lineWords) ->
                                    val lineY = lineWords.first().bounds!!.centerY() * actualViewHeight
                                    abs(t.y - lineY)
                                }?.value?.minByOrNull { word ->
                                    val wordCenterX = (word.bounds!!.left + word.bounds!!.right) / 2f * actualViewWidth
                                    abs(t.x - wordCenterX)
                                }?.let { words.indexOf(it) }
                                
                                bestWordIndex?.let { wordIndex ->
                                    if (activeHandle == "start") {
                                        selection = selection.update(wordIndex.coerceAtMost(selection.endIndex), selection.endIndex)
                                    } else {
                                        selection = selection.update(selection.startIndex, wordIndex.coerceAtLeast(selection.startIndex))
                                    }
                                }
                            }
                        }
                        // Consume all pointer events during drag
                        return@awaitEachGesture
                    }
                    
                    // STEP 3: Continuous drag candidate - near selection or handle
                    if (hitIndex != null) {
                        val word = words[hitIndex]
                        val wordBounds = boundsToPx(word.bounds!!, actualViewWidth, actualViewHeight)
                        
                        // Check if near selection or handles for continue-drag
                        val nearSelection = android.graphics.Rect(
                            wordBounds.left - 16, wordBounds.top - 16,
                            wordBounds.right + 16, wordBounds.bottom + 16
                        ).contains(touchPos.x.toInt(), touchPos.y.toInt())
                        
                        val startHandleTip = words.getOrNull(selection.startIndex)?.bounds?.let { 
                            val r = boundsToPx(it, actualViewWidth, actualViewHeight)
                            Offset(r.left.toFloat(), r.bottom.toFloat())
                        }
                        val endHandleTip = words.getOrNull(selection.endIndex)?.bounds?.let {
                            val r = boundsToPx(it, actualViewWidth, actualViewHeight)
                            Offset(r.right.toFloat(), r.bottom.toFloat())
                        }
                        
                        val nearStartHandle = startHandleTip?.let { tip ->
                            abs(touchPos.x - tip.x) < 64 * 3 && abs(touchPos.y - tip.y) < 64 * 3
                        } ?: false
                        
                        val nearEndHandle = endHandleTip?.let { tip ->
                            abs(touchPos.x - tip.x) < 64 * 3 && abs(touchPos.y - tip.y) < 64 * 3
                        } ?: false
                        
                        val isContinueDrag = nearSelection || nearStartHandle || nearEndHandle
                        
                        if (isContinueDrag) {
                            val dragHandle = if (nearStartHandle && (touchPos.x - startHandleTip!!.x).absoluteValue < (endHandleTip?.x?.let { touchPos.x - it }?.absoluteValue ?: Float.MAX_VALUE)) "start" else "end"
                            
                            var continueDragOffset = Offset.Zero
                            if (dragHandle == "start") {
                                continueDragOffset = touchPos - startHandleTip!!
                            } else {
                                continueDragOffset = touchPos - endHandleTip!!
                            }
                            
                            // Long-press detection
                            val viewCfg = android.view.ViewConfiguration.get(context)
                            val longPressTimeout = viewCfg.longPressTimeoutMillis
                            
                            // Wait for move or lift
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) {
                                    // Tap - select word
                                    if (!isSmartOk) {
                                        selection = SelectionState(hitIndex, hitIndex)
                                        onWordTap(word)
                                    } else {
                                        selection = SelectionState(hitIndex, hitIndex)
                                    }
                                    break
                                }
                                
                                val moveDelta = (pos - touchPos).getDistance()
                                if (moveDelta > viewCfg.touchSlop) {
                                    // It's a drag, not a tap
                                    change.consume()
                                    
                                    val currentTip = if (dragHandle == "start") startHandleTip!! else endHandleTip!!
                                    val target = pos - continueDragOffset - Offset(0f, 12.dp.toPx())
                                    
                                    val bestWordIndex = words.groupBy { 
                                        (boundsToPx(it.bounds!!, actualViewWidth, actualViewHeight).centerY() / 20).toInt()
                                    }.minByOrNull { (_, lineWords) ->
                                        val lineY = lineWords.first().bounds!!.centerY() * actualViewHeight
                                        abs(target.y - lineY)
                                    }?.value?.minByOrNull { w ->
                                        val wordCenterX = (w.bounds!!.left + w.bounds!!.right) / 2f * actualViewWidth
                                        abs(target.x - wordCenterX)
                                    }?.let { words.indexOf(it) }
                                    
                                    bestWordIndex?.let { wordIndex ->
                                        if (dragHandle == "start") {
                                            selection = selection.update(wordIndex.coerceAtMost(selection.endIndex), selection.endIndex)
                                        } else {
                                            selection = selection.update(selection.startIndex, wordIndex.coerceAtLeast(selection.startIndex))
                                        }
                                    }
                                }
                            }
                            return@awaitEachGesture
                        }
                    }
                    
                    // STEP 3: Else if not near selection/handle, treat as tap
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
                val selectedWords = (selection.startIndex..selection.endIndex).mapNotNull { words.getOrNull(it) }
                val linesMap = mutableMapOf<Int, MutableList<CaptureWord>>()
                for (i in selection.startIndex..selection.endIndex) {
                    val word = words.getOrNull(i) ?: continue
                    val rect = boundsToPx(word.bounds!!, actualViewWidth, actualViewHeight)
                    val lineKey = (rect.centerY() / 20).toInt()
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
            
            // 3. Draw Smart OK Teardrop Handles (SVG-based)
            if (isSmartOk && selection.isActive) {
                val radius = 9.dp.toPx()
                
                // Start handle at bottom-left of first selected word
                words.getOrNull(selection.startIndex)?.bounds?.let { bounds ->
                    val rect = boundsToPx(bounds, actualViewWidth, actualViewHeight)
                    val tipX = rect.left.toFloat()
                    val tipY = rect.bottom.toFloat()
                    val center = Offset(tipX - radius, tipY + radius)
                    
                    drawCircle(color = colors.accent, radius = radius, center = center)
                    drawRect(
                        color = colors.accent,
                        topLeft = Offset(tipX, tipY),
                        size = UiSize(radius, radius)
                    )
                }
                
                // End handle at bottom-right of last selected word
                words.getOrNull(selection.endIndex)?.bounds?.let { bounds ->
                    val rect = boundsToPx(bounds, actualViewWidth, actualViewHeight)
                    val tipX = rect.right.toFloat()
                    val tipY = rect.bottom.toFloat()
                    val center = Offset(tipX + radius, tipY + radius)
                    
                    drawCircle(color = colors.accent, radius = radius, center = center)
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