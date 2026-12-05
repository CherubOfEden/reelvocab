package app.reelvocab.feature.capture.session

import android.content.Context
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.os.Build
import android.util.DisplayMetrics
import android.util.Log
import android.util.Size
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

interface CaptureSessionListener {
    fun onSessionInvalid(reason: String)
}

class CaptureSession(
    private val context: Context,
    private val scope: CoroutineScope,
    private val listener: CaptureSessionListener,
    private val policy: SessionPolicy = SessionPolicy()
) {
    private val state = CaptureSessionState.Idle
    private var projection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null

    suspend fun ensure(): Result<Unit> = withContext(Dispatchers.IO) {
        Log.d("CaptureSession", "ensure() called, state=${state.name}")
        if (state == CaptureSessionState.Ready) {
            Log.d("CaptureSession", "ensure() success, already ready")
            return@withContext Result.success(Unit)
        }
        if (policy.needsPermission(state, PermissionPolicy.OncePerSession)) {
            launchPermissionFlow()
        }
        Result.success(Unit)
    }

    suspend fun grabFrame(): Result<Bitmap> = withContext(Dispatchers.IO) {
        Log.d("CaptureSession", "grabFrame() called")
        val reader = imageReader ?: return@withContext Result.failure(
            IllegalStateException("No image reader")
        )
        
        var image = reader.acquireLatestImage()
        if (image == null) {
            // One retry after 1.5s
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
    suspend fun takeSmartCopy(): Result<Bitmap> = takeScreenshot()
    suspend fun takeSmartOk(): Result<Bitmap> = takeScreenshot()
    suspend fun takeGuidedLines(): Result<Bitmap> = takeScreenshot()
    suspend fun takeQuickWords(): Result<Bitmap> = takeScreenshot()
        val result = ensure()
    suspend fun takeSmartCopy(): Result<Bitmap> = takeScreenshot()
    suspend fun takeSmartOk(): Result<Bitmap> = takeScreenshot()
    suspend fun takeGuidedLines(): Result<Bitmap> = takeScreenshot()
    suspend fun takeQuickWords(): Result<Bitmap> = takeScreenshot()
        if (result.isFailure) return Result.failure(result.exceptionOrNull()!!)
    suspend fun takeSmartCopy(): Result<Bitmap> = takeScreenshot()
    suspend fun takeSmartOk(): Result<Bitmap> = takeScreenshot()
    suspend fun takeGuidedLines(): Result<Bitmap> = takeScreenshot()
    suspend fun takeQuickWords(): Result<Bitmap> = takeScreenshot()
        return grabFrame()
    suspend fun takeSmartCopy(): Result<Bitmap> = takeScreenshot()
    suspend fun takeSmartOk(): Result<Bitmap> = takeScreenshot()
    suspend fun takeGuidedLines(): Result<Bitmap> = takeScreenshot()
    suspend fun takeQuickWords(): Result<Bitmap> = takeScreenshot()
    }
    suspend fun takeSmartCopy(): Result<Bitmap> = takeScreenshot()
    suspend fun takeSmartOk(): Result<Bitmap> = takeScreenshot()
    suspend fun takeGuidedLines(): Result<Bitmap> = takeScreenshot()
    suspend fun takeQuickWords(): Result<Bitmap> = takeScreenshot()

    fun release() {
        Log.d("CaptureSession", "release() called")
        projection?.stop()
        projection = null
        virtualDisplay?.release()
        virtualDisplay = null
        imageReader?.close()
        imageReader = null
    }

    fun onSystemStop() {
        Log.d("CaptureSession", "onSystemStop() called")
        listener.onSessionInvalid("System stopped screen capture")
        release()
    }

    private suspend fun launchPermissionFlow(): Result<Unit> = withContext(scope.coroutineContext) {
        // Launch permission activity and wait for result
        // This is a placeholder - actual implementation uses CapturePermissionActivity
        Log.d("CaptureSession", "launchPermissionFlow() - would launch CapturePermissionActivity")
        Result.success(Unit)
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