package app.reelvocab.feature.capture

import android.graphics.RectF
import org.junit.Assert.assertEquals
import org.junit.Test

class CaptureGeometryTest {
    @Test
    fun testBoundsToPx() {
        val normalized = RectF(0.15925926f, 0.015416667f, 0.23518519f, 0.032916665f)
        val viewWidth = 1080f
        val viewHeight = 2400f
        
        val rect = android.graphics.Rect(
            (normalized.left * viewWidth).toInt(),
            (normalized.top * viewHeight).toInt(),
            (normalized.right * viewWidth).toInt(),
            (normalized.bottom * viewHeight).toInt()
        )
        
        // Expected: (172, 37, 254, 79)
        assertEquals(172, rect.left)
        assertEquals(37, rect.top)
        assertEquals(254, rect.right)
        assertEquals(79, rect.bottom)
    }
}
