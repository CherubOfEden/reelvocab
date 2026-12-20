package app.reelvocab.core.data.feed

import android.content.Context
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Singleton
class DefaultFeedLoader @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    /**
     * Reads feed_default.json from assets and parses via FeedParser.
     * Returns null if the asset is missing or fails to parse.
     */
    suspend fun load(): FeedJson? = withContext(Dispatchers.IO) {
        val raw = try {
            context.assets.open("feed_default.json").bufferedReader().use { it.readText() }
        } catch (e: Exception) {
            Log.e("FEED", "Default feed asset missing: ${e.message}")
            return@withContext null
        }

        when (val result = FeedParser.parse(raw, nowMs = System.currentTimeMillis())) {
            is FeedParseResult.Ok -> result.feed
            is FeedParseResult.Failed -> {
                Log.e("FEED", "Default feed parse failed: ${result.reason}")
                null
            }
        }
    }
}
