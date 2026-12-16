package app.reelvocab.core.data.feed

object FeedFetchDecision {
    private const val STALE_AFTER_MS = 24L * 60 * 60 * 1000

    fun shouldRefresh(lastFetchedAtMs: Long?, nowMs: Long): Boolean =
        lastFetchedAtMs == null || nowMs - lastFetchedAtMs > STALE_AFTER_MS

    fun isHttpSuccess(code: Int): Boolean = code in 200..299

    fun isHttpNotModified(code: Int): Boolean = code == 304
}
