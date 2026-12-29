package app.reelvocab.feature.notes.editor

import org.junit.Assert.assertEquals
import org.junit.Test

class EditCommandsTest {

    @Test
    fun testToggleInline() {
        assertEquals(TextState("**hello**", 2, 7), EditCommands.toggleInline(TextState("hello", 0, 5), EditCommands.BOLD))
        assertEquals(TextState("hello", 0, 5), EditCommands.toggleInline(TextState("**hello**", 2, 7), EditCommands.BOLD))
        assertEquals(TextState("****hello", 2, 2), EditCommands.toggleInline(TextState("hello", 0, 0), EditCommands.BOLD))
        assertEquals(TextState("say *hi* there", 5, 7), EditCommands.toggleInline(TextState("say hi there", 4, 6), EditCommands.ITALIC))
        assertEquals(TextState("***x***", 3, 4), EditCommands.toggleInline(TextState("**x**", 2, 3), EditCommands.ITALIC))
        assertEquals(TextState(" **a** ", 3, 4), EditCommands.toggleInline(TextState(" a ", 0, 3), EditCommands.BOLD))
        assertEquals(TextState("a", 0, 1), EditCommands.toggleInline(TextState("**a**", 0, 5), EditCommands.BOLD))
        assertEquals(TextState("~~x~~", 2, 3), EditCommands.toggleInline(TextState("x", 0, 1), EditCommands.STRIKE))
    }

    @Test
    fun testSetHeading() {
        assertEquals(TextState("# hello", 2, 2), EditCommands.setHeading(TextState("hello", 0, 0), 1))
        assertEquals(TextState("hello", 1, 1), EditCommands.setHeading(TextState("# hello", 3, 3), 1))
        assertEquals(TextState("## hello", 3, 3), EditCommands.setHeading(TextState("# hello", 0, 0), 2))
        assertEquals(TextState("# item", 2, 2), EditCommands.setHeading(TextState("- item", 0, 0), 1))
        assertEquals(TextState("x", 1, 1), EditCommands.setHeading(TextState("## x", 0, 0), 0))
        assertEquals(TextState("## a\n## b", 3, 3), EditCommands.setHeading(TextState("a\nb", 0, 3), 2))
    }

    @Test
    fun testToggleBullet() {
        val t1 = EditCommands.toggleBullet(TextState("a", 0, 1))
        assertEquals("- a", t1.text)
        assertEquals(2, t1.selStart)
        assertEquals(3, t1.selEnd)

        val t2 = EditCommands.toggleBullet(t1)
        assertEquals("a", t2.text)

        assertEquals("- a", EditCommands.toggleBullet(TextState("1. a", 0, 4)).text)
        assertEquals("- a\n\n- b", EditCommands.toggleBullet(TextState("a\n\nb", 0, 4)).text)
        assertEquals("- ", EditCommands.toggleBullet(TextState("", 0, 0)).text)
    }

    @Test
    fun testToggleNumbered() {
        val t1 = EditCommands.toggleNumbered(TextState("a\nb", 0, 3))
        assertEquals("1. a\n2. b", t1.text)
        assertEquals(3, t1.selStart)
        assertEquals(9, t1.selEnd)

        val t2 = EditCommands.toggleNumbered(t1)
        assertEquals("a\nb", t2.text)
    }

    @Test
    fun testToggleChecklistAndQuote() {
        assertEquals("a", EditCommands.toggleChecklist(TextState("- [x] a", 0, 7)).text)
        assertEquals("- [ ] a", EditCommands.toggleChecklist(TextState("a", 0, 1)).text)
        assertEquals("> a", EditCommands.toggleQuote(TextState("a", 0, 1)).text)
    }

    @Test
    fun testInsertDivider() {
        assertEquals(TextState("abc\n---\n", 8, 8), EditCommands.insertDivider(TextState("abc", 1, 1)))
    }
}
