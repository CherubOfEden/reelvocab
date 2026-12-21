package app.reelvocab.core.data.notifications

object NotificationProducers {
    fun triggered(
        dueCount: Int,
        streak: Int,
        reviewedToday: Int,
        currentHourLocal: Int,
    ): List<NotificationType> = buildList {
        if (dueCount > 0) add(NotificationType.WordsDue)
        if (streak >= 3 && reviewedToday <= 0 && currentHourLocal >= 18) {
            add(NotificationType.StreakAtRisk)
        }
    }
}
