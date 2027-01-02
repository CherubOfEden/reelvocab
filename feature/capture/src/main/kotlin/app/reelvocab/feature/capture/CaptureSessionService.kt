package app.reelvocab.feature.capture

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.hardware.display.DisplayManager
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.util.Log
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.compose.ui.graphics.toArgb
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import app.reelvocab.core.designsystem.theme.ReelThemeRuntime
import app.reelvocab.core.domain.model.MediaVaultRepository
import app.reelvocab.core.domain.model.VaultItem
import app.reelvocab.core.domain.model.VaultKind
import app.reelvocab.core.common.DiagLog
import app.reelvocab.core.data.bubble.BubbleState
import app.reelvocab.core.data.bubble.BubbleStateManager
import app.reelvocab.core.data.bubble.BubbleSettings
import app.reelvocab.core.data.bubble.BubbleTap
import app.reelvocab.core.data.bubble.CaptureMode
import app.reelvocab.core.data.bubble.MenuGroup
import app.reelvocab.core.data.bubble.TapAction
import app.reelvocab.core.data.bubble.groupCaptureModes
import app.reelvocab.core.data.bubble.isOverTarget
import app.reelvocab.core.data.bubble.parseMenuModes
import app.reelvocab.core.data.bubble.resolveTapAction
import dagger.hilt.android.AndroidEntryPoint
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import app.reelvocab.feature.capture.OverlayOwner
import app.reelvocab.feature.capture.ReeliBubbleView
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Helper object to provide intent flags for capture-related activities launched from services.
 * These flags help prevent picture-in-picture entry and other unwanted behavior when
 * the service launches activity over a playing video.
 */
object CaptureLaunch {
    /**
     * Intent flags to apply when launching capture activities from a service.
     * FLAG_ACTIVITY_NO_USER_ACTION prevents the activity from being started by the user,
     * which helps avoid triggering picture-in-picture.
     * FLAG_ACTIVITY_NO_ANIMATION prevents activity animations (avoids visual glitches).
     * FLAG_ACTIVITY_NEW_TASK is required when starting from a service context.
     */
    val intentFlags: Int get() = Intent.FLAG_ACTIVITY_NO_USER_ACTION or Intent.FLAG_ACTIVITY_NO_ANIMATION or Intent.FLAG_ACTIVITY_NEW_TASK
    
    fun logLaunch(activityName: String, context: Context) {
        Log.d("CaptureLaunch", "Launching $activityName from service with flags=$intentFlags")
        DiagLog.log("CaptureLaunch: launching $activityName with flags=$intentFlags")
    }
}

@AndroidEntryPoint
class CaptureSessionService : Service() {
    interface ForegroundServiceStarter {
        fun startForeground(id: Int, notification: android.app.Notification, type: Int)
    }

    @Inject lateinit var vault: MediaVaultRepository

    private val stateManager = BubbleStateManager()
    private var idleTimerJob: kotlinx.coroutines.Job? = null
    @Volatile private var isActiveUse = false

    private val bubblePrefsListener =
        android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (CapturePreferences.isSleepTimerKey(key)) {
                handler.post {
                    if (stateManager.state == BubbleState.Awake && !isActiveUse) {
                        // Cancel the old timer and restart with the new value.
                        startIdleTimer()
                    }
                }
            }
        }
    
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var windowManager: WindowManager
    private var pill: View? = null
    private var pillOwner: OverlayOwner? = null
    private var reeliBubble: ReeliBubbleView? = null
    private var projection: MediaProjection? = null
    private var ghosting = false
    @Volatile private var recordingActive = false
    private var pillPosition = Pair(0, 0)
    private var session: app.reelvocab.feature.capture.session.CaptureSession? = null
    private var pauseBar: View? = null
    private var wakeLock: android.os.PowerManager.WakeLock? = null
    private var cancelTarget: View? = null
    private var cancelTargetParams: WindowManager.LayoutParams? = null
    private var cancelMode = false
    private var cancelMagnetized = false
    private var longPressRunnable: Runnable? = null

    private fun acquireWakeLock() {
        if (wakeLock == null) {
            val pm = getSystemService(Context.POWER_SERVICE) as android.os.PowerManager
            wakeLock = pm.newWakeLock(android.os.PowerManager.SCREEN_BRIGHT_WAKE_LOCK or android.os.PowerManager.ACQUIRE_CAUSES_WAKEUP, "ReelVocab:CaptureService")
        }
        wakeLock?.acquire(10 * 60 * 1000L /* 10 minutes */)
    }

    private fun startIdleTimer() {
        idleTimerJob?.cancel()
        idleTimerJob = null
        // Only count down while the bubble is awake and not being used/recording.
        if (stateManager.state != BubbleState.Awake || isActiveUse || recordingActive) return
        val settings = CapturePreferences.bubbleSettings(this)
        if (settings.autoSleepSeconds > 0) {
            idleTimerJob = scope.launch {
                delay(settings.autoSleepSeconds * 1000L)
                transitionToSleeping()
            }
        }
    }

    private fun setActiveUse(active: Boolean) {
        isActiveUse = active
        handler.post {
            if (active) {
                idleTimerJob?.cancel()
                idleTimerJob = null
            } else {
                startIdleTimer()
            }
        }
    }

    private fun transitionToSleeping() {
        // Never sleep while a capture or recording is in progress.
        if (isActiveUse || recordingActive) return
        if (stateManager.state == BubbleState.Awake) {
            stateManager.transitionToSleeping()
            reeliBubble?.showSleep()
            val settings = CapturePreferences.bubbleSettings(this)
            // ViewPropertyAnimator must run on the main looper.
            handler.post {
                pill?.animate()?.alpha(settings.sleepOpacity)?.setDuration(200)?.start()
                removeModeMenu()
            }
        }
    }

    private fun transitionToAwake() {
        if (stateManager.state == BubbleState.Sleeping) {
            stateManager.transitionToAwake()
            reeliBubble?.showIdle()
            // ViewPropertyAnimator must run on the main looper.
            handler.post {
                pill?.animate()?.alpha(1.0f)?.setDuration(200)?.start()
            }
            startIdleTimer()
        }
    }

    private fun loadWatermarkBitmap(path: String): android.graphics.Bitmap? {
        if (path.isBlank()) return null
        return runCatching {
            val file = File(path)
            if (!file.exists()) return@runCatching null
            android.graphics.BitmapFactory.decodeFile(file.absolutePath)
        }.getOrNull()
    }

    private fun balanceTextIntoLines(text: String, numLines: Int): String {
        val words = text.split("\\s+".toRegex()).filter { it.isNotBlank() }
        if (numLines <= 1 || words.size <= 1) return text
        val lines = mutableListOf<MutableList<String>>()
        for (i in 0 until numLines) lines.add(mutableListOf())
        
        val wordsPerLine = kotlin.math.ceil(words.size.toFloat() / numLines).toInt()
        var currentLine = 0
        for ((index, word) in words.withIndex()) {
            if (index > 0 && index % wordsPerLine == 0 && currentLine < numLines - 1) {
                currentLine++
            }
            lines[currentLine].add(word)
        }
        return lines.filter { it.isNotEmpty() }.joinToString("\n") { it.joinToString(" ") }
    }

    private fun setGhostMode(enabled: Boolean) {
        // Update state flags before touching the view so the sleep-timer state can
        // never drift out of sync with the recording state (e.g. if pill is null).
        ghosting = enabled
        val settings = CapturePreferences.bubbleSettings(this)
        
        if (enabled) {
            // The bubble just became the faint "recording" ghost bubble, i.e. a
            // video/audio recording is now active. Kill the idle/sleep timer now.
            recordingActive = true
            setActiveUse(true)
            val recOpacity = settings.recordingOpacity
            val watermark = settings.watermarkMode
            val text = settings.watermarkText
            Log.e("BUBBLE_DEBUG", "Recording appearance: opacity=$recOpacity, watermark=$watermark, text=$text")
        }
        val view = pill ?: return
        val opacity = if (enabled) settings.recordingOpacity else 1.0f
        view.alpha = opacity
        
        val iconView = view.findViewById<android.widget.ImageView>(R.id.bubble_icon)
        val textView = view.findViewById<android.widget.TextView>(R.id.bubble_text)
        val imageView = view.findViewById<android.widget.ImageView>(R.id.bubble_image)
        val density = resources.displayMetrics.density
        val defaultSize = (PILL_SIZE_DP * density).toInt()
        val params = view.layoutParams as WindowManager.LayoutParams
        
        if (enabled && settings.watermarkMode == "text") {
            iconView.visibility = View.GONE
            imageView.visibility = View.GONE
            view.clipToOutline = false
            textView.visibility = View.VISIBLE
            textView.textSize = settings.watermarkFontSize
            
            // Set text alignment
            textView.gravity = when (settings.watermarkTextAlign) {
                "left" -> Gravity.START
                "right" -> Gravity.END
                else -> Gravity.CENTER
            }
            
            val rawText = settings.watermarkText
            val displayText = balanceTextIntoLines(rawText, settings.watermarkLines)
            textView.text = displayText
            
            val paint = textView.paint
            paint.textSize = settings.watermarkFontSize * density
            
            val lines = displayText.split("\n")
            val maxLineWidth = lines.maxOf { paint.measureText(it) }
            val lineHeight = paint.textSize * 1.2f
            val totalHeight = lineHeight * lines.size
            
            val horizontalPadding = (20 * density).toInt()
            val verticalPadding = (16 * density).toInt()
            
            if (settings.watermarkLayoutMode == "stacked") {
                // Perfect circle with 1:1 aspect ratio, increasing size to fit text
                val contentDimension = kotlin.math.max(maxLineWidth, totalHeight)
                val circleSize = (contentDimension + horizontalPadding * 2).toInt().coerceAtLeast(defaultSize)
                
                params.width = circleSize
                params.height = circleSize
                
                (view.background as? GradientDrawable)?.apply {
                    shape = GradientDrawable.OVAL
                    if (settings.bubbleBorderSize > 0f) {
                        setStroke((settings.bubbleBorderSize * density).roundToInt().coerceAtLeast(1), ReelThemeRuntime.colors.actionFill.toArgb())
                    } else {
                        setStroke(0, android.graphics.Color.TRANSPARENT)
                    }
                }
            } else {
                // Linear / multi-line capsule/rectangle matching wrapped text exactly
                val rectWidth = (maxLineWidth + horizontalPadding * 2).toInt().coerceAtLeast(defaultSize)
                val rectHeight = (totalHeight + verticalPadding * 2).toInt().coerceAtLeast(defaultSize)
                
                params.width = rectWidth
                params.height = rectHeight
                
                (view.background as? GradientDrawable)?.apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = rectHeight / 2f
                    if (settings.bubbleBorderSize > 0f) {
                        setStroke((settings.bubbleBorderSize * density).roundToInt().coerceAtLeast(1), ReelThemeRuntime.colors.actionFill.toArgb())
                    } else {
                        setStroke(0, android.graphics.Color.TRANSPARENT)
                    }
                }
            }
        } else if (enabled && settings.watermarkMode == "image") {
            iconView.visibility = View.GONE
            textView.visibility = View.GONE
            
            val bitmap = loadWatermarkBitmap(settings.watermarkImageUri)
            val sizePx = (settings.watermarkImageSize * density).roundToInt().coerceAtLeast(defaultSize)
            params.width = sizePx
            params.height = sizePx
            
            if (bitmap != null) {
                imageView.layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    Gravity.CENTER,
                )
                imageView.setImageBitmap(bitmap)
                imageView.visibility = View.VISIBLE
                view.clipToOutline = true
            } else {
                imageView.visibility = View.GONE
                iconView.visibility = View.VISIBLE
                view.clipToOutline = false
            }
            
            (view.background as? GradientDrawable)?.apply {
                shape = GradientDrawable.OVAL
                if (settings.bubbleBorderSize > 0f) {
                    setStroke((settings.bubbleBorderSize * density).roundToInt().coerceAtLeast(1), ReelThemeRuntime.colors.actionFill.toArgb())
                } else {
                    setStroke(0, android.graphics.Color.TRANSPARENT)
                }
            }
        } else {
            iconView.visibility = View.VISIBLE
            textView.visibility = View.GONE
            imageView.visibility = View.GONE
            view.clipToOutline = false
            
            params.width = defaultSize
            params.height = defaultSize
            
            (view.background as? GradientDrawable)?.apply {
                shape = GradientDrawable.OVAL
                if (settings.bubbleBorderSize > 0f) {
                    setStroke((settings.bubbleBorderSize * density).roundToInt().coerceAtLeast(1), ReelThemeRuntime.colors.actionFill.toArgb())
                } else {
                    setStroke(0, android.graphics.Color.TRANSPARENT)
                }
            }
        }
        
        if (enabled) {
            params.flags = params.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
        } else {
            params.flags = params.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL.inv()
        }
        windowManager.updateViewLayout(view, params)
        
        if (enabled) {
            pillPosition = Pair(params.x, params.y)
        }
    }
    private var capturing = false
    private var modeMenu: View? = null
    private var captureGeneration = 0L
    private var captureRetries = 0
    private var wordConsentInFlight = false
    private var pendingWordMode: WordCaptureMode? = null
    private var pendingCapture: PendingCapture? = null
    @Volatile private var isRecordingModeCrop = false

    private val handler = Handler(Looper.getMainLooper())
    private var pauseBarHandler: Handler? = null
    private var pauseBarDurationRunnable: Runnable? = null
    private val consentTimeout = Runnable {
        wordConsentInFlight = false
    }

    private data class PendingCapture(
        val crop: android.graphics.RectF?,
        val delayMs: Long,
    )

    override fun onCreate() {
        super.onCreate()
        activeInstance = this
        windowManager = getSystemService(WindowManager::class.java)
        setRunning(true)
        BubbleTileService.refreshTile(this)
        createChannel()
        CapturePreferences.registerBubbleListener(this, bubblePrefsListener)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START_PILL -> {
                startPillForeground()
                if (!ensurePill()) stopEverything()
                // If permission was granted at bubble-on time, start the session
                if (MediaProjectionTokenHolder.hasToken()) {
                    startSession(MediaProjectionTokenHolder.resultCode, MediaProjectionTokenHolder.data!!)
                }
            }

            ACTION_START_SESSION -> {
                val intentData = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(EXTRA_DATA, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra<Intent>(EXTRA_DATA)
                }
                // Use MediaProjectionTokenHolder as fallback if intent extra is null (IPC survival issue)
                val resultCode = if (intentData == null && MediaProjectionTokenHolder.hasToken()) {
                    MediaProjectionTokenHolder.resultCode
                } else {
                    intent.getIntExtra(EXTRA_RESULT_CODE, 0)
                }
                val data = if (intentData == null && MediaProjectionTokenHolder.hasToken()) {
                    MediaProjectionTokenHolder.data
                } else {
                    intentData
                }
                val captureNow = intent.getBooleanExtra(EXTRA_CAPTURE_NOW, false)
                val crop = intent.readCropRect()
                if (data == null) {
                    stopEverything()
                } else {
                    startSession(resultCode, data)
                    if (!ensurePill()) {
                        stopEverything()
                        return START_NOT_STICKY
                    }
                    if (captureNow) captureFrame(crop, CAPTURE_DELAY_MS)
                }
            }

            ACTION_CAPTURE -> startWordCapture()

            ACTION_CROP_STARTED -> {
                // A capture/crop flow is active; pause the sleep countdown.
                setActiveUse(true)
                // Don't hide pill in recording mode - it will show ghost bubble later
                if (!isRecordingModeCrop) {
                    Log.e("BUBBLE_DEBUG", "bubble visibility -> ${View.GONE}", Throwable())
                    pill?.visibility = View.GONE
                }
                modeMenu?.visibility = View.GONE
            }

            ACTION_CROP_CANCELLED -> restoreOverlays()

            ACTION_RECORDING_STARTED -> {
                cancelCapture()
                releaseProjection()
                removeModeMenu(animate = false)
                setGhostMode(true)
                // Recording is now in progress; pause the sleep countdown.
                setActiveUse(true)
                reeliBubble?.showListening()
            }

            ACTION_RECORDING_STOPPED -> {
                removeModeMenu()
                removePauseBar()
                setGhostMode(false)
                // Recording has ended; the bubble can sleep again.
                recordingActive = false
                if (isRunning && pill == null) ensurePill()
                // Bubble is awake again after recording; resume the idle timer.
                setActiveUse(false)
                reeliBubble?.showIdle()
            }

            ACTION_RELEASE_CAPTURE -> releaseCaptureSession()

            ACTION_WORD_CONSENT_FINISHED -> wordConsentInFlight = false

            ACTION_STOP -> stopEverything()
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        Log.e("BUBBLE_DEBUG", "SERVICE onDestroy", Throwable())
        Log.e("CAPTURE_DEBUG", "SERVICE DESTROYED")
        if (activeInstance === this) activeInstance = null
        CapturePreferences.unregisterBubbleListener(this, bubblePrefsListener)
        cancelCapture()
        session?.release(app.reelvocab.feature.capture.session.ReleaseReason.ServiceDestroyed)
        session = null
        releaseProjection()
        removePill()
        removeModeMenu(animate = false)
        scope.cancel()
        setRunning(false)
        BubbleTileService.refreshTile(this)
        super.onDestroy()
    }

    private fun startPillForeground() {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, buildNotification(), type)
    }

    private fun startCaptureForeground() {
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            buildNotification(),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION,
        )
    }

    private fun createChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.capture_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        )
        channel.description = getString(R.string.capture_channel_description)
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, CaptureSessionService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.capture_notification_title))
            .setContentText(getString(R.string.capture_notification_text))
            .setSmallIcon(R.drawable.ic_capture_pill)
            .setOngoing(true)
            .setSilent(true)
            .addAction(0, getString(R.string.capture_stop), stopIntent)
            .build()
    }

    private fun ensurePill(): Boolean {
        if (pill != null) return true
        if (!Settings.canDrawOverlays(this)) return false

        val density = resources.displayMetrics.density
        val size = (PILL_SIZE_DP * density).roundToInt()
        val margin = (PILL_MARGIN_DP * density).roundToInt()

        val settings = CapturePreferences.bubbleSettings(this)
        val pillFrame = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(ReelThemeRuntime.colors.base.toArgb())
                if (settings.bubbleBorderSize > 0f) {
                    setStroke((settings.bubbleBorderSize * density).roundToInt().coerceAtLeast(1), ReelThemeRuntime.colors.actionFill.toArgb())
                } else {
                    setStroke(0, android.graphics.Color.TRANSPARENT)
                }
            }
            elevation = 10f * density
            contentDescription = getString(R.string.capture_pill_description)
        }
        pillFrameOwner = OverlayOwner()
        pillFrameOwner?.let { owner ->
            setViewTreeLifecycleOwner(pillFrame, owner)
            setViewTreeSavedStateRegistryOwner(pillFrame, owner)
            owner.start()
        }
        pillFrame.alpha = if (ghosting) CapturePreferences.ghostOpacity(this) else 1.0f
        val iconSize = (PILL_ICON_DP * density).roundToInt()
        reeliBubble = ReeliBubbleView(this).apply {
            id = R.id.bubble_icon
            layoutParams = FrameLayout.LayoutParams(
                iconSize,
                iconSize,
                Gravity.CENTER,
            )
        }
        pillFrame.addView(reeliBubble)
        pillFrame.addView(
            TextView(this).apply {
                id = R.id.bubble_text
                visibility = View.GONE
                textSize = 12f
                setTextColor(ReelThemeRuntime.colors.textPrimary.toArgb())
                typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
                setShadowLayer(4f, 0f, 1f, ReelThemeRuntime.colors.overlayDark.toArgb())
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    Gravity.CENTER,
                )
            },
        )
        pillFrame.addView(
            ImageView(this).apply {
                id = R.id.bubble_image
                visibility = View.GONE
                scaleType = ImageView.ScaleType.CENTER_CROP
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    Gravity.CENTER,
                )
            },
        )

        val savedPos = CapturePreferences.bubblePosition(this)
        val params = WindowManager.LayoutParams(
            size,
            size,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            if (savedPos != null) {
                x = savedPos.first
                y = savedPos.second
            } else {
                x = resources.displayMetrics.widthPixels - size - margin
                y = resources.displayMetrics.heightPixels / 3
            }
        }

        attachGestures(pillFrame, params, margin)
        runCatching { windowManager.addView(pillFrame, params) }.onSuccess { 
            pill = pillFrame
            Log.e("BUBBLE_DEBUG", "ADDING bubble view", Throwable())
            // Prepare the (hidden) drag-to-cancel target alongside the bubble.
            ensureCancelTarget()
            // Start the idle timer for the freshly shown (awake) bubble.
            startIdleTimer()
        }
        return pill != null
    }

    private fun attachGestures(
        view: View,
        params: WindowManager.LayoutParams,
        margin: Int,
    ) {
        val gestures = GestureDetector(
            this,
            object : GestureDetector.SimpleOnGestureListener() {
                override fun onDown(e: MotionEvent): Boolean = true
                override fun onSingleTapUp(e: MotionEvent): Boolean {
                    val settings = CapturePreferences.bubbleSettings(this@CaptureSessionService)
                    val action = resolveTapAction(
                        bubbleTapSetting = BubbleTap.fromStorage(settings.bubbleTap),
                        defaultMode = CaptureMode.fromStorage(settings.defaultMode) ?: CaptureMode.SmartCopy,
                        bubbleState = when {
                            stateManager.state == BubbleState.Sleeping -> BubbleState.Sleeping
                            ghosting -> BubbleState.Recording
                            else -> BubbleState.Awake
                        },
                    )
                    when (action) {
                        TapAction.DoNothing -> Unit
                        is TapAction.LaunchMode -> {
                            startIdleTimer()
                            removeModeMenu(animate = false)
                            launchCaptureMode(action.mode)
                        }
                        TapAction.OpenMenu -> {
                            startIdleTimer()
                            showModeMenu()
                        }
                    }
                    return true
                }

                override fun onDoubleTap(e: MotionEvent): Boolean {
                    if (stateManager.state == BubbleState.Sleeping) {
                        transitionToAwake()
                        return true
                    }
                    if (ghosting) {
                        // Double tap pauses recording
                        val viber = getSystemService(android.os.Vibrator::class.java)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            viber?.vibrate(android.os.VibrationEffect.createOneShot(50L, android.os.VibrationEffect.DEFAULT_AMPLITUDE))
                        } else {
                            @Suppress("DEPRECATION")
                            viber?.vibrate(50L)
                        }
                        RecordingService.pause(this@CaptureSessionService)
                        showPauseBar()
                        return true
                    }
                    return false
                }
            },
        )
        val slop = android.view.ViewConfiguration.get(this).scaledTouchSlop
        var startX = 0
        var startY = 0
        var downX = 0f
        var downY = 0f
        var dragging = false

        view.setOnTouchListener { v, event ->
            gestures.onTouchEvent(event)
            if (ghosting || stateManager.state == BubbleState.Sleeping) {
                if (stateManager.state == BubbleState.Sleeping && event.actionMasked == MotionEvent.ACTION_DOWN) {
                    // Let gestures (double tap) process
                } else if (stateManager.state == BubbleState.Sleeping) {
                    return@setOnTouchListener false
                }
            }
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    if (ghosting || stateManager.state == BubbleState.Sleeping) return@setOnTouchListener false
                    // Any touch on an awake bubble restarts the idle timer.
                    startIdleTimer()
                    startX = params.x
                    startY = params.y
                    downX = event.rawX
                    downY = event.rawY
                    dragging = false
                    cancelMode = false
                    cancelMagnetized = false
                    // Long-press -> drag-to-cancel mode.
                    val lp = Runnable {
                        longPressRunnable = null
                        if (ghosting || stateManager.state != BubbleState.Awake || cancelMode) return@Runnable
                        cancelMode = true
                        cancelMagnetized = false
                        dragging = false
                        // Cancel mode is active use; keep the bubble awake.
                        setActiveUse(true)
                        hapticTick()
                        removeModeMenu(animate = false)
                        showCancelTarget()
                    }
                    longPressRunnable = lp
                    handler.postDelayed(lp, LONG_PRESS_MS)
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    if (ghosting || stateManager.state == BubbleState.Sleeping) return@setOnTouchListener false
                    val dx = event.rawX - downX
                    val dy = event.rawY - downY
                    if (cancelMode) {
                        // Drag-to-cancel: bubble follows the finger continuously.
                        params.x = (startX + dx).roundToInt()
                        params.y = (startY + dy).roundToInt()
                        windowManager.updateViewLayout(v, params)
                        updateCancelMagnet(v, params)
                    } else {
                        if (!dragging && (abs(dx) > slop || abs(dy) > slop)) {
                            // Moved before the long-press fired: treat as a drag.
                            cancelLongPress()
                            dragging = true
                        }
                        if (dragging) {
                            params.x = (startX + dx).roundToInt()
                            params.y = (startY + dy).roundToInt()
                            windowManager.updateViewLayout(v, params)
                        }
                    }
                    true
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    cancelLongPress()
                    if (cancelMode) {
                        finishCancelMode(v, params)
                        return@setOnTouchListener true
                    }
                    if (ghosting) return@setOnTouchListener false
                    if (dragging) {
                        val metrics = resources.displayMetrics
                        params.x = if (params.x + v.width / 2 < metrics.widthPixels / 2) {
                            margin
                        } else {
                            metrics.widthPixels - v.width - margin
                        }
                        params.y = params.y.coerceIn(0, metrics.heightPixels - v.height)
                        windowManager.updateViewLayout(v, params)
                        CapturePreferences.setBubblePosition(this, params.x, params.y)
                        // Dragging counts as interaction; restart the idle timer.
                        startIdleTimer()
                    }
                    dragging
                }

                else -> false
            }
        }
    }

    private fun cancelLongPress() {
        longPressRunnable?.let { handler.removeCallbacks(it) }
        longPressRunnable = null
    }

    private fun hapticTick() {
        val viber = getSystemService(android.os.Vibrator::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            viber?.vibrate(android.os.VibrationEffect.createOneShot(30L, android.os.VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            viber?.vibrate(30L)
        }
    }

    private fun showCancelTarget() {
        ensureCancelTarget()
        val target = cancelTarget ?: return
        target.scaleX = 1f
        target.scaleY = 1f
        target.visibility = View.VISIBLE
        target.animate()?.cancel()
        target.animate()?.alpha(1f)?.setDuration(150L)?.start()
    }

    private fun hideCancelTarget() {
        val target = cancelTarget ?: return
        target.animate()?.cancel()
        target.animate()?.alpha(0f)?.setDuration(150L)?.withEndAction {
            if (!cancelMode) target.visibility = View.GONE
        }?.start()
    }

    /** Scales the target while the bubble is magnetized over it. */
    private fun updateCancelMagnet(view: View, params: WindowManager.LayoutParams) {
        val target = cancelTarget ?: return
        val targetParams = cancelTargetParams ?: return
        val density = resources.displayMetrics.density
        val radius = CANCEL_TARGET_RADIUS_DP * density
        val bubbleCx = params.x + view.width / 2f
        val bubbleCy = params.y + view.height / 2f
        val targetCx = targetParams.x + target.width / 2f
        val targetCy = targetParams.y + target.height / 2f
        val over = isOverTarget(bubbleCx, bubbleCy, targetCx, targetCy, radius)
        if (over) {
            // Magnetize: snap the bubble center onto the target center.
            params.x = (targetCx - view.width / 2f).roundToInt()
            params.y = (targetCy - view.height / 2f).roundToInt()
            windowManager.updateViewLayout(view, params)
        }
        if (over != cancelMagnetized) {
            cancelMagnetized = over
            val scale = if (over) CANCEL_TARGET_ACTIVE_SCALE else 1f
            target.animate()?.scaleX(scale)?.scaleY(scale)?.setDuration(120L)?.start()
        }
    }

    private fun finishCancelMode(view: View, params: WindowManager.LayoutParams) {
        val target = cancelTarget
        val targetParams = cancelTargetParams
        val overTarget = if (target != null && targetParams != null) {
            val density = resources.displayMetrics.density
            val radius = CANCEL_TARGET_RADIUS_DP * density
            val bubbleCx = params.x + view.width / 2f
            val bubbleCy = params.y + view.height / 2f
            val targetCx = targetParams.x + target.width / 2f
            val targetCy = targetParams.y + target.height / 2f
            isOverTarget(bubbleCx, bubbleCy, targetCx, targetCy, radius)
        } else {
            false
        }
        cancelMode = false
        cancelMagnetized = false
        hideCancelTarget()
        if (overTarget) {
            turnBubbleOff()
            return
        }
        // Not over the target: drop the bubble where released; it stays awake.
        val metrics = resources.displayMetrics
        params.y = params.y.coerceIn(0, metrics.heightPixels - view.height)
        windowManager.updateViewLayout(view, params)
        CapturePreferences.setBubblePosition(this, params.x, params.y)
        // Leaving cancel mode ends active use; restart the sleep countdown.
        setActiveUse(false)
    }

    private fun turnBubbleOff() {
        val message = getString(R.string.bubble_off_toast)
        runCatching {
            session?.release(app.reelvocab.feature.capture.session.ReleaseReason.BubbleOff)
        }
        session = null
        cancelMode = false
        cancelMagnetized = false
        removePill()
        stopEverything()
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    private fun showPauseBar() {
        removePauseBar()
        removePauseBarHandler()
        val pillView = pill ?: return
        val pillParams = pillView.layoutParams as WindowManager.LayoutParams
        val density = resources.displayMetrics.density
        
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                setColor(ReelThemeRuntime.colors.base.toArgb())
                setStroke((1f * density).roundToInt().coerceAtLeast(1), ReelThemeRuntime.colors.accent.toArgb())
            }
            setPadding((12 * density).toInt(), (6 * density).toInt(), (12 * density).toInt(), (6 * density).toInt())
            elevation = 12f * density
            gravity = Gravity.CENTER_VERTICAL
        }

        // Duration display
        val durationText = TextView(this).apply {
            setTextColor(ReelThemeRuntime.colors.textPrimary.toArgb())
            textSize = 14f
            text = formatDuration(RecordingService.getElapsedMs(this@CaptureSessionService))
            setPadding(0, 0, (8 * density).toInt(), 0)
        }
        bar.addView(durationText)
        
        // Start duration updates only if not paused
        if (!RecordingService.isPaused(this)) {
            val durationHandler = Handler(Looper.getMainLooper())
            val durationRunnable = object : Runnable {
                override fun run() {
                    val elapsed = RecordingService.getElapsedMs(this@CaptureSessionService)
                    android.util.Log.d("TIMER", "Pause bar ticker tick, elapsed=$elapsed, isPaused=${RecordingService.isPaused(this@CaptureSessionService)}")
                    durationText.text = formatDuration(elapsed)
                    durationHandler.postDelayed(this, 1000L)
                }
            }
            durationHandler.post(durationRunnable)
            pauseBarHandler = durationHandler
            pauseBarDurationRunnable = durationRunnable
        }

        fun button(iconRes: Int, text: String, action: () -> Unit) {
            val btn = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding((12 * density).toInt(), (8 * density).toInt(), (12 * density).toInt(), (8 * density).toInt())
                setOnClickListener { action() }
                gravity = Gravity.CENTER
            }
            btn.addView(ImageView(this).apply {
                setImageResource(iconRes)
                setColorFilter(ReelThemeRuntime.colors.accent.toArgb())
                layoutParams = LinearLayout.LayoutParams((18 * density).toInt(), (18 * density).toInt())
            })
            btn.addView(TextView(this).apply {
                this.text = text
                setTextColor(ReelThemeRuntime.colors.textPrimary.toArgb())
                textSize = 14f
                setPadding((8 * density).toInt(), 0, 0, 0)
            })
            bar.addView(btn)
        }

        button(android.R.drawable.ic_media_play, getString(R.string.recording_resume)) {
            removePauseBar()
            // Resume with delay per requirements
            val viber = getSystemService(android.os.Vibrator::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                viber?.vibrate(android.os.VibrationEffect.createOneShot(50L, android.os.VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                viber?.vibrate(50L)
            }
            handler.postDelayed({
                RecordingService.resume(this)
                setGhostMode(true)
            }, CapturePreferences.resumeDelayMs(this))
        }

        button(android.R.drawable.ic_menu_close_clear_cancel, getString(R.string.capture_stop)) {
            removePauseBar()
            RecordingService.stop(this)
            setGhostMode(false)
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            val metrics = resources.displayMetrics
            val barWidthEstimate = (180 * density).toInt()
            val pillSize = (PILL_SIZE_DP * density).toInt()
            val margin = (PILL_MARGIN_DP * density).toInt()
            
            if (pillParams.x + pillSize / 2 < metrics.widthPixels / 2) {
                // Pill is on the left
                x = pillParams.x + pillSize + margin
            } else {
                // Pill is on the right
                x = pillParams.x - barWidthEstimate - margin
            }
            y = pillParams.y + (pillSize / 2) - (40 * density / 2).toInt()
        }

        runCatching { 
            windowManager.addView(bar, params)
            pauseBar = bar
            // Also restore pill visibility when paused
            setGhostMode(false)
        }
    }

    private fun removePauseBar() {
        val bar = pauseBar ?: return
        pauseBar = null
        runCatching { windowManager.removeViewImmediate(bar) }
        removePauseBarHandler()
    }

    private fun removePauseBarHandler() {
        pauseBarHandler?.removeCallbacksAndMessages(null)
        pauseBarHandler = null
        pauseBarDurationRunnable = null
    }

    private fun startWordCapture() {
        val mode = CapturePreferences.wordCaptureMode(this)
        if (mode == WordCaptureMode.Ask) {
            showModeMenu()
        } else {
            requestWordCapture(mode)
        }
    }

    private fun requestWordCapture(mode: WordCaptureMode? = null) {
        reeliBubble?.showThinking()
        val now = System.currentTimeMillis()
        DiagLog.log("REQUEST_WORD_CAPTURE ENTER mode=$mode time=$now session=${session?.hashCode()}, valid=${session?.isProjectionValid()}, capturing=$capturing")
        Log.e("CAPTURE_DEBUG", "REQUEST_WORD_CAPTURE ENTER mode=$mode, capturing=$capturing, session=$session")
        removeModeMenu()
        val captureMode = mode ?: CapturePreferences.wordCaptureMode(this)
            .takeUnless { it == WordCaptureMode.Ask }
            ?: WordCaptureMode.GuidedLines
        
        val state = when {
            session?.isProjectionValid() == true -> CaptureSessionState.Ready
            session == null -> CaptureSessionState.Idle
            else -> CaptureSessionState.Invalid
        }
        
        val decision = captureEntryDecision(
            state = state,
            hasValidSession = session?.isProjectionValid() == true,
            mode = captureMode,
            gateInFlight = capturing,
            askInFlight = wordConsentInFlight,
            policy = CapturePreferences.permissionPolicy(this)
        )
        
        when (decision) {
            is CaptureEntryAction.Capture -> {
                setActiveUse(true)
                pendingWordMode = captureMode
                DiagLog.log("CAPTURE_FRAME_ENTRY time=$now")
                captureFrame()
            }
            CaptureEntryAction.AskPermissionThenCapture -> {
                setActiveUse(true)
                pendingWordMode = captureMode
                askForPermission()
            }
            CaptureEntryAction.WaitForPermission -> {
                setActiveUse(true)
                pendingWordMode = captureMode
                askForPermission()
            }
            CaptureEntryAction.IgnoreBusy -> {
                Log.e("CAPTURE_DEBUG", "Ignoring capture request, already in flight")
                DiagLog.log("SKIP: already busy")
            }
        }
    }

    private fun askForPermission() {
        Log.e("CAPTURE_DEBUG", "askForPermission()")
        wordConsentInFlight = true
        app.reelvocab.feature.capture.session.CapturePermissionResultHolder.setCallback { resultCode, data ->
            wordConsentInFlight = false
            if (resultCode == android.app.Activity.RESULT_OK && data != null) {
                startSession(this, resultCode, data, captureImmediately = true)
            } else {
                Toast.makeText(this, getString(R.string.capture_permission_refused), Toast.LENGTH_LONG).show()
                restoreOverlays()
            }
        }
        app.reelvocab.feature.capture.session.CapturePermissionActivity.requestPermission(this)
    }

    private fun openRecorder(mode: String) {
        removeModeMenu()
        // A recorder is being launched; pause the sleep countdown.
        setActiveUse(true)
        // Drop the word-capture projection before the recorder obtains its own fresh
        // consent, so the two flows never hold a MediaProjection at the same time.
        releaseProjection()
        val intent = CaptureActivity.recordIntent(
            context = this,
            mode = mode,
            launchSource = CaptureLaunchSource.Pip,
        ).addFlags(CaptureLaunch.intentFlags)
        CaptureLaunch.logLaunch("CaptureActivity", this)
        startActivity(intent)
    }

    private fun openCaptureSettings() {
        removeModeMenu()
        packageManager.getLaunchIntentForPackage(packageName)
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ?.putExtra("app.reelvocab.extra.OPEN_SETTINGS", true)
            ?.let { intent -> runCatching { startActivity(intent) } }
    }

    private fun captureModeLabelRes(mode: CaptureMode): Int = when (mode) {
        CaptureMode.SmartCopy -> R.string.capture_mode_smart_copy
        CaptureMode.SmartOk -> R.string.capture_mode_smart_ok
        CaptureMode.GuidedLines -> R.string.capture_mode_guided_lines
        CaptureMode.QuickWords -> R.string.capture_mode_quick_words
        CaptureMode.Video -> R.string.capture_mode_video
        CaptureMode.Audio -> R.string.capture_mode_audio
        CaptureMode.Dictionary -> R.string.capture_dictionary
        CaptureMode.CaptureSettings -> R.string.capture_settings
    }

    private fun launchCaptureMode(mode: CaptureMode) {
        when (mode) {
            CaptureMode.SmartCopy -> requestWordCapture(WordCaptureMode.SmartCopy)
            CaptureMode.SmartOk -> requestWordCapture(WordCaptureMode.SmartOk)
            CaptureMode.GuidedLines -> requestWordCapture(WordCaptureMode.GuidedLines)
            CaptureMode.QuickWords -> requestWordCapture(WordCaptureMode.QuickWords)
            CaptureMode.Video -> openRecorder(CaptureActivity.MODE_VIDEO)
            CaptureMode.Audio -> openRecorder(CaptureActivity.MODE_AUDIO)
            CaptureMode.Dictionary -> openQuickDictionary()
            CaptureMode.CaptureSettings -> openCaptureSettings()
        }
    }

    private fun openQuickDictionary() {
        val intent = Intent(this, QuickDictionaryActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION or Intent.FLAG_ACTIVITY_NO_USER_ACTION)
        }
        CaptureLaunch.logLaunch("QuickDictionaryActivity", this)
        startActivity(intent)
    }

    private fun showModeMenu() {
        removeModeMenu(animate = false)
        if (!Settings.canDrawOverlays(this)) return
        val density = resources.displayMetrics.density
        val menu = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 14f * density
                setColor(ReelThemeRuntime.colors.base.toArgb())
                setStroke((1f * density).roundToInt().coerceAtLeast(1), ReelThemeRuntime.colors.accentMuted.toArgb())
            }
            setPadding(
                (8 * density).toInt(),
                (8 * density).toInt(),
                (8 * density).toInt(),
                (8 * density).toInt(),
            )
            elevation = 10f * density
            isClickable = true
        }
        val settings = CapturePreferences.bubbleSettings(this)
        val defaultMode = CaptureMode.fromStorage(settings.defaultMode)
        fun section(title: String) {
            menu.addView(
                TextView(this).apply {
                    text = title
                    textSize = 10f
                    typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
                    setTextColor(ReelThemeRuntime.colors.textTertiary.toArgb())
                    letterSpacing = 0.12f
                    setPadding(
                        (18 * density).toInt(),
                        (10 * density).toInt(),
                        (18 * density).toInt(),
                        (4 * density).toInt(),
                    )
                },
            )
        }
        fun item(label: String, mode: CaptureMode? = null, action: () -> Unit) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(
                    (18 * density).toInt(),
                    (14 * density).toInt(),
                    (18 * density).toInt(),
                    (14 * density).toInt(),
                )
                setOnClickListener {
                    removeModeMenu(animate = false)
                    action()
                }
                addView(
                    TextView(context).apply {
                        text = label
                        textSize = 15f
                        typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
                        setTextColor(ReelThemeRuntime.colors.textPrimary.toArgb())
                        layoutParams = LinearLayout.LayoutParams(
                            0,
                            LinearLayout.LayoutParams.WRAP_CONTENT,
                            1f,
                        )
                    },
                )
                if (mode != null && mode == defaultMode) {
                    addView(
                        View(context).apply {
                            background = GradientDrawable().apply {
                                shape = GradientDrawable.OVAL
                                setColor(ReelThemeRuntime.colors.gold.toArgb())
                            }
                            layoutParams = LinearLayout.LayoutParams(
                                (6 * density).toInt(),
                                (6 * density).toInt(),
                            ).apply {
                                marginStart = (8 * density).toInt()
                            }
                        },
                    )
                }
            }
            menu.addView(row)
        }
        val groupedModes = groupCaptureModes(parseMenuModes(settings.menuModes))
        val sectionLabels = mapOf(
            MenuGroup.Words to R.string.capture_menu_words,
            MenuGroup.Record to R.string.capture_menu_record,
            MenuGroup.More to R.string.capture_menu_more,
        )
        MenuGroup.entries.forEach { group ->
            val modes = groupedModes[group].orEmpty()
            val hasSleep = group == MenuGroup.More
            if (modes.isEmpty() && !hasSleep) return@forEach
            section(getString(sectionLabels.getValue(group)))
            modes.forEach { mode ->
                item(getString(captureModeLabelRes(mode)), mode) {
                    launchCaptureMode(mode)
                }
            }
            if (hasSleep) {
                item(getString(R.string.capture_sleep)) { transitionToSleeping() }
            }
        }

        val bounds = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            windowManager.currentWindowMetrics.bounds
        } else {
            android.graphics.Rect(
                0,
                0,
                resources.displayMetrics.widthPixels,
                resources.displayMetrics.heightPixels,
            )
        }
        val insets = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            windowManager.currentWindowMetrics.windowInsets.getInsetsIgnoringVisibility(
                android.view.WindowInsets.Type.systemBars(),
            )
        } else {
            android.graphics.Insets.of(0, 0, 0, 0)
        }
        val marginPx = (MENU_EDGE_MARGIN_DP * density).toInt()
        val gapPx = (MENU_GAP_DP * density).toInt()
        val pillParams = pill?.layoutParams as? WindowManager.LayoutParams
        val pillSize = (PILL_SIZE_DP * density).toInt()
        val pillX = pillParams?.x ?: (bounds.width() - pillSize - marginPx)
        val pillY = pillParams?.y ?: (bounds.height() / 3)
        val maxWidth = (bounds.width() * 0.68f).toInt()
        menu.measure(
            View.MeasureSpec.makeMeasureSpec(maxWidth, View.MeasureSpec.AT_MOST),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
        )
        val menuWidth = menu.measuredWidth.coerceAtMost(maxWidth)
        val menuHeight = menu.measuredHeight
        val minTop = insets.top + marginPx
        val maxTop = (bounds.height() - insets.bottom - menuHeight - marginPx)
            .coerceAtLeast(minTop)
        val above = pillY - menuHeight - gapPx
        val below = pillY + pillSize + gapPx
        val menuTop = (if (above >= minTop) above else below).coerceIn(minTop, maxTop)
        val rightEdge = (pillX + pillSize).coerceAtMost(bounds.width() - marginPx)
        val startMargin = (rightEdge - menuWidth)
            .coerceIn(marginPx, (bounds.width() - menuWidth - marginPx).coerceAtLeast(marginPx))
        val menuParams = FrameLayout.LayoutParams(
            menuWidth,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.TOP or Gravity.START,
        ).apply {
            topMargin = menuTop
            leftMargin = startMargin
        }
        val scrim = FrameLayout(this).apply {
            setBackgroundColor(android.graphics.Color.TRANSPARENT)
            isClickable = true
            setOnClickListener { removeModeMenu() }
            addView(menu, menuParams)
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        )
        runCatching { windowManager.addView(scrim, params) }.onSuccess {
            modeMenu = scrim
            menu.alpha = 0f
            menu.translationY = if (above >= minTop) 20f * density else -20f * density
            menu.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(170L)
                .start()
        }
    }

    private fun removeModeMenu(animate: Boolean = true) {
        val menu = modeMenu ?: return
        modeMenu = null
        val density = resources.displayMetrics.density
        val card = (menu as? FrameLayout)?.getChildAt(0)
        if (animate && card != null) {
            card.animate()
                .alpha(0f)
                .translationY(24f * density)
                .setDuration(140L)
                .withEndAction { runCatching { windowManager.removeView(menu) } }
                .start()
        } else {
            runCatching { windowManager.removeView(menu) }
        }
    }

    private fun launchConsent() {
        if (wordConsentInFlight) return
        wordConsentInFlight = true
        handler.removeCallbacks(consentTimeout)
        handler.postDelayed(consentTimeout, CONSENT_TIMEOUT_MS)
        runCatching {
            val intent = CaptureActivity.consentIntent(this)
                .addFlags(CaptureLaunch.intentFlags)
            CaptureLaunch.logLaunch("CaptureActivity(Consent)", this)
            startActivity(intent)
        }.onFailure {
            handler.removeCallbacks(consentTimeout)
            wordConsentInFlight = false
            pendingCapture = null
        }
    }

    private fun startSession(resultCode: Int, data: Intent, captureImmediately: Boolean = false) {
        val now = System.currentTimeMillis()
        DiagLog.log("START_SESSION ENTER resultCode=$resultCode captureImmediately=$captureImmediately time=$now session=${session?.hashCode()}")
        Log.e("CAPTURE_DEBUG", "START_SESSION ENTER resultCode=$resultCode, captureImmediately=$captureImmediately, session=$session")
        DiagLog.log("CaptureSessionService: startSession resultCode=$resultCode")
        Log.d("CaptureSessionService", "startSession: resultCode=$resultCode")
        wordConsentInFlight = false
        handler.removeCallbacks(consentTimeout)
        captureGeneration += 1
        captureRetries = 0
        startCaptureForeground()
        MediaProjectionTokenHolder.set(resultCode, data)
        
        // Legacy flow for video/audio - keep MediaProjectionTokenHolder write
        val manager = getSystemService(MediaProjectionManager::class.java)
        val created = runCatching {
            manager.getMediaProjection(resultCode, data)
        }.getOrNull()
        if (created == null) {
            // MediaProjection token is invalid or expired (Android 14+) or permission denied
            // Treat this gracefully: clear token, reset session, restore bubble, and prompt for fresh permission
            DiagLog.log("START_SESSION: getMediaProjection returned null - token invalid/expired/denied")
            Log.e("CAPTURE_DEBUG", "START_SESSION: getMediaProjection returned null, token invalid/expired/denied")
            MediaProjectionTokenHolder.clear()
            session = null
            pendingCapture = null
            restoreOverlays()
            Toast.makeText(this, getString(R.string.capture_permission_refused), Toast.LENGTH_LONG).show()
            return
        }
        // Keep a handle so releaseProjection()/detachForRecording() actually stop THIS
        // projection. Previously the field was never assigned, so an early detach for
        // recording stopped nothing and the system only killed the word projection when
        // the recorder's new projection started — a race that made the first attempt fail.
        projection = created
        created.registerCallback(
            object : MediaProjection.Callback() {
                override fun onStop() {
                    MediaProjectionTokenHolder.clear()
                    releaseResources()
                }
            },
            handler,
        )
        
        // Create CaptureSession for state tracking and future use
        session = app.reelvocab.feature.capture.session.CaptureSession(
            context = this,
            scope = scope,
            listener = sessionListener,
            permissionPolicy = CapturePreferences.permissionPolicy(this),
        ).apply {
            // Initialize with the existing projection
            initializeFromProjection(created)
        }
        
        if (captureImmediately) {
            captureFrame()
        }
    }

    private val sessionListener = object : app.reelvocab.feature.capture.session.CaptureSessionListener {
        override fun onSessionInvalid(reason: String) {
            Log.d("CaptureSessionService", "Session invalid: $reason")
            DiagLog.log("CAPTURE_SESSION_INVALID: $reason")
            MediaProjectionTokenHolder.clear()
            // Clear the projection so the session knows it needs re-initialization
            session?.discardForReconnect()
            // Do NOT set session = null or call releaseCaptureSession()
            // The PIP bubble must stay alive - on next capture, request permission again
            restoreOverlays()
        }
    }

    private fun captureFrame(crop: android.graphics.RectF? = null, delayMs: Long = 0L) {
        val now = System.currentTimeMillis()
        DiagLog.log("CAPTURE_FRAME ENTER time=$now session=${session?.hashCode()}, valid=${session?.isProjectionValid()}, capturing=$capturing")
        Log.e("CAPTURE_DEBUG", "CAPTURE_FRAME ENTER time=$now, session=$session, capturing=$capturing")
        if (capturing) {
            DiagLog.log("SKIP capturing=true, already in progress")
            return
        }
        
        val currentSession = session
        if (currentSession == null || !currentSession.isProjectionValid()) {
            Log.e("CAPTURE_DEBUG", "No valid session for capture!")
            DiagLog.log("CAPTURE_DEBUG: No valid session, cannot capture")
            restoreOverlays()
            Toast.makeText(this, getString(R.string.capture_session_lost), Toast.LENGTH_SHORT).show()
            return
        }
        
        pendingCapture = null
        Log.e("CAPTURE_DEBUG", "Session found, calling captureFrameNow")
        if (captureRetries > MAX_CAPTURE_RETRIES) {
            captureRetries = 0
            restoreOverlays()
            return
        }
        capturing = true
        // A capture is now in progress; pause the sleep countdown.
        setActiveUse(true)
        val generation = captureGeneration
        val hideOverlays = pill != null || modeMenu != null
        if (hideOverlays) {
            val newPillVisibility = View.GONE
            Log.e("BUBBLE_DEBUG", "bubble visibility -> $newPillVisibility", Throwable())
            pill?.visibility = View.GONE
            modeMenu?.visibility = View.GONE
        }
        val wait = maxOf(if (hideOverlays) OVERLAY_HIDE_DELAY_MS else 0L, delayMs)
        handler.postDelayed({
            Log.e("CAPTURE_DEBUG", "Delayed captureFrameNow, generation=$generation, currentGen=$captureGeneration")
            if (generation == captureGeneration) captureFrameNow(session!!, crop, generation)
        }, wait)
    }

    private fun captureFrameNow(
        currentSession: app.reelvocab.feature.capture.session.CaptureSession,
        crop: android.graphics.RectF?,
        generation: Long,
    ) {
        Log.e("CAPTURE_DEBUG", "captureFrameNow() entered")
        if (generation != captureGeneration) {
            capturing = false
            return
        }
        val postCrop = crop == null && CapturePreferences.showCropOverlay(this)
        
        Log.e("CAPTURE_DEBUG", "Calling session.grabFrame()")
        scope.launch {
            try {
                val result = currentSession.grabFrame()
                Log.e("CAPTURE_DEBUG", "grabFrame() isSuccess=${result.isSuccess}, exception=${result.exceptionOrNull()}")
                if (result.isFailure || generation != captureGeneration) {
                    Log.e("CAPTURE_DEBUG", "grabFrame failed or generation changed")
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                        restoreOverlays()
                        capturing = false
                        scheduleCaptureRetry(crop, generation)
                    }
                    return@launch
                }
                
                val captureResult = result.getOrThrow()
                val fullBitmap = captureResult.bitmap
                Log.e("CAPTURE_DEBUG", "Got bitmap: ${fullBitmap.width}x${fullBitmap.height}")
                val bitmap = cropBitmap(fullBitmap, crop)
                if (bitmap !== fullBitmap) fullBitmap.recycle()

                val capturedAt = System.currentTimeMillis()
                val file = File(cacheDir, "capture_$capturedAt.png")
                FileOutputStream(file).use { output ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)
                }
                bitmap.recycle()
                if (!postCrop) {
                    runCatching {
                        val vaultDir = File(filesDir, "vault").apply { mkdirs() }
                        val saved = File(vaultDir, "capture_$capturedAt.png")
                        file.copyTo(saved, overwrite = true)
                        scope.launch {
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
                    }
                }

                Log.e("CAPTURE_DEBUG", "Launching UI activity")
                reeliBubble?.showHappy()
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    captureRetries = 0
                    val mode = pendingWordMode
                        ?: CapturePreferences.wordCaptureMode(this@CaptureSessionService).takeUnless { it == WordCaptureMode.Ask }
                        ?: WordCaptureMode.GuidedLines

                    if (mode.isSmart) {
                        val intent = SmartCaptureActivity.intent(this@CaptureSessionService, file.absolutePath, mode.storage)
                            .addFlags(CaptureLaunch.intentFlags)
                        CaptureLaunch.logLaunch("SmartCaptureActivity", this@CaptureSessionService)
                        startActivity(intent)
                    } else {
                        val imageIntent = CaptureActivity.imageIntent(this@CaptureSessionService, file.absolutePath, mode)
                            .addFlags(CaptureLaunch.intentFlags)
                        if (postCrop) {
                            imageIntent.putExtra(CaptureActivity.EXTRA_CROP_AFTER_CAPTURE, true)
                        }
                        CaptureLaunch.logLaunch("CaptureActivity", this@CaptureSessionService)
                        startActivity(imageIntent)
                    }
                }
            } finally {
                // ALWAYS reset capturing flag, even if exception is thrown
                capturing = false
                Log.e("CAPTURE_DEBUG", "Capturing flag reset to false in finally")
            }
        }
    }

    private fun scheduleCaptureRetry(crop: android.graphics.RectF?, generation: Long) {
        if (generation != captureGeneration) return
        if (captureRetries >= MAX_CAPTURE_RETRIES) {
            captureRetries = 0
            return
        }
        captureRetries += 1
        handler.postDelayed({
            if (generation == captureGeneration) captureFrame(crop)
        }, RETRY_DELAY_MS)
    }

    private fun cancelCapture() {
        captureGeneration += 1
        captureRetries = 0
        capturing = false
    }

    private fun restoreOverlays() {
        Log.e("BUBBLE_DEBUG", "restoreOverlays called")
        isRecordingModeCrop = false
        val newPillVisibility = View.VISIBLE
        Log.e("BUBBLE_DEBUG", "bubble visibility -> $newPillVisibility", Throwable())
        pill?.visibility = View.VISIBLE
        val newMenuVisibility = View.VISIBLE
        modeMenu?.visibility = View.VISIBLE
        // The capture flow has ended; resume the sleep countdown unless a
        // recording is still running (its ghost bubble is in use).
        if (!ghosting && !recordingActive) setActiveUse(false)
    }

    private fun releaseCaptureSession() {
        cancelCapture()
        val actuallyReleased = session?.release(app.reelvocab.feature.capture.session.ReleaseReason.CaptureFinished) ?: false
        if (!actuallyReleased) {
            // Session was NOT released (permissionPolicy == OncePerSession), keep service running
            return
        }
        if (isRunning && pill != null) {
            startPillForeground()
        } else {
            stopEverything()
        }
    }

    private fun releaseProjection() {
        handler.removeCallbacks(consentTimeout)
        wordConsentInFlight = false
        pendingCapture = null
        captureGeneration += 1
        val current = projection
        projection = null
        if (current != null) {
            DiagLog.log("CSP: releaseProjection stopping live projection")
            runCatching { current.stop() }
        }
        releaseResources()
    }

    private fun detachForRecording() {
        releaseProjection()
        removeModeMenu(animate = false)
        // Note: removePill() removed here to use Ghost Bubble instead
    }

    private fun releaseResources() {
        handler.removeCallbacks(consentTimeout)
        wordConsentInFlight = false
        pendingCapture = null
        projection = null
    }

    private fun removePill() {
        removeCancelTarget()
        val current = pill ?: return
        Log.e("BUBBLE_DEBUG", "REMOVING bubble view", Throwable())
        pill = null
        pillFrameOwner?.stop()
        pillFrameOwner = null
        runCatching { windowManager.removeView(current) }
    }

    private fun ensureCancelTarget() {
        if (cancelTarget != null) return
        val density = resources.displayMetrics.density
        val size = (CANCEL_TARGET_SIZE_DP * density).roundToInt()
        val metrics = resources.displayMetrics
        val view = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                // Quiet-luxury palette: dark charcoal fill, muted bronze ring.
                setColor(ReelThemeRuntime.colors.elevated.toArgb())
                setStroke((2f * density).roundToInt().coerceAtLeast(1), ReelThemeRuntime.colors.gold.toArgb())
            }
            elevation = 12f * density
            // Purely visual until Cancel Mode is entered.
            alpha = 0f
            visibility = View.GONE
        }
        view.addView(
            ImageView(this).apply {
                setImageResource(android.R.drawable.ic_menu_close_clear_cancel)
                // Muted bronze "X" to match the accent.
                setColorFilter(ReelThemeRuntime.colors.gold.toArgb())
                val icon = (size * 0.45f).roundToInt()
                layoutParams = FrameLayout.LayoutParams(icon, icon, Gravity.CENTER)
            },
        )
        val params = WindowManager.LayoutParams(
            size,
            size,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                // Never intercept touches; hit-testing is done in the bubble itself.
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (metrics.widthPixels - size) / 2
            y = metrics.heightPixels - size - (CANCEL_TARGET_BOTTOM_MARGIN_DP * density).roundToInt()
        }
        runCatching { windowManager.addView(view, params) }
        cancelTarget = view
        cancelTargetParams = params
    }

    private fun removeCancelTarget() {
        val current = cancelTarget ?: return
        cancelTarget = null
        cancelTargetParams = null
        runCatching { windowManager.removeView(current) }
    }

    private fun stopEverything() {
        Log.e("BUBBLE_DEBUG", "stopEverything called", Throwable())
        cancelCapture()
        releaseProjection()
        removePill()
        removeModeMenu(animate = false)
        setRunning(false)
        BubbleTileService.refreshTile(this)
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun formatDuration(elapsedMs: Long): String {
        val totalSeconds = (elapsedMs / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%d:%02d", minutes, seconds)
        }
    }

    companion object {
        private const val CHANNEL_ID = "capture_session"
        private const val NOTIFICATION_ID = 4102
        private const val ACTION_START_PILL = "app.reelvocab.capture.START_PILL"
        private const val ACTION_START_SESSION = "app.reelvocab.capture.START_SESSION"
        private const val ACTION_CAPTURE = "app.reelvocab.capture.CAPTURE"
        private const val ACTION_CROP_STARTED = "app.reelvocab.capture.CROP_STARTED"
        private const val ACTION_CROP_CANCELLED = "app.reelvocab.capture.CROP_CANCELLED"
        private const val ACTION_STOP = "app.reelvocab.capture.STOP"
        private const val ACTION_RECORDING_STARTED = "app.reelvocab.capture.RECORDING_STARTED"
        private const val ACTION_RECORDING_STOPPED = "app.reelvocab.capture.RECORDING_STOPPED"
        private const val ACTION_RELEASE_CAPTURE = "app.reelvocab.capture.RELEASE_CAPTURE"
        private const val ACTION_WORD_CONSENT_FINISHED = "app.reelvocab.capture.WORD_CONSENT_FINISHED"
        private const val EXTRA_RESULT_CODE = "result_code"
        private const val EXTRA_DATA = "projection_data"
        private const val EXTRA_CAPTURE_NOW = "capture_now"

        private const val PILL_SIZE_DP = 48
        private const val PILL_ICON_DP = 34
        private const val PILL_MARGIN_DP = 12
        private const val MENU_EDGE_MARGIN_DP = 12
        private const val MENU_GAP_DP = 10
        private const val CAPTURE_DELAY_MS = 350L
        private const val RETRY_DELAY_MS = 150L
        private const val OVERLAY_HIDE_DELAY_MS = 120L
        private const val MAX_CAPTURE_RETRIES = 16
        private const val CONSENT_TIMEOUT_MS = 12_000L
        private const val LONG_PRESS_MS = 500L
        private const val CANCEL_TARGET_SIZE_DP = 96
        private const val CANCEL_TARGET_RADIUS_DP = 72f
        private const val CANCEL_TARGET_BOTTOM_MARGIN_DP = 96
        private const val CANCEL_TARGET_ACTIVE_SCALE = 1.15f

        private val _running = MutableStateFlow(false)
        val runningFlow: StateFlow<Boolean> = _running.asStateFlow()
        val isRunning: Boolean get() = _running.value

        private fun setRunning(value: Boolean) {
            _running.value = value
        }

        fun startPill(context: Context) {
            if (CapturePreferences.permissionPolicy(context) == PermissionPolicy.OncePerSession) {
                // Register callback to receive permission result
                app.reelvocab.feature.capture.session.CapturePermissionResultHolder.setCallback { resultCode, data ->
                    DiagLog.log("CaptureSessionService: permission callback result=$resultCode")
                    if (resultCode == android.app.Activity.RESULT_OK && data != null) {
                        // Permission granted, start the session
                        startSession(context, resultCode, data, captureImmediately = false)
                    }
                }
                app.reelvocab.feature.capture.session.CapturePermissionActivity.requestPermission(context)
            }
            ContextCompat.startForegroundService(
                context,
                Intent(context, CaptureSessionService::class.java)
                    .setAction(ACTION_START_PILL),
            )
        }

        fun startSession(
            context: Context,
            resultCode: Int,
            data: Intent,
            captureImmediately: Boolean,
            crop: android.graphics.RectF? = null,
        ) {
            Log.d("CaptureSessionService", "startSession: resultCode=$resultCode, captureNow=$captureImmediately")
            ContextCompat.startForegroundService(
                context,
                Intent(context, CaptureSessionService::class.java)
                    .setAction(ACTION_START_SESSION)
                    .putExtra(EXTRA_RESULT_CODE, resultCode)
                    .putExtra(EXTRA_DATA, data)
                    .putExtra(EXTRA_CAPTURE_NOW, captureImmediately)
                    .putCropRect(crop),
            )
        }

        fun requestCapture(context: Context) {
            context.startService(
                Intent(context, CaptureSessionService::class.java)
                    .setAction(ACTION_CAPTURE),
            )
        }

        fun cropOverlayStarted(context: Context, isRecording: Boolean = false) {
            activeInstance?.handler?.post {
                activeInstance?.isRecordingModeCrop = isRecording
                // In recording mode, don't hide the pill - it will show ghost bubble
                if (!isRecording) {
                    Log.e("BUBBLE_DEBUG", "bubble visibility -> ${View.GONE}", Throwable())
                    activeInstance?.pill?.visibility = View.GONE
                }
                activeInstance?.modeMenu?.visibility = View.GONE
            }
        }

        fun restoreOverlays(context: Context) {
            activeInstance?.handler?.post {
                activeInstance?.restoreOverlays()
            }
        }

        fun cropOverlayCancelled(context: Context) {
            activeInstance?.handler?.post {
                activeInstance?.isRecordingModeCrop = false
                activeInstance?.restoreOverlays()
            }
        }

        fun stop(context: Context) {
            context.startService(
                Intent(context, CaptureSessionService::class.java)
                    .setAction(ACTION_STOP),
            )
        }

        /**
         * Turns the bubble off exactly like the B3 drag-to-cancel drop: releases the
         * session with [app.reelvocab.feature.capture.session.ReleaseReason.BubbleOff]
         * and stops the service. Used by the Quick Settings tile.
         */
        fun turnOff(context: Context) {
            val instance = activeInstance
            if (instance != null) {
                instance.handler.post { instance.turnBubbleOff() }
                return
            }
            runCatching {
                context.startService(
                    Intent(context, CaptureSessionService::class.java)
                        .setAction(ACTION_STOP),
                )
            }
        }

        fun wordConsentFinished(context: Context) {
            activeInstance?.handler?.post {
                activeInstance?.wordConsentInFlight = false
            }
        }

        fun releaseCapture(context: Context) {
            val instance = activeInstance
            if (instance != null) {
                instance.handler.post { instance.releaseCaptureSession() }
                return
            }
            runCatching {
                context.startService(
                    Intent(context, CaptureSessionService::class.java)
                        .setAction(ACTION_RELEASE_CAPTURE),
                )
            }
        }

        @Volatile private var activeInstance: CaptureSessionService? = null

        fun recordingStarted(context: Context) {
            activeInstance?.detachForRecording()
            runCatching {
                context.startService(
                    Intent(context, CaptureSessionService::class.java)
                        .setAction(ACTION_RECORDING_STARTED),
                )
            }
        }

        /**
         * Release the word-capture projection as soon as a recording consent flow begins,
         * well before RecordingService creates its own MediaProjection. Stopping the word
         * projection and creating the recording projection back-to-back races with the
         * asynchronous onStop, which invalidates the new projection (recording then only
         * works on the second attempt). Detaching early during the consent dialog avoids it.
         */
        fun releaseProjectionForRecording() {
            val instance = activeInstance ?: return
            DiagLog.log("CSP: detach word projection early for recording")
            instance.detachForRecording()
        }

        fun recordingStopped(context: Context) {
            context.startService(
                Intent(context, CaptureSessionService::class.java)
                    .setAction(ACTION_RECORDING_STOPPED),
            )
        }

        fun bringOverlaysToFront() {
            activeInstance?.let { service ->
                service.handler.post {
                    service.pill?.let { v ->
                        if (v.isAttachedToWindow) {
                            val lp = v.layoutParams as WindowManager.LayoutParams
                            runCatching { service.windowManager.removeViewImmediate(v) }
                            runCatching { service.windowManager.addView(v, lp) }
                        }
                    }
                    service.pauseBar?.let { v ->
                        if (v.isAttachedToWindow) {
                            val lp = v.layoutParams as WindowManager.LayoutParams
                            runCatching { service.windowManager.removeViewImmediate(v) }
                            runCatching { service.windowManager.addView(v, lp) }
                        }
                    }
                }
            }
        }
    }
}
