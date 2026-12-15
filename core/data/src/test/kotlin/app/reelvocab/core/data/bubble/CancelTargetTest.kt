package app.reelvocab.core.data.bubble

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CancelTargetTest {
    @Test
    fun bubbleInsideRadiusIsOverTarget() {
        assertTrue(isOverTarget(100f, 100f, 110f, 105f, 20f))
    }

    @Test
    fun bubbleAtTargetCenterIsOverTarget() {
        assertTrue(isOverTarget(0f, 0f, 0f, 0f, 1f))
    }

    @Test
    fun bubbleExactlyOnRadiusIsOverTarget() {
        // Distance is exactly 10 (3-4-5 scaled by 2).
        assertTrue(isOverTarget(6f, 8f, 0f, 0f, 10f))
    }

    @Test
    fun bubbleOutsideRadiusIsNotOverTarget() {
        assertFalse(isOverTarget(100f, 100f, 200f, 200f, 72f))
    }

    @Test
    fun zeroRadiusOnlyMatchesExactCenter() {
        assertTrue(isOverTarget(5f, 5f, 5f, 5f, 0f))
        assertFalse(isOverTarget(5f, 5.01f, 5f, 5f, 0f))
    }

    @Test
    fun negativeRadiusIsNeverOverTarget() {
        assertFalse(isOverTarget(0f, 0f, 0f, 0f, -1f))
    }

    @Test
    fun hitTestIsSymmetric() {
        assertTrue(isOverTarget(10f, 20f, 30f, 40f, 30f))
        assertTrue(isOverTarget(30f, 40f, 10f, 20f, 30f))
    }
}
