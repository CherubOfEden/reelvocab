package app.reelvocab.feature.capture

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Swipe-to-crop view for media editing.
 * Touch anywhere and swipe to resize the crop rectangle.
 * Direction determines which edge follows:
 * - swipe down = top edge moves down
 * - swipe up = bottom edge moves up
 * - swipe right = left edge moves right
 * - swipe left = right edge moves left
 * Diagonal swipes move both vertical and horizontal edges.
 */
class SwipeCropView(ctx: Context, attrs: AttributeSet? = null) : View(ctx, attrs) {
    var bitmap: android.graphics.Bitmap? = null
        set(value) {
            field = value
            computeImageRect()
            invalidate()
        }
    
    var cropRect: RectF = RectF()
        set(value) {
            field.set(value)
            invalidate()
        }
    
    var onCropChanged: ((RectF) -> Unit)? = null
    var onUndo: (() -> Unit)? = null
    var onReset: (() -> Unit)? = null
    var onFull: (() -> Unit)? = null  // NEW: handler for "Full" button
    
    var showHint: Boolean = false
        set(value) {
            field = value
            invalidate()
        }
    
    // Inset values (left, top, right, bottom) in pixels
    private var insetLeft = 0f
    private var insetTop = 0f
    private var insetRight = 0f
    private var insetBottom = 0f
    
    private val d = resources.displayMetrics.density
    private val slop = 16 * d
    private val minSize = 80 * d
    private val snap = 24 * d
    private val insetPadding = 16 * d  // Additional padding beyond system insets
    
    private var _imageRect = RectF()
    val imageRect: RectF get() = _imageRect
    private val undoStack = ArrayDeque<RectF>()
    
    private var downX = 0f
    private var downY = 0f
    private var hEdge = 0  // 0=none, 1=left, 2=right
    private var vEdge = 0  // 0=none, 1=top, 2=bottom
    private var hLock = 0f
    private var hStart = 0f
    private var vLock = 0f
    private var vStart = 0f
    
    private val bgPaint = Paint().apply {
        color = Color.BLACK
        alpha = 120
    }
    
    private val borderPaint = Paint().apply {
        style = Paint.Style.STROKE
        strokeWidth = 2 * d
        color = Color.WHITE
    }
    
    private val textPaint = Paint().apply {
        color = Color.WHITE
        textSize = 14 * d
        isAntiAlias = true
    }
    
    private val hintPaint = Paint().apply {
        color = Color.YELLOW
        textSize = 12 * d
        isAntiAlias = true
    }
    
    init {
        cropRect = RectF()
        _imageRect = RectF()
    }
    
