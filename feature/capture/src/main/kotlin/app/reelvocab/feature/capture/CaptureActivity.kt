package app.reelvocab.feature.capture

import android.Manifest
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.RectF
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import app.reelvocab.core.designsystem.theme.ReelTheme
import app.reelvocab.core.designsystem.tts.ProvideReelSpeaker
import app.reelvocab.core.domain.model.MediaVaultRepository
import app.reelvocab.core.domain.model.VaultItem
import app.reelvocab.core.domain.model.VaultKind
import dagger.hilt.android.AndroidEntryPoint
import app.reelvocab.core.common.DiagLog
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@AndroidEntryPoint
class CaptureActivity : ComponentActivity() {

    @Inject lateinit var vault: MediaVaultRepository

    private var recordingMode: String? = null
    private var selectedAudioSource = AudioSourceMode.Internal
    private var launchSource = CaptureLaunchSource.App
    private var sourceDialog: AlertDialog? = null
    private var recordingCrop: RectF? = null
    private var cropOverlayVisible by mutableStateOf(false)
    private var isRecordingModeCrop by mutableStateOf(false)
    private var cropDoneAction: ((RectF) -> Unit)? = null
    private var cropCancelAction: (() -> Unit)? = null
    private var recordingLaunched = false
    private var awaitingExternalResult = false
    private var awaitingWordConsent = false
    private var consentLaunchTimeMs: Long = 0
    private var capturedBitmap by mutableStateOf<Bitmap?>(null)
    private var cropCapturedImage by mutableStateOf(false)
    private var imageCropHidesOverlays = false

    private val consentLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val data = result.data
        val mode = recordingMode
        val timeDeltaMs = SystemClock.elapsedRealtime() - consentLaunchTimeMs
        val dataIsNull = data == null
        val flowType = when {
            mode == null -> "WordCapture"
            else -> "Recording(${mode})"
        }
        DiagLog.log("Permission result: flow=$flowType component=CaptureActivity resultCode=${result.resultCode} dataNull=$dataIsNull timeDeltaMs=$timeDeltaMs"); DiagLog.log("VIDEO handoff: consent result received(${result.resultCode}, $dataIsNull)")
        awaitingExternalResult = false
        if (mode == null) {
            awaitingWordConsent = false
            CaptureSessionService.wordConsentFinished(this)
            if (result.resultCode == RESULT_OK && data != null) {
                CaptureSessionService.startSession(
                    context = this,
                    resultCode = result.resultCode,
                    data = data,
                    captureImmediately = true,
                )
            } else {
                // Permission refused or dismissed for word capture
                Toast.makeText(this, R.string.capture_permission_refused, Toast.LENGTH_LONG).show()
            }
            finish()
            return@registerForActivityResult
        }

        if (result.resultCode == RESULT_OK && data != null) {
            // Fresh recording consent granted. Hand it to RecordingService through the
            // same-process holder so its getMediaProjection() gets a live binder (an
            // Intent extra loses it across the startForegroundService() boundary), then
            // let the service start its MEDIA_PROJECTION FGS and create the projection.
            awaitRecordingResult = false
            RecordingConsentHolder.set(result.resultCode, data)
            DiagLog.log("VIDEO handoff: consent stored in RecordingConsentHolder; service will create projection")
            startRecordingService(result.resultCode, data, selectedAudioSource)
        } else if (awaitRecordingResult) {
            // User denied recording permission.
            RecordingConsentHolder.clear()
            RecordingProjectionHolder.clear()
            awaitRecordingResult = false
            Toast.makeText(this, R.string.capture_permission_refused, Toast.LENGTH_LONG).show()
            finish()
        } else if (mode == MODE_AUDIO && selectedAudioSource != AudioSourceMode.Microphone) {
            Toast.makeText(this, R.string.recording_internal_fallback, Toast.LENGTH_LONG).show()
            startRecordingService(0, null, AudioSourceMode.Microphone)
        } else {
            RecordingConsentHolder.clear()
            RecordingProjectionHolder.clear()
            Toast.makeText(this, R.string.recording_permission_refused, Toast.LENGTH_LONG)
                .show()
            finish()
        }
    }

    private val audioPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        awaitingExternalResult = false
        val mode = recordingMode ?: return@registerForActivityResult
        if (!granted) {
            if (mode == MODE_AUDIO) {
                Toast.makeText(this, R.string.capture_permission_audio, Toast.LENGTH_LONG).show()
                finish()
                return@registerForActivityResult
            }
            Toast.makeText(this, R.string.recording_video_without_audio, Toast.LENGTH_LONG).show()
            finish()
            return@registerForActivityResult
        }
        // Audio permission granted, continue to notification then projection
        requestNotificationThenProjection()
    }

    private val notificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        awaitingExternalResult = false
        if (!granted) {
            Toast.makeText(this, R.string.recording_notification_required, Toast.LENGTH_LONG).show()
        }
        requestProjectionOrStart()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        Log.e("BUBBLE_DEBUG", "CaptureActivity onCreate")
        super.onCreate(savedInstanceState)
        
        // Hide system bars for all capture modes to prevent them from popping up
        window.setFlags(
            WindowManager.LayoutParams.FLAG_FULLSCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            WindowManager.LayoutParams.FLAG_FULLSCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        )
        
        val imagePath = intent.getStringExtra(EXTRA_IMAGE_PATH)
        if (imagePath != null) {
            showCapture(imagePath)
            return
        }
        val mode = intent.getStringExtra(EXTRA_RECORD_MODE)
        if (mode != null) {
            recordingMode = mode
            launchSource = launchSourceFrom(intent)
            intent.getStringExtra(EXTRA_AUDIO_SOURCE)?.let { stored ->
                selectedAudioSource = AudioSourceMode.fromStorage(stored)
            }
            if (mode == MODE_VIDEO && shouldShowCropOverlay()) {
                isRecordingModeCrop = true
                hideBubble()
                android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                    showCropOverlay(
                        onDone = { crop ->
                            recordingCrop = crop
                            startRecordingSetup()
                        },
                        onCancel = {
                            showBubble()
                            finish()
                        },
                        cropStyle = CapturePreferences.cropStyle(this),
                    )
                }, 300)
            } else {
                startRecordingSetup()
            }
            return
        }
        requestConsent()
    }

    override fun onResume() {
        Log.e("BUBBLE_DEBUG", "CaptureActivity onResume")
        super.onResume()
    }

    override fun onPause() {
        Log.e("BUBBLE_DEBUG", "CaptureActivity onPause")
        super.onPause()
    }

    override fun onStop() {
        Log.e("BUBBLE_DEBUG", "CaptureActivity onStop")
        super.onStop()
        if (isChangingConfigurations || isFinishing || awaitingExternalResult) return
        abandonTransientCapture()
    }

    override fun onDestroy() {
        Log.e("BUBBLE_DEBUG", "CaptureActivity onDestroy", Throwable())
        CaptureSessionService.restoreOverlays(this)
        capturedBitmap?.let { image ->
            capturedBitmap = null
            if (!image.isRecycled) image.recycle()
        }
        sourceDialog?.dismiss()
        sourceDialog = null
        if (awaitingWordConsent) {
            awaitingWordConsent = false
            CaptureSessionService.wordConsentFinished(this)
        }
        if (imageCropHidesOverlays) {
            imageCropHidesOverlays = false
            if (CaptureSessionService.isRunning) {
                CaptureSessionService.cropOverlayCancelled(this)
            }
        }
        if (
            !recordingLaunched &&
            recordingMode != null &&
            CaptureSessionService.isRunning
        ) {
            CaptureSessionService.cropOverlayCancelled(this)
        }
        super.onDestroy()
    }

    private fun abandonTransientCapture() {
        cropOverlayVisible = false
        recordingCrop = null
        imageCropHidesOverlays = false
        cropDoneAction = null
        cropCancelAction = null
        sourceDialog?.dismiss()
        sourceDialog = null
        if (CaptureSessionService.isRunning) {
            CaptureSessionService.cropOverlayCancelled(this)
            // Session survives Cancel/Back/Save&Close - do NOT call releaseCapture
        }
        if (!isFinishing) finishAndRemoveTask()
    }

    private fun shouldShowCropOverlay(): Boolean =
        CapturePreferences.showCropOverlay(this)

    private fun hideBubble() {}
    private fun showBubble() {}

    private fun startRecordingSetup() {
        if (intent.getBooleanExtra(EXTRA_SKIP_SOURCE_DIALOG, false)) {
            continueRecordingSetup()
        } else {
            showAudioSourceDialog()
        }
    }

    private var cropOverlayStyle by mutableStateOf("swipe")

    private fun showCropOverlay(
        onDone: (RectF) -> Unit,
        onCancel: () -> Unit,
        cropStyle: String = "swipe",
    ) {
        cropDoneAction = onDone
        cropCancelAction = onCancel
        cropOverlayVisible = true
        cropOverlayStyle = cropStyle
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.setFlags(
            WindowManager.LayoutParams.FLAG_FULLSCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            WindowManager.LayoutParams.FLAG_FULLSCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        )
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        window.isStatusBarContrastEnforced = false
        window.isNavigationBarContrastEnforced = false
        WindowCompat.getInsetsController(window, window.decorView).hide(
            androidx.core.view.WindowInsetsCompat.Type.systemBars()
        )
        if (CaptureSessionService.isRunning) {
            CaptureSessionService.cropOverlayStarted(this, isRecording = isRecordingModeCrop)
        }
        setContent {
            ReelTheme {
                if (cropOverlayVisible) {
                    CropOverlay(
                        onDone = { crop ->
                            cropOverlayVisible = false
                            val action = cropDoneAction
                            cropDoneAction = null
                            cropCancelAction = null
                            action?.invoke(normalizedCrop(crop))
                        },
                        onCancel = {
                            cropOverlayVisible = false
                            isRecordingModeCrop = false
                            if (CaptureSessionService.isRunning) {
                                CaptureSessionService.cropOverlayCancelled(this)
                            }
                            val action = cropCancelAction
                            cropDoneAction = null
                            cropCancelAction = null
                            action?.invoke()
                        },
                        cropStyle = cropOverlayStyle,
                    )
                }
            }
        }
    }

    private fun showAudioSourceDialog() {
        val current = CapturePreferences.audioSource(this)
        var choice = current
        val labels = arrayOf(
            getString(R.string.recording_audio_source_internal),
            getString(R.string.recording_audio_source_microphone),
            getString(R.string.recording_audio_source_both),
        )
        val selectedIndex = when (current) {
            AudioSourceMode.Internal -> 0
            AudioSourceMode.Microphone -> 1
            AudioSourceMode.Both -> 2
        }
        sourceDialog = AlertDialog.Builder(this)
            .setTitle(R.string.recording_audio_source_title)
            .setSingleChoiceItems(labels, selectedIndex) { _, which ->
                choice = when (which) {
                    1 -> AudioSourceMode.Microphone
                    2 -> AudioSourceMode.Both
                    else -> AudioSourceMode.Internal
                }
            }
            .setPositiveButton(R.string.recording_audio_source_confirm) { dialog, _ ->
                selectedAudioSource = choice
                CapturePreferences.setAudioSource(this, choice)
                sourceDialog = null
                dialog.dismiss()
                // Start recording with FRESH permission request (no session dependency)
                startFreshRecording()
            }
            .setNegativeButton(R.string.capture_cancel) { dialog, _ ->
                sourceDialog = null
                dialog.dismiss()
                finish()
            }
            .setOnCancelListener {
                sourceDialog = null
                finish()
            }
            .create()
        sourceDialog?.show()
    }

    // New: Start recording with a guaranteed FRESH MediaProjection session.
    // This ensures video/audio capture always gets a clean permission flow,
    // independent of any previous "Word Capture" sessions.
    private fun startFreshRecording() {
        val mode = recordingMode ?: return
        val source = selectedAudioSource
        
        // First, ensure audio permission is granted
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            awaitingExternalResult = true
            audioPermission.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        
        // Then, check notification permission (required for foreground service)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            awaitingExternalResult = true
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        
        // Microphone-only audio needs no screen capture; start it directly.
        if (mode == MODE_AUDIO && source == AudioSourceMode.Microphone) {
            startRecordingService(0, null, source)
            return
        }

        // Request FRESH screen capture permission (bypasses any stale session)
        launchRecordingConsent()
    }

    private var awaitRecordingResult = false

    // Starts the MEDIA_PROJECTION foreground service (after consent) and then the caller
    // waits for foregroundReady before calling getMediaProjection(), which the platform
    // rejects unless such a running FGS exists.
    private fun launchRecordingConsent() {
        // Release any live word-capture projection now, so it is fully stopped by the time
        // the service creates the recording projection. Doing it at consent time (rather
        // than inside the service) gives the async onStop time to land and avoids the race
        // that made the first recording attempt fail after using word capture.
        CaptureSessionService.releaseProjectionForRecording()
        awaitRecordingResult = true
        awaitingExternalResult = true
        consentLaunchTimeMs = SystemClock.elapsedRealtime()
        consentLauncher.launch(getSystemService(MediaProjectionManager::class.java).createScreenCaptureIntent())
    }

    private fun continueRecordingSetup() {
        // DEPRECATED: This function is kept for other flows.
        // New recording setup goes through startFreshRecording() instead.
        if (
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.RECORD_AUDIO,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            awaitingExternalResult = true
            audioPermission.launch(Manifest.permission.RECORD_AUDIO)
        } else {
            requestNotificationThenProjection()
        }
    }

    private fun requestNotificationThenProjection() {
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            awaitingExternalResult = true
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        requestProjectionOrStart()
    }

    private fun requestProjectionOrStart() {
        val mode = recordingMode ?: return
        val needsProjection = mode == MODE_VIDEO || selectedAudioSource != AudioSourceMode.Microphone
        if (needsProjection) {
            requestConsent()
        } else {
            startRecordingService(0, null, selectedAudioSource)
        }
    }

    private fun requestConsent() {
        awaitingWordConsent = recordingMode == null
        if (recordingMode != null) {
            launchRecordingConsent()
        } else {
            val manager = getSystemService(MediaProjectionManager::class.java)
            awaitingExternalResult = true
            consentLaunchTimeMs = SystemClock.elapsedRealtime()
            consentLauncher.launch(manager.createScreenCaptureIntent())
        }
    }

    private fun startRecordingService(
        resultCode: Int,
        data: Intent?,
        source: AudioSourceMode,
    ) {
        val mode = recordingMode ?: return
        val dataNull = data == null
        DiagLog.log("VIDEO handoff: calling RecordingService.start($mode) extras: resultCode=$resultCode, dataNull=$dataNull, audioSource=${source.storage}, crop=$recordingCrop")
        recordingLaunched = true
        RecordingService.start(
            context = this,
            resultCode = resultCode,
            data = data,
            mode = mode,
            audioSource = source,
            launchSource = launchSource,
            crop = recordingCrop,
        )
        finish()
    }

    private fun saveCapturedCrop(bitmap: Bitmap) {
        val snapshot = bitmap.copy(Bitmap.Config.ARGB_8888, false) ?: return
        val capturedAt = System.currentTimeMillis()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                runCatching {
                    val vaultDir = File(filesDir, "vault").apply { mkdirs() }
                    val saved = File(vaultDir, "capture_$capturedAt.png")
                    FileOutputStream(saved).use { output ->
                        snapshot.compress(Bitmap.CompressFormat.PNG, 100, output)
                    }
                    vault.add(
                        VaultItem(
                            id = "capture_$capturedAt",
                            uri = "file://${saved.absolutePath}",
                            title = "Capture " + SimpleDateFormat(
                                "MMM d, HH:mm",
                                Locale.getDefault(),
                            ).format(Date(capturedAt)),
                            kind = VaultKind.Image,
                            createdAtEpochMs = capturedAt,
                        ),
                    )
                }
            } finally {
                snapshot.recycle()
            }
        }
    }

    private fun showCapture(imagePath: String) {
        // Hide system bars before showing capture UI to prevent them from popping up
        window.setFlags(
            WindowManager.LayoutParams.FLAG_FULLSCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            WindowManager.LayoutParams.FLAG_FULLSCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        )
        
        imageCropHidesOverlays = intent.getBooleanExtra(EXTRA_CROP_AFTER_CAPTURE, false)
        val captureMode = WordCaptureMode.fromStorage(
            intent.getStringExtra(EXTRA_WORD_CAPTURE_MODE),
        )?.takeUnless { it == WordCaptureMode.Ask } ?: WordCaptureMode.GuidedLines
        val bitmap = BitmapFactory.decodeFile(imagePath)
        File(imagePath).delete()
        if (bitmap == null) {
            finish()
            return
        }
        capturedBitmap = bitmap
        cropCapturedImage = imageCropHidesOverlays
        setContent {
            ReelTheme {
                val image = capturedBitmap
                if (image != null) {
                    if (cropCapturedImage) {
                        CropOverlay(
                            bitmap = image,
                            onDone = { crop ->
                                val cropped = cropBitmap(image, crop)
                                capturedBitmap = cropped
                                cropCapturedImage = false
                                if (cropped !== image) image.recycle()
                                saveCapturedCrop(cropped)
                            },
                            onCancel = {
                                capturedBitmap = null
                                image.recycle()
                                finishAndRemoveTask()
                            },
                            cropStyle = CapturePreferences.cropStyle(this),
                        )
                    } else {
                        ProvideReelSpeaker {
                            InAppCapture(
                                bitmap = image,
                                sourceTitle = getString(R.string.capture_screen_source),
                                timestampMs = 0L,
                                captureMode = captureMode,
                                onDismiss = {
                                    capturedBitmap = null
                                    image.recycle()
                                    CaptureSessionService.restoreOverlays(this@CaptureActivity)
                                    finishAndRemoveTask()
                                },
                                onSaved = {
                                    capturedBitmap = null
                                    image.recycle()
                                    CaptureSessionService.restoreOverlays(this@CaptureActivity)
                                    finishAndRemoveTask()
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    companion object {
        private const val EXTRA_IMAGE_PATH = "image_path"
        private const val EXTRA_WORD_CAPTURE_MODE = "word_capture_mode"
        private const val EXTRA_RECORD_MODE = "record_mode"
        const val EXTRA_START_FROM_QUICK_SETTINGS = "start_from_quick_settings"
        const val EXTRA_START_FROM_PIP = "start_from_pip"
        private const val EXTRA_AUDIO_SOURCE = "audio_source"
        private const val EXTRA_SKIP_SOURCE_DIALOG = "skip_source_dialog"
        const val EXTRA_CROP_AFTER_CAPTURE = "crop_after_capture"
        const val MODE_VIDEO = "video"
        const val MODE_AUDIO = "audio"

        fun consentIntent(context: Context): Intent =
            Intent(context, CaptureActivity::class.java)

        fun imageIntent(
            context: Context,
            imagePath: String,
            captureMode: WordCaptureMode? = null,
        ): Intent = Intent(context, CaptureActivity::class.java).apply {
            putExtra(EXTRA_IMAGE_PATH, imagePath)
            if (captureMode != null) putExtra(EXTRA_WORD_CAPTURE_MODE, captureMode.storage)
        }

        fun recordIntent(
            context: Context,
            mode: String,
            launchSource: CaptureLaunchSource = CaptureLaunchSource.App,
            audioSource: AudioSourceMode? = null,
            skipSourceDialog: Boolean = false,
        ): Intent = Intent(context, CaptureActivity::class.java).apply {
            putExtra(EXTRA_RECORD_MODE, mode)
            when (launchSource) {
                CaptureLaunchSource.QuickSettings ->
                    putExtra(EXTRA_START_FROM_QUICK_SETTINGS, true)

                CaptureLaunchSource.Pip -> putExtra(EXTRA_START_FROM_PIP, true)
                CaptureLaunchSource.App -> Unit
            }
            if (audioSource != null) {
                putExtra(EXTRA_AUDIO_SOURCE, audioSource.storage)
                putExtra(EXTRA_SKIP_SOURCE_DIALOG, skipSourceDialog)
            }
        }

        private fun launchSourceFrom(intent: Intent): CaptureLaunchSource = when {
            intent.getBooleanExtra(EXTRA_START_FROM_QUICK_SETTINGS, false) ->
                CaptureLaunchSource.QuickSettings

            intent.getBooleanExtra(EXTRA_START_FROM_PIP, false) -> CaptureLaunchSource.Pip
            else -> CaptureLaunchSource.App
        }
    }
}
