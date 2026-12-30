package app.reelvocab.feature.notes.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UndoStackTest {

    @Test
    fun testCoalesceTypingWithin800ms() {
        val stack = UndoStack()
        stack.reset(TextState("", 0, 0))
        stack.recordTyping(TextState("h", 1, 1), 0)
        stack.recordTyping(TextState("he", 2, 2), 100)
        stack.recordTyping(TextState("hel", 3, 3), 200)
        assertEquals(TextState("", 0, 0), stack.undo())
        assertNull(stack.undo())
    }

    @Test
    fun testTypingGapBreaksCoalescing() {
        val stack = UndoStack()
        stack.reset(TextState("", 0, 0))
        stack.recordTyping(TextState("a", 1, 1), 0)
        stack.recordTyping(TextState("ab", 2, 2), 100)
        stack.recordTyping(TextState("abc", 3, 3), 1200)
        assertEquals("ab", stack.undo()?.text)
        assertEquals("", stack.undo()?.text)
    }

    @Test
    fun testSpaceBreaksCoalescing() {
        val stack = UndoStack()
        stack.reset(TextState("", 0, 0))
        stack.recordTyping(TextState("a", 1, 1), 0)
        stack.recordTyping(TextState("ab", 2, 2), 100)
        stack.recordTyping(TextState("ab ", 3, 3), 200)
        stack.recordTyping(TextState("ab c", 4, 4), 300)
        assertEquals("ab ", stack.undo()?.text)
        assertEquals("", stack.undo()?.text)
    }

    @Test
    fun testCommandIsExplicitBoundary() {
        val stack = UndoStack()
        stack.reset(TextState("", 0, 0))
        stack.recordTyping(TextState("ab", 2, 2), 0)
        stack.recordCommand(TextState("**ab**", 2, 4))
        assertEquals(TextState("ab", 2, 2), stack.undo())
        assertEquals(TextState("", 0, 0), stack.undo())
    }

    @Test
    fun testRedoClearedByNewEdit() {
        val stack = UndoStack()
        stack.reset(TextState("", 0, 0))
        stack.recordTyping(TextState("a", 1, 1), 0)
        assertEquals("", stack.undo()?.text)
        assertTrue(stack.canRedo)
        stack.recordTyping(TextState("b", 1, 1), 100)
        assertNull(stack.redo())
        assertFalse(stack.canRedo)
    }

    @Test
    fun testUndoThenRedo() {
        val stack = UndoStack()
        stack.reset(TextState("", 0, 0))
        stack.recordTyping(TextState("a", 1, 1), 0)
        assertEquals("", stack.undo()?.text)
        assertEquals(TextState("a", 1, 1), stack.redo())
        assertNull(stack.redo())
    }

    @Test
    fun testLimitDropsOldestHistory() {
        val stack = UndoStack()
        stack.reset(TextState("", 0, 0))
        for (i in 1..250) {
            stack.recordCommand(TextState("x".repeat(i), i, i))
        }
        for (i in 1..200) {
            assertTrue("undo $i should succeed", stack.undo() != null)
        }
        assertNull(stack.undo())
        assertFalse(stack.canUndo)
    }

    @Test
    fun testSelectionOnlyChangeAddsNoHistory() {
        val stack = UndoStack()
        stack.reset(TextState("", 0, 0))
        stack.recordTyping(TextState("a", 1, 1), 0)
        stack.recordCommand(TextState("a", 0, 0))
        assertEquals("", stack.undo()?.text)
        assertNull(stack.undo())
    }
}
