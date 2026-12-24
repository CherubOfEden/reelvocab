package app.reelvocab.core.data.notifications

enum class NotificationType {
    WordsDue,
    StreakAtRisk,
}

data class NotificationItem(
    val id: Long,
    val type: NotificationType,
    val title: String,
    val body: String,
    val createdAt: Long,
    val read: Boolean = false,
    val deepLink: String? = null,
)

fun List<NotificationItem>.unreadCount(): Int = count { !it.read }
