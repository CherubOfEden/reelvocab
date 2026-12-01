package app.reelvocab.feature.capture

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Rect
import android.graphics.RectF
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalSeparator
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import app.reelvocab.core.designsystem.theme.ReelTheme
import dagger.hilt.android.AndroidEntryPoint
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

@AndroidEntryPoint
class SmartCaptureActivity : ComponentActivity() {

    @Inject lateinit var ocrEngine: OcrEngine

    companion object {
        const val EXTRA_IMAGE_PATH = "extra_image_path"
        const val EXTRA_MODE = "extra_mode"
        const val BLACK_THRESHOLD = 0.99f
        const val LUMINANCE_THRESHOLD = 8

        fun intent(context: android.content.Context, imagePath: String, mode: String) =
            android.content.Intent(context, SmartCaptureActivity::class.java).apply {
                putExtra(EXTRA_IMAGE_PATH, imagePath)
                putExtra(EXTRA_MODE, mode)
            }
    }

    private lateinit var bitmap: Bitmap
    private var captureMode = WordCaptureMode.SmartCopy
    private var screenWidth = 0
    private var screenHeight = 0

    private val overlayPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val imagePath = intent.getStringExtra(EXTRA_IMAGE_PATH)
        val modeStr = intent.getStringExtra(EXTRA_MODE)
        captureMode = WordCaptureMode.fromStorage(modeStr) ?: WordCaptureMode.SmartCopy

        bitmap = BitmapFactory.decodeFile(imagePath) ?: run {
            finish()
            return
        }

        Log.d("SMARTCAP", "mode=$captureMode bitmap size=${bitmap.width}x${bitmap.height}")

        checkBlackFrame()

        setContent {
            ReelTheme {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black)
                ) {
                    val context = LocalContext.current

                    LaunchedEffect(Unit) {
                        screenWidth = maxWidth.toInt()
                        screenHeight = maxHeight.toInt()
                        Log.d("SMARTCAP", "screen size=$screenWidth x $screenHeight")
                        
                        if (!Settings.canDrawOverlays(context)) {
                            overlayPermission.launch(android.Manifest.permission.SYSTEM_ALERT_WINDOW)
                        }
                    }

                    val image = remember(bitmap) { bitmap.asImageBitmap() }
                    
                    Image(
                        bitmap = image,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit
                    )

                    var ocrResult by remember { mutableStateOf<OcrResult?>(null) }
                    var loading by remember { mutableStateOf(true) }

                    LaunchedEffect(bitmap) {
                        try {
                            val result = ocrEngine.recognize(bitmap)
                            loading = false
                            if (result.isEmpty) {
                                Toast.makeText(this@SmartCaptureActivity, "No text found", Toast.LENGTH_SHORT).show()
                                finish()
                            } else {
                                ocrResult = result
                                Log.d("SMARTCAP", "word count=${result.lines.sumOf { it.words.size }}, line count=${result.lines.size}")
                            }
                        } catch (e: Exception) {
                            loading = false
                            Log.e("SMARTCAP", "OCR error", e)
                            Toast.makeText(this@SmartCaptureActivity, "OCR failed", Toast.LENGTH_SHORT).show()
                            finish()
                        }
                    }

                    if (loading) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = ReelTheme.colors.accent)
                        }
                    } else if (ocrResult != null) {
                        SmartSelectionOverlay(
                            bitmap = bitmap,
                            result = ocrResult!!,
                            mode = captureMode,
                            onCancel = { finish() },
                        )
                    }
                }
            }
        }

        if (!bitmap.isRecycled) {
            bitmap.recycle()
        }
    }

    private fun checkBlackFrame() {
        val width = bitmap.width
        val height = bitmap.height
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
        
        var blackCount = 0
        for (pixel in pixels) {
            val r = android.graphics.Color.red(pixel)
            val g = android.graphics.Color.green(pixel)
            val b = android.graphics.Color.blue(pixel)
            val luminance = (0.299 * r + 0.587 * g + 0.114 * b) / 255f
            if (luminance < LUMINANCE_THRESHOLD / 255f) {
                blackCount++
            }
        }
        
        val blackRatio = blackCount.toFloat() / pixels.size
        Log.d("SMARTCAP", "black ratio=$blackRatio")
        
        if (blackRatio > BLACK_THRESHOLD) {
            runOnUiThread {
                Toast.makeText(
                    this,
                    "Screen content appears blocked. Try Quick Dictionary instead.",
                    Toast.LENGTH_LONG
                ).show()
            }
            finish()
        }
    }
}