package app.reelvocab.feature.capture.session

import android.content.Context
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.os.Build
import android.util.Log
import android.util.Size
import app.reelvocab.core.common.DiagLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

import app.reelvocab.feature.capture.PermissionPolicy
import java.util.UUID

interface CaptureSessionListener {
    fun onSessionInvalid(reason: String)
}

// Pure function: check if resize is needed
fun needsResize(
    existingWidth: Int,
    existingHeight: Int,
    existingDpi: Int,
    currentWidth: Int,
    currentHeight: Int,
    currentDpi: Int
): Boolean {
    return existingWidth != currentWidth || existingHeight != currentHeight || existingDpi != currentDpi
}

// Pure function: get orientation as string for logging
fun orientationOf(width: Int, height: Int): String {
    return if (width > height) "landscape" else "portrait"
}

class CaptureSession(
    private val context: Context,
    private val scope: CoroutineScope,
    private val listener: CaptureSessionListener,
    private val permissionPolicy: PermissionPolicy = PermissionPolicy.OncePerSession
) {
    private val sessionId = UUID.randomUUID().toString().take(8)
    private val state = CaptureSessionState.Idle
    private var projection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    // Track current virtual display size for resize detection
    private var displayWidth: Int = 0
    private var displayHeight: Int = 0
    private var displayDpi: Int = 0

    fun start(resultCode: Int, data: android.content.Intent, caller: String = "start") {
        Log.d("CaptureSession", "[$sessionId] $caller: start() called with resultCode=$resultCode")
        val manager = context.getSystemService(android.media.projection.MediaProjectionManager::class.java)
        val proj = runCatching { manager.getMediaProjection(resultCode, data) }.getOrNull()
        if (proj == null) {
            listener.onSessionInvalid("Failed to create MediaProjection")
            return
        }
        initializeFromProjection(proj, caller)
    }

    fun initializeFromProjection(proj: MediaProjection, caller: String = "initialize") {
        DiagLog.log("[$sessionId] $caller: initializeFromProjection")
        projection = proj
        createVirtualDisplay()
        // Register callback to detect when system stops the projection
        projection?.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() {
                DiagLog.log("[$sessionId] onStop: MediaProjection stopped")
                Log.d("CaptureSession", "[$sessionId] MediaProjection.onStop() called")
                listener.onSessionInvalid("System stopped screen capture")
                release(ReleaseReason.SystemStop)
            }
        }, android.os.Handler(android.os.Looper.getMainLooper()))
    }

    suspend fun ensure(caller: String = "ensure"): Result<Unit> = withContext(Dispatchers.IO) {
        DiagLog.log("[$sessionId] $caller: ensure, state=${state.name}")
        Log.d("CaptureSession", "[$sessionId] $caller: ensure() called, state=${state.name}")
        if (projection != null) {
            Log.d("CaptureSession", "[$sessionId] $caller: ensure() success, projection already exists")
            return@withContext Result.success(Unit)
        }
        Result.success(Unit)
    }

    suspend fun grabFrame(caller: String = "grabFrame"): Result<Bitmap> = withContext(Dispatchers.IO) {
        val startTime = System.currentTimeMillis()
        DiagLog.log("[$sessionId] $caller: grabFrame, state=${state.name}")
        Log.d("CaptureSession", "[$sessionId] $caller: grabFrame() called")
        
        // Get current screen metrics (rotation-aware)
        val currentScreenSize = getRealScreenSize()
        val currentDpi = getDensityDpi()
        val rotation = getRotationDegrees()
        
        Log.d("CaptureSession", "[$sessionId] getRealScreenSize() returns $currentScreenSize, dpi=$currentDpi, rotation=$rotation°")
        
        // Check if we need to resize (screen orientation changed or density changed)
        if (virtualDisplay != null && imageReader != null) {
            if (needsResize(displayWidth, displayHeight, displayDpi, currentScreenSize.width, currentScreenSize.height, currentDpi)) {
                Log.d("CaptureSession", "[$sessionId] Screen size or DPI changed, resizing: $displayWidth x $displayHeight @ $displayDpi -> ${currentScreenSize.width} x ${currentScreenSize.height} @ $currentDpi")
                if (!resizeVirtualDisplay(currentScreenSize.width, currentScreenSize.height, currentDpi)) {
                    Log.d("CaptureSession", "[$sessionId] resizeVirtualDisplay() failed")
                    // Fall through to try with current reader anyway
                }
            }
        }
        
        val reader = imageReader ?: return@withContext Result.failure(
            IllegalStateException("No image reader")
        )
        
        // Discard images that don't match current screen size (old frames from before resize)
        val readerWidth = reader.width
        val readerHeight = reader.height
        val readerDpi = displayDpi
        var attemptCount = 0
        val maxAttempts = 3
        
        var image = reader.acquireLatestImage()
        while (image != null && (image.width != readerWidth || image.height != readerHeight)) {
            Log.d("CaptureSession", "[$sessionId] Discarding stale image ${image.width}x${image.height}, expected ${readerWidth}x${readerHeight}")
            image.close()
            if (++attemptCount >= maxAttempts) break
            delay(100)
            image = reader.acquireLatestImage()
        }
        
        if (image == null) {
            delay(1500)
            attemptCount = 0
            image = reader.acquireLatestImage()
        }
        
        if (image == null) {
            val timeTaken = System.currentTimeMillis() - startTime
            Log.d("CaptureSession", "[$sessionId] grabFrame() failed: no image after retry")
            DiagLog.log("[$sessionId][$caller] FAILED: no_image, time=${timeTaken}ms, rotation=$rotation°, real=${currentScreenSize.width}x${currentScreenSize.height}, reader=${readerWidth}x${readerHeight}, dpi=$readerDpi/$currentDpi")
            return@withContext Result.failure(IllegalStateException("No image available"))
        }
        
        val plane = image.planes[0]
        val pixelStride = plane.pixelStride
        val rowStride = plane.rowStride
        val width = image.width
        val height = image.height
        val rowPadding = rowStride - pixelStride * width
        
        val padded = Bitmap.createBitmap(
            width + rowPadding / pixelStride,
            height,
            Bitmap.Config.ARGB_8888
        )
        padded.copyPixelsFromBuffer(plane.buffer)
        val fullBitmap = Bitmap.createBitmap(padded, 0, 0, width, height)
        if (padded !== fullBitmap) padded.recycle()
        
        image.close()
        val timeTaken = System.currentTimeMillis() - startTime
        val orientation = orientationOf(width, height)
        Log.d("CaptureSession", "[$sessionId] grabFrame() success, time=${timeTaken}ms, ${width}x${height} ($orientation)")
        DiagLog.log("[$sessionId][$caller] SUCCESS: time=${timeTaken}ms, rotation=$rotation°, real=${currentScreenSize.width}x${currentScreenSize.height}, display=${displayWidth}x${displayHeight}, reader=$readerWidth x $readerHeight, bitmap=${width}x${height}, dpi=$currentDpi, orientation=$orientation")
        Result.success(fullBitmap)
    }

    suspend fun takeScreenshot(): Result<Bitmap> {
        val result = ensure()
        if (result.isFailure) return Result.failure(result.exceptionOrNull()!!)
        return grabFrame()
    }

    suspend fun takeSmartCopy(): Result<Bitmap> = takeScreenshot()
    suspend fun takeSmartOk(): Result<Bitmap> = takeScreenshot()
    suspend fun takeGuidedLines(): Result<Bitmap> = takeScreenshot()
    suspend fun takeQuickWords(): Result<Bitmap> = takeScreenshot()

    fun shouldRelease(reason: ReleaseReason): Boolean {
        return when (reason) {
            ReleaseReason.BubbleOff, ReleaseReason.SystemStop, ReleaseReason.ServiceDestroyed -> true
            ReleaseReason.CaptureFinished -> permissionPolicy == PermissionPolicy.AskEveryTime
        }
    }

    fun release(reason: ReleaseReason) {
        DiagLog.log("[$sessionId] release(reason=$reason)")
        if (!shouldRelease(reason)) {
            Log.d("CaptureSession", "[$sessionId] Skipping release for reason: $reason")
            return
        }
        Log.d("CaptureSession", "[$sessionId] release() called with reason=$reason")
        projection?.stop()
        projection = null
        virtualDisplay?.release()
        virtualDisplay = null
        imageReader?.close()
        imageReader = null
    }

    fun release() {
        release(ReleaseReason.SystemStop)
    }

    fun onSystemStop() {
        DiagLog.log("[$sessionId] onSystemStop")
        Log.d("CaptureSession", "[$sessionId] onSystemStop() called")
        listener.onSessionInvalid("System stopped screen capture")
        release(ReleaseReason.SystemStop)
    }

    private fun createVirtualDisplay(): Boolean {
        val proj = projection ?: return false
        
        val screenSize = getRealScreenSize()
        val width = (screenSize.width / 2) * 2
        val height = (screenSize.height / 2) * 2
        val dpi = getDensityDpi()
        
        Log.d("CaptureSession", "[$sessionId] createVirtualDisplay(): setting size ${width}x${height} @ $dpi based on screen ${screenSize.width}x${screenSize.height}")
        
        val reader = ImageReader.newInstance(
            screenSize.width,
            screenSize.height,
            PixelFormat.RGBA_8888,
            2
        )
        
        virtualDisplay = proj.createVirtualDisplay(
            "reelvocab-capture",
            width,
            height,
            dpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            reader.surface,
            null,
            null
        )
        imageReader = reader
        // Track the display size for resize detection
        displayWidth = width
        displayHeight = height
        displayDpi = dpi
        return true
    }
    
    private fun resizeVirtualDisplay(width: Int, height: Int, dpi: Int): Boolean {
        Log.d("CaptureSession", "[$sessionId] resizeVirtualDisplay(): ${displayWidth}x${displayHeight}@${displayDpi} -> ${width}x${height}@${dpi}")
        DiagLog.log("[$sessionId] resizeVirtualDisplay: ${displayWidth}x${displayHeight}@${displayDpi} -> ${width}x${height}@${dpi}")
        
        val proj = projection ?: return false
        
        try {
            // Close old image reader
            imageReader?.close()
            // Create new image reader at new size
            val newReader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
            // Release old virtual display
            virtualDisplay?.release()
            // Create new virtual display with new reader
            virtualDisplay = proj.createVirtualDisplay(
                "reelvocab-capture",
                width,
                height,
                dpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                newReader.surface,
                null,
                null
            )
            imageReader = newReader
            
            // Update tracked dimensions
            displayWidth = width
            displayHeight = height
            displayDpi = dpi
            
            // Give it time to settle after recreating
            delay(200)
            return true
        } catch (e: Exception) {
            Log.e("CaptureSession", "[$sessionId] resizeVirtualDisplay() exception: ${e.message}")
            return false
        }
    }

    private fun getRealScreenSize(): Size {
        // Use DisplayManager to get current display metrics, which reflects rotation
        val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        val display = displayManager.getDisplay(0) ?: return Size(
            context.resources.displayMetrics.widthPixels,
            context.resources.displayMetrics.heightPixels
        )
        
        val metrics = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // R: use exact metrics for modern API
            @Suppress("DEPRECATION")
            android.view.Display.METRICS_ALL
            val m = android.util.DisplayMetrics()
            display.getRealMetrics(m)
            Size(m.widthPixels, m.heightPixels)
        } else {
            @Suppress("DEPRECATION")
            Size(display.getRealSize())
        }
        
        Log.d("CaptureSession", "[$sessionId] getRealScreenSize(): $metrics")
        return metrics
    }
    
    private fun getDensityDpi(): Int {
        // Get current density dpi from the default display, which reflects rotation
        val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        val display = displayManager.getDisplay(0) ?: return context.resources.displayMetrics.densityDpi
        
        val metrics = android.util.DisplayMetrics()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            display.getRealMetrics(metrics)
        } else {
            @Suppress("DEPRECATION")
            display.getRealMetrics(metrics)
        }
        return metrics.densityDpi
    }
    
    private fun getRotationDegrees(): Int {
        val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        val display = displayManager.getDisplay(0) ?: return 0
        return when (display.rotation) {
            android.view.Surface.ROTATION_0 -> 0
            android.view.Surface.ROTATION_90 -> 90
            android.view.Surface.ROTATION_180 -> 180
            android.view.Surface.ROTATION_270 -> 270
            else -> 0
        }
    }
}