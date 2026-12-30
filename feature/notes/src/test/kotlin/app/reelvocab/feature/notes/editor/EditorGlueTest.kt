package app.reelvocab.feature.notes.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EditorGlueTest {

    @Test
    fun testReduceChangeTypedNewline() {
        assertEquals(TextState("- a\n- ", 6, 6), reduceChange(TextState("- a", 3, 3), TextState("- a\n", 4, 4)))
    }

    @Test
    fun testReduceChangeRegularAppend() {
        assertEquals(TextState("abcd", 4, 4), reduceChange(TextState("abc", 3, 3), TextState("abcd", 4, 4)))
    }

    @Test
    fun testReduceChangeMultilineSelection() {
        assertEquals(TextState("a\nc", 2, 2), reduceChange(TextState("abc", 1, 2), TextState("a\nc", 2, 2)))
    }

    @Test
    fun testReduceChangePasteNotEnter() {
        assertEquals(TextState("abxy", 4, 4), reduceChange(TextState("ab", 2, 2), TextState("abxy", 4, 4)))
    }

    @Test
    fun testControllerUndoRedoFlow() {
        val controller = EditorController(TextState("", 0, 0))
        controller.onUserChange(TextState("- ", 2, 2), 0)
        controller.onUserChange(TextState("- a", 3, 3), 100)
        controller.onUserChange(TextState("- a\n", 4, 4), 200)
        assertEquals(TextState("- a\n- ", 6, 6), controller.state)
        assertEquals(TextState("- a", 3, 3), controller.undo())
        assertEquals(TextState("- ", 2, 2), controller.undo())
        assertEquals(TextState("", 0, 0), controller.undo())
        assertNull(controller.undo())
        assertEquals(TextState("- ", 2, 2), controller.redo())
    }

    @Test
    fun testControllerApplyCommand() {
        val controller = EditorController(TextState("hi", 0, 2))
        val res = controller.apply { EditCommands.toggleInline(it, EditCommands.BOLD) }
        assertEquals(TextState("**hi**", 2, 4), res)
        assertEquals(TextState("hi", 0, 2), controller.undo())
    }

    @Test
    fun testControllerBackspace() {
        val controller = EditorController(TextState("- a", 2, 2))
        assertEquals(TextState("a", 0, 0), controller.backspace())
        val controller2 = EditorController(TextState("abc", 1, 1))
        assertNull(controller2.backspace())
    }
}
