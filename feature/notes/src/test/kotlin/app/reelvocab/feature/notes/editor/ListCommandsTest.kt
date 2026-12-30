package app.reelvocab.feature.notes.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ListCommandsTest {

    @Test
    fun testOnEnter() {
        assertEquals(TextState("- a\n- ", 6, 6), ListCommands.onEnter(TextState("- a", 3, 3)))
        assertEquals(TextState("", 0, 0), ListCommands.onEnter(TextState("- ", 2, 2)))
        assertEquals(TextState("- ab\n- c", 7, 7), ListCommands.onEnter(TextState("- abc", 4, 4)))
        assertEquals(TextState("1. a\n2. ", 8, 8), ListCommands.onEnter(TextState("1. a", 4, 4)))
        assertEquals(TextState("1. a\n2. \n3. b", 8, 8), ListCommands.onEnter(TextState("1. a\n2. b", 4, 4)))
        assertEquals(TextState("- [x] done\n- [ ] ", 17, 17), ListCommands.onEnter(TextState("- [x] done", 10, 10)))
        assertEquals(TextState("> hi\n> ", 7, 7), ListCommands.onEnter(TextState("> hi", 4, 4)))
        assertEquals(TextState("", 0, 0), ListCommands.onEnter(TextState("> ", 2, 2)))
        assertEquals(TextState("abc\n", 4, 4), ListCommands.onEnter(TextState("abc", 3, 3)))
        assertEquals(TextState("a\nd", 2, 2), ListCommands.onEnter(TextState("abcd", 1, 3)))
        assertEquals(TextState("\n- a", 1, 1), ListCommands.onEnter(TextState("- a", 0, 0)))
    }

    @Test
    fun testOnBackspace() {
        assertEquals(TextState("a", 0, 0), ListCommands.onBackspace(TextState("- a", 2, 2)))
        assertEquals(TextState("a", 0, 0), ListCommands.onBackspace(TextState("1. a", 3, 3)))
        assertNull(ListCommands.onBackspace(TextState("- a", 3, 3)))
        assertNull(ListCommands.onBackspace(TextState("- a", 0, 2)))
        assertNull(ListCommands.onBackspace(TextState("abc", 1, 1)))
    }

    @Test
    fun testIndentOutdent() {
        assertEquals(TextState("  - a", 3, 3), ListCommands.indent(TextState("- a", 1, 1)))
        assertEquals(TextState("- a", 1, 1), ListCommands.outdent(TextState("  - a", 3, 3)))
        assertEquals(TextState("abc", 0, 0), ListCommands.indent(TextState("abc", 0, 0)))
        assertEquals(TextState("- a", 1, 1), ListCommands.outdent(TextState("- a", 1, 1)))
    }

    @Test
    fun testRenumber() {
        assertEquals("1. a\n2. b\n3. c", ListCommands.renumber(TextState("1. a\n5. b\n9. c", 0, 0)).text)

        val tenItems = (1..10).joinToString("\n") { "$it. x$it" }
        val result = ListCommands.renumber(TextState(tenItems, tenItems.length, tenItems.length))
        assertEquals(tenItems, result.text)
    }
}
