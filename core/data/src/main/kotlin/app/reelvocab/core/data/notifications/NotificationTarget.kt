package app.reelvocab.core.data.notifications

import java.util.Locale

const val NOTIFICATION_DEEP_LINK_REVIEW = "reelvocab://review"
const val NOTIFICATION_DEEP_LINK_REMINDERS = "reelvocab://reminders"
const val NOTIFICATION_DEEP_LINK_SETTINGS = "reelvocab://settings"

enum class NotificationTarget {
    Review,
    Reminders,
    Settings,
    None,
}

fun notificationTarget(deepLink: String?): NotificationTarget =
    when (deepLink?.trim()?.lowercase(Locale.ROOT)) {
        NOTIFICATION_DEEP_LINK_REVIEW -> NotificationTarget.Review
        NOTIFICATION_DEEP_LINK_REMINDERS -> NotificationTarget.Reminders
        NOTIFICATION_DEEP_LINK_SETTINGS -> NotificationTarget.Settings
        else -> NotificationTarget.None
    }
