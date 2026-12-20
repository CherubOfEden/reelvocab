package app.reelvocab.core.data.feed

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FeedRefresher @Inject constructor(
    @ApplicationContext private val context: Context,
    private val feedRepository: FeedRepository,
    private val clock: Clock,
) {
    suspend fun refreshIfStale() {
        val last = feedRepository.readLastFetchedAtMs()
        if (!FeedFetchDecision.shouldRefresh(last, clock.millis())) return
        val req = OneTimeWorkRequestBuilder<DailyFeedWorker>().build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            DailyFeedWorker.WORK_NAME_ONCE,
            ExistingWorkPolicy.KEEP,
            req,
        )
    }
}