    /** Set insets from system (status bar, nav bar, cutout, gestures) in pixels */
    fun setInsets(left: Float, top: Float, right: Float, bottom: Float) {
        insetLeft = left
        insetTop = top
        insetRight = right
        insetBottom = bottom
    }
    
    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        android.util.Log.d("CROP", "onSizeChanged w=$w h=$h insets=${insetLeft},${insetTop},${insetRight},${insetBottom}")
        if (bitmap == null) {
            // Initialize crop rectangle inset by system insets + 16dp padding
            val insetTotal = RectF(
                insetLeft + insetPadding,
                insetTop + insetPadding,
                w.toFloat() - insetRight - insetPadding,
                h.toFloat() - insetBottom - insetPadding
            )
            _imageRect.set(insetTotal)
            if (cropRect.isEmpty()) {
                cropRect.set(insetTotal)
            }
        } else {
            computeImageRect()
        }
    }
    private fun computeImageRect() {
        val b = bitmap ?: return
        val scale = minOf(width.toFloat() / b.width, height.toFloat() / b.height)
        val w = b.width * scale
        val h = b.height * scale
        _imageRect.set(
            (width - w) / 2 + insetLeft,
            (height - h) / 2 + insetTop,
            (width + w) / 2 - insetRight,
            (height + h) / 2 - insetBottom
        )
        if (cropRect.isEmpty()) {
            cropRect.set(_imageRect)
        }
    }
    
    private fun snapTo(v: Float, border: Float): Float {
        return if (abs(v - border) < snap) border else v
    }
    private fun safeCoerce(v: Float, a: Float, b: Float): Float {
        val lo = minOf(a, b)
        val hi = maxOf(a, b)
        return v.coerceIn(lo, hi)
    }

    private fun safeCoerceInt(v: Int, a: Int, b: Int): Int {
        val lo = minOf(a, b)
        val hi = maxOf(a, b)
        return v.coerceIn(lo, hi)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (width == 0 || height == 0 || _imageRect.isEmpty) return true
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                hEdge = 0
                vEdge = 0
                undoStack.addLast(RectF(cropRect))
                if (undoStack.size > 20) undoStack.removeFirst()
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (hEdge == 0 && abs(event.x - downX) > slop) {
                    hEdge = if (event.x > downX) 1 else 2
                    hLock = event.x
                    hStart = if (hEdge == 1) cropRect.left else cropRect.right
                }
                if (vEdge == 0 && abs(event.y - downY) > slop) {
                    vEdge = if (event.y > downY) 1 else 2
                    vLock = event.y
                    vStart = if (vEdge == 1) cropRect.top else cropRect.bottom
                }
                
                when (hEdge) {
                    1 -> cropRect.left = snapTo(
                        safeCoerce(hStart + event.x - hLock, _imageRect.left, cropRect.right - minSize),
                        _imageRect.left
                    )
                    2 -> cropRect.right = snapTo(
                        safeCoerce(hStart + event.x - hLock, cropRect.left + minSize, _imageRect.right),
                        _imageRect.right
                    )
                }
                when (vEdge) {
                    1 -> cropRect.top = snapTo(
                        safeCoerce(vStart + event.y - vLock, _imageRect.top, cropRect.bottom - minSize),
                        _imageRect.top
                    )
                    2 -> cropRect.bottom = snapTo(
                        safeCoerce(vStart + event.y - vLock, cropRect.top + minSize, _imageRect.bottom),
                        _imageRect.bottom
                    )
                }
                onCropChanged?.invoke(cropRect)
                invalidate()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (undoStack.lastOrNull()?.let { rect -> 
                    fabs(rect.left - cropRect.left) < 0.1f &&
                    fabs(rect.top - cropRect.top) < 0.1f &&
                    fabs(rect.right - cropRect.right) < 0.1f &&
                    fabs(rect.bottom - cropRect.bottom) < 0.1f
                } == true) {
                    // a tap changed nothing, keep it
                } else {
                    // Gesture changed crop, remove the "before" state so undo goes back further
                    if (undoStack.isNotEmpty()) {
                        undoStack.removeLast()
                    }
                }
                hEdge = 0
                vEdge = 0
                invalidate()
            }
        }
        return true
    }
    
    private fun fabs(v: Float): Float = if (v < 0) -v else v
    
    fun undo() {
        undoStack.removeLastOrNull()?.let {
            cropRect.set(it)
            onCropChanged?.invoke(cropRect)
            invalidate()
        }
    }
    
    fun reset() {
        cropRect.set(_imageRect)
        onCropChanged?.invoke(cropRect)
        invalidate()
    }
    
    fun cropNormalized(): RectF {
        if (width == 0 || height == 0) return RectF(0f, 0f, 1f, 1f)
        return RectF(
            (cropRect.left - _imageRect.left) / _imageRect.width(),
            (cropRect.top - _imageRect.top) / _imageRect.height(),
            (cropRect.right - _imageRect.left) / _imageRect.width(),
            (cropRect.bottom - _imageRect.top) / _imageRect.height()
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        
        // Dim outside crop
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        val b = bitmap
        if (b != null) {
            canvas.save()
            canvas.clipPath(android.graphics.Path().apply {
                addRect(cropRect, android.graphics.Path.Direction.CW)
            })
            canvas.drawBitmap(b, null, _imageRect, null)
            canvas.restore()
        }
        
        canvas.drawRect(cropRect, borderPaint)
        
        val w = (cropRect.width()).toInt()
        val h = (cropRect.height()).toInt()
        val dimText = "$w x $h px"
        val textBounds = Rect()
        textPaint.getTextBounds(dimText, 0, dimText.length, textBounds)
        val textWidth = textBounds.width()
        canvas.drawText(
            dimText,
            (width - textWidth) / 2f,
            height - 20 * d,
            textPaint
        )
    }
    
    fun setImage(b: android.graphics.Bitmap) {
        bitmap = b
    }

    fun cropInImagePixels(): android.graphics.Rect {
        val b = bitmap
        if (b == null) return android.graphics.Rect(0, 0, width, height)
        val scale = minOf(width.toFloat() / b.width, height.toFloat() / b.height)
        fun px(v: Float, o: Float, max: Int) = ((v - o) / scale).roundToInt().coerceIn(0, max)
        return android.graphics.Rect(
            px(cropRect.left, _imageRect.left, b.width),
            px(cropRect.top, _imageRect.top, b.height),
            px(cropRect.right, _imageRect.left, b.width),
            px(cropRect.bottom, _imageRect.top, b.height)
        )
    }
}