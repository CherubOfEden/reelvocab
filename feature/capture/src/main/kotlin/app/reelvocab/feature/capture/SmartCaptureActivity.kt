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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.reelvocab.core.data.theme.ThemeLabState
import app.reelvocab.core.data.theme.ThemeLabStore
import app.reelvocab.core.designsystem.theme.ReelTheme
import app.reelvocab.core.domain.model.Enrichment
import dagger.hilt.android.AndroidEntryPoint
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

import android.content.pm.ActivityInfo
import android.view.WindowManager
import app.reelvocab.core.common.DiagLog

@AndroidEntryPoint
class SmartCaptureActivity : ComponentActivity() {

    @Inject lateinit var ocrEngine: OcrEngine
    @Inject lateinit var themeLabStore: ThemeLabStore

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
        Log.e("BUBBLE_DEBUG", "SmartCaptureActivity onCreate")
        try {
            val imagePath = intent.getStringExtra(EXTRA_IMAGE_PATH) ?: run {
                Log.e("SMARTCAP", "No image path")
                finish()
                return
            }
            this.imagePath = imagePath
            
            // Use device's current orientation (no forced rotation)
            // This allows the activity to match the current screen orientation
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            
            super.onCreate(savedInstanceState)
            
            val displayWidth = resources.displayMetrics.widthPixels
            val displayHeight = resources.displayMetrics.heightPixels
            
            val modeStr = intent.getStringExtra(EXTRA_MODE)
            captureMode = WordCaptureMode.fromStorage(modeStr) ?: WordCaptureMode.SmartCopy
            val isSmartOk = captureMode == WordCaptureMode.SmartOk

            bitmap = BitmapFactory.decodeFile(imagePath) ?: run {
                Log.e("SMARTCAP", "Failed to load bitmap")
                finish()
                return
            }
            
            val msg = "Bitmap: ${bitmap.width}x${bitmap.height} | Screen: ${displayWidth}x${displayHeight} | Requested Orientation: unspecified"
            Log.e("DIAG_W3", msg)
            DiagLog.log("DIAG_W3: $msg")
            
            Log.d("SMARTCAP", "mode=$captureMode bitmap=${bitmap.width}x${bitmap.height}, view=${displayWidth}x${displayHeight}")

            // Full-screen edge-to-edge setup - hide system bars to prevent them from popping up during capture
            window.setFlags(
                WindowManager.LayoutParams.FLAG_FULLSCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                WindowManager.LayoutParams.FLAG_FULLSCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
            )
            WindowCompat.setDecorFitsSystemWindows(window, false)
            val insetsController = WindowInsetsControllerCompat(window, window.decorView)
            insetsController.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            insetsController.isAppearanceLightStatusBars = false
            insetsController.isAppearanceLightNavigationBars = false
            window.attributes.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES

            setContent {
                val labState by themeLabStore.state.collectAsState(initial = ThemeLabState())
                ReelTheme(
                    comboId = labState.activeComboId,
                    comboEdits = labState.editedColors,
                ) {
                    val colors = ReelTheme.colors
                    var ocrResult by remember { mutableStateOf<OcrResult?>(null) }
                    var loading by remember { mutableStateOf(true) }
                    val context = LocalContext.current
                    val viewModel: CaptureViewModel = hiltViewModel()
                    val state by viewModel.state.collectAsStateWithLifecycle()
                    
                    // Panel visibility for Smart Definition Panel
                    var panelVisible by remember { mutableStateOf(false) }
                    var selectedWords by remember { mutableStateOf<List<CaptureWord>>(emptyList()) }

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
                            CircularProgressIndicator(color = colors.accent)
                        }
                    } else if (ocrResult != null) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            // Debug strip
                            Text(
                                text = msg,
                                modifier = Modifier.align(Alignment.TopCenter).background(colors.overlayWarm),
                                color = colors.overlayDark
                            )

                            // Draw the image as the background
                            val image = remember(bitmap) {
                                if (bitmap.isRecycled) return@remember null
                                bitmap.asImageBitmap() 
                            }
                            
                            image?.let { img ->
                                Image(
                                    bitmap = img,
                                    contentDescription = null,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Fit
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
                                        if (SmartCapConfig.SMARTCAP_DEBUG) {
                                            Toast.makeText(this@SmartCaptureActivity, "tap: ${word.text}", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    onConfirm = { words ->
                                        Log.d("SMARTCAP", "confirming words: ${words.size}")
                                        if (words.isNotEmpty()) {
                                            selectedWords = words
                                            panelVisible = true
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
                                        selectedWords = listOf(word)
                                        panelVisible = true
                                        viewModel.select(word)
                                    }
                                )
                            }
                        }
                    }
                    
                    // Smart Definition Panel for Smart Copy and Smart OK
                    if (panelVisible) {
                        SmartDefinitionPanel(
                            selectedWords = selectedWords,
                            panelVisible = panelVisible,
onDismiss = { 
                                panelVisible = false
                                if (!isSmartOk) {
                                    viewModel.dismissSelection()
                                } else {
                                    viewModel.dismissMultiSelection()
                                }
                            },
                            onSave = { _, _, _, _, _, _, _, _, _, _ -> },
                            onSaveAndClose = { 
                            editedText: String, 
                            editedDefinition: String?, 
                            translation: String?,
                            headword: String?,
                            example: String?,
                            synonyms: List<String>,
                            antonyms: List<String>,
                            contextLine: String?,
                            ipa: String?,
                            wordClass: app.reelvocab.core.domain.model.WordClass?
                        ->
                            if (isSmartOk) {
                                viewModel.savePhrase(
                                    phrase = editedText,
                                    editedDefinition = editedDefinition,
                                    translation = translation,
                                    headword = headword ?: editedText,
                                    example = example,
                                    synonyms = synonyms,
                                    antonyms = antonyms,
                                    contextLine = contextLine,
                                    ipa = ipa,
                                    wordClass = wordClass,
                                    sourceTitle = "Smart Capture",
                                    timestampMs = System.currentTimeMillis(),
                                ) {
                                    finish()
                                }
                            } else {
                                val word = selectedWords.firstOrNull() ?: return@SmartDefinitionPanel
                                viewModel.save(
                                    word = word,
                                    editedText = editedText,
                                    editedDefinition = editedDefinition,
                                    translation = translation,
                                    headword = headword ?: editedText,
                                    example = example,
                                    synonyms = synonyms,
                                    antonyms = antonyms,
                                    contextLine = contextLine,
                                    ipa = ipa,
                                    wordClass = wordClass,
                                    sourceTitle = "Smart Capture",
                                    timestampMs = System.currentTimeMillis(),
                                ) {
                                    finish()
                                }
                            }
                        },
                             onLookup = viewModel::enrichSafely,
                             onTranslate = viewModel::translateCustom
                        )
                    }
                }
            }

        } catch (e: Throwable) {
            Log.e("SMARTCAP", "Activity crash", e)
            showCrashDialog(e)
            finish()
            CaptureSessionService.wordConsentFinished(this)
            // DO NOT call releaseCapture on crash either, session must survive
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
    
    override fun onStop() {
        super.onStop()
        // If the activity is stopped without finishing (e.g. user navigates away),
        // we must restore the PIP bubble so it remains accessible.
        CaptureSessionService.restoreOverlays(this)
    }
    
    override fun finish() {
        CaptureSessionService.wordConsentFinished(this)
        // Session survives Cancel/Back/Save&Close - do NOT call releaseCapture
        CaptureSessionService.restoreOverlays(this)
        super.finish()
        finishAndRemoveTask()
        overridePendingTransition(0, 0)
    }
    
    override fun onDestroy() {
        Log.e("BUBBLE_DEBUG", "SmartCaptureActivity onDestroy", Throwable())
        Log.e("CAPTURE_DEBUG", "SmartCaptureActivity destroyed")
        super.onDestroy()
        imagePath?.let { File(it).delete() }
        if (::bitmap.isInitialized && !bitmap.isRecycled) {
            bitmap.recycle()
        }
    }
}