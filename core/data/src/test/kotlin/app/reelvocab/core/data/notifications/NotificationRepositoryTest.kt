package app.reelvocab.core.data.notifications

import app.reelvocab.core.data.db.NotificationDao
import app.reelvocab.core.data.db.NotificationItemEntity
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationRepositoryTest {

    private class FakeNotificationDao : NotificationDao {
        private val rows = MutableStateFlow<List<NotificationItemEntity>>(emptyList())
        private var nextId = 1L

        override fun observeAll(): Flow<List<NotificationItemEntity>> = rows.map { list ->
            list.sortedWith(
                compareByDescending<NotificationItemEntity> { it.createdAt }.thenByDescending { it.id },
            )
        }

        override fun observeUnreadCount(): Flow<Int> = rows.map { list ->
            list.count { !it.read }
        }

        override suspend fun insert(item: NotificationItemEntity): Long {
            val id = nextId++
            rows.value = rows.value + item.copy(id = id)
            return id
        }

        override suspend fun markAllRead() {
            rows.value = rows.value.map { it.copy(read = true) }
        }

        override suspend fun countTypeBetween(type: String, startMs: Long, endMs: Long): Int =
            rows.value.count {
                it.type == type && it.createdAt >= startMs && it.createdAt < endMs
            }
    }

    private class MutableClock(
        var currentInstant: Instant,
        private val zone: ZoneId,
    ) : Clock() {
        override fun getZone(): ZoneId = zone
        override fun withZone(zone: ZoneId): Clock = MutableClock(currentInstant, zone)
        override fun instant(): Instant = currentInstant
    }

    @Test
    fun `addOncePerCalendarDay dedupes one type per day and allows the next day`() = runBlocking {
        val clock = MutableClock(Instant.parse("2026-12-21T10:00:00Z"), ZoneOffset.UTC)
        val repository = NotificationRepository(FakeNotificationDao(), clock)

        assertTrue(repository.addOncePerCalendarDay(
            type = NotificationType.WordsDue,
            title = "Title",
            body = "Body",
        ))
        assertFalse(repository.addOncePerCalendarDay(
            type = NotificationType.WordsDue,
            title = "Title",
            body = "Body",
        ))
        assertTrue(repository.addOncePerCalendarDay(
            type = NotificationType.StreakAtRisk,
            title = "Streak",
            body = "Body",
        ))
        assertEquals(2, repository.items.first().size)

        clock.currentInstant = Instant.parse("2026-12-22T00:01:00Z")
        assertTrue(repository.addOncePerCalendarDay(
            type = NotificationType.WordsDue,
            title = "Title",
            body = "Body",
        ))
        assertEquals(3, repository.items.first().size)
    }

    @Test
    fun `unread count reflects inserted items and mark all read`() = runBlocking {
        val clock = MutableClock(Instant.parse("2026-12-21T10:00:00Z"), ZoneOffset.UTC)
        val repository = NotificationRepository(FakeNotificationDao(), clock)

        repository.add(NotificationType.WordsDue, "Title", "Body")
        assertEquals(1, repository.unreadCount.first())

        repository.markAllRead()
        assertEquals(0, repository.unreadCount.first())
        assertTrue(repository.items.first().all { it.read })
    }
}
