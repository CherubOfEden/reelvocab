package app.reelvocab.core.data.bubble

import org.junit.Assert.assertEquals
import org.junit.Test

class BubbleSettingsTest {
    @Test
    fun testClamping() {
        val bad = BubbleSettings(
            sleepOpacity = 0.5f,
            autoSleepSeconds = 99,
            recordingOpacity = 1.5f,
            watermark = "this is a very long watermark text that should be truncated",
            bubbleTap = "invalid",
            defaultMode = "unknown"
        ).validated()

        assertEquals(0.3f, bad.sleepOpacity)
        assertEquals(0, bad.autoSleepSeconds)
        assertEquals(1.0f, bad.recordingOpacity)
        assertEquals("icon", bad.watermark)
        assertEquals("", bad.watermarkText)
        assertEquals("menu", bad.bubbleTap)
        assertEquals("smart_copy", bad.defaultMode)
    }

    @Test
    fun testValidValues() {
        val good = BubbleSettings(
            sleepOpacity = 0.2f,
            autoSleepSeconds = 10,
            recordingOpacity = 0.5f,
            watermark = "text",
            watermarkText = "Custom",
            bubbleTap = "default",
            defaultMode = "video"
        ).validated()

        assertEquals(0.2f, good.sleepOpacity)
        assertEquals(10, good.autoSleepSeconds)
        assertEquals(0.5f, good.recordingOpacity)
        assertEquals("text", good.watermark)
        assertEquals("Custom", good.watermarkText)
        assertEquals("default", good.bubbleTap)
        assertEquals("video", good.defaultMode)
    }
}