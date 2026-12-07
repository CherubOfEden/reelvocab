package app.reelvocab.feature.capture.session

import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.Color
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

// Pure function: get orientation for frame
fun orientationForFrame(frameWidth: Int, frameHeight: Int, displayRotation: Int): Int {
    return if (frameHeight >= frameWidth) {
        if (displayRotation == 180) ActivityInfo.SCREEN_ORIENTATION_REVERSE_PORTRAIT
        else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    } else {
        if (displayRotation == 270) ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE
        else ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
    }
}


// Pure function: find content bounds (non-black area) in a bitmap
// Returns Rect of content; if bars are detected (nearly pure black on at least 8% of both opposite sides),
// the returned rect is the content area (bars are excluded)
data class ContentRect(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    fun width(): Int = right - left
    fun height(): Int = bottom - top
}

data class CaptureResult(val bitmap: Bitmap, val rotationDegrees: Int)

fun findContentBounds(bitmap: Bitmap, blackThreshold: Float = 0.99f, barThresholdPct: Float = 0.08f): ContentRect {
    val width = bitmap.width
    val height = bitmap.height
    val pixels = IntArray(width * height)
    bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
    return findContentBounds(pixels, width, height, blackThreshold, barThresholdPct)
}

fun findContentBounds(pixels: IntArray, width: Int, height: Int, blackThreshold: Float = 0.99f, barThresholdPct: Float = 0.08f): ContentRect {
    if (width == 0 || height == 0) return ContentRect(0, 0, 0, 0)
    
    val left = findLeftBoundary(pixels, width, height, blackThreshold, barThresholdPct)
    val right = findRightBoundary(pixels, width, height, blackThreshold, barThresholdPct)
    val top = findTopBoundary(pixels, width, height, blackThreshold, barThresholdPct)
    val bottom = findBottomBoundary(pixels, width, height, blackThreshold, barThresholdPct)
    
    return ContentRect(left, top, right, bottom)
}

private fun findLeftBoundary(pixels: IntArray, width: Int, height: Int, blackThreshold: Float, barThresholdPct: Float): Int {
    for (x in 0 until width) {
        val blackCount = (0 until height).count { y -> isNearlyBlack(pixels[y * width + x], blackThreshold) }
        if (blackCount.toFloat() / height < barThresholdPct) return x
    }
    return 0
}

private fun findRightBoundary(pixels: IntArray, width: Int, height: Int, blackThreshold: Float, barThresholdPct: Float): Int {
    for (x in width - 1 downTo 0) {
        val blackCount = (0 until height).count { y -> isNearlyBlack(pixels[y * width + x], blackThreshold) }
        if (blackCount.toFloat() / height < barThresholdPct) return x + 1
    }
    return width
}

private fun findTopBoundary(pixels: IntArray, width: Int, height: Int, blackThreshold: Float, barThresholdPct: Float): Int {
    for (y in 0 until height) {
        val blackCount = (0 until width).count { x -> isNearlyBlack(pixels[y * width + x], blackThreshold) }
        if (blackCount.toFloat() / width < barThresholdPct) return y
    }
    return 0
}

private fun findBottomBoundary(pixels: IntArray, width: Int, height: Int, blackThreshold: Float, barThresholdPct: Float): Int {
    for (y in height - 1 downTo 0) {
        val blackCount = (0 until width).count { x -> isNearlyBlack(pixels[y * width + x], blackThreshold) }
        if (blackCount.toFloat() / width < barThresholdPct) return y + 1
    }
    return height
}

private fun isNearlyBlack(pixel: Int, threshold: Float): Boolean {
    val r = (pixel shr 16) and 0xff
    val g = (pixel shr 8) and 0xff
    val b = pixel and 0xff
    val luminance = 0.299f * r + 0.587f * g + 0.114f * b
    // threshold = 0.99f means pixel is nearly black if darkness ratio >= 0.99
    // darkness = 1 - luminance/255, so nearly black if (1 - luminance/255) >= threshold
    // which means luminance/255 <= 1 - threshold
    // For threshold = 0.99, this means luminance <= 2.55 (very dark pixels)
    val darkness = 1 - luminance / 255f
    return darkness >= threshold
}

fun createTestBitmap(width: Int, height: Int, backgroundColor: Int, contentColor: Int): Bitmap {
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(backgroundColor)
    val paint = android.graphics.Paint()
    paint.color = contentColor
    canvas.drawRect(10f, 10f, (width - 10).toFloat(), (height - 10).toFloat(), paint)
    return bitmap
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
    
    fun isProjectionValid(): Boolean = projection != null
    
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
        Log.e("CAPTURE_DEBUG", "initializeFromProjection() called with projection=$proj")
        DiagLog.log("[$sessionId] $caller: initializeFromProjection")
        projection = proj
        val created = createVirtualDisplay()
        Log.e("CAPTURE_DEBUG", "createVirtualDisplay() returned $created, vd=${virtualDisplay != null}, ir=${imageReader != null}")
        // Register callback to detect when system stops the projection
        projection?.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() {
                Log.e("CAPTURE_DEBUG", "MediaProjection.onStop() called!", Throwable("onStop fired from MediaProjection"))
                DiagLog.log("[$sessionId] onStop: MediaProjection stopped")
                Log.d("CaptureSession", "[$sessionId] MediaProjection.onStop() called")
                // Don't invalidate the entire session - just clear the token and mark as stopped
                // The PIP bubble should remain alive; a new capture will re-request permission
                MediaProjectionTokenHolder.clear()
                releaseResources()
                // Do NOT call listener.onSessionInvalid() here - that would destroy the session
                // Instead, mark the session as stopped so future captures can re-initialize
                projection = null
                virtualDisplay = null
                imageReader = null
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

    suspend fun grabFrame(caller: String = "grabFrame"): Result<CaptureResult> = withContext(Dispatchers.IO) {
        Log.e("CAPTURE_DEBUG", "grabFrame() started, caller=$caller, sessionId=$sessionId, vd=$virtualDisplay, ir=$imageReader")
        Log.e("CAPTURE_DEBUG", "grabFrame: state=$state, projection=$projection")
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
                resizeVirtualDisplay(currentScreenSize.width, currentScreenSize.height, currentDpi)
            }
        }
        
        // If ImageReader not created yet, create the VirtualDisplay
        if (virtualDisplay == null) {
            Log.e("CAPTURE_DEBUG", "VirtualDisplay is null, calling createVirtualDisplay()")
            if (!createVirtualDisplay()) {
                Log.e("CAPTURE_DEBUG", "createVirtualDisplay() failed")
                return@withContext Result.failure(IllegalStateException("Failed to create VirtualDisplay"))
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
        
        var image = try {
            reader.acquireLatestImage()
        } catch (e: Exception) {
            Log.e("CAPTURE_DEBUG", "acquireLatestImage failed", e)
            null
        }
        
        while (image != null && (image.width != readerWidth || image.height != readerHeight)) {
            Log.d("CaptureSession", "[$sessionId] Discarding stale image ${image.width}x${image.height}, expected ${readerWidth}x${readerHeight}")
            image.close()
            if (++attemptCount >= maxAttempts) break
            delay(100)
            image = try { reader.acquireLatestImage() } catch (e: Exception) { null }
        }
        
        if (image == null) {
            delay(1500)
            attemptCount = 0
            image = try { reader.acquireLatestImage() } catch (e: Exception) { null }
        }
        
        if (image == null) {
            val timeTaken = System.currentTimeMillis() - startTime
            Log.e("CAPTURE_DEBUG", "grabFrame() FAILED: no image after retry")
            Log.d("CaptureSession", "[$sessionId] grabFrame() failed: no image after retry")
            DiagLog.log("[$sessionId][$caller] FAILED: no_image, time=${timeTaken}ms, rotation=$rotation°, real=${currentScreenSize.width}x${currentScreenSize.height}, reader=${readerWidth}x${readerHeight}, dpi=$readerDpi/$currentDpi")
            return@withContext Result.failure(IllegalStateException("No image available"))
        }
        
        try {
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
            
            // Find content bounds to detect letterboxing
            val contentBounds = findContentBounds(fullBitmap)
            val isLetterboxed = contentBounds.left > 0 || contentBounds.top > 0 || 
                contentBounds.right < width || contentBounds.bottom < height
            
            image.close()
            val timeTaken = System.currentTimeMillis() - startTime
            val orientation = orientationOf(width, height)
            Log.e("CAPTURE_DEBUG", "grabFrame() SUCCESS, bitmap=${width}x${height}")
            Log.d("CaptureSession", "[$sessionId] grabFrame() success, time=${timeTaken}ms, ${width}x${height} ($orientation) letterboxed=$isLetterboxed")
            DiagLog.log("[$sessionId][$caller] SUCCESS: time=${timeTaken}ms, rotation=$rotation°, real=${currentScreenSize.width}x${currentScreenSize.height}, display=${displayWidth}x${displayHeight}, reader=$readerWidth x $readerHeight, bitmap=${width}x${height}, dpi=$currentDpi, orientation=$orientation, contentBounds=${contentBounds.width()}x${contentBounds.height()} (${contentBounds.left},${contentBounds.top}-${contentBounds.right},${contentBounds.bottom}), LETTERBOXED=$isLetterboxed")
            Result.success(CaptureResult(fullBitmap, rotation))
        } catch (e: Exception) {
            Log.e("CAPTURE_DEBUG", "Processing image failed", e)
            image.close()
            Result.failure(e)
        }
    }

    suspend fun takeScreenshot(): Result<CaptureResult> {
        val result = ensure()
        if (result.isFailure) return Result.failure(result.exceptionOrNull()!!)
        return grabFrame()
    }

    suspend fun takeSmartCopy(): Result<CaptureResult> = takeScreenshot()
    suspend fun takeSmartOk(): Result<CaptureResult> = takeScreenshot()
    suspend fun takeGuidedLines(): Result<CaptureResult> = takeScreenshot()
    suspend fun takeQuickWords(): Result<CaptureResult> = takeScreenshot()

    fun shouldRelease(reason: ReleaseReason): Boolean {
        return when (reason) {
            ReleaseReason.BubbleOff, ReleaseReason.SystemStop, ReleaseReason.ServiceDestroyed -> true
            ReleaseReason.CaptureFinished -> permissionPolicy == PermissionPolicy.AskEveryTime
        }
    }

    fun release(reason: ReleaseReason): Boolean {
        DiagLog.log("[$sessionId] release(reason=$reason)")
        Log.e("CAPTURE_DEBUG", "session.release called, reason=$reason", Throwable("release stacktrace"))
        if (!shouldRelease(reason)) {
            Log.d("CaptureSession", "[$sessionId] Skipping release for reason: $reason")
            return false
        }
        Log.d("CaptureSession", "[$sessionId] release() called with reason=$reason")
        projection?.stop()
        projection = null
        virtualDisplay?.release()
        virtualDisplay = null
        imageReader?.close()
        imageReader = null
        return true
    }

    fun release() {
        release(ReleaseReason.SystemStop)
    }

    /**
     * Discard projection and display resources without invalidating the session.
     * Called when MediaProjection stops unexpectedly (e.g., Activity backgrounded).
     * The PIP bubble stays alive; next capture will re-request permission.
     */
    fun discardForReconnect() {
        Log.d("CaptureSession", "[$sessionId] discardForReconnect() called")
        projection?.stop()
        projection = null
        virtualDisplay?.release()
        virtualDisplay = null
        imageReader?.close()
        imageReader = null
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
        
        Log.e("CAPTURE_DEBUG", "createVirtualDisplay(): proj=$proj, screen=${screenSize.width}x${screenSize.height}, vd=${virtualDisplay != null}, ir=${imageReader != null}")
        
        try {
            val reader = ImageReader.newInstance(
                screenSize.width,
                screenSize.height,
                PixelFormat.RGBA_8888,
                2
            )
            
            Log.e("CAPTURE_DEBUG", "About to createVirtualDisplay for proj=$proj")
            val vd = proj.createVirtualDisplay(
                "reelvocab-capture",
                width,
                height,
                dpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                reader.surface,
                null,
                null
            )
            Log.e("CAPTURE_DEBUG", "createVirtualDisplay() succeeded, vd=$vd")
            virtualDisplay = vd
            imageReader = reader
            // Track the display size for resize detection
            displayWidth = width
            displayHeight = height
            displayDpi = dpi
            return true
        } catch (e: Exception) {
            Log.e("CAPTURE_DEBUG", "createVirtualDisplay() failed", e)
            return false
        }
    }
    
    private suspend fun resizeVirtualDisplay(width: Int, height: Int, dpi: Int): Boolean {
        Log.e("DIAG_W3_RESIZE", "Resizing VirtualDisplay to ${width}x${height}")
        DiagLog.log("[$sessionId] resizeVirtualDisplay(): ${displayWidth}x${displayHeight}@${displayDpi} -> ${width}x${height}@${dpi}")
        
        val vd = virtualDisplay ?: return false
        
        try {
            // Resize the virtual display using resize() API
            vd.resize(width, height, dpi)
            
            // Close old image reader
            imageReader?.close()
            
            // Create new image reader at new size
            val newReader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
            
            // Update the surface on the virtual display
            vd.setSurface(newReader.surface)
            
            imageReader = newReader
            
            // Update tracked dimensions
            displayWidth = width
            displayHeight = height
            displayDpi = dpi
            
            // Give it time to settle after resizing
            delay(200)
            return true
        } catch (e: Exception) {
            Log.e("CaptureSession", "[$sessionId] resizeVirtualDisplay() exception: ${e.message}")
            DiagLog.log("[$sessionId] resizeVirtualDisplay() exception: ${e.message}")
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
        
        val metrics = android.util.DisplayMetrics()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            display.getRealMetrics(metrics)
        } else {
            @Suppress("DEPRECATION")
            display.getRealMetrics(metrics)
        }
        
        Log.d("CaptureSession", "[$sessionId] getRealScreenSize(): ${metrics.widthPixels}x${metrics.heightPixels}")
        return Size(metrics.widthPixels, metrics.heightPixels)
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