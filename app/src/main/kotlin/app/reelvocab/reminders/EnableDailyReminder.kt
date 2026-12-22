package app.reelvocab.reminders

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.reelvocab.R
import app.reelvocab.core.data.reminders.ReminderSettings
import app.reelvocab.core.data.reminders.validated
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton

sealed interface EnableDailyReminderResult {
    data object Enabled : EnableDailyReminderResult
    data object NeedsPermission : EnableDailyReminderResult
    data class Denied(
        val message: String,
        val actionLabel: String,
        val settingsIntent: Intent,
    ) : EnableDailyReminderResult
}

@Singleton
class EnableDailyReminder @Inject constructor(
    @ApplicationContext private val context: Context,
    private val coordinator: ReminderCoordinator,
) {

    suspend operator fun invoke(defaultTime: LocalTime? = null): EnableDailyReminderResult {
        val current = ReminderPrefs.settings(context).validated()
        val updated = if (defaultTime == null) {
            current.copy(enabled = true)
        } else {
            current.copy(enabled = true, times = listOf(defaultTime))
        }
        ReminderPrefs.saveSettings(context, updated)

        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return EnableDailyReminderResult.NeedsPermission
        }
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) {
            return deniedResult()
        }

        coordinator.arm()
        return EnableDailyReminderResult.Enabled
    }

    private fun deniedResult(): EnableDailyReminderResult.Denied =
        EnableDailyReminderResult.Denied(
            message = context.getString(R.string.reminder_permission_denied),
            actionLabel = context.getString(R.string.reminder_open_settings),
            settingsIntent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
}
