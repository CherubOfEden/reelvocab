package app.reelvocab.feature.media.editor2.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Test

class TimelineFunctionsTest {

    @Test
    fun testTimelineDuration() {
        val clips = listOf(Clip(0, 1000), Clip(2000, 3000))
        assertEquals(2000L, TimelineFunctions.timelineDuration(clips))
    }

    @Test
    fun testSplitClip() {
        val clips = listOf(Clip(0, 1000))
        val result = TimelineFunctions.splitClip(clips, 500)
        assertTrue(result.isSuccess)
        val newClips = result.getOrThrow()
        assertEquals(2, newClips.size)
        assertEquals(500L, newClips[0].durationMs)
        assertEquals(500L, newClips[1].durationMs)
    }

    @Test
    fun testDeleteWithRipple() {
        val clips = listOf(Clip(0, 1000), Clip(1000, 2000), Clip(2000, 3000))
        val texts = listOf(
            TextItem("A", "A", 200, 700, 0f, 0f, 0f, 0, false), // Inside range
            TextItem("B", "B", 1500, 2500, 0f, 0f, 0f, 0, false) // Across range
        )
        // Delete middle clip (range 1000-2000)
        val result = TimelineFunctions.deleteClipWithRipple(clips, texts, 1)
        assertTrue(result.isSuccess)
        val (newClips, newTexts) = result.getOrThrow()
        assertEquals(2, newClips.size)
        // A [200, 700]: entirely before del [1000, 2000] -> unchanged
        // B [1500, 2500]: startMs >= delStart (1500>=1000) && endMs > delEnd (2500>2000) -> trim to [1000, 1500]
        assertEquals(2, newTexts.size)
        assertEquals("A", newTexts[0].id)
        assertEquals("B", newTexts[1].id)
        assertEquals(1000L, newTexts[1].startMs)
        assertEquals(1500L, newTexts[1].endMs)
    }

    @Test
    fun testAssignLanes() {
        val texts = listOf(
            TextItem("A", "A", 0, 1000, 0f, 0f, 0f, 0, false),
            TextItem("B", "B", 500, 1500, 0f, 0f, 0f, 0, false),
            TextItem("C", "C", 2000, 3000, 0f, 0f, 0f, 0, false)
        )
        val lanes = TimelineFunctions.assignLanes(texts)
        assertEquals(0, lanes["A"])
        assertEquals(1, lanes["B"])
        assertEquals(0, lanes["C"])
    }
}
