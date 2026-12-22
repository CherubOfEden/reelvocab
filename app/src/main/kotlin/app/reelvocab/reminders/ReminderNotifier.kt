package app.reelvocab.reminders

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.reelvocab.MainActivity
import app.reelvocab.R
import app.reelvocab.core.data.reminders.DailyContent

object ReminderNotifier {

    private const val DAILY_CHANNEL_ID = "morning_alarm"
    private const val DUE_CHANNEL_ID = "due_vocabulary"
    private const val LEGACY_CHANNEL_ID = "morning_review"
    private const val DAILY_NOTIFICATION_ID = 8401
    private const val DUE_NOTIFICATION_ID = 8402
    private const val LEGACY_DAILY_NOTIFICATION_ID = 8201
    private const val LEGACY_DUE_NOTIFICATION_ID = 8204
    private const val DAILY_REQUEST_CODE = 8401
    private const val SNOOZE_REQUEST_CODE = 8403
    private const val DUE_REQUEST_CODE = 8402
    private const val DUE_ACTIVE_CHECK_API = Build.VERSION_CODES.M
    private const val SNOOZE_ACTION = "app.reelvocab.reminder.SNOOZE"

    fun canPostNotifications(context: Context): Boolean {
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun isDueNotificationActive(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < DUE_ACTIVE_CHECK_API) return false
        return runCatching {
            NotificationManagerCompat.from(context)
                .activeNotifications
                .any { it.id == DUE_NOTIFICATION_ID }
        }.getOrDefault(false)
    }

    @SuppressLint("MissingPermission")
    fun postDaily(context: Context, content: DailyContent) {
        if (!canPostNotifications(context)) return
        cancelLegacyNotifications(context)
        createDailyChannel(context)

        val title = when (content) {
            is DailyContent.DueSummary ->
                context.getString(R.string.reminder_due_title)
            is DailyContent.SuggestWord ->
                content.word?.let { context.getString(R.string.reminder_word_title, it) }
                    ?: context.getString(R.string.reminder_title)
            is DailyContent.Skip ->
                context.getString(R.string.reminder_title)
        }
        val body = when (content) {
            is DailyContent.DueSummary ->
                context.resources.getQuantityString(
                    R.plurals.reminder_due_body,
                    content.count,
                    content.count,
                )
            is DailyContent.SuggestWord ->
                context.getString(R.string.reminder_body)
            is DailyContent.Skip ->
                context.getString(R.string.reminder_body)
        }

        val reviewIntent = reviewIntent(context)
        val reviewPendingIntent = PendingIntent.getActivity(
            context,
            DAILY_REQUEST_CODE,
            reviewIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val snoozePendingIntent = PendingIntent.getBroadcast(
            context,
            SNOOZE_REQUEST_CODE,
            Intent(context, ReminderReceiver::class.java)
                .setAction(SNOOZE_ACTION)
                .putExtra(ReminderReceiver.EXTRA_SNOOZE, true),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val builder = NotificationCompat.Builder(context, DAILY_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(reviewPendingIntent)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .addAction(
                0,
                context.getString(R.string.reminder_overlay_snooze),
                snoozePendingIntent,
            )
            .addAction(
                0,
                context.getString(R.string.reminder_overlay_review),
                reviewPendingIntent,
            )

        if (
            ReminderPrefs.fullScreen(context) &&
            FullScreenAlarms.isAllowed(context) &&
            !Settings.canDrawOverlays(context)
        ) {
            builder.setFullScreenIntent(reviewPendingIntent, true)
        }

        runCatching {
            NotificationManagerCompat.from(context).notify(DAILY_NOTIFICATION_ID, builder.build())
        }
        if (Settings.canDrawOverlays(context)) {
            runCatching { MorningOverlayService.start(context) }
        }
    }

    @SuppressLint("MissingPermission")
    fun postDue(context: Context, count: Int) {
        if (count <= 0) {
            cancelDue(context)
            return
        }
        if (!canPostNotifications(context)) return
        cancelLegacyNotifications(context)
        createDueChannel(context)

        val reviewPendingIntent = PendingIntent.getActivity(
            context,
            DUE_REQUEST_CODE,
            reviewIntent(context),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val body = context.resources.getQuantityString(R.plurals.reminder_due_body, count, count)
        val builder = NotificationCompat.Builder(context, DUE_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.reminder_due_title))
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(reviewPendingIntent)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .addAction(
                0,
                context.getString(R.string.reminder_overlay_review),
                reviewPendingIntent,
            )

        runCatching {
            NotificationManagerCompat.from(context).notify(DUE_NOTIFICATION_ID, builder.build())
        }
    }

    fun cancelDue(context: Context) {
        NotificationManagerCompat.from(context).cancel(DUE_NOTIFICATION_ID)
    }

    fun cancelAll(context: Context) {
        val manager = NotificationManagerCompat.from(context)
        manager.cancel(DAILY_NOTIFICATION_ID)
        manager.cancel(DUE_NOTIFICATION_ID)
        cancelLegacyNotifications(context)
    }

    fun cancelLegacyNotifications(context: Context) {
        val manager = NotificationManagerCompat.from(context)
        manager.cancel(LEGACY_DAILY_NOTIFICATION_ID)
        manager.cancel(LEGACY_DUE_NOTIFICATION_ID)
    }

    private fun reviewIntent(context: Context): Intent =
        Intent(context, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_OPEN_REVIEW, true)
            .addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP,
            )

    private fun createDailyChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.deleteNotificationChannel(LEGACY_CHANNEL_ID)
        val channel = NotificationChannel(
            DAILY_CHANNEL_ID,
            context.getString(R.string.reminder_channel_name),
            NotificationManager.IMPORTANCE_HIGH,
        )
        channel.description = context.getString(R.string.reminder_channel_description)
        channel.setShowBadge(false)
        manager.createNotificationChannel(channel)
    }

    private fun createDueChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            DUE_CHANNEL_ID,
            context.getString(R.string.reminder_due_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        )
        channel.description = context.getString(R.string.reminder_due_channel_description)
        channel.setShowBadge(false)
        manager.createNotificationChannel(channel)
    }
}
