package app.reelvocab.core.data.feed

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedParserTest {

    private val now = Instant.parse("2026-12-16T00:00:00Z").toEpochMilli()
    private val hourMs = 60L * 60L * 1000L

    private fun ok(json: String, nowMs: Long = now): FeedParseResult.Ok {
        val result = FeedParser.parse(json, nowMs)
        assertTrue("expected Ok but was $result", result is FeedParseResult.Ok)
        return result as FeedParseResult.Ok
    }

    private fun failed(json: String, nowMs: Long = now): FeedParseResult.Failed {
        val result = FeedParser.parse(json, nowMs)
        assertTrue("expected Failed but was $result", result is FeedParseResult.Failed)
        return result as FeedParseResult.Failed
    }

    @Test
    fun validMinimal_returnsOkWithZeroDropped() {
        val result = ok("""{"version":1,"facts":[{"id":"f1","text":"A fact"}],"recommendations":[]}""")
        assertEquals(0, result.droppedCount)
        assertEquals(1, result.feed.facts.size)
    }

    @Test
    fun versionTwo_returnsFailedUnsupportedVersion() {
        val result = failed("""{"version":2,"facts":[],"recommendations":[]}""")
        assertTrue(result.reason.contains("unsupported version"))
    }

    @Test
    fun invalidJson_returnsFailed() {
        failed("""{"version":1, "facts": [ }""")
    }

    @Test
    fun blankInput_returnsFailed() {
        failed("   ")
    }

    @Test
    fun factText_htmlTagsStripped() {
        val result = ok("""{"version":1,"facts":[{"id":"f1","text":"<b>Hello</b> <i>world</i>"}]}""")
        assertEquals("Hello world", result.feed.facts[0].text)
    }

    @Test
    fun factText_300Chars_truncatedTo220() {
        val longText = "a".repeat(300)
        val result = ok("""{"version":1,"facts":[{"id":"f1","text":"$longText"}]}""")
        assertEquals(220, result.feed.facts[0].text.length)
    }

    @Test
    fun factBlankText_droppedAndCounted() {
        val result = ok("""{"version":1,"facts":[{"id":"f1","text":"<b></b>"}]}""")
        assertEquals(0, result.feed.facts.size)
        assertEquals(1, result.droppedCount)
    }

    @Test
    fun recommendationBlankTitle_dropped() {
        val result = ok("""{"version":1,"recommendations":[{"id":"r1","title":"","year":2000,"hook":"h"}]}""")
        assertEquals(0, result.feed.recommendations.size)
        assertEquals(1, result.droppedCount)
    }

    @Test
    fun recommendationInvalidListening_defaultedToMedium() {
        val result = ok(
            """{"version":1,"recommendations":[{"id":"r1","title":"T","year":2000,"hook":"h","listening":"invalid"}]}""",
        )
        assertEquals("medium", result.feed.recommendations[0].listening)
    }

    @Test
    fun recommendationHook200Chars_truncatedTo120() {
        val longHook = "h".repeat(200)
        val result = ok(
            """{"version":1,"recommendations":[{"id":"r1","title":"T","year":2000,"hook":"$longHook"}]}""",
        )
        assertEquals(120, result.feed.recommendations[0].hook.length)
    }

    @Test
    fun announcementPastValidTo_dropped() {
        val result = ok(
            """{"version":1,"announcement":{"id":"a1","text":"Old","validTo":"2026-12-01T00:00:00Z"}}""",
        )
        assertNull(result.feed.announcement)
    }

    @Test
    fun announcementFutureValidTo_kept() {
        val result = ok(
            """{"version":1,"announcement":{"id":"a1","text":"New","validTo":"2027-01-01T00:00:00Z"}}""",
        )
        assertNotNull(result.feed.announcement)
        assertEquals("New", result.feed.announcement?.text)
    }

    @Test
    fun sixHundredFacts_cappedTo500_dropped100() {
        val facts = (1..600).joinToString(",") { """{"id":"f$it","text":"fact $it"}""" }
        val result = ok("""{"version":1,"facts":[$facts]}""")
        assertEquals(500, result.feed.facts.size)
        assertEquals(100, result.droppedCount)
    }

    @Test
    fun isStale_25hTrue_23hFalse_24hFalse() {
        assertTrue(FeedParser.isStale(now - 25 * hourMs, now))
        assertTrue(!FeedParser.isStale(now - 23 * hourMs, now))
        assertTrue(!FeedParser.isStale(now - 24 * hourMs, now))
    }
}
