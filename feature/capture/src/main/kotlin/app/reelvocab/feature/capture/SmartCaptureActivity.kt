package app.reelvocab.feature.capture

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import app.reelvocab.core.designsystem.theme.ReelTheme

class SmartCaptureActivity : ComponentActivity() {

    companion object {
        const val EXTRA_IMAGE_PATH = "extra_image_path"
        const val EXTRA_MODE = "extra_mode"
        const val EXTRA_SCREENSHOT_TIME = "extra_screenshot_time"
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
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black)
                ) {
                    val context = LocalContext.current

                    LaunchedEffect(Unit) {
                        if (!Settings.canDrawOverlays(context)) {
                            overlayPermission.launch(android.Manifest.permission.SYSTEM_ALERT_WINDOW)
                        }
                    }

                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit
                    )
                }
            }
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

    override fun onDestroy() {
        super.onDestroy()
        if (!bitmap.isRecycled) {
            bitmap.recycle()
        }
    }
}