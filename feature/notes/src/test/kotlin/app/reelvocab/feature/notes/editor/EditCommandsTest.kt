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
        assertEquals("## hello", EditCommands.setHeading(TextState("# hello", 0, 0), 2).text)
        assertEquals("# item", EditCommands.setHeading(TextState("- item", 0, 0), 1).text)
        assertEquals("x", EditCommands.setHeading(TextState("## x", 0, 0), 0).text)
        assertEquals("## a\n## b", EditCommands.setHeading(TextState("a\nb", 0, 3), 2).text)
        assertEquals("###### deep", EditCommands.setHeading(TextState("deep", 0, 0), 6).text)
        assertEquals("#### four", EditCommands.setHeading(TextState("###### four", 0, 0), 4).text)
        assertEquals("### mid", EditCommands.setHeading(TextState("## mid", 0, 0), 3).text)
        assertEquals("deep", EditCommands.setHeading(TextState("###### deep", 0, 0), 6).text)
    }

    @Test
    fun testApplySizeWrapsSelection() {
        assertEquals(
            TextState("hello {size:24}world{/size}", 15, 20),
            EditCommands.applySize(TextState("hello world", 6, 11), 24),
        )
        assertEquals(
            TextState("hi", 1, 1),
            EditCommands.applySize(TextState("hi", 1, 1), 24),
        )
        assertEquals(
            TextState("{size:48}hi{/size}", 9, 11),
            EditCommands.applySize(TextState("hi", 0, 2), 99),
        )
    }

    @Test
    fun testApplySizeReplacesExistingTag() {
        assertEquals(
            TextState("hello {size:30}world{/size}", 15, 20),
            EditCommands.applySize(TextState("hello {size:20}world{/size}", 15, 20), 30),
        )
        assertEquals(
            TextState("{size:12}hi{/size}", 0, 18),
            EditCommands.applySize(TextState("{size:20}hi{/size}", 0, 18), 12),
        )
    }

    @Test
    fun testStripSizeTags() {
        assertEquals("Hello world", stripSizeTags("{size:24}Hello{/size} {size:12}world{/size}"))
        assertEquals("plain", stripSizeTags("plain"))
    }

    @Test
    fun testStripFormatTags() {
        assertEquals(
            "Hello world",
            stripFormatTags("{size:24}{color:#E53935}Hello{/color}{/size} {bg:#1E88E5}world{/bg}"),
        )
        assertEquals("plain", stripFormatTags("plain"))
    }

    @Test
    fun testApplySizeUpdatesEnclosingTag() {
        assertEquals(
            TextState("{size:30}hi{/size}", 10, 10),
            EditCommands.applySize(TextState("{size:20}hi{/size}", 10, 10), 30),
        )
    }

    @Test
    fun testApplyColorWrapsSelection() {
        assertEquals(
            TextState("hello {color:#E53935}world{/color}", 21, 26),
            EditCommands.applyColor(TextState("hello world", 6, 11), 0xFFE53935L, background = false),
        )
        assertEquals(
            TextState("{bg:#E53935}hi{/bg}", 12, 14),
            EditCommands.applyColor(TextState("hi", 0, 2), 0xFFE53935L, background = true),
        )
        assertEquals(
            TextState("hi", 1, 1),
            EditCommands.applyColor(TextState("hi", 1, 1), 0xFFE53935L, background = false),
        )
        assertEquals(
            TextState("{color:#1E88E5}hi{/color}", 0, 25),
            EditCommands.applyColor(TextState("{color:#E53935}hi{/color}", 0, 25), 0xFF1E88E5L, background = false),
        )
    }

    @Test
    fun testTransformCase() {
        assertEquals(
            TextState("HELLO WORLD", 0, 11),
            EditCommands.transformCase(TextState("hello world", 0, 11), CaseMode.UPPER),
        )
        assertEquals(
            TextState("hello world", 0, 11),
            EditCommands.transformCase(TextState("HeLLo WoRLd", 0, 11), CaseMode.LOWER),
        )
        assertEquals(
            TextState("Hello World", 0, 11),
            EditCommands.transformCase(TextState("hELLO wORLD", 0, 11), CaseMode.TITLE),
        )
        assertEquals(
            TextState("abc DEF", 4, 7),
            EditCommands.transformCase(TextState("abc def", 4, 7), CaseMode.UPPER),
        )
        assertEquals(
            TextState("HeLLo", 0, 5),
            EditCommands.transformCase(TextState("HeLLo", 0, 5), CaseMode.NORMAL),
        )
        assertEquals(
            TextState("{size:24}Hello World{/size}", 0, 27),
            EditCommands.transformCase(TextState("{size:24}hello world{/size}", 0, 27), CaseMode.TITLE),
        )
        assertEquals(
            TextState("{color:#E53935}HI{/color}", 0, 25),
            EditCommands.transformCase(TextState("{color:#E53935}hi{/color}", 0, 25), CaseMode.UPPER),
        )
    }

    @Test
    fun testApplySizeUndo() {
        val controller = EditorController(TextState("hi", 0, 2))
        val changed = controller.apply { EditCommands.applySize(it, 24) }
        assertEquals("{size:24}hi{/size}", changed.text)
        val undone = controller.undo()
        assertEquals("hi", undone?.text)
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
