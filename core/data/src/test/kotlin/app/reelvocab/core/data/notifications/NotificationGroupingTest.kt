package app.reelvocab.core.data.notifications

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test

class NotificationGroupingTest {

    @Test
    fun `items are grouped by local day newest first and sorted newest first`() {
        val items = listOf(
            notification(1, "2026-12-21T08:00:00Z"),
            notification(2, "2026-12-20T23:00:00Z"),
            notification(3, "2026-12-21T10:00:00Z"),
        )

        val groups = groupNotificationsByDay(items, ZoneOffset.UTC)

        assertEquals(
            listOf(LocalDate.parse("2026-12-21"), LocalDate.parse("2026-12-20")),
            groups.map { it.date },
        )
        assertEquals(listOf(3L, 1L), groups.first().items.map { it.id })
        assertEquals(listOf(2L), groups.last().items.map { it.id })
    }

    @Test
    fun `day bounds cover the local calendar day`() {
        val bounds = notificationDayBounds(
            nowMs = Instant.parse("2026-12-21T10:00:00Z").toEpochMilli(),
            zone = ZoneOffset.UTC,
        )

        assertEquals(Instant.parse("2026-12-21T00:00:00Z").toEpochMilli(), bounds.startMs)
        assertEquals(Instant.parse("2026-12-22T00:00:00Z").toEpochMilli(), bounds.endMs)
    }

    private fun notification(id: Long, createdAt: String) = NotificationItem(
        id = id,
        type = NotificationType.WordsDue,
        title = "Words due",
        body = "You have words to review.",
        createdAt = Instant.parse(createdAt).toEpochMilli(),
        deepLink = "reelvocab://review",
    )
}
