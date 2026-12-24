package app.reelvocab.reminders

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException

@HiltWorker
class DueAlertWorker @AssistedInject constructor(
    @Assisted private val context: Context,
    @Assisted params: WorkerParameters,
    private val coordinator: ReminderCoordinator,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result = try {
        val plannedAt = inputData.getLong(KEY_PLANNED_AT_MS, 0L).takeIf { it > 0L }
        coordinator.runDueAlert(plannedAt)
        Result.success()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Throwable) {
        Result.retry()
    }

    companion object {
        const val KEY_PLANNED_AT_MS = "planned_at_ms"
    }
}
