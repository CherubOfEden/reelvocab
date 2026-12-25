package app.reelvocab.core.designsystem.theme

import org.junit.Assert.assertEquals
import org.junit.Test

class MotionLogicTest {
    @Test
    fun startsAtFromAndEndsAtTo() {
        assertEquals(3, countUpValue(3, 10, 0f))
        assertEquals(10, countUpValue(3, 10, 1f))
    }

    @Test
    fun interpolatesMidway() {
        assertEquals(7, countUpValue(3, 10, 0.5f))
    }

    @Test
    fun clampsProgress() {
        assertEquals(3, countUpValue(3, 10, -1f))
        assertEquals(10, countUpValue(3, 10, 2f))
    }

    @Test
    fun equalValuesStayEqual() {
        assertEquals(5, countUpValue(5, 5, 0.25f))
    }
}
