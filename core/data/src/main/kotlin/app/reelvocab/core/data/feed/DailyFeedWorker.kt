package app.reelvocab.core.data.feed

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ListenableWorker.Result
import androidx.work.WorkerParameters
import app.reelvocab.core.common.DiagLog
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

@HiltWorker
class DailyFeedWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val httpClient: FeedHttpClient,
    private val etagStore: FeedEtagStore,
    private val feedRepository: FeedRepository,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val etag = etagStore.read()
        val result = httpClient.fetch(ifNoneMatch = etag)
        return when (result) {
            is FetchResult.NoUrl -> {
                DiagLog.log("FEED no url configured")
                Result.success()
            }
            is FetchResult.NotModified -> {
                DiagLog.log("FEED 304 not modified")
                Result.success()
            }
            is FetchResult.Fetched -> {
                val parsed = FeedParser.parse(result.body, System.currentTimeMillis())
                when (parsed) {
                    is FeedParseResult.Ok -> {
                        feedRepository.replaceCache(parsed.feed, System.currentTimeMillis())
                        etagStore.write(result.newEtag)
                        DiagLog.log(
                            "FEED fetched ok facts=${parsed.feed.facts.size} " +
                                "recs=${parsed.feed.recommendations.size} " +
                                "dropped=${parsed.droppedCount}"
                        )
                        Result.success()
                    }
                    is FeedParseResult.Failed -> {
                        DiagLog.log("FEED parse failed: ${parsed.reason}")
                        if (runAttemptCount < 1) Result.retry() else Result.failure()
                    }
                }
            }
            is FetchResult.Failed -> {
                DiagLog.log("FEED fetch failed: ${result.reason}")
                if (runAttemptCount < 1) Result.retry() else Result.failure()
            }
        }
    }

    companion object {
        const val WORK_NAME_ONCE = "daily_feed_fetch_once"
    }
}
