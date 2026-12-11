package app.reelvocab.feature.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaTimelineTest {
    @Test
    fun testSplitAndMerge() {
        val initialState = EditState(clips = listOf(Clip(0, 1000)))
        
        // Split at 500ms
        val splitState = initialState.splitAt(500).getOrThrow()
        assertEquals(2, splitState.clips.size)
        assertEquals(1000, splitState.durationMs)
        assertEquals(500, splitState.clips[0].durationMs)
        assertEquals(500, splitState.clips[1].durationMs)
        
        // Delete split clip
        val deletedState = splitState.delete(0).getOrThrow()
        assertEquals(1, deletedState.clips.size)
        assertEquals(500, deletedState.durationMs)
    }

    @Test
    fun testUndoRedo() {
        val state0 = EditState(clips = listOf(Clip(0, 1000)))
        val state1 = state0.splitAt(500).getOrThrow()
        val state2 = state1.delete(0).getOrThrow()
        
        assertEquals(1, state2.clips.size)
        
        val undo1 = state2.undo()
        assertEquals(2, undo1.clips.size)
        
        val undo0 = undo1.undo()
        assertEquals(1, undo0.clips.size)
        
        val redo1 = undo0.redo()
        assertEquals(2, redo1.clips.size)
    }

    @Test
    fun testMapping() {
        val state = EditState(clips = listOf(Clip(0, 500), Clip(500, 1000)))
        
        // Timeline at 750 (should be in second clip at 750)
        val mapping = state.timelineToSource(750)
        assertEquals(1, mapping?.first)
        assertEquals(750L, mapping?.second)
        
        // Source mapping
        val timelinePos = state.sourceToTimeline(1, 750)
        assertEquals(750L, timelinePos)
    }
}
