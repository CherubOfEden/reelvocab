package app.reelvocab.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import app.reelvocab.core.data.db.ReminderHistoryDao
import dagger.hilt.android.AndroidEntryPoint
import java.time.Clock
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException

@AndroidEntryPoint
class ReminderActionReceiver : BroadcastReceiver() {

    @Inject lateinit var historyDao: ReminderHistoryDao
    @Inject lateinit var coordinator: ReminderCoordinator
    @Inject lateinit var diagnosticsStore: ReminderDiagnosticsStore
    @Inject lateinit var clock: Clock

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_SNOOZE_ONE_HOUR -> {
                val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, -1)
                if (notificationId != -1) {
                    NotificationManagerCompat.from(context).cancel(notificationId)
                }
                coordinator.scheduleSnooze()
            }
            ACTION_NOT_NOW -> {
                val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, -1)
                if (notificationId != -1) {
                    NotificationManagerCompat.from(context).cancel(notificationId)
                }
                recordDismissed(context, intent)
            }
            ACTION_DISMISSED -> recordDismissed(context, intent)
        }
    }

    private fun recordDismissed(context: Context, intent: Intent) {
        val historyType = intent.getStringExtra(EXTRA_HISTORY_TYPE) ?: return
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                historyDao.latestIdForType(historyType)?.let { id ->
                    historyDao.markDismissed(id, clock.millis())
                    diagnosticsStore.record(
                        ReminderDiagnosticKind.TRACKING,
                        ReminderDiagnosticOutcome.DISMISSED,
                        historyType,
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // A missed tracking row should not stop the notification action.
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_SNOOZE_ONE_HOUR = "app.reelvocab.reminder.ACTION_SNOOZE_1H"
        const val ACTION_NOT_NOW = "app.reelvocab.reminder.ACTION_NOT_NOW"
        const val ACTION_DISMISSED = "app.reelvocab.reminder.ACTION_DISMISSED"
        const val EXTRA_NOTIFICATION_ID = "notification_id"
        const val EXTRA_HISTORY_TYPE = "history_type"
    }
}
