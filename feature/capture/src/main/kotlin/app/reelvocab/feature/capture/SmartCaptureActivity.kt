package app.reelvocab.feature.capture

import android.app.AlertDialog
import android.content.ClipData
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Bundle
import android.widget.Toast
import android.content.Intent
import android.view.HapticFeedbackConstants
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Divider
import androidx.compose.material3.Text
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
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
            val modeStr = intent.getStringExtra(EXTRA_MODE)
            captureMode = WordCaptureMode.fromStorage(modeStr) ?: WordCaptureMode.SmartCopy

            bitmap = BitmapFactory.decodeFile(imagePath) ?: run {
                Log.e("SMARTCAP", "Failed to load bitmap")
                finish()
                return
            }

            Log.d("SMARTCAP", "mode=$captureMode bitmap size=${bitmap.width}x${bitmap.height}")

            setContent {
                ReelTheme {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black)
                    ) {
                        val context = LocalContext.current
                        val viewModel: CaptureViewModel = hiltViewModel()
                        val state by viewModel.state.collectAsStateWithLifecycle()
                        val image = remember(bitmap) { 
                            if (bitmap.isRecycled) return@remember null
                            bitmap.asImageBitmap() 
                        }

                        if (image == null) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("Image unavailable", color = Color.Red)
                            }
                        } else {
                            Image(
                                bitmap = image,
                                contentDescription = null,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Fit
                            )
                        }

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
                            SmartSelectionOverlay(
                                bitmap = bitmap,
                                result = ocrResult!!,
                                mode = captureMode,
                                onCancel = { finish() },
                                onWordTap = { word ->
                                    Log.d("SMARTCAP", "tap: $word mode=${if (captureMode == WordCaptureMode.SmartCopy) "COPY" else "OK"}")
                                    if (captureMode == WordCaptureMode.SmartCopy) {
                                        viewModel.select(word)
                                    }
                                },
                                onConfirm = { words ->
                                    Log.d("SMARTCAP", "confirm: ${words.joinToString(" ") { it.text }}")
                                    if (captureMode == WordCaptureMode.SmartOk) {
                                        viewModel.prepareSelection(words)
                                    }
                                }
                            )
                        }
                        
                        if (state.selected != null) {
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
            }

            // Removed premature recycle - bitmap will be recycled in onDestroy
        } catch (e: Throwable) {
            Log.e("SMARTCAP", "Activity crash", e)
            showCrashDialog(e)
            finish()
            // Restore the bubble service
            CaptureSessionService.wordConsentFinished(this)
            CaptureSessionService.releaseCapture(this)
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
            
        // Show dialog on next launch or immediately if we can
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
    
    override fun onDestroy() {
        super.onDestroy()
        if (!bitmap.isRecycled) {
            bitmap.recycle()
        }
    }
    
    override fun onBackPressed() {
        // Handle back press - the Cancel button in overlay handles normal cancellation
        // This is for system back button
        finish()
    }
}