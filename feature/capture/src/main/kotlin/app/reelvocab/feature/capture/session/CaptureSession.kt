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
        DiagLog.log("[$sessionId] $caller: grabFrame")
        Log.d("CaptureSession", "[$sessionId] $caller: grabFrame() called")
        val reader = imageReader ?: return@withContext Result.failure(
            IllegalStateException("No image reader")
        )
        
        var image = reader.acquireLatestImage()
        if (image == null) {
            delay(1500)
            image = reader.acquireLatestImage()
        }
        
        if (image == null) {
            Log.d("CaptureSession", "grabFrame() failed: no image after retry")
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
        Log.d("CaptureSession", "grabFrame() success")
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
            context.resources.displayMetrics.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            reader.surface,
            null,
            null
        )
        imageReader = reader
        return true
    }

    private fun getRealScreenSize(): Size {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val metrics = context.getResources().getDisplayMetrics()
            return Size(metrics.widthPixels, metrics.heightPixels)
        }
        return Size(
            context.resources.displayMetrics.widthPixels,
            context.resources.displayMetrics.heightPixels
        )
    }
}