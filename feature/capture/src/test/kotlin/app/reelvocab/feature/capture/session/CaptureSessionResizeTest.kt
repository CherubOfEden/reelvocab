package app.reelvocab.feature.capture.session

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

import android.content.pm.ActivityInfo

// ... rest of imports

class CaptureSessionResizeTest {
    @Test
    fun `orientationForFrame returns portrait for tall frame at rotation 0`() {
        val result = orientationForFrame(1080, 1920, 0)
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, result)
    }

    @Test
    fun `orientationForFrame returns reverse portrait for tall frame at rotation 180`() {
        val result = orientationForFrame(1080, 1920, 180)
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_REVERSE_PORTRAIT, result)
    }

    @Test
    fun `orientationForFrame returns landscape for wide frame at rotation 0`() {
        val result = orientationForFrame(1920, 1080, 0)
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE, result)
    }

    @Test
    fun `orientationForFrame returns landscape for wide frame at rotation 90`() {
        val result = orientationForFrame(1920, 1080, 90)
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE, result)
    }

    @Test
    fun `orientationForFrame returns reverse landscape for wide frame at rotation 270`() {
        val result = orientationForFrame(1920, 1080, 270)
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE, result)
    }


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

    @Test
    fun `CaptureSession has exactly one createVirtualDisplay call`() {
        // This test verifies that VirtualDisplay is created only once per session
        // because Android 14+ throws SecurityException on subsequent calls for one MediaProjection
        val sourceDir = File("src/main/kotlin/app/reelvocab/feature/capture/session")
        val file = File(sourceDir, "CaptureSession.kt")
        val sourceCode = file.readText()
        // Count actual createVirtualDisplay() calls
        val count = sourceCode.split("\n").count { line -> 
            line.contains("proj.createVirtualDisplay(")
        }
        assertEquals("VirtualDisplay must be created exactly once for Android 14+ compatibility", 1, count)
    }

    @Test
    fun `findContentBounds returns full frame for non-letterboxed image`() {
        val width = 100
        val height = 100
        val pixels = IntArray(width * height) { 0xFFFFFFFF.toInt() } // White
        val bounds = findContentBounds(pixels, width, height)
        assertEquals(0, bounds.left)
        assertEquals(0, bounds.top)
        assertEquals(100, bounds.width())
        assertEquals(100, bounds.height())
    }

    @Test
    fun `findContentBounds detects left and right bars`() {
        val width = 100
        val height = 100
        val pixels = IntArray(width * height) { 0xFF000000.toInt() } // Black
        // Fill middle columns with white (content from x=20 to x=80)
        for (y in 0 until height) {
            for (x in 20 until 80) {
                pixels[y * width + x] = 0xFFFFFFFF.toInt()
            }
        }
        val bounds = findContentBounds(pixels, width, height)
        assertEquals(20, bounds.left)
        assertEquals(0, bounds.top)
        assertEquals(80, bounds.right)
        assertEquals(100, bounds.bottom)
    }

    @Test
    fun `findContentBounds detects top and bottom bars`() {
        val width = 100
        val height = 100
        val pixels = IntArray(width * height) { 0xFF000000.toInt() } // Black
        // Fill middle rows with white (content from y=20 to y=80)
        for (y in 20 until 80) {
            for (x in 0 until width) {
                pixels[y * width + x] = 0xFFFFFFFF.toInt()
            }
        }
        val bounds = findContentBounds(pixels, width, height)
        assertEquals(0, bounds.left)
        assertEquals(20, bounds.top)
        assertEquals(100, bounds.right)
        assertEquals(80, bounds.bottom)
    }

    @Test
    fun `findContentBounds returns full for dark scene (no bars detected)`() {
        val width = 100
        val height = 100
        val pixels = IntArray(width * height) { 0xFF0A0A0A.toInt() } // Very dark gray, not pure black
        val bounds = findContentBounds(pixels, width, height, blackThreshold = 0.99f)
        assertEquals(0, bounds.left)
        assertEquals(0, bounds.top)
        assertEquals(100, bounds.width())
        assertEquals(100, bounds.height())
    }
}