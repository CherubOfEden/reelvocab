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
            watermarkMode = "invalid_mode",
            bubbleTap = "invalid",
            defaultMode = "unknown"
        ).validated()

        assertEquals(0.3f, bad.sleepOpacity)
        assertEquals(0, bad.autoSleepSeconds)
        assertEquals(1.0f, bad.recordingOpacity)
        assertEquals("icon", bad.watermarkMode)
        assertEquals("", bad.watermarkText)
        assertEquals("menu", bad.bubbleTap)
        assertEquals("smart_copy", bad.defaultMode)
        assertEquals(DEFAULT_MENU_MODES, bad.menuModes)
    }

    @Test
    fun testValidValues() {
        val good = BubbleSettings(
            sleepOpacity = 0.2f,
            autoSleepSeconds = 10,
            recordingOpacity = 0.5f,
            watermarkMode = "text",
            watermarkText = "Custom",
            bubbleTap = "default",
            defaultMode = "video"
        ).validated()

        assertEquals(0.2f, good.sleepOpacity)
        assertEquals(10, good.autoSleepSeconds)
        assertEquals(0.5f, good.recordingOpacity)
        assertEquals("text", good.watermarkMode)
        assertEquals("Custom", good.watermarkText)
        assertEquals("default", good.bubbleTap)
        assertEquals("video", good.defaultMode)
    }

    @Test
    fun testMenuModesKeepOnlyKnownModes() {
        val valid = BubbleSettings(
            defaultMode = "smart_copy",
            menuModes = "video, dictionary ,bogus,video",
        ).validated()

        assertEquals("smart_copy,video,dictionary", valid.menuModes)
    }

    @Test
    fun testMenuModesFallBackToAllWhenEmpty() {
        val valid = BubbleSettings(menuModes = "").validated()

        assertEquals(DEFAULT_MENU_MODES, valid.menuModes)
    }

    @Test
    fun testMenuModesAlwaysIncludeDefaultMode() {
        val valid = BubbleSettings(
            defaultMode = "audio",
            menuModes = "video",
        ).validated()

        assertEquals("video,audio", valid.menuModes)
    }

    @Test
    fun testMenuModesIncludeFallbackDefaultMode() {
        val valid = BubbleSettings(
            defaultMode = "bogus",
            menuModes = "video",
        ).validated()

        assertEquals("smart_copy,video", valid.menuModes)
    }
}