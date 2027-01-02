package app.reelvocab.feature.capture

import android.content.Context
import android.graphics.PixelFormat
import android.graphics.Rect
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.util.Log
import androidx.compose.ui.graphics.toArgb
import app.reelvocab.core.designsystem.theme.ReelThemeRuntime

internal class CropMaskOverlay(private val context: Context) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val views = mutableListOf<View>()

    fun show(hole: Rect) {
        hide()
        
        val screenSize = realScreenSize(context)
        val screenWidth = screenSize.width
        val screenHeight = screenSize.height
        
        // 2px bigger hole
        val left = (hole.left - 2).coerceAtLeast(0)
        val top = (hole.top - 2).coerceAtLeast(0)
        val right = (hole.right + 2).coerceAtMost(screenWidth)
        val bottom = (hole.bottom + 2).coerceAtMost(screenHeight)
        
        // Strips: Top, Bottom, Left, Right
        val strips = mutableListOf<Rect>()
        if (top > 0) strips.add(Rect(0, 0, screenWidth, top))
        if (bottom < screenHeight) strips.add(Rect(0, bottom, screenWidth, screenHeight))
        if (left > 0) strips.add(Rect(0, top, left, bottom))
        if (right < screenWidth) strips.add(Rect(right, top, screenWidth, bottom))
        
        Log.d("CROP", "mask hole=$hole strips=$strips")

        for (strip in strips) {
            val view = View(context).apply {
                setBackgroundColor(ReelThemeRuntime.colors.overlayDark.copy(alpha = 0.8f).toArgb())
                setOnTouchListener { _, _ -> true }
            }
            
            val params = WindowManager.LayoutParams(
                strip.width(),
                strip.height(),
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                        WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = strip.left
                y = strip.top
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }
            
            windowManager.addView(view, params)
            views.add(view)
        }
    }
    
    fun hide() {
        if (views.isNotEmpty()) Log.d("CROP", "mask hidden")
        for (view in views) {
            try {
                windowManager.removeViewImmediate(view)
            } catch (e: Exception) {
                // Ignore
            }
        }
        views.clear()
    }
}
