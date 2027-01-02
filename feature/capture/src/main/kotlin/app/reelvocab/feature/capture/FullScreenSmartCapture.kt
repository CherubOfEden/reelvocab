package app.reelvocab.feature.capture

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import app.reelvocab.core.designsystem.component.ReelButton
import app.reelvocab.core.designsystem.theme.ReelTheme

@Composable
fun FullScreenSmartCapture(
    bitmap: Bitmap,
    onDismiss: () -> Unit,
    onConfirm: (Bitmap, android.graphics.Rect) -> Unit,
) {
    val colors = ReelTheme.colors
    val imageBitmap = remember(bitmap) { bitmap.asImageBitmap() }
    var rectLeft by remember { mutableStateOf(bitmap.width * 0.1f) }
    var rectTop by remember { mutableStateOf(bitmap.height * 0.3f) }
    var rectRight by remember { mutableStateOf(bitmap.width * 0.9f) }
    var rectBottom by remember { mutableStateOf(bitmap.height * 0.5f) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.overlayDark),
    ) {
        androidx.compose.foundation.Image(
            bitmap = imageBitmap,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize(),
        )

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        // Simple full selection box dragging for handles
                        rectLeft = (rectLeft + dragAmount.x).coerceIn(0f, bitmap.width.toFloat() - 100f)
                        rectTop = (rectTop + dragAmount.y).coerceIn(0f, bitmap.height.toFloat() - 100f)
                        rectRight = (rectRight + dragAmount.x).coerceIn(rectLeft + 50f, bitmap.width.toFloat())
                        rectBottom = (rectBottom + dragAmount.y).coerceIn(rectTop + 50f, bitmap.height.toFloat())
                    }
                },
        ) {
            val scaleX = size.width / bitmap.width
            val scaleY = size.height / bitmap.height

            val left = rectLeft * scaleX
            val top = rectTop * scaleY
            val right = rectRight * scaleX
            val bottom = rectBottom * scaleY

            // Scrim
            val scrimColor = colors.overlayDark.copy(alpha = 0.5f)
            drawRect(scrimColor, topLeft = Offset.Zero, size = Size(size.width, top))
            drawRect(scrimColor, topLeft = Offset(0f, bottom), size = Size(size.width, size.height - bottom))
            drawRect(scrimColor, topLeft = Offset(0f, top), size = Size(left, bottom - top))
            drawRect(scrimColor, topLeft = Offset(right, top), size = Size(size.width - right, bottom - top))

            // Border
            drawRect(
                color = colors.overlayLight,
                topLeft = Offset(left, top),
                size = Size(right - left, bottom - top),
                style = Stroke(width = 3.dp.toPx()),
            )

            // Draggable handles at corners
            val handleRadius = 12.dp.toPx()
            drawCircle(colors.overlayLight, radius = handleRadius, center = Offset(left, top))
            drawCircle(colors.overlayLight, radius = handleRadius, center = Offset(right, top))
            drawCircle(colors.overlayLight, radius = handleRadius, center = Offset(left, bottom))
            drawCircle(colors.overlayLight, radius = handleRadius, center = Offset(right, bottom))
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(24.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            ReelButton(
                text = "Cancel",
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
            )
            ReelButton(
                text = "OK",
                onClick = {
                    val cropRect = android.graphics.Rect(
                        rectLeft.toInt().coerceAtLeast(0),
                        rectTop.toInt().coerceAtLeast(0),
                        rectRight.toInt().coerceAtMost(bitmap.width),
                        rectBottom.toInt().coerceAtMost(bitmap.height),
                    )
                    onConfirm(bitmap, cropRect)
                },
                modifier = Modifier.weight(1f),
            )
        }
    }
}
