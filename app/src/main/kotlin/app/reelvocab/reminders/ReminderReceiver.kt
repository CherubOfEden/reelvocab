package app.reelvocab.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_SNOOZE || intent.getBooleanExtra(EXTRA_SNOOZE, false)) {
            ReminderScheduler.scheduleSnooze(context)
            return
        }
        ReminderScheduler.scheduleIfEnabled(context)
    }

    companion object {
        const val EXTRA_SNOOZE = "app.reelvocab.extra.SNOOZE"
        private const val ACTION_SNOOZE = "app.reelvocab.reminder.SNOOZE"
    }
}
