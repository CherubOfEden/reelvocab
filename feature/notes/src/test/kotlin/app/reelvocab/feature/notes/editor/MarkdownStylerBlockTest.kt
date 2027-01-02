package app.reelvocab.feature.notes.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.system.measureTimeMillis

class MarkdownStylerBlockTest {

    @Test
    fun testBasicBlocks() {
        assertSetEquals(setOf(MdSpan(0, 4, MdKind.H1), MdSpan(0, 2, MdKind.MARKER)), MarkdownStyler.style("# Hi"))
        assertSetEquals(setOf(MdSpan(0, 4, MdKind.H2), MdSpan(0, 3, MdKind.MARKER)), MarkdownStyler.style("## A"))
        assertSetEquals(setOf(MdSpan(0, 5, MdKind.H3), MdSpan(0, 4, MdKind.MARKER)), MarkdownStyler.style("### A"))
        assertSetEquals(setOf(MdSpan(0, 6, MdKind.H4), MdSpan(0, 5, MdKind.MARKER)), MarkdownStyler.style("#### A"))
        assertSetEquals(setOf(MdSpan(0, 7, MdKind.H5), MdSpan(0, 6, MdKind.MARKER)), MarkdownStyler.style("##### A"))
        assertSetEquals(setOf(MdSpan(0, 8, MdKind.H6), MdSpan(0, 7, MdKind.MARKER)), MarkdownStyler.style("###### A"))
        assertSetEquals(setOf(MdSpan(0, 3, MdKind.QUOTE), MdSpan(0, 2, MdKind.MARKER)), MarkdownStyler.style("> q"))
        assertSetEquals(setOf(MdSpan(0, 3, MdKind.BULLET), MdSpan(0, 2, MdKind.MARKER)), MarkdownStyler.style("- a"))
        assertSetEquals(setOf(MdSpan(0, 3, MdKind.BULLET), MdSpan(0, 2, MdKind.MARKER)), MarkdownStyler.style("* a"))
        assertSetEquals(setOf(MdSpan(0, 5, MdKind.BULLET), MdSpan(0, 4, MdKind.MARKER)), MarkdownStyler.style("  - a"))
        assertSetEquals(setOf(MdSpan(0, 4, MdKind.NUMBERED), MdSpan(0, 3, MdKind.MARKER)), MarkdownStyler.style("1. a"))
        assertSetEquals(setOf(MdSpan(0, 5, MdKind.NUMBERED), MdSpan(0, 4, MdKind.MARKER)), MarkdownStyler.style("12. a"))
        assertSetEquals(setOf(MdSpan(0, 7, MdKind.CHECK_OPEN), MdSpan(0, 6, MdKind.MARKER)), MarkdownStyler.style("- [ ] a"))
        assertSetEquals(setOf(MdSpan(0, 7, MdKind.CHECK_DONE), MdSpan(0, 6, MdKind.MARKER)), MarkdownStyler.style("- [x] a"))
        assertSetEquals(setOf(MdSpan(0, 3, MdKind.DIVIDER), MdSpan(0, 3, MdKind.MARKER)), MarkdownStyler.style("---"))
    }

    @Test
    fun testNoBlocks() {
        assertTrue(MarkdownStyler.style("#nospace").none { it.kind != MdKind.MARKER })
        assertTrue(MarkdownStyler.style("####### x").none { it.kind != MdKind.MARKER })
    }

    @Test
    fun testFencedBlock() {
        val text = "```\n# not a heading\n```"
        val spans = MarkdownStyler.style(text)
        assertTrue(spans.any { it.kind == MdKind.CODE })
        assertTrue(spans.none { it.kind == MdKind.H1 })
    }

    @Test
    fun testOffsets() {
        val text = "a\n# b"
        val spans = MarkdownStyler.style(text)
        assertTrue(spans.any { it.kind == MdKind.H1 && it.start == 2 })
    }

    @Test
    fun testPerformance() {
        val large = "a\n".repeat(80_000)
        val time = measureTimeMillis { MarkdownStyler.style(large) }
        assertTrue("Performance: $time ms", time < 1000)
    }

    private fun assertSetEquals(expected: Set<MdSpan>, actual: List<MdSpan>) {
        assertEquals(expected, actual.toSet())
    }
}
