package app.reelvocab.reminders

import android.Manifest
import android.annotation.SuppressLint
import android.app.KeyguardManager
import android.app.Notification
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
import app.reelvocab.core.data.reminders.DailySummaryTitleStyle
import app.reelvocab.core.data.reminders.ReminderNotificationType
import app.reelvocab.core.data.reminders.ReminderPresentation
import app.reelvocab.core.data.reminders.reminderPresentation
import app.reelvocab.core.data.reminders.reminderReviewMinutes
import app.reelvocab.core.domain.model.DictionaryEntry
import app.reelvocab.core.domain.model.displayThesaurus

sealed interface ReminderPermissionStatus {
    data object Allowed : ReminderPermissionStatus
    data object NeedsPermission : ReminderPermissionStatus
    data class Denied(val channelBlocked: Boolean) : ReminderPermissionStatus
}

object ReminderNotifier {

    const val CHANNEL_ID = "review_reminders_v2"

    private const val LEGACY_DAILY_CHANNEL_ID = "morning_alarm"
    private const val LEGACY_DUE_CHANNEL_ID = "due_vocabulary"
    private const val LEGACY_REVIEW_CHANNEL_ID = "morning_review"
    private const val LEGACY_REVIEW_REMINDERS_CHANNEL_ID = "review_reminders"
    private const val LEGACY_DAILY_NOTIFICATION_ID = 8201
    private const val LEGACY_DUE_NOTIFICATION_ID = 8204

    private const val RC_DAILY_REVIEW = 8401
    private const val RC_DUE_REVIEW = 8402
    private const val RC_SUGGESTION_REVIEW = 8403
    private const val RC_DAILY_SNOOZE = 8404
    private const val RC_DUE_SNOOZE = 8405
    private const val RC_DAILY_DELETE = 8411
    private const val RC_DUE_DELETE = 8412
    private const val RC_SUGGESTION_DELETE = 8413
    private const val RC_NOT_NOW = 8414

