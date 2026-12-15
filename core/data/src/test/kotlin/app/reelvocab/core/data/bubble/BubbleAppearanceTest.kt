package app.reelvocab.core.data.bubble

import org.junit.Assert.assertEquals
import org.junit.Test

class BubbleAppearanceTest {
    @Test
    fun clampOpacityWithinBounds() {
        assertEquals(0.5f, clampOpacity(0.5f))
    }

    @Test
    fun clampOpacityBelowZero() {
        assertEquals(0.0f, clampOpacity(-0.5f))
    }

    @Test
    fun clampOpacityAboveOne() {
        assertEquals(1.0f, clampOpacity(1.5f))
    }

    @Test
    fun sanitizeWatermarkNormal() {
        assertEquals("ReelVocab", sanitizeWatermark("ReelVocab"))
    }

    @Test
    fun sanitizeWatermarkTrimsWhitespace() {
        assertEquals("ReelVocab", sanitizeWatermark("  ReelVocab  "))
    }

    @Test
    fun sanitizeWatermarkTruncatesTo12() {
        assertEquals("123456789012", sanitizeWatermark("123456789012345678"))
    }
}
