package app.reelvocab.core.data.home

import app.reelvocab.core.data.db.SeenItemDao
import app.reelvocab.core.data.db.SeenItemEntity
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton

object SeenTypes {
    const val FACT = "fact"
    const val RECOMMENDATION = "recommendation"
    const val WORD_OF_DAY = "word_of_day"
}

@Singleton
class SeenRepository @Inject constructor(
    private val seenItemDao: SeenItemDao,
    private val clock: Clock,
) {
    suspend fun markSeen(id: String, type: String) {
        markSeen(id, type, clock.millis())
    }

    suspend fun markSeen(id: String, type: String, shownAt: Long) {
        seenItemDao.insert(SeenItemEntity(id = id, type = type, shownAt = shownAt))
    }

    suspend fun seenIds(type: String, since: Long): Set<String> =
        LinkedHashSet(seenItemDao.seenIds(type, since))

    suspend fun seenRecords(type: String, since: Long): List<SeenRecord> =
        seenItemDao.seenRecords(type, since).map { SeenRecord(id = it.id, shownAt = it.shownAt) }

    suspend fun forget(type: String, ids: Set<String>) {
        if (ids.isNotEmpty()) {
            seenItemDao.deleteIds(type, ids.toList())
        }
    }
}
