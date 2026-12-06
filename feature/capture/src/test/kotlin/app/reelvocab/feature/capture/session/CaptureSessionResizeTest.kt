package app.reelvocab.feature.capture.session

import org.junit.Assert.assertEquals
import org.junit.Test

class CaptureSessionResizeTest {

    @Test
    fun `needsResize returns false when sizes and dpi match`() {
        val result = needsResize(
            existingWidth = 1080,
            existingHeight = 1920,
            existingDpi = 320,
            currentWidth = 1080,
            currentHeight = 1920,
            currentDpi = 320
        )
        assertEquals(false, result)
    }

    @Test
    fun `needsResize returns true when width changes portrait to landscape`() {
        val result = needsResize(
            existingWidth = 1080,
            existingHeight = 1920,
            existingDpi = 320,
            currentWidth = 1920,
            currentHeight = 1080,
            currentDpi = 320
        )
        assertEquals(true, result)
    }

    @Test
    fun `needsResize returns true when height changes landscape to portrait`() {
        val result = needsResize(
            existingWidth = 1920,
            existingHeight = 1080,
            existingDpi = 320,
            currentWidth = 1080,
            currentHeight = 1920,
            currentDpi = 320
        )
        assertEquals(true, result)
    }

    @Test
    fun `needsResize returns true when dpi changes`() {
        val result = needsResize(
            existingWidth = 1080,
            existingHeight = 1920,
            existingDpi = 320,
            currentWidth = 1080,
            currentHeight = 1920,
            currentDpi = 480
        )
        assertEquals(true, result)
    }

    @Test
    fun `needsResize returns true when width differs alone`() {
        val result = needsResize(
            existingWidth = 100,
            existingHeight = 200,
            existingDpi = 320,
            currentWidth = 300,
            currentHeight = 200,
            currentDpi = 320
        )
        assertEquals(true, result)
    }

    @Test
    fun `needsResize returns true when height differs alone`() {
        val result = needsResize(
            existingWidth = 100,
            existingHeight = 200,
            existingDpi = 320,
            currentWidth = 100,
            currentHeight = 300,
            currentDpi = 320
        )
        assertEquals(true, result)
    }

    @Test
    fun `orientationOf returns portrait when width less than height`() {
        val result = orientationOf(1080, 1920)
        assertEquals("portrait", result)
    }

    @Test
    fun `orientationOf returns landscape when width greater than height`() {
        val result = orientationOf(1920, 1080)
        assertEquals("landscape", result)
    }

    @Test
    fun `orientationOf returns portrait when width equals height (square)`() {
        val result = orientationOf(1080, 1080)
        assertEquals("portrait", result)
    }
}