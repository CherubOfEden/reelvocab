package app.reelvocab.feature.notes.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownStylerInlineTest {

    @Test
    fun testInlineStyles() {
        assertSetEquals(setOf(MdSpan(0, 8, MdKind.BOLD), MdSpan(0, 2, MdKind.MARKER), MdSpan(6, 8, MdKind.MARKER)), MarkdownStyler.style("**bold**"))
        assertSetEquals(setOf(MdSpan(0, 4, MdKind.ITALIC), MdSpan(0, 1, MdKind.MARKER), MdSpan(3, 4, MdKind.MARKER)), MarkdownStyler.style("*it*"))
        assertSetEquals(setOf(MdSpan(0, 4, MdKind.ITALIC), MdSpan(0, 1, MdKind.MARKER), MdSpan(3, 4, MdKind.MARKER)), MarkdownStyler.style("_it_"))
        
        assertEquals(0, MarkdownStyler.style("snake_case_word").count { it.kind != MdKind.MARKER })
        assertEquals(0, MarkdownStyler.style("2 * 3 * 4").count { it.kind != MdKind.MARKER })
        assertEquals(0, MarkdownStyler.style("**open").count { it.kind != MdKind.MARKER })

        assertSetEquals(setOf(MdSpan(0, 5, MdKind.STRIKE), MdSpan(0, 2, MdKind.MARKER), MdSpan(3, 5, MdKind.MARKER)), MarkdownStyler.style("~~x~~"))
        assertSetEquals(setOf(MdSpan(0, 5, MdKind.HIGHLIGHT), MdSpan(0, 2, MdKind.MARKER), MdSpan(3, 5, MdKind.MARKER)), MarkdownStyler.style("==x=="))
        
        val codeSpans = MarkdownStyler.style("`a**b**c`")
        assertTrue(codeSpans.any { it.kind == MdKind.CODE })
        assertTrue(codeSpans.none { it.kind == MdKind.BOLD })
        
        assertSetEquals(setOf(MdSpan(0, 15, MdKind.LINK), MdSpan(0, 1, MdKind.MARKER), MdSpan(2, 15, MdKind.MARKER)), MarkdownStyler.style("[t](http://a.b)"))
        
        val headerBold = MarkdownStyler.style("# **x**")
        assertTrue(headerBold.any { it.kind == MdKind.H1 })
        assertTrue(headerBold.any { it.kind == MdKind.BOLD })
    }

    @Test
    fun testSizeTags() {
        assertSetEquals(
            setOf(
                MdSpan(0, 18, MdKind.SIZE, 24f),
                MdSpan(0, 9, MdKind.MARKER),
                MdSpan(11, 18, MdKind.MARKER),
            ),
            MarkdownStyler.style("{size:24}hi{/size}"),
        )
        assertSetEquals(
            setOf(
                MdSpan(0, 19, MdKind.SIZE, 10f),
                MdSpan(0, 9, MdKind.MARKER),
                MdSpan(12, 19, MdKind.MARKER),
            ),
            MarkdownStyler.style("{size:10}abc{/size}"),
        )
        assertSetEquals(
            setOf(
                MdSpan(0, 19, MdKind.SIZE, 48f),
                MdSpan(0, 9, MdKind.MARKER),
                MdSpan(12, 19, MdKind.MARKER),
            ),
            MarkdownStyler.style("{size:99}abc{/size}"),
        )
        assertTrue(MarkdownStyler.style("{size:24}open").none { it.kind == MdKind.SIZE })
    }

    @Test
    fun testColorTags() {
        assertSetEquals(
            setOf(
                MdSpan(0, 25, MdKind.COLOR_FG, colorArgb = 0xFFE53935L),
                MdSpan(0, 15, MdKind.MARKER),
                MdSpan(17, 25, MdKind.MARKER),
            ),
            MarkdownStyler.style("{color:#E53935}hi{/color}"),
        )
        assertSetEquals(
            setOf(
                MdSpan(0, 19, MdKind.COLOR_BG, colorArgb = 0xFF1E88E5L),
                MdSpan(0, 12, MdKind.MARKER),
                MdSpan(14, 19, MdKind.MARKER),
            ),
            MarkdownStyler.style("{bg:#1E88E5}hi{/bg}"),
        )
        assertTrue(MarkdownStyler.style("{color:#E53935}open").none { it.kind == MdKind.COLOR_FG })
    }

    private fun assertSetEquals(expected: Set<MdSpan>, actual: List<MdSpan>) {
        assertEquals(expected, actual.toSet())
    }
}
