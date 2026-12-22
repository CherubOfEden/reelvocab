package app.reelvocab.reminders

import android.content.Context
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface ReminderEntryPoint {
    fun reminderCoordinator(): ReminderCoordinator
    fun enableDailyReminder(): EnableDailyReminder
}

internal fun reminderCoordinator(context: Context): ReminderCoordinator =
    reminderEntryPoint(context).reminderCoordinator()

internal fun enableDailyReminder(context: Context): EnableDailyReminder =
    reminderEntryPoint(context).enableDailyReminder()

private fun reminderEntryPoint(context: Context): ReminderEntryPoint =
    EntryPointAccessors.fromApplication(
        context.applicationContext,
        ReminderEntryPoint::class.java,
    )
