package app.reelvocab.core.data.feed

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedFetchDecisionTest {

    private val hour = 60L * 60 * 1000
    private val day = 24 * hour
    private val now = 1_000_000_000_000L

    @Test
    fun shouldRefresh_nullLastFetched_returnsTrue() {
        assertTrue(FeedFetchDecision.shouldRefresh(null, now))
    }

    @Test
    fun shouldRefresh_23hAgo_returnsFalse() {
        assertFalse(FeedFetchDecision.shouldRefresh(now - 23 * hour, now))
    }

    @Test
    fun shouldRefresh_exactly24hAgo_returnsFalse() {
        assertFalse(FeedFetchDecision.shouldRefresh(now - day, now))
    }

    @Test
    fun shouldRefresh_25hAgo_returnsTrue() {
        assertTrue(FeedFetchDecision.shouldRefresh(now - 25 * hour, now))
    }

    @Test
    fun isHttpSuccess_200_returnsTrue() {
        assertTrue(FeedFetchDecision.isHttpSuccess(200))
    }

    @Test
    fun isHttpSuccess_299_returnsTrue() {
        assertTrue(FeedFetchDecision.isHttpSuccess(299))
    }

    @Test
    fun isHttpSuccess_199_returnsFalse() {
        assertFalse(FeedFetchDecision.isHttpSuccess(199))
    }

    @Test
    fun isHttpSuccess_300_returnsFalse() {
        assertFalse(FeedFetchDecision.isHttpSuccess(300))
    }

    @Test
    fun isHttpNotModified_304_returnsTrue() {
        assertTrue(FeedFetchDecision.isHttpNotModified(304))
    }

    @Test
    fun isHttpNotModified_200_returnsFalse() {
        assertFalse(FeedFetchDecision.isHttpNotModified(200))
    }
}
