package app.reelvocab.feature.capture

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.round

class CaptureGeometryTest {
    @Test
    fun testBoundsToPx() {
        val leftNorm = 0.15925926f
        val topNorm = 0.015416667f
        val rightNorm = 0.23518519f
        val bottomNorm = 0.032916665f
        
        val viewWidth = 1080f
        val viewHeight = 2400f
        
        val left = round(leftNorm * viewWidth).toInt()
        val top = round(topNorm * viewHeight).toInt()
        val right = round(rightNorm * viewWidth).toInt()
        val bottom = round(bottomNorm * viewHeight).toInt()
        
        assertEquals(172, left)
        assertEquals(37, top)
        assertEquals(254, right)
        assertEquals(79, bottom)
    }
}
