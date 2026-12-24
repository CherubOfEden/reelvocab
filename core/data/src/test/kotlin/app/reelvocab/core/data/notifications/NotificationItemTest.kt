package app.reelvocab.core.data.notifications

import org.junit.Assert.assertEquals
import org.junit.Test

class NotificationItemTest {

    @Test
    fun `unread count ignores read items`() {
        val items = listOf(
            notification(id = 1, read = false),
            notification(id = 2, read = true),
            notification(id = 3, read = false),
        )

        assertEquals(2, items.unreadCount())
        assertEquals(0, emptyList<NotificationItem>().unreadCount())
    }

    private fun notification(id: Long, read: Boolean) = NotificationItem(
        id = id,
        type = NotificationType.WordsDue,
        title = "Words due",
        body = "You have words to review.",
        createdAt = 1_000L,
        read = read,
        deepLink = "reelvocab://review",
    )
}
