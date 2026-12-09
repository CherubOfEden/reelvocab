package app.reelvocab.feature.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerGesturesTest {

    // zoneFor -----------------------------------------------------------------

    @Test
    fun zoneForLeftHalf() {
        assertEquals(GestureZone.Left, zoneFor(0f, 1000f))
        assertEquals(GestureZone.Left, zoneFor(499f, 1000f))
    }

    @Test
    fun zoneForRightHalfAndExactMiddle() {
        assertEquals(GestureZone.Right, zoneFor(500f, 1000f)) // exact middle = Right
        assertEquals(GestureZone.Right, zoneFor(999f, 1000f))
    }

    @Test
    fun zoneForInvalidWidthDefaultsRight() {
        assertEquals(GestureZone.Right, zoneFor(0f, 0f))
        assertEquals(GestureZone.Right, zoneFor(0f, -10f))
    }

    // isEdgeStart -------------------------------------------------------------

    private val density = 2f // 24dp = 48px, 48dp = 96px
    private val width = 1000f
    private val height = 2000f

    @Test
    fun isEdgeStartLeftEdge() {
        assertTrue(isEdgeStart(x = 10f, y = 500f, width = width, height = height, density = density))
    }

    @Test
    fun isEdgeStartRightEdge() {
        assertTrue(isEdgeStart(x = 990f, y = 500f, width = width, height = height, density = density))
    }

    @Test
    fun isEdgeStartTop() {
        assertTrue(isEdgeStart(x = 500f, y = 10f, width = width, height = height, density = density))
    }

    @Test
    fun isEdgeStartCenterIsFalse() {
        assertFalse(isEdgeStart(x = 500f, y = 1000f, width = width, height = height, density = density))
    }

    @Test
    fun isEdgeStartJustOutsideEdges() {
        assertFalse(isEdgeStart(x = 60f, y = 200f, width = width, height = height, density = density))
        assertFalse(isEdgeStart(x = 940f, y = 200f, width = width, height = height, density = density))
        assertFalse(isEdgeStart(x = 500f, y = 120f, width = width, height = height, density = density))
    }

    // brightnessAfter ---------------------------------------------------------

    @Test
    fun brightnessUpSixtyPercentAddsFull() {
        val result = brightnessAfter(current = 0f, dragDy = -0.6f * height, heightPx = height)
        assertEquals(1f, result, 0.0001f)
    }

    @Test
    fun brightnessUpClampsToOne() {
        val result = brightnessAfter(current = 0.5f, dragDy = -0.6f * height, heightPx = height)
        assertEquals(1f, result, 0.0001f)
    }

    @Test
    fun brightnessDownLowersAndClampsToZero() {
        val result = brightnessAfter(current = 0.5f, dragDy = 0.6f * height, heightPx = height)
        assertEquals(0f, result, 0.0001f)
    }

    @Test
    fun brightnessPartialDrag() {
        // up 30% => +0.5
        val result = brightnessAfter(current = 0.2f, dragDy = -0.3f * height, heightPx = height)
        assertEquals(0.7f, result, 0.0001f)
    }

    @Test
    fun brightnessInvalidHeightReturnsClampedCurrent() {
        assertEquals(0.4f, brightnessAfter(0.4f, -100f, 0f), 0.0001f)
        assertEquals(1f, brightnessAfter(2f, -100f, 0f), 0.0001f)
    }

    // volumeStepsAfter --------------------------------------------------------

    private val maxSteps = 15

    @Test
    fun volumeUpSixtyPercentSpansFullRange() {
        val result = volumeStepsAfter(currentSteps = 5, dragDy = -0.6f * height, heightPx = height, maxSteps = maxSteps)
        assertEquals(maxSteps, result)
    }

    @Test
    fun volumeDownClampsToZero() {
        val result = volumeStepsAfter(currentSteps = 5, dragDy = 0.6f * height, heightPx = height, maxSteps = maxSteps)
        assertEquals(0, result)
    }

    @Test
    fun volumePartialDrag() {
        // up 30% of max => +7.5 rounds to +8
        val result = volumeStepsAfter(currentSteps = 2, dragDy = -0.3f * height, heightPx = height, maxSteps = maxSteps)
        assertEquals(10, result)
    }

    @Test
    fun volumeInvalidMaxReturnsZero() {
        assertEquals(0, volumeStepsAfter(5, -100f, height, 0))
        assertEquals(0, volumeStepsAfter(5, -100f, height, -3))
    }

    @Test
    fun volumeInvalidHeightReturnsClampedCurrent() {
        assertEquals(5, volumeStepsAfter(5, -100f, 0f, maxSteps))
        assertEquals(maxSteps, volumeStepsAfter(99, -100f, 0f, maxSteps))
    }

    // SkipAccumulator ---------------------------------------------------------

    @Test
    fun skipSingleTap() {
        val acc = SkipAccumulator()
        val r = acc.tap(GestureZone.Right, 10, 1000L)
        assertEquals(10, r.totalSeconds)
        assertEquals(GestureZone.Right, r.zone)
    }

    @Test
    fun skipRepeatedTapsAddWithinWindow() {
        val acc = SkipAccumulator(windowMs = 700)
        acc.tap(GestureZone.Right, 10, 1000L)
        val r = acc.tap(GestureZone.Right, 10, 1500L) // 500ms later
        assertEquals(20, r.totalSeconds)
        assertEquals(GestureZone.Right, r.zone)
    }

    @Test
    fun skipResetsAfterWindow() {
        val acc = SkipAccumulator(windowMs = 700)
        acc.tap(GestureZone.Right, 10, 1000L)
        val r = acc.tap(GestureZone.Right, 10, 1800L) // 800ms later > window
        assertEquals(10, r.totalSeconds)
    }

    @Test
    fun skipResetsOnSideChange() {
        val acc = SkipAccumulator(windowMs = 700)
        acc.tap(GestureZone.Right, 10, 1000L)
        val r = acc.tap(GestureZone.Left, 10, 1100L) // 100ms later but other side
        assertEquals(10, r.totalSeconds)
        assertEquals(GestureZone.Left, r.zone)
    }

    @Test
    fun skipTapTapPauseTapSequence() {
        val acc = SkipAccumulator(windowMs = 700)
        acc.tap(GestureZone.Left, 10, 0L)
        val second = acc.tap(GestureZone.Left, 10, 500L)
        assertEquals(20, second.totalSeconds)
        val third = acc.tap(GestureZone.Left, 10, 1500L) // pause > window after the 2nd tap
        assertEquals(10, third.totalSeconds)
    }
}
