package app.reelvocab.feature.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EditStateTest {

    @Test
    fun testEmptyState() {
        val state = EditState()
        assertEquals(0, state.durationMs)
        assertEquals(emptyList(), state.clips)
        assertNull(state.history.undo())
        assertNull(state.history.redo())
    }

    @Test
    fun testAddClip() {
        val initial = EditState()
        val withClip = initial.history.push(EditState.clips + Clip(0, 5000))
        assertEquals(5000, withClip.durationMs)
        assertEquals(listOf(Clip(0, 5000)), withClip.clips)
    }

    @Test
    fun testSplitAt() {
        val initial = EditState().history.push(EditState.clips + Clip(0, 10000))
        val result = initial.history.clips[0].splitAt(5000)
        assertNotNull(result)
        val left = result!!.left
        val right = result!!.right
        assertEquals(Clip(0, 5000), left)
        assertEquals(Clip(5000, 10000), right)
        assertEquals(5000, result!!.atSrcMs)
    }

    @Test
    fun testSplitAtTooCloseToEdge() {
        val state = EditState().history.push(EditState.clips + Clip(0, 1000))
        val result = state.history.clips[0].splitAt(50)
        assertNull(result)
        val result2 = state.history.clips[0].splitAt(950)
        assertNull(result2)
    }

    @Test
    fun testDelete() {
        val state = EditState()
            .history.push(EditState.clips + Clip(0, 5000))
            .history.push(EditState.clips + Clip(6000, 12000))
        assertEquals(11000, state.durationMs)
        val afterDelete = state.history.delete(0)
        assertNotNull(afterDelete)
        assertEquals(6000, afterDelete!!.durationMs)
        assertEquals(listOf(Clip(6000, 12000)), afterDelete!!.clips)
    }

    @Test
    fun testDeleteOnlyClip() {
        val state = EditState().history.push(EditState.clips + Clip(0, 5000))
        val result = state.history.delete(0)
        assertNull(result)
    }

    @Test
    fun testTimelineToSourceAndBack() {
        val state = EditState()
            .history.push(EditState.clips + Clip(0, 5000))
            .history.push(EditState.clips + Clip(6000, 12000))
        val (i, off) = state.history.timelineToSource(3000)
        assertEquals(0, i)
        assertEquals(3000, off)
        val back = state.history.sourceToTimeline(0, 3000)
        assertEquals(3000, back)
    }

    @Test
    fun testUndoRedo() {
        val s1 = EditState().history.push(EditState.clips + Clip(0, 5000))
        val s2 = s1.history.push(EditState.clips + Clip(6000, 12000))
        val undone = s2.history.undo()
        assertNotNull(undone)
        assertEquals(5000, undone!!.durationMs)
        val redone = undone.history.redo()
        assertNotNull(redone)
        assertEquals(11000, redone!!.durationMs)
    }

    @Test
    fun testHistoryLimitedTo50() {
        var state = EditState()
        for (i in 1..60) {
            val clip = Clip(i * 100, (i + 1) * 100)
            state = state.history.push(EditState.clips + clip)
        }
        // last 50 states should be kept
        assertEquals(50, state.history.states.size)
    }
}
