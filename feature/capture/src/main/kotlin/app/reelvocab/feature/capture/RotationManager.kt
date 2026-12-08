package app.reelvocab.feature.capture

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.view.Display
import app.reelvocab.core.common.DiagLog

/**
 * Watches the default display for rotation/size changes and reports the new
 * real display size after a short debounce. Used while screen recording so the
 * recorder can react to orientation changes.
 */
internal object RotationManager {
    private const val DEBOUNCE_MS = 300L

    private val handler = Handler(Looper.getMainLooper())
    private val pending = Runnable { deliver() }

    private var appContext: Context? = null
    private var displayManager: DisplayManager? = null
    private var displayListener: DisplayManager.DisplayListener? = null
    private var callback: ((width: Int, height: Int) -> Unit)? = null
    private var lastWidth = -1
    private var lastHeight = -1
    private var running = false

    val isRunning: Boolean get() = running

    fun start(context: Context, onRotation: (width: Int, height: Int) -> Unit) {
        stop()
        val app = context.applicationContext
        appContext = app
        callback = onRotation
        val dm = app.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        displayManager = dm

        val (size, _) = CaptureDisplay.currentSize(app)
        lastWidth = size.width
        lastHeight = size.height

        val listener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) {
                // no-op
            }

            override fun onDisplayRemoved(displayId: Int) {
                // no-op
            }

            override fun onDisplayChanged(displayId: Int) {
                if (displayId != Display.DEFAULT_DISPLAY) return
                handler.removeCallbacks(pending)
                handler.postDelayed(pending, DEBOUNCE_MS)
            }
        }
        displayListener = listener
        dm.registerDisplayListener(listener, handler)
        running = true
    }

    fun stop() {
        handler.removeCallbacks(pending)
        val dm = displayManager
        val listener = displayListener
        if (dm != null && listener != null) {
            runCatching { dm.unregisterDisplayListener(listener) }
        }
        displayManager = null
        displayListener = null
        callback = null
        appContext = null
        running = false
    }

    private fun deliver() {
        val ctx = appContext ?: return
        val cb = callback ?: return
        val (size, _) = CaptureDisplay.currentSize(ctx)
        if (size.width == lastWidth && size.height == lastHeight) return
        lastWidth = size.width
        lastHeight = size.height
        DiagLog.log("ROTATION detected size=${size.width}x${size.height}")
        cb(size.width, size.height)
    }
}
