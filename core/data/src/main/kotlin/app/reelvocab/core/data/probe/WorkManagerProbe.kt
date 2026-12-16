package app.reelvocab.core.data.probe

import android.app.Notification
import android.content.Context
import android.content.pm.ServiceInfo
import androidx.hilt.work.HiltWorker
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.ListenableWorker.Result
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.PeriodicWorkRequest
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.util.concurrent.TimeUnit

/**
 * Compile-only probes for the WorkManager 2.9.1 APIs used in H4b/H4c.
 * Nothing here is ever called at runtime.
 */
@Suppress("unused")
object WorkManagerProbe {

    fun periodicWithFlex(): PeriodicWorkRequest =
        PeriodicWorkRequest.Builder(
            ProbeWorker::class.java,
            24,
            TimeUnit.HOURS,
            6,
            TimeUnit.HOURS,
        ).build()

    fun constraints(): Constraints =
        Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .setRequiresBatteryNotLow(true)
            .build()

    fun withBackoff(): PeriodicWorkRequest =
        PeriodicWorkRequest.Builder(ProbeWorker::class.java, 24, TimeUnit.HOURS)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
            .build()

    fun enqueueUniquePeriodic(context: Context, request: PeriodicWorkRequest) =
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork("probe", ExistingPeriodicWorkPolicy.KEEP, request)

    fun oneTimeWithInitialDelay(): OneTimeWorkRequest =
        OneTimeWorkRequest.Builder(ProbeWorker::class.java)
            .setInitialDelay(0, TimeUnit.MILLISECONDS)
            .build()

    fun enqueueUnique(context: Context, request: OneTimeWorkRequest) =
        WorkManager.getInstance(context)
            .enqueueUniqueWork("probe", ExistingWorkPolicy.REPLACE, request)

    fun foregroundInfo(notification: Notification): ForegroundInfo =
        ForegroundInfo(1, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)

    // Referenced only to verify the Hilt-Work + assisted-injection types compile.
    // ProbeWorker is intentionally NOT annotated with @HiltWorker in this slice.
    fun hiltWorkerTypesCompile(
        assisted: Assisted,
        assistedInject: AssistedInject,
        hiltWorker: HiltWorker,
    ) = Unit
}

class ProbeWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result = Result.success()
}
