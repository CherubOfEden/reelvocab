package app.reelvocab.core.data.feed

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequest
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

object FeedScheduler {
    const val WORK_NAME_PERIODIC = "daily_feed_fetch_periodic"
    private const val REPEAT_HOURS = 24L
    private const val FLEX_HOURS = 6L
    private const val BACKOFF_MINUTES = 15L

    fun schedulePeriodic(context: Context) {
        val req = PeriodicWorkRequest.Builder(
            DailyFeedWorker::class.java,
            REPEAT_HOURS, TimeUnit.HOURS,
            FLEX_HOURS, TimeUnit.HOURS,
        )
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .setRequiresBatteryNotLow(true)
                    .build()
            )
            .setBackoffCriteria(
                BackoffPolicy.EXPONENTIAL,
                BACKOFF_MINUTES, TimeUnit.MINUTES,
            )
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_NAME_PERIODIC,
            ExistingPeriodicWorkPolicy.KEEP,
            req,
        )
    }
}
