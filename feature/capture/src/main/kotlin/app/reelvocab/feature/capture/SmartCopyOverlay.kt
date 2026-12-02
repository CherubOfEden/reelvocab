package app.reelvocab.feature.capture

import android.graphics.Bitmap
import android.graphics.RectF
import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect as ComposeRect
import androidx.compose.ui.geometry.Size as UiSize
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import app.reelvocab.core.designsystem.theme.ReelTheme
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sqrt

@Composable
fun SmartCopyOverlay(
    bitmap: Bitmap,
    result: OcrResult,
    onCancel: () -> Unit,
    onWordSelect: (CaptureWord) -> Unit,
) {
    val colors = ReelTheme.colors
    val context = LocalContext.current
    var viewSize by remember { mutableStateOf(IntSize.Zero) }
    
    val words = remember(result) {
        val allWords = result.lines.flatMap { it.allWords.filter { it.bounds != null } }
        val sorted = allWords.sortedWith(compareBy({ it.bounds?.centerY() ?: 0f }, { it.bounds?.centerX() ?: 0f }))
        
        sorted.take(5).forEachIndexed { index, word ->
            val b = word.bounds
            Log.d("SMARTCAP", "Word $index [${word.text}]: bitmap-space bounds = [${b?.left}, ${b?.top}, ${b?.right}, ${b?.bottom}]")
        }
        sorted
    }
    
    var selectedIndex by remember(words) { mutableStateOf<Int?>(null) }
    var lastTouchPos by remember { mutableStateOf<Offset?>(null) }
    var lastTouchResult by remember { mutableStateOf("none") }
    
    val viewWidth = if (viewSize.width > 0) viewSize.width.toFloat() else 1f
    val viewHeight = if (viewSize.height > 0) viewSize.height.toFloat() else 1f
    
    val scaleX = viewWidth 
    val scaleY = viewHeight
    
    // Auto-select nearest word to screen center initially as indicator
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
            selectedIndex = nearestIndex
            Log.d("SMARTCAP", "SmartCopy auto-selected center word: '${words[nearestIndex].text}'")
        }
    }
    
    // Toast on open (only if SMARTCAP_DEBUG is true)
    LaunchedEffect(viewSize) {
        if (viewSize.width > 0 && SmartCapConfig.SMARTCAP_DEBUG) {
            Toast.makeText(context, "words=${words.size} view=${viewSize.width}x${viewSize.height} bitmap=${bitmap.width}x${bitmap.height}", Toast.LENGTH_SHORT).show()
        }
    }
    
    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { viewSize = it }
    ) {
        // Debug diagnostic text at top (only if SMARTCAP_DEBUG is true)
        if (SmartCapConfig.SMARTCAP_DEBUG) {
            val firstBoxStr = words.firstOrNull()?.bounds?.let { 
                val r = boundsToPx(it, viewWidth, viewHeight)
                "[${it.left},${it.top},${it.right},${it.bottom}] -> [${r.left},${r.top},${r.right},${r.bottom}]"
            } ?: "none"
            
            Column(modifier = Modifier.padding(top = 40.dp, start = 16.dp).zIndex(2f)) {
                Text(
                    text = "words=${words.size} view=${viewSize.width}x${viewSize.height} bitmap=${bitmap.width}x${bitmap.height} firstBox=$firstBoxStr",
                    color = Color.Yellow,
                    fontSize = 11.sp
                )
            }
        }
        
        // Gesture layer and Canvas for highlighting and outlines
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(words, scaleX, scaleY) {
                    detectTapGestures(
                        onTap = { offset ->
                            lastTouchPos = offset
                            val hitIndex = findSmartCopyWordAt(offset, words, scaleX, scaleY)
                            
                            lastTouchResult = if (hitIndex != null) words[hitIndex].text else "none"
                            if (SmartCapConfig.SMARTCAP_DEBUG) {
                                Toast.makeText(context, "tap ${offset.x.toInt()},${offset.y.toInt()} -> $lastTouchResult", Toast.LENGTH_SHORT).show()
                            }
                            Log.d("SMARTCAP", "tap ${offset.x},${offset.y} -> $lastTouchResult")
                            
                            if (hitIndex != null) {
                                selectedIndex = hitIndex
                                val word = words[hitIndex]
                                if (SmartCapConfig.SMARTCAP_DEBUG) {
                                    Toast.makeText(context, "panel: ${word.text}", Toast.LENGTH_SHORT).show()
                                }
                                Log.d("SMARTCAP", "panel: ${word.text}")
                                onWordSelect(word)
                            }
                        }
                    )
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                // 1. Draw Red Outline for every word's screen box (only if SMARTCAP_DEBUG is true)
                if (SmartCapConfig.SMARTCAP_DEBUG) {
                    for (word in words) {
                        word.bounds?.let { bounds ->
                            val rect = boundsToPx(bounds, size.width, size.height)
                            drawRect(
                                color = Color.Red.copy(alpha = 0.6f),
                                topLeft = Offset(rect.left.toFloat(), rect.top.toFloat()),
                                size = UiSize(rect.width().toFloat(), rect.height().toFloat()),
                                style = Stroke(width = 1.dp.toPx())
                            )
                        }
                    }
                }
                
                // 2. Draw Selection Highlight (Bronze ~35% alpha, rounded corners)
                selectedIndex?.let { idx ->
                    words.getOrNull(idx)?.bounds?.let { bounds ->
                        val rect = boundsToPx(bounds, size.width, size.height)
                        drawRoundRect(
                            color = colors.accent.copy(alpha = 0.35f),
                            topLeft = Offset(rect.left.toFloat(), rect.top.toFloat()),
                            size = UiSize(rect.width().toFloat(), rect.height().toFloat()),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx())
                        )
                        drawRoundRect(
                            color = colors.accent,
                            topLeft = Offset(rect.left.toFloat(), rect.top.toFloat()),
                            size = UiSize(rect.width().toFloat(), rect.height().toFloat()),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx()),
                            style = Stroke(width = 2.dp.toPx())
                        )
                    }
                }
                
                // 3. Draw Green Dot at touch position (only if SMARTCAP_DEBUG is true)
                if (SmartCapConfig.SMARTCAP_DEBUG) {
                    lastTouchPos?.let { pos ->
                        drawCircle(color = Color.Green, radius = 6.dp.toPx(), center = pos)
                    }
                }
            }
        }
        
        // Single Cancel Pill
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 96.dp)
                .zIndex(3f)
        ) {
            Box(
                modifier = Modifier
                    .height(36.dp)
                    .background(colors.cancelPill, RoundedCornerShape(18.dp))
                    .border(1.dp, colors.accent, RoundedCornerShape(18.dp))
                    .clickable {
                        Log.d("SMARTCAP", "Cancel clicked")
                        onCancel()
                    }
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Cancel",
                    color = Color.White,
                    fontSize = 13.sp
                )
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

private fun findSmartCopyWordAt(position: Offset, words: List<CaptureWord>, viewWidth: Float, viewHeight: Float): Int? {
    // (a) Inflated box check (8dp inflation)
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