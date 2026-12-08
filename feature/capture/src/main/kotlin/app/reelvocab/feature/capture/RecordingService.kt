package app.reelvocab.feature.capture

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.graphics.Bitmap
import android.graphics.Rect
import android.graphics.RectF
import android.media.MediaMetadataRetriever
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import android.widget.Toast
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import app.reelvocab.core.domain.model.MediaVaultRepository
import app.reelvocab.core.domain.model.VaultItem
import app.reelvocab.core.domain.model.VaultKind
import androidx.media3.common.MediaItem
import androidx.media3.effect.Crop
import androidx.media3.transformer.Effects
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Composition
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.Transformer
import dagger.hilt.android.AndroidEntryPoint
import android.net.Uri
import app.reelvocab.core.common.DiagLog
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.math.min
import kotlin.math.max

@AndroidEntryPoint
class RecordingService : Service() {

    @Inject lateinit var vault: MediaVaultRepository
    @Inject lateinit var autoCapture: AutoCaptureManager

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val extractionScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val transcribeMutex = Mutex()

    private val handler = Handler(Looper.getMainLooper())

    private var recordingEngine: RotationRecordingEngine? = null
    private var cropMask: CropMaskOverlay? = null
    private var activeCrop: android.graphics.RectF? = null
    private var recordingFile: File? = null
    private var recordingProjection: MediaProjection? = null
    private var recordingKind: RecordingKind? = null
    private var recordingTitle: String = ""
    private var recordingStartedAtEpochMs = 0L
    private var transcriber: OnDeviceTranscriber? = null
    private var launchSource = CaptureLaunchSource.App
    private var stoppingRecording = false
    private var recordingActive = false
    private var recordingPaused = false
    private var countdownRemaining = 0
    private var countdownEngine: RotationRecordingEngine? = null

    private var wakeLock: android.os.PowerManager.WakeLock? = null

    private fun acquireWakeLock() {
        if (wakeLock == null) {
            val pm = getSystemService(Context.POWER_SERVICE) as android.os.PowerManager
            wakeLock = pm.newWakeLock(android.os.PowerManager.SCREEN_BRIGHT_WAKE_LOCK or android.os.PowerManager.ACQUIRE_CAUSES_WAKEUP, "ReelVocab:RecordingService")
        }
        wakeLock?.acquire(10 * 60 * 1000L) // 10 minutes
    }

    private fun releaseWakeLock() {
        wakeLock?.takeIf { it.isHeld }?.release()
    }

    private val countdownRunnable = object : Runnable {
        override fun run() {
            val engine = countdownEngine ?: return
            if (stoppingRecording) return
            if (countdownRemaining <= 1) {
                countdownRemaining = 0
                countdownEngine = null
                startEngine(engine)
                return
            }
            countdownRemaining -= 1
            updateRecordingNotification(countdown = countdownRemaining)
            handler.postDelayed(this, COUNTDOWN_INTERVAL_MS)
        }
    }

    override fun onCreate() {
        super.onCreate()
        activeInstance = this
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PREPARE -> {
                // Start a foreground service of type MEDIA_PROJECTION *before* creating the
                // MediaProjection. The platform (and this device) only allow
                // getMediaProjection() when the app already has an FGS whose type includes
                // FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION. CaptureSessionService does this
                // unconditionally, so mirror that here instead of gating on SDK 34+.
                val notificationType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
                } else {
                    0
                }
                val prepared = runCatching {
                    ServiceCompat.startForeground(
                        this,
                        NOTIFICATION_ID,
                        buildRecordingNotification(RecordingKind.Video),
                        notificationType,
                    )
                }
                foregroundReady = prepared.isSuccess
                DiagLog.log("RS prepare: media-projection FGS ready=${prepared.isSuccess} type=$notificationType sdk=${Build.VERSION.SDK_INT} ex=${prepared.exceptionOrNull()?.javaClass?.simpleName}: ${prepared.exceptionOrNull()?.message}")
            }

            ACTION_START_RECORDING -> {
                // IMMEDIATE FOREGROUND START (critical to prevent ForegroundServiceDidNotStartInTimeException)
                val mode = intent.getStringExtra(EXTRA_RECORD_MODE) ?: CaptureActivity.MODE_AUDIO
                val source = AudioSourceMode.fromStorage(intent.getStringExtra(EXTRA_AUDIO_SOURCE))
                val needsProjection = mode == CaptureActivity.MODE_VIDEO || source != AudioSourceMode.Microphone
                val notificationType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    if (needsProjection) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION else 0
                } else 0
                ServiceCompat.startForeground(this, NOTIFICATION_ID, buildRecordingNotification(if (mode == CaptureActivity.MODE_VIDEO) RecordingKind.Video else RecordingKind.Audio), notificationType)
                
                // Now proceed with the rest of the initialization
                val intentData = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(EXTRA_DATA, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra<Intent>(EXTRA_DATA)
                }
                val sourceLaunch = CaptureLaunchSource.fromStorage(intent.getStringExtra(EXTRA_LAUNCH_SOURCE))
                val crop = intent.readCropRect()
                // The recorder obtains its own projection from the fresh consent passed in the
                // start intent. It never reads or clears the shared MediaProjectionTokenHolder,
                // so a word-capture session can no longer consume the recording's consent.
                val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, 0)
                val data = intentData
                val projectionRequired = mode == CaptureActivity.MODE_VIDEO
                DiagLog.log("RS onStartCommand: mode=$mode resultCode=$resultCode dataNull=${data == null} projectionRequired=$projectionRequired")
                if (projectionRequired && data == null && !RecordingProjectionHolder.has() && !RecordingConsentHolder.has()) {
                    DiagLog.log("RS FAIL step=onStartCommand reason=missing projection data")
                    Toast.makeText(this, R.string.recording_permission_refused, Toast.LENGTH_LONG).show()
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                    return START_NOT_STICKY
                }
                startRecording(
                    resultCode = resultCode,
                    data = data,
                    mode = mode,
                    requestedSource = source,
                    startFrom = sourceLaunch,
                    crop = crop,
                )
            }

            ACTION_PAUSE -> pauseRecording()
            ACTION_RESUME -> resumeRecording()
            ACTION_STOP -> stopRecording()
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        if (activeInstance === this) activeInstance = null
        foregroundReady = false
        cancelCountdown()
        val engine = recordingEngine
        recordingEngine = null
        if (engine != null) {
            Thread({ runCatching { engine.stop() } }, "rv-recording-release").start()
        }
        runCatching { recordingProjection?.stop() }
        recordingProjection = null
        clearRecordingState()
        RecordingProjectionHolder.clear()
        resetBubble()
        scope.cancel()
        extractionScope.cancel()
        super.onDestroy()
    }

    private fun requestProjectionConsent(
        mode: String,
        source: AudioSourceMode,
        launchSource: CaptureLaunchSource,
    ) {
        val intent = CaptureActivity.recordIntent(
            context = this,
            mode = mode,
            launchSource = launchSource,
            audioSource = source,
            skipSourceDialog = true,
        ).addFlags(CaptureLaunch.intentFlags)
        CaptureLaunch.logLaunch("CaptureActivity(Consent)", this)
        runCatching { startActivity(intent) }.onFailure {
            showToast(getString(R.string.recording_start_failed, "Unable to open capture screen"))
        }
    }

    private fun startRecording(
        resultCode: Int,
        data: Intent?,
        mode: String,
        requestedSource: AudioSourceMode,
        startFrom: CaptureLaunchSource,
        crop: android.graphics.RectF?,
    ) {
        if (recordingEngine != null || stoppingRecording) return
        val kind = if (mode == CaptureActivity.MODE_VIDEO) {
            RecordingKind.Video
        } else {
            RecordingKind.Audio
        }
        val hasMicPermission = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED

        if (kind == RecordingKind.Audio && !hasMicPermission) {
            showToast(R.string.recording_permission_required)
            finishService()
            return
        }

        val hasConsent = data != null && resultCode != 0

        if (CaptureSessionService.isRunning) {
            // Release the word-capture session's projection synchronously (same process)
            // so it does not hold a second active MediaProjection while we record.
            CaptureSessionService.recordingStarted(this)
        }

        launchSource = startFrom

        // Obtain the projection. Prefer a live MediaProjection object created in
        // CaptureActivity (same process); otherwise create it from the consent handed
        // over through the same-process RecordingConsentHolder (mirrors the working
        // CaptureSessionService path). The Intent-extra path is a last resort only.
        // Internal (playback) audio needs the MediaProjection too, so keep the
        // MEDIA_PROJECTION foreground-service type for video AND for non-microphone audio.
        // Dropping it (e.g. re-starting foreground with microphone-only) cancels the
        // projection and breaks AudioPlaybackCapture.
        val needsProjection = kind == RecordingKind.Video || requestedSource != AudioSourceMode.Microphone
        var projection: MediaProjection? = RecordingProjectionHolder.take()
        if (projection != null) {
            DiagLog.log("RS getMediaProjection: source=activityHolder result=true")
        } else {
            val consent = RecordingConsentHolder.take()
            if (consent != null) {
                val manager = getSystemService(MediaProjectionManager::class.java)
                projection = runCatching { manager.getMediaProjection(consent.first, consent.second) }.getOrNull()
                DiagLog.log("RS getMediaProjection: source=consentHolder result=${projection != null}")
            } else if (hasConsent && data != null) {
                val manager = getSystemService(MediaProjectionManager::class.java)
                projection = runCatching { manager.getMediaProjection(resultCode, data) }.getOrNull()
                DiagLog.log("RS getMediaProjection: source=intent result=${projection != null}")
            } else {
                DiagLog.log("RS getMediaProjection: source=none result=false")
            }
        }
        projection?.registerCallback(
            object : MediaProjection.Callback() {
                override fun onStop() {
                    handler.post { if (!stoppingRecording) stopRecording() }
                }
            },
            handler,
        )

        if (kind == RecordingKind.Video && projection == null) {
            DiagLog.log("RS FAIL step=getMediaProjection reason=null for video")
            showToast(R.string.recording_permission_refused)
            finishService()
            return
        }

        try {
            startRecordingForeground(kind, needsProjection && projection != null, hasMicPermission)
        } catch (error: Throwable) {
            Log.e("RecordingService", "Failed to start recording", error)
            showToast(getString(R.string.recording_start_failed, error.message ?: "Unknown error"))
            finishService()
            return
        }

        var source = requestedSource
        if (kind == RecordingKind.Audio && source != AudioSourceMode.Microphone && projection == null) {
            source = AudioSourceMode.Microphone
            showToast(R.string.recording_internal_fallback)
        }

        val startedAt = System.currentTimeMillis()
        val vaultDir = File(filesDir, "vault").apply { mkdirs() }
        val extension = if (kind == RecordingKind.Video) "mp4" else "m4a"
        val file = File(vaultDir, "recording_$startedAt.$extension")

        recordingKind = kind
        recordingFile = file
        recordingProjection = projection
        recordingStartedAtEpochMs = startedAt
        activeCrop = crop
        recordedStartedAtMs = startedAt
        recordingTitle = getString(
            if (kind == RecordingKind.Video) {
                R.string.recording_title_video
            } else {
                R.string.recording_title_audio
            },
        )
        stoppingRecording = false
        recordingActive = false
        autoCapture.reset()
        transcriber = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            OnDeviceTranscriber(this)
        } else {
            null
        }

        // Create recording engine with the valid projection
        val engine = try {
            Log.d("CROP", "received crop=$crop")
            RotationRecordingEngine(
                context = this,
                kind = kind,
                projection = projection,
                requestedAudioSource = source,
                outputFile = file,
                crop = crop,
                listener = object : RecordingListener {
                    override fun onLevel(level: Float) = Unit

                    override fun onSpeechSegment(segment: SpeechSegment) {
                        if (!recordingActive || recordingEngine == null) return
                        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
                        val recognizer = transcriber ?: return
                        val sessionStartedAt = recordingStartedAtEpochMs
                        val title = recordingTitle
                        runCatching {
                            extractionScope.launch {
                                try {
                                    val transcript = transcribeMutex.withLock {
                                        runCatching { recognizer.transcribe(segment) }.getOrNull()
                                    } ?: return@launch
                                    if (
                                        recordingEngine == null ||
                                        recordingStartedAtEpochMs != sessionStartedAt
                                    ) {
                                        return@launch
                                    }
                                    autoCapture.capture(
                                        transcript = transcript,
                                        segmentStartMs = segment.startMs,
                                        sourceTitle = title,
                                        recordingStartEpochMs = sessionStartedAt,
                                    )
                                } catch (cancelled: CancellationException) {
                                    throw cancelled
                                } catch (error: Throwable) {
                                    // Auto-capture is best effort and must never stop recording.
                                }
                            }
                        }
                    }

                    override fun onError(error: Throwable) {
                        handler.post { if (!stoppingRecording) stopRecording() }
                    }

                    override fun onAudioSourceChanged(
                        requested: AudioSourceMode,
                        active: AudioSourceMode,
                    ) {
                        handler.post { showAudioSourceToast(requested, active) }
                    }
                },
            )
        } catch (error: Throwable) {
            runCatching { projection?.stop() }
            runCatching { file.delete() }
            clearRecordingState()
            showToast(getString(R.string.recording_start_failed, error.message ?: "Unknown error"))
            finishService()
            return
        }

        recordingEngine = engine
        beginCountdown(engine)
    }

    private fun beginCountdown(engine: RotationRecordingEngine) {
        countdownEngine = engine
        countdownRemaining = COUNTDOWN_SECONDS
        updateRecordingNotification(countdown = countdownRemaining)
        handler.postDelayed(countdownRunnable, COUNTDOWN_INTERVAL_MS)
    }

    private fun cancelCountdown() {
        handler.removeCallbacks(countdownRunnable)
        countdownRemaining = 0
        countdownEngine = null
    }

    private var accumulatedMs = 0L
    private var segmentStartRealtime = 0L
    private var isRecordingRunning = false

    private fun startEngine(engine: RotationRecordingEngine) {
        if (stoppingRecording) return
        segmentStartRealtime = android.os.SystemClock.elapsedRealtime()
        isRecordingRunning = true
        acquireWakeLock()
        try {
            engine.start()
        } catch (error: Throwable) {
            cancelCountdown()
            releaseWakeLock()
            runCatching { recordingProjection?.stop() }
            runCatching { recordingFile?.delete() }
            clearRecordingState()
            Log.e("RecordingService", "Failed to start recording", error)
            showToast(getString(R.string.recording_start_failed, error.message ?: "Unknown error"))
            finishService()
            return
        }
        recordingActive = true
        recordingPaused = false
        updateRecordingNotification()
        showMaskIfEnabled()
    }

    private fun pauseRecording() {
        if (!recordingActive || recordingPaused) return
        val now = android.os.SystemClock.elapsedRealtime()
        accumulatedMs += (now - segmentStartRealtime)
        isRecordingRunning = false
        recordingEngine?.pause()
        recordingPaused = true
        Log.d("TIMER", "Paused, elapsed=${getElapsedMs()}, isPaused=$recordingPaused")
        updateRecordingNotification()
    }

    private fun resumeRecording() {
        if (!recordingActive || !recordingPaused) return
        segmentStartRealtime = android.os.SystemClock.elapsedRealtime()
        isRecordingRunning = true
        recordingEngine?.resume()
        recordingPaused = false
        Log.d("TIMER", "Resumed, elapsed=${getElapsedMs()}, isPaused=$recordingPaused")
        updateRecordingNotification()
    }

    // Get elapsed time for timer display (used by notification and pause bar)
    private fun getElapsedMs(): Long {
        return accumulatedMs + if (isRecordingRunning) (android.os.SystemClock.elapsedRealtime() - segmentStartRealtime) else 0L
    }

    private fun stopRecording() {
        if (stoppingRecording) return
        hideMask()
        val engine = recordingEngine
        if (engine == null) {
            activeCrop = null
            finishService()
            return
        }
        stoppingRecording = true
        cancelCountdown()

        val file = recordingFile
        val startedAt = recordingStartedAtEpochMs
        val kind = recordingKind
        val projection = recordingProjection
        val title = recordingTitle
        val crop = activeCrop

        recordingEngine = null
        recordingFile = null
        recordingProjection = null
        recordingKind = null
        // activeCrop is cleared after save, not here
        transcriber = null

        Log.d("CROP", "activeCrop when Stop is pressed=$crop")

        scope.launch {
            val stopped = runCatching { engine.stop() }.getOrDefault(false)
            runCatching { projection?.stop() }
            if (stopped && file != null && file.length() > 0L && kind != null) {
                // Save the recording to the library first (both video and audio).
                // This ensures the file is saved even if crop post-processing fails.
                saveRecording(file, null, startedAt, title, kind)

                // For video with crop, we need to post-process
                if (kind == RecordingKind.Video && crop != null && crop.isNotFull()) {
                    val screenWidth = realScreenSize(this@RecordingService).width
                    val screenHeight = realScreenSize(this@RecordingService).height

                    // FIX A2: Validate rectangle before use
                    val cropLeft = max(0f, crop.left)
                    val cropTop = max(0f, crop.top)
                    val cropRight = min(1f, crop.right)
                    val cropBottom = min(1f, crop.bottom)

                    // Ensure left < right and top < bottom
                    if (cropLeft < cropRight && cropTop < cropBottom) {
                        val expectedWidth = ((cropRight - cropLeft) * screenWidth).toInt() / 2 * 2
                        val expectedHeight = ((cropBottom - cropTop) * screenHeight).toInt() / 2 * 2

                        Log.d("CROP", "crop rect=[$cropLeft,$cropTop,$cropRight,$cropBottom] expected=${expectedWidth}x$expectedHeight")

                        if (expectedWidth >= 2 && expectedHeight >= 2) {
                            // Prepare crop file
                            val finalFile = File(file.parentFile, "cropped_${file.name}")
                            finalFile.delete() // FIX A2: Delete old file first

                            // Run transformer on main thread with Looper
                            @Suppress("UnsafeOptInUsageError")
                            try {
                                withContext(Dispatchers.Main) {
                                    val l = 2f * cropLeft - 1f
                                    val r = 2f * cropRight - 1f
                                    val t = 1f - 2f * cropTop
                                    val b = 1f - 2f * cropBottom

                                    val transformer = Transformer.Builder(this@RecordingService)
                                        .addListener(object : Transformer.Listener {
                                            override fun onCompleted(
                                                composition: Composition,
                                                result: ExportResult,
                                            ) {
                                                Log.d("CROP", "post-process completed")
                                                // Verify dimensions from cropped file
                                                val retrieved = MediaMetadataRetriever().apply {
                                                    setDataSource(finalFile.absolutePath)
                                                }
                                                val savedWidth = retrieved.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                                                val savedHeight = retrieved.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
                                                retrieved.release()
                                                Log.d("CROP", "saved output size=${savedWidth}x$savedHeight")
                                                val cropStr = String.format("crop=[%.2f,%.2f,%.2f,%.2f]", cropLeft, cropTop, cropRight, cropBottom)
                                                Log.d("CROP", "$cropStr expected=${expectedWidth}x$expectedHeight saved=${savedWidth}x$savedHeight")
                                                Toast.makeText(this@RecordingService, "$cropStr expected=${expectedWidth}x$expectedHeight saved=${savedWidth}x$savedHeight", Toast.LENGTH_LONG).show()

                                                // FIX A1: Replace full copy with cropped version
                                                // Delete the saved full version and replace with cropped
                                                file.delete()
                                                finalFile.renameTo(file)
                                                // Update vault with cropped file (same ID replaces the entry)
                                                scope.launch {
                                                    runCatching {
                                                        vault.add(
                                                            VaultItem(
                                                                id = "recording_$startedAt",
                                                                uri = "file://${file.absolutePath}",
                                                                title = "$title · " + SimpleDateFormat(
                                                                    "MMM d, HH:mm",
                                                                    Locale.getDefault(),
                                                                ).format(Date(startedAt)),
                                                                kind = VaultKind.Video,
                                                                createdAtEpochMs = startedAt,
                                                            ),
                                                        )
                                                    }
                                                    activeCrop = null
                                                    recordingActive = false
                                                    stoppingRecording = false
                                                    finishService()
                                                }
                                            }

                                            override fun onError(
                                                composition: Composition,
                                                result: ExportResult,
                                                e: ExportException,
                                            ) {
                                                Log.e("CROP", "crop failed", e)
                                                Toast.makeText(this@RecordingService, "Crop failed, saved full video", Toast.LENGTH_LONG).show()
                                                // Clean up temp crop file
                                                finalFile.delete()
                                                scope.launch {
                                                    recordingActive = false
                                                    stoppingRecording = false
                                                    finishService()
                                                }
                                            }
                                        }).build()

                                    val mediaItem = MediaItem.Builder()
                                        .setUri(Uri.parse(file.toURI().toString()))
                                        .build()
                                    val editedItem = EditedMediaItem.Builder(mediaItem)
                                        .setEffects(Effects(emptyList(), listOf(Crop(l, r, b, t))))
                                        .build()
                                    transformer.start(editedItem, finalFile.absolutePath)
                                }
                            } catch (e: Throwable) {
                                // FIX A2: Wrap entire crop step in try/catch
                                Log.e("CROP", "crop exception", e)
                                Toast.makeText(this@RecordingService, "Crop failed, saved full video", Toast.LENGTH_LONG).show()
                                scope.launch {
                                    recordingActive = false
                                    stoppingRecording = false
                                    finishService()
                                }
                            }
                        } else {
                            Log.e("CROP", "Invalid crop dimensions: ${expectedWidth}x$expectedHeight")
                            scope.launch {
                                recordingActive = false
                                stoppingRecording = false
                                finishService()
                            }
                        }
                    } else {
                        Log.e("CROP", "Invalid crop rectangle: left=$cropLeft, right=$cropRight, top=$cropTop, bottom=$cropBottom")
                        scope.launch {
                            recordingActive = false
                            stoppingRecording = false
                            finishService()
                        }
                    }
                } else {
                    // Already saved above (audio or video without crop). Always reset
                    // state and stop the service so the next recording can start.
                    activeCrop = null
                    recordingActive = false
                    stoppingRecording = false
                    finishService()
                }
            } else {
                runCatching { file?.delete() }
                activeCrop = null
                recordingActive = false
                stoppingRecording = false
                finishService()
            }
        }
    }

    private fun RectF.isNotFull(): Boolean {
        return left > 0f || top > 0f || right < 1f || bottom < 1f
    }

    private fun resetBubble() {
        if (CaptureSessionService.isRunning) {
            CaptureSessionService.recordingStopped(this)
        }
    }

    private suspend fun saveRecording(
        file: File,
        croppedFile: File?,
        startedAt: Long,
        title: String,
        kind: RecordingKind,
    ) {
        val finalFile = croppedFile ?: file
        runCatching {
            vault.add(
                VaultItem(
                    id = "recording_$startedAt",
                    uri = "file://${finalFile.absolutePath}",
                    title = "$title · " + SimpleDateFormat(
                        "MMM d, HH:mm",
                        Locale.getDefault(),
                    ).format(Date(startedAt)),
                    kind = if (kind == RecordingKind.Video) {
                        VaultKind.Video
                    } else {
                        VaultKind.Audio
                    },
                    createdAtEpochMs = startedAt,
                ),
            )
        }
        // Clear crop after save completes
        activeCrop = null
    }

    private fun finishService() {
        releaseWakeLock()
        cancelCountdown()
        resetBubble()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun createChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.recording_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        )
        channel.description = getString(R.string.recording_channel_description)
        channel.setShowBadge(false)
        channel.lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        manager.createNotificationChannel(channel)
    }

    private fun startRecordingForeground(
        kind: RecordingKind,
        usesProjection: Boolean,
        hasMic: Boolean,
    ) {
        var type = 0
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            if (usesProjection) type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            if (hasMic) type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        }
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            buildRecordingNotification(kind),
            type,
        )
    }

    private fun buildRecordingNotification(
        kind: RecordingKind,
        countdown: Int? = null,
    ): Notification {
        val stopIntent = PendingIntent.getService(
            this,
            REQUEST_STOP,
            Intent(this, RecordingService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val pauseIntent = PendingIntent.getService(
            this,
            REQUEST_PAUSE,
            Intent(this, RecordingService::class.java).setAction(ACTION_PAUSE),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val resumeIntent = PendingIntent.getService(
            this,
            REQUEST_RESUME,
            Intent(this, RecordingService::class.java).setAction(ACTION_RESUME),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val paused = recordingPaused
        val elapsed = getElapsedMs()
        val active = recordingActive && countdown == null
        val text = when {
            countdown != null -> getString(R.string.recording_notification_starting, countdown)
            paused -> getString(R.string.recording_notification_paused, formatElapsed(elapsed))
            active -> getString(R.string.recording_notification_duration, formatElapsed(elapsed))
            else -> getString(R.string.recording_notification_text)
        }
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(
                getString(
                    if (kind == RecordingKind.Video) {
                        R.string.recording_notification_video
                    } else {
                        R.string.recording_notification_audio
                    },
                ),
            )
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_capture_pill)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
        packageManager.getLaunchIntentForPackage(packageName)?.let { launchIntent ->
            builder.setContentIntent(
                PendingIntent.getActivity(
                    this,
                    REQUEST_OPEN,
                    launchIntent,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                ),
            )
        }
        if (active) {
            builder
                .setShowWhen(!paused)
                .setUsesChronometer(!paused)
                .setWhen(System.currentTimeMillis() - elapsed)
        }
        if (countdown == null && recordingActive) {
            if (paused) {
                builder.addAction(
                    android.R.drawable.ic_media_play,
                    getString(R.string.recording_resume),
                    resumeIntent,
                )
            } else {
                builder.addAction(
                    android.R.drawable.ic_media_pause,
                    getString(R.string.recording_pause),
                    pauseIntent,
                )
            }
        }
        builder.addAction(
            android.R.drawable.ic_menu_close_clear_cancel,
            getString(R.string.capture_stop),
            stopIntent,
        )
        return builder.build()
    }

    private fun updateRecordingNotification(countdown: Int? = null) {
        val kind = recordingKind ?: return
        val elapsed = getElapsedMs()
        Log.d("TIMER", "Updating notification, elapsed=$elapsed, isPaused=$recordingPaused")
        runCatching {
            getSystemService(NotificationManager::class.java).notify(
                NOTIFICATION_ID,
                buildRecordingNotification(kind, countdown),
            )
        }
    }

    private fun formatElapsed(elapsedMs: Long): String {
        val totalSeconds = elapsedMs / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    private fun showAudioSourceToast(requested: AudioSourceMode, active: AudioSourceMode) {
        val message = when {
            requested == AudioSourceMode.Both && active == AudioSourceMode.Both -> return
            requested == AudioSourceMode.Both && active == AudioSourceMode.Microphone ->
                R.string.recording_both_mic_only

            requested == AudioSourceMode.Both && active == AudioSourceMode.Internal ->
                R.string.recording_both_internal_only

            requested == AudioSourceMode.Internal && active == AudioSourceMode.Microphone ->
                R.string.recording_internal_fallback

            else -> return
        }
        showToast(message)
    }

    private fun showToast(message: Int) {
        Toast.makeText(this, getString(message), Toast.LENGTH_LONG).show()
    }

    private fun showToast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    private fun showMaskIfEnabled() {
        val crop = activeCrop
        if (!CapturePreferences.cropMaskEnabled(this)) {
            Log.d("CROP", "mask skipped: preference disabled")
            return
        }
        if (crop == null || crop.isFullScreen()) {
            Log.d("CROP", "mask skipped: full screen")
            return
        }
        if (!Settings.canDrawOverlays(this)) {
            Log.d("CROP", "mask skipped: permission denied")
            return
        }

        try {
            val screenSize = realScreenSize(this)
            val pixels = pixelCrop(crop, screenSize.width, screenSize.height) ?: return
            val hole = Rect(pixels.left, pixels.top, pixels.right, pixels.bottom)

            cropMask = CropMaskOverlay(this).apply {
                show(hole)
            }
            CaptureSessionService.bringOverlaysToFront()
            Log.d("CROP", "mask hole=$hole shown")
        } catch (e: Exception) {
            Log.e("CROP", "mask failed", e)
        }
    }

    private fun hideMask() {
        if (cropMask != null) {
            cropMask?.hide()
            cropMask = null
            Log.d("CROP", "mask hidden")
        }
    }

    private fun clearRecordingState() {
        recordingEngine = null
        recordingFile = null
        recordingProjection = null
        recordingKind = null
        recordingStartedAtEpochMs = 0L
        recordedStartedAtMs = 0L
        recordingTitle = ""
        recordingActive = false
        stoppingRecording = false
        activeCrop = null
        hideMask()
    }

    private var recordedStartedAtMs = 0L

    companion object {
        private const val CHANNEL_ID = "recording_session"
        private const val NOTIFICATION_ID = 4203
        private const val ACTION_START_RECORDING = "app.reelvocab.recording.START"
        private const val ACTION_PREPARE = "app.reelvocab.recording.PREPARE"
        private const val ACTION_PAUSE = "app.reelvocab.recording.PAUSE"
        private const val ACTION_RESUME = "app.reelvocab.recording.RESUME"
        private const val ACTION_STOP = "app.reelvocab.recording.STOP"
        private const val EXTRA_RECORD_MODE = "record_mode"
        private const val EXTRA_AUDIO_SOURCE = "audio_source"
        private const val EXTRA_LAUNCH_SOURCE = "launch_source"
        private const val EXTRA_RESULT_CODE = "result_code"
        private const val EXTRA_DATA = "projection_data"
        private const val REQUEST_PAUSE = 3
        private const val REQUEST_RESUME = 4
        private const val REQUEST_STOP = 2
        private const val REQUEST_OPEN = 5
        private const val COUNTDOWN_SECONDS = 5
        private const val COUNTDOWN_INTERVAL_MS = 1_000L

        private var startedAtMs = 0L

        fun getElapsedMs(context: Context): Long {
            val instance = activeInstance
            return instance?.getElapsedMs() ?: 0L
        }

        fun isPaused(context: Context): Boolean {
            val instance = activeInstance
            return instance?.recordingPaused ?: false
        }

        @Volatile private var activeInstance: RecordingService? = null

        // True once the MEDIA_PROJECTION foreground service is running, i.e. it is
        // safe for the Activity to call getMediaProjection() without a SecurityException.
        @Volatile var foregroundReady: Boolean = false

        fun prepare(context: Context) {
            DiagLog.log("RS.prepare: starting media-projection FGS before getMediaProjection")
            foregroundReady = false
            val intent = Intent(context, RecordingService::class.java).setAction(ACTION_PREPARE)
            ContextCompat.startForegroundService(context, intent)
        }

        fun start(
            context: Context,
            resultCode: Int,
            data: Intent?,
            mode: String,
            audioSource: AudioSourceMode,
            launchSource: CaptureLaunchSource,
            crop: android.graphics.RectF? = null,
        ) {
            val caller = Throwable().stackTrace.getOrNull(1)?.let { "${it.className}.${it.methodName}:${it.lineNumber}" } ?: "unknown"
            DiagLog.log("RS.start called by $caller")
            val intent = Intent(context, RecordingService::class.java)
                .setAction(ACTION_START_RECORDING)
                .putExtra(EXTRA_RESULT_CODE, resultCode)
                .putExtra(EXTRA_RECORD_MODE, mode)
                .putExtra(EXTRA_AUDIO_SOURCE, audioSource.storage)
                .putExtra(EXTRA_LAUNCH_SOURCE, launchSource.storage)
                .putCropRect(crop)
            if (data != null) intent.putExtra(EXTRA_DATA, data)
            DiagLog.log("RS.start: about to call startForegroundService")
            ContextCompat.startForegroundService(context, intent)
        }

        fun pause(context: Context) {
            context.startService(Intent(context, RecordingService::class.java).setAction(ACTION_PAUSE))
        }

        fun resume(context: Context) {
            context.startService(Intent(context, RecordingService::class.java).setAction(ACTION_RESUME))
        }

        fun stop(context: Context) {
            context.startService(Intent(context, RecordingService::class.java).setAction(ACTION_STOP))
        }
    }

}
