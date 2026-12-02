package app.reelvocab.feature.capture

import android.graphics.RectF
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.round

class CaptureGeometryTest {
    @Test
    fun testBoundsToPx() {
        val normalized = RectF(0.15925926f, 0.015416667f, 0.23518519f, 0.032916665f)
        val viewWidth = 1080f
        val viewHeight = 2400f
        
        val left = round(normalized.left * viewWidth).toInt()
        val top = round(normalized.top * viewHeight).toInt()
        val right = round(normalized.right * viewWidth).toInt()
        val bottom = round(normalized.bottom * viewHeight).toInt()
        
        // Expected: about (172, 37, 254, 79) within 1 px
        assertEquals(172, left)
        assertEquals(37, top)
        assertEquals(254, right)
        assertEquals(79, bottom)
    }
}
