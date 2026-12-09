package app.reelvocab.feature.capture

import android.content.Context
import android.hardware.display.DisplayManager
import android.util.DisplayMetrics
import android.util.Size
import android.view.Display

internal object CaptureDisplay {
    fun currentSize(ctx: Context): Pair<Size, Int> {
        val dm = ctx.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        val display = dm.getDisplay(Display.DEFAULT_DISPLAY)
        val metrics = DisplayMetrics()
        
        @Suppress("DEPRECATION")
        display.getRealMetrics(metrics)
        
        return Size(metrics.widthPixels, metrics.heightPixels) to metrics.densityDpi
    }
    
    fun rotation(ctx: Context): Int {
        val dm = ctx.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        return dm.getDisplay(Display.DEFAULT_DISPLAY).rotation
    }
}
