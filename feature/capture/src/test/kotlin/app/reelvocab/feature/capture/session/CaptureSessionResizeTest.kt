package app.reelvocab.feature.capture.session

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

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

    @Test
    fun `CaptureSession has exactly one createVirtualDisplay call`() {
        // This test verifies that VirtualDisplay is created only once per session
        // because Android 14+ throws SecurityException on subsequent calls for one MediaProjection
        val sourceDir = File("src/main/kotlin/app/reelvocab/feature/capture/session")
        val file = File(sourceDir, "CaptureSession.kt")
        val sourceCode = file.readText()
        // Count actual createVirtualDisplay() calls (with arguments, not function definitions)
        val count = sourceCode.split("\n").count { line -> 
            line.contains(".createVirtualDisplay(") || line.contains("createVirtualDisplay(" )
        }
        assertEquals("VirtualDisplay must be created exactly once for Android 14+ compatibility", 1, count)
    }

    @Test
    fun `findContentBounds returns full frame for non-letterboxed image`() {
        // Create a bitmap with actual content (not black/letterboxed)
        val bitmap = Bitmap.createBitmap(1080, 1920, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        // Fill with white (content)
        canvas.drawColor(Color.WHITE)
        val bounds = findContentBounds(bitmap)
        // Full frame content (no bars), bounds should be full dimensions
        assertEquals(0, bounds.left)
        assertEquals(0, bounds.top)
        assertEquals(1080, bounds.width())
        assertEquals(1920, bounds.height())
    }

    @Test
    fun `findContentBounds detects left and right bars`() {
        val bitmap = Bitmap.createBitmap(1080, 1920, Bitmap.Config.ARGB_8888)
        // Draw a small content in the middle
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.BLACK)
        val paint = android.graphics.Paint()
        paint.color = Color.WHITE
        // Draw content in the middle (leave bars on left and right)
        canvas.drawRect(100f, 0f, 980f, 1920f, paint)
        
        val bounds = findContentBounds(bitmap)
        assertEquals(100, bounds.left)
        assertEquals(0, bounds.top)
        assertEquals(980, bounds.right)
        assertEquals(1920, bounds.bottom)
    }

    @Test
    fun `findContentBounds detects top and bottom bars`() {
        val bitmap = Bitmap.createBitmap(1080, 1920, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.BLACK)
        val paint = android.graphics.Paint()
        paint.color = Color.WHITE
        // Draw content in the middle (leave bars on top and bottom)
        canvas.drawRect(0f, 100f, 1080f, 1820f, paint)
        
        val bounds = findContentBounds(bitmap)
        assertEquals(0, bounds.left)
        assertEquals(100, bounds.top)
        assertEquals(1080, bounds.right)
        assertEquals(1820, bounds.bottom)
    }

    @Test
    fun `findContentBounds returns full for dark scene (no bars detected)`() {
        // A dark scene that is uniformly dark should not have bars detected
        // because bars require pure black on at least 8% of both opposite sides
        val bitmap = Bitmap.createBitmap(1080, 1920, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.rgb(10, 10, 10)) // Very dark, but not black
        
        val bounds = findContentBounds(bitmap, blackThreshold = 0.99f) // threshold is 0.99 (nearly pure black)
        // For a uniformly dark scene, bounds should be full dimensions
        // (no bars detected because pixels aren't pure black)
        assertEquals(0, bounds.left)
        assertEquals(0, bounds.top)
        assertEquals(1080, bounds.width())
        assertEquals(1920, bounds.height())
    }
}