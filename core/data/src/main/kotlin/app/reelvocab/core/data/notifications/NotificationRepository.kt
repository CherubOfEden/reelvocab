package app.reelvocab.core.data.notifications

import app.reelvocab.core.data.db.NotificationDao
import app.reelvocab.core.data.db.NotificationItemEntity
import java.time.Clock
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Singleton
class NotificationRepository @Inject constructor(
    private val notificationDao: NotificationDao,
    private val clock: Clock,
) {
    private val zone: ZoneId get() = clock.zone

    val items: Flow<List<NotificationItem>> = notificationDao.observeAll().map { entities ->
        entities.map { it.toModel() }
    }

    val unreadCount: Flow<Int> = notificationDao.observeUnreadCount()

    suspend fun markRead(id: Long) {
        notificationDao.markRead(id)
    }

    suspend fun markAllRead() {
        notificationDao.markAllRead()
    }

    suspend fun delete(id: Long): NotificationItem? {
        val existing = notificationDao.getById(id) ?: return null
        notificationDao.deleteById(id)
        return existing.toModel()
    }

    suspend fun restore(item: NotificationItem) {
        notificationDao.insert(item.toEntity())
    }

    suspend fun clearAll(): List<NotificationItem> {
        val existing = notificationDao.getAll()
        if (existing.isNotEmpty()) {
            notificationDao.deleteAll()
        }
        return existing.map { it.toModel() }
    }

    suspend fun restore(items: List<NotificationItem>) {
        items.forEach { notificationDao.insert(it.toEntity()) }
    }

    suspend fun add(
        type: NotificationType,
        title: String,
        body: String,
        deepLink: String? = null,
        createdAt: Long = clock.millis(),
    ): Long = notificationDao.insert(
        NotificationItemEntity(
            type = type.name,
            title = title,
            body = body,
            createdAt = createdAt,
            deepLink = deepLink,
        ),
    )

    suspend fun addOncePerCalendarDay(
        type: NotificationType,
        title: String,
        body: String,
        deepLink: String? = null,
        nowMs: Long = clock.millis(),
    ): Boolean {
        val bounds = notificationDayBounds(nowMs, zone)
        if (notificationDao.countTypeBetween(type.name, bounds.startMs, bounds.endMs) > 0) {
            return false
        }
        add(
            type = type,
            title = title,
            body = body,
            deepLink = deepLink,
            createdAt = nowMs,
        )
        return true
    }
}

private fun NotificationItemEntity.toModel(): NotificationItem = NotificationItem(
    id = id,
    type = NotificationType.entries.firstOrNull { it.name == type } ?: NotificationType.WordsDue,
    title = title,
    body = body,
    createdAt = createdAt,
    read = read,
    deepLink = deepLink,
)

private fun NotificationItem.toEntity(): NotificationItemEntity = NotificationItemEntity(
    id = id,
    type = type.name,
    title = title,
    body = body,
    createdAt = createdAt,
    read = read,
    deepLink = deepLink,
)
