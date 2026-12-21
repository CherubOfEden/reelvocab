package app.reelvocab.core.data.notifications

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class NotificationDayGroup(
    val date: LocalDate,
    val items: List<NotificationItem>,
)

data class NotificationDayBounds(
    val startMs: Long,
    val endMs: Long,
)

fun groupNotificationsByDay(
    items: List<NotificationItem>,
    zone: ZoneId = ZoneId.systemDefault(),
): List<NotificationDayGroup> =
    items.groupBy { item ->
        Instant.ofEpochMilli(item.createdAt).atZone(zone).toLocalDate()
    }.map { (date, dayItems) ->
        NotificationDayGroup(
            date = date,
            items = dayItems.sortedWith(
                compareByDescending<NotificationItem> { it.createdAt }.thenByDescending { it.id },
            ),
        )
    }.sortedByDescending { it.date }

fun notificationDayBounds(nowMs: Long, zone: ZoneId): NotificationDayBounds {
    val date = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
    return NotificationDayBounds(
        startMs = date.atStartOfDay(zone).toInstant().toEpochMilli(),
        endMs = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli(),
    )
}
