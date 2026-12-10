package app.reelvocab.feature.media

/**
 * Holds the full playback queue in memory so it does not have to travel inside the
 * navigation route. Putting a whole media list into [PlayerRoute] overflows the
 * route/deep-link length and makes navigation fail, so callers stash the list here
 * (keyed by the seed item uri) right before navigating; [PlayerScreen] reads it back.
 */
object PlaybackQueueStore {

    @Volatile
    private var seedUri: String? = null

    @Volatile
    private var queue: List<PlayerTrack> = emptyList()

    @Volatile
    private var startIndex: Int = 0

    fun remember(seedUri: String, queue: List<PlayerTrack>, startIndex: Int) {
        this.seedUri = seedUri
        this.queue = queue
        this.startIndex = startIndex
    }

    fun queueFor(uri: String): List<PlayerTrack>? =
        if (uri == seedUri && queue.isNotEmpty()) queue else null

    fun indexFor(uri: String): Int = if (uri == seedUri) startIndex else 0
}