    fun permissionStatus(context: Context): ReminderPermissionStatus {
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return ReminderPermissionStatus.NeedsPermission
        }
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) {
            return ReminderPermissionStatus.Denied(channelBlocked = false)
        }
        val channel = context.getSystemService(NotificationManager::class.java)
            ?.getNotificationChannel(CHANNEL_ID)
        if (channel != null && channel.importance == NotificationManager.IMPORTANCE_NONE) {
            return ReminderPermissionStatus.Denied(channelBlocked = true)
        }
        return ReminderPermissionStatus.Allowed
    }

    fun canPostNotifications(context: Context): Boolean =
        permissionStatus(context) == ReminderPermissionStatus.Allowed

    fun isDueNotificationActive(context: Context): Boolean =
        runCatching {
            NotificationManagerCompat.from(context)
                .activeNotifications
                .any { it.id == ReminderNotificationType.Due.notificationId }
        }.getOrDefault(false)

    @SuppressLint("MissingPermission")
    fun postDailySummary(
        context: Context,
        dueCount: Int,
        titleStyle: DailySummaryTitleStyle,
        historyType: String = ReminderNotificationType.Daily.historyType,
    ) {
        if (!canPostNotifications(context)) return
        ensureChannel(context)
        cancelLegacyNotifications(context)
        cancelNotification(context, ReminderNotificationType.Suggestion)

        val title = when (titleStyle) {
            DailySummaryTitleStyle.Count -> context.resources.getQuantityString(
                R.plurals.reminder_daily_title_count,
                dueCount,
                dueCount,
            )
            DailySummaryTitleStyle.Waiting -> context.getString(R.string.reminder_daily_title_waiting)
            DailySummaryTitleStyle.FewMinutes -> context.getString(R.string.reminder_daily_title_few_minutes)
            DailySummaryTitleStyle.Ready -> context.getString(R.string.reminder_daily_title_ready)
        }
        val body = context.getString(R.string.reminder_review_time, reminderReviewMinutes(dueCount))
        val reviewPending = reviewNowPendingIntent(
            context,
            RC_DAILY_REVIEW,
            historyType,
        )
        val snoozePending = snoozePendingIntent(
            context,
            ReminderNotificationType.Daily,
            RC_DAILY_SNOOZE,
        )
        val builder = baseBuilder(context, ReminderNotificationType.Daily)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(reviewPending)
            .setDeleteIntent(
                deletePendingIntent(
                    context,
                    RC_DAILY_DELETE,
                    historyType,
                ),
            )
            .addAction(
                0,
                context.getString(R.string.reminder_action_review_now),
                reviewPending,
            )
            .addAction(
                0,
                context.getString(R.string.reminder_action_snooze_hour),
                snoozePending,
            )
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setPublicVersion(publicVersion(context, reviewPending))

        notify(context, ReminderNotificationType.Daily, builder.build())
        val keyguardLocked = context.getSystemService(KeyguardManager::class.java)
            ?.isKeyguardLocked ?: false
        if (
            reminderPresentation(keyguardLocked, Settings.canDrawOverlays(context)) ==
            ReminderPresentation.Overlay
        ) {
            runCatching { MorningOverlayService.start(context) }
        }
    }

    @SuppressLint("MissingPermission")
    fun postSuggestion(
        context: Context,
        wordId: String?,
        entry: DictionaryEntry? = null,
        historyType: String = ReminderNotificationType.Suggestion.historyType,
    ) {
        if (!canPostNotifications(context)) return
        ensureChannel(context)
        cancelLegacyNotifications(context)
        cancelNotification(context, ReminderNotificationType.Daily)

        val word = entry?.lemma?.trim()?.takeIf { it.isNotEmpty() }
            ?: wordId?.trim()?.takeIf { it.isNotEmpty() }
            ?: return
        val suggestionId = wordId?.trim()?.takeIf { it.isNotEmpty() } ?: word
        val definition = oneLine(entry?.senses?.firstOrNull()?.definition)
            ?: context.getString(R.string.reminder_no_words_body)
        val example = oneLine(entry?.senses?.firstOrNull()?.allExamples?.firstOrNull())
        val baseText = if (example != null) {
            definition + "\n\n" + context.getString(R.string.reminder_suggestion_example, example)
        } else {
            definition
        }
        val synonyms = entry?.displayThesaurus()?.synonyms.orEmpty().take(4)
        val bigText = if (synonyms.isNotEmpty()) {
            baseText + "\n\n" + context.getString(
                R.string.reminder_overlay_synonyms,
                synonyms.joinToString(", "),
            )
        } else {
            baseText
        }
        val suggestionPending = suggestionPendingIntent(
            context,
            suggestionId,
            RC_SUGGESTION_REVIEW,
            historyType,
        )
        val notNowPending = notNowPendingIntent(context, RC_NOT_NOW, historyType)
        val builder = baseBuilder(context, ReminderNotificationType.Suggestion)
            .setContentTitle(word)
            .setContentText(definition)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setContentIntent(suggestionPending)
            .setDeleteIntent(
                deletePendingIntent(
                    context,
                    RC_SUGGESTION_DELETE,
                    historyType,
                ),
            )
            .addAction(
                0,
                context.getString(R.string.reminder_action_learn_word),
                suggestionPending,
            )
            .addAction(
                0,
                context.getString(R.string.reminder_action_not_now),
                notNowPending,
            )
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPublicVersion(publicVersion(context, suggestionPending))

        notify(context, ReminderNotificationType.Suggestion, builder.build())
    }

    @SuppressLint("MissingPermission")
    fun postDue(
        context: Context,
        count: Int,
        words: List<String>,
        historyType: String = ReminderNotificationType.Due.historyType,
    ) {
        if (count <= 0) {
            cancelDue(context)
            return
        }
        if (!canPostNotifications(context)) return
        ensureChannel(context)
        cancelLegacyNotifications(context)

        val shownWords = words
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .take(MAX_DUE_WORDS)
        val title = context.resources.getQuantityString(
            R.plurals.reminder_due_notification_title,
            count,
            count,
        )
        val inbox = NotificationCompat.InboxStyle().setBigContentTitle(title)
        if (shownWords.isEmpty()) {
            inbox.addLine(context.getString(R.string.reminder_public_text))
        } else {
            shownWords.forEach { inbox.addLine(it) }
            val remaining = count - shownWords.size
            if (remaining > 0) {
                inbox.setSummaryText(context.getString(R.string.reminder_due_more, remaining))
            }
        }
        val contentText = if (shownWords.isEmpty()) {
            context.getString(R.string.reminder_public_text)
        } else {
            shownWords.joinToString(", ")
        }
        val reviewPending = reviewNowPendingIntent(
            context,
            RC_DUE_REVIEW,
            historyType,
        )
        val snoozePending = snoozePendingIntent(
            context,
            ReminderNotificationType.Due,
            RC_DUE_SNOOZE,
        )
        val builder = baseBuilder(context, ReminderNotificationType.Due)
            .setContentTitle(title)
            .setContentText(contentText)
            .setStyle(inbox)
            .setContentIntent(reviewPending)
            .setDeleteIntent(
                deletePendingIntent(
                    context,
                    RC_DUE_DELETE,
                    historyType,
                ),
            )
            .addAction(
                0,
                context.getString(R.string.reminder_action_review_now),
                reviewPending,
            )
            .addAction(
                0,
                context.getString(R.string.reminder_action_snooze_hour),
                snoozePending,
            )
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPublicVersion(publicVersion(context, reviewPending))

        notify(context, ReminderNotificationType.Due, builder.build())
    }

    fun postDailyContent(
        context: Context,
        content: DailyContent,
        titleStyle: DailySummaryTitleStyle,
        suggestionEntry: DictionaryEntry? = null,
        historyType: String? = null,
    ) {
        when (content) {
            is DailyContent.DueSummary ->
                postDailySummary(
                    context,
                    content.count,
                    titleStyle,
                    historyType ?: ReminderNotificationType.Daily.historyType,
                )
            is DailyContent.SuggestWord ->
                postSuggestion(
                    context,
                    content.word,
                    suggestionEntry,
                    historyType ?: ReminderNotificationType.Suggestion.historyType,
                )
            is DailyContent.Skip -> Unit
        }
    }

    fun cancelDue(context: Context) {
        NotificationManagerCompat.from(context).cancel(ReminderNotificationType.Due.notificationId)
    }

    fun cancelNotification(context: Context, type: ReminderNotificationType) {
        NotificationManagerCompat.from(context).cancel(type.notificationId)
    }

    fun cancelAll(context: Context) {
        val manager = NotificationManagerCompat.from(context)
        ReminderNotificationType.entries.forEach { manager.cancel(it.notificationId) }
        manager.cancel(LEGACY_DAILY_NOTIFICATION_ID)
        manager.cancel(LEGACY_DUE_NOTIFICATION_ID)
    }

    fun cancelLegacyNotifications(context: Context) {
        val manager = NotificationManagerCompat.from(context)
        manager.cancel(LEGACY_DAILY_NOTIFICATION_ID)
        manager.cancel(LEGACY_DUE_NOTIFICATION_ID)
    }

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.deleteNotificationChannel(LEGACY_DAILY_CHANNEL_ID)
        manager.deleteNotificationChannel(LEGACY_DUE_CHANNEL_ID)
        manager.deleteNotificationChannel(LEGACY_REVIEW_CHANNEL_ID)
        manager.deleteNotificationChannel(LEGACY_REVIEW_REMINDERS_CHANNEL_ID)
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.review_reminders_channel_name),
            NotificationManager.IMPORTANCE_HIGH,
        )
        channel.description = context.getString(R.string.review_reminders_channel_description)
        channel.setShowBadge(false)
        manager.createNotificationChannel(channel)
    }

    @SuppressLint("MissingPermission")
    private fun notify(
        context: Context,
        type: ReminderNotificationType,
        notification: Notification,
    ) {
        runCatching {
            NotificationManagerCompat.from(context).notify(type.notificationId, notification)
        }
    }

    private fun baseBuilder(
        context: Context,
        type: ReminderNotificationType,
    ): NotificationCompat.Builder = NotificationCompat.Builder(context, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_stat_reelvocab)
        .setColor(ContextCompat.getColor(context, R.color.notification_accent))
        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        .setAutoCancel(true)
        .setOnlyAlertOnce(true)
        .setPriority(NotificationCompat.PRIORITY_DEFAULT)

    private fun publicVersion(
        context: Context,
        contentIntent: PendingIntent,
    ): Notification = NotificationCompat.Builder(context, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_stat_reelvocab)
        .setColor(ContextCompat.getColor(context, R.color.notification_accent))
        .setContentTitle(context.getString(R.string.reminder_public_title))
        .setContentText(context.getString(R.string.reminder_public_text))
        .setContentIntent(contentIntent)
        .setAutoCancel(true)
        .setOnlyAlertOnce(true)
        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        .build()

    private fun reviewNowPendingIntent(
        context: Context,
        requestCode: Int,
        historyType: String,
    ): PendingIntent = PendingIntent.getActivity(
        context,
        requestCode,
        Intent(context, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_OPEN_REVIEW, true)
            .putExtra(MainActivity.EXTRA_REMINDER_HISTORY_TYPE, historyType)
            .addFlags(activityFlags()),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun suggestionPendingIntent(
        context: Context,
        wordId: String,
        requestCode: Int,
        historyType: String,
    ): PendingIntent = PendingIntent.getActivity(
        context,
        requestCode,
        Intent(context, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_SUGGESTED_WORD_ID, wordId)
            .putExtra(MainActivity.EXTRA_REMINDER_HISTORY_TYPE, historyType)
            .addFlags(activityFlags()),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun snoozePendingIntent(
        context: Context,
        type: ReminderNotificationType,
        requestCode: Int,
    ): PendingIntent = PendingIntent.getBroadcast(
        context,
        requestCode,
        Intent(context, ReminderActionReceiver::class.java)
            .setAction(ReminderActionReceiver.ACTION_SNOOZE_ONE_HOUR)
            .putExtra(ReminderActionReceiver.EXTRA_NOTIFICATION_ID, type.notificationId),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun deletePendingIntent(
        context: Context,
        requestCode: Int,
        historyType: String,
    ): PendingIntent = PendingIntent.getBroadcast(
        context,
        requestCode,
        Intent(context, ReminderActionReceiver::class.java)
            .setAction(ReminderActionReceiver.ACTION_DISMISSED)
            .putExtra(ReminderActionReceiver.EXTRA_HISTORY_TYPE, historyType),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun notNowPendingIntent(
        context: Context,
        requestCode: Int,
        historyType: String,
    ): PendingIntent = PendingIntent.getBroadcast(
        context,
        requestCode,
        Intent(context, ReminderActionReceiver::class.java)
            .setAction(ReminderActionReceiver.ACTION_NOT_NOW)
            .putExtra(
                ReminderActionReceiver.EXTRA_NOTIFICATION_ID,
                ReminderNotificationType.Suggestion.notificationId,
            )
            .putExtra(ReminderActionReceiver.EXTRA_HISTORY_TYPE, historyType),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun activityFlags(): Int =
        Intent.FLAG_ACTIVITY_NEW_TASK or
            Intent.FLAG_ACTIVITY_CLEAR_TOP or
            Intent.FLAG_ACTIVITY_SINGLE_TOP

    private fun oneLine(text: String?): String? =
        text?.replace(Regex("\\s+"), " ")?.trim()?.takeIf { it.isNotEmpty() }

    private const val MAX_DUE_WORDS = 5
}
