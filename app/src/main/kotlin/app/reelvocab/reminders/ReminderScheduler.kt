package app.reelvocab.reminders

import android.content.Context

object ReminderScheduler {

    fun scheduleIfEnabled(context: Context) {
        if (ReminderPrefs.isEnabled(context)) schedule(context)
    }

    fun arm(context: Context) {
        reminderCoordinator(context).armAsync()
    }

    fun schedule(context: Context) {
        arm(context)
    }

    fun cancel(context: Context) {
        reminderCoordinator(context).cancelAllAsync()
    }

    fun scheduleSnooze(context: Context) {
        reminderCoordinator(context).scheduleSnooze()
    }

    fun cancelSnooze(context: Context) {
        reminderCoordinator(context).cancelSnooze()
    }
}
