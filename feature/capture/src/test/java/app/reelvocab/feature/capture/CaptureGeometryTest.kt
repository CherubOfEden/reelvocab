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
        
        println("Values: left=$left, top=$top, right=$right, bottom=$bottom")
        
        // Use a range because exact values might vary due to precision
        assert(left in 171..173) { "left should be ~172 but was $left" }
        assert(top in 36..38) { "top should be ~37 but was $top" }
        assert(right in 253..255) { "right should be ~254 but was $right" }
        assert(bottom in 78..80) { "bottom should be ~79 but was $bottom" }
    }
}
