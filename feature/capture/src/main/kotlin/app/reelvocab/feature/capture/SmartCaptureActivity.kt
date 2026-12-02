package app.reelvocab.feature.capture

import android.app.AlertDialog
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.reelvocab.core.designsystem.theme.ReelTheme
import dagger.hilt.android.AndroidEntryPoint
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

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
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
    }

    private lateinit var bitmap: Bitmap
    private var captureMode = WordCaptureMode.SmartCopy
    private var imagePath: String? = null

    private val overlayPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        try {
            super.onCreate(savedInstanceState)

            val imagePath = intent.getStringExtra(EXTRA_IMAGE_PATH) ?: run {
                Log.e("SMARTCAP", "No image path")
                finish()
                return
            }
            this.imagePath = imagePath
            val modeStr = intent.getStringExtra(EXTRA_MODE)
            captureMode = WordCaptureMode.fromStorage(modeStr) ?: WordCaptureMode.SmartCopy
            val isSmartOk = captureMode == WordCaptureMode.SmartOk

            bitmap = BitmapFactory.decodeFile(imagePath) ?: run {
                Log.e("SMARTCAP", "Failed to load bitmap")
                finish()
                return
            }

            // Get real display size
            val displayWidth = resources.displayMetrics.widthPixels
            val displayHeight = resources.displayMetrics.heightPixels

            Log.d("SMARTCAP", "mode=$captureMode bitmap=${bitmap.width}x${bitmap.height}, view=${displayWidth}x${displayHeight}")

            // Full-screen edge-to-edge setup
            WindowCompat.setDecorFitsSystemWindows(window, false)
            val insetsController = WindowInsetsControllerCompat(window, window.decorView)
            insetsController.isAppearanceLightStatusBars = false
            insetsController.isAppearanceLightNavigationBars = false
            window.attributes.layoutInDisplayCutoutMode = android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES

            setContent {
                ReelTheme {
                    var ocrResult by remember { mutableStateOf<OcrResult?>(null) }
                    var loading by remember { mutableStateOf(true) }
                    val context = LocalContext.current
                    val viewModel: CaptureViewModel = hiltViewModel()
                    val state by viewModel.state.collectAsStateWithLifecycle()

                    // Debug toast on overlay open (only if SMARTCAP_DEBUG is true)
                    LaunchedEffect(ocrResult) {
                        if (ocrResult != null && SmartCapConfig.SMARTCAP_DEBUG) {
                            Toast.makeText(
                                this@SmartCaptureActivity,
                                "mode=${if (isSmartOk) "OK" else "COPY"} words=${ocrResult!!.lines.sumOf { it.words.size }} view=${displayWidth}x${displayHeight} bitmap=${bitmap.width}x${bitmap.height}",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }

                    LaunchedEffect(bitmap) {
                        try {
                            val result = ocrEngine.recognize(bitmap)
                            loading = false
                            if (result.isEmpty) {
                                Toast.makeText(this@SmartCaptureActivity, "No text found", Toast.LENGTH_SHORT).show()
                                finish()
                            } else {
                                ocrResult = result
                                Log.d("SMARTCAP", "word count=${result.lines.sumOf { it.words.size }}")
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
                        // Draw the image as the background
                        val image = remember(bitmap) {
                            if (bitmap.isRecycled) return@remember null
                            bitmap.asImageBitmap() 
                        }
                        
                        Box(modifier = Modifier.fillMaxSize()) {
                            image?.let { img ->
                                Image(
                                    bitmap = img,
                                    contentDescription = null,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.FillBounds
                                )
                            }
                            
                            if (isSmartOk) {
                                SmartOkOverlay(
                                    bitmap = bitmap,
                                    result = ocrResult!!,
                                    mode = captureMode,
                                    isSmartOk = isSmartOk,
                                    viewWidth = displayWidth.toFloat(),
                                    viewHeight = displayHeight.toFloat(),
                                    onCancel = { finish() },
                                    onWordTap = { word ->
                                        Log.d("SMARTCAP", "tap: ${word.text} mode=OK")
                                        if (SmartCapConfig.SMARTCAP_DEBUG) {
                                            Toast.makeText(this@SmartCaptureActivity, "tap: ${word.text}", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    onConfirm = { words ->
                                        val wordStr = words.joinToString(" ") { w -> w.text }
                                        Log.d("SMARTCAP", "confirm: $wordStr")
                                        if (SmartCapConfig.SMARTCAP_DEBUG) {
                                            Toast.makeText(this@SmartCaptureActivity, "sel: $wordStr", Toast.LENGTH_SHORT).show()
                                        }
                                        if (words.isNotEmpty()) {
                                            viewModel.prepareSelection(words)
                                        }
                                    }
                                )
                            } else {
                                SmartCopyOverlay(
                                    bitmap = bitmap,
                                    result = ocrResult!!,
                                    onCancel = { finish() },
                                    onWordSelect = { word ->
                                        viewModel.select(word)
                                    }
                                )
                            }
                        }
                    }
                    
                    if (state.selected != null) {
                        Log.d("SMARTCAP", "panel: ${state.selected!!.text}")
                        SaveWordSheet(
                            word = state.selected!!,
                            sourceTitle = "Smart Capture",
                            timestampMs = System.currentTimeMillis(),
                            preview = state.preview,
                            previewLoading = state.previewLoading,
                            saving = state.saving,
                            saveError = state.saveError,
                            translation = state.translation,
                            translationLoading = state.translationLoading,
                            translationError = state.translationError,
                            onDismiss = viewModel::dismissSelection,
                            onTextChange = { viewModel.previewEdited(it, state.selected!!.line) },
                            onTranslate = viewModel::translate,
                            onSave = { edited, definition ->
                                viewModel.save(state.selected!!, edited, definition, "Smart Capture", System.currentTimeMillis()) {
                                    finish()
                                }
                            }
                        )
                    }
                    
                    if (state.multiSelection != null) {
                        SaveSelectionSheet(
                            selection = state.multiSelection!!,
                            multiLoading = state.multiLoading,
                            saving = state.multiSaving,
                            saveError = state.multiError,
                            onDismiss = viewModel::dismissMultiSelection,
                            onSave = { editedDefinitions ->
                                viewModel.saveSelection(
                                    selection = state.multiSelection!!,
                                    sourceTitle = "Smart Capture",
                                    timestampMs = System.currentTimeMillis(),
                                    editedDefinitions = editedDefinitions
                                ) {
                                    finish()
                                }
                            }
                        )
                    }
                }
            }

        } catch (e: Throwable) {
            Log.e("SMARTCAP", "Activity crash", e)
            showCrashDialog(e)
            finish()
            CaptureSessionService.wordConsentFinished(this)
            CaptureSessionService.releaseCapture(this)
            CaptureSessionService.restoreOverlays(this)
        }
    }

    private fun showCrashDialog(e: Throwable) {
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val crashFile = File(filesDir, "crash_$timestamp.txt")
        crashFile.writeText(e.stackTraceToString())
        
        val prefs = getSharedPreferences("crash_report", MODE_PRIVATE)
        prefs.edit()
            .putBoolean("pending_crash_dialog", true)
            .putString("crash_file_name", crashFile.name)
            .apply()
            
        runOnUiThread {
            val crashLog = crashFile.readText()
            AlertDialog.Builder(this)
                .setTitle("ReelVocab stopped unexpectedly")
                .setMessage("An error occurred. Tap Copy to save the crash log.")
                .setPositiveButton("Copy") { _, _ ->
                    val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("Crash log", crashLog))
                }
                .setNegativeButton("Delete") { _, _ ->
                    crashFile.delete()
                }
                .setNeutralButton("OK") { _, _ ->
                    crashFile.delete()
                }
                .show()
        }
    }
    
    override fun finish() {
        CaptureSessionService.wordConsentFinished(this)
        CaptureSessionService.releaseCapture(this)
        CaptureSessionService.restoreOverlays(this)
        super.finish()
        finishAndRemoveTask()
        overridePendingTransition(0, 0)
    }
    
    override fun onDestroy() {
        super.onDestroy()
        imagePath?.let { File(it).delete() }
        if (::bitmap.isInitialized && !bitmap.isRecycled) {
            bitmap.recycle()
        }
    }
}