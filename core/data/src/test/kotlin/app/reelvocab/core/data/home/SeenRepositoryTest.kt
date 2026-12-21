package app.reelvocab.core.data.home

import app.reelvocab.core.data.db.SeenItemDao
import app.reelvocab.core.data.db.SeenItemEntity
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SeenRepositoryTest {

    private class FakeSeenItemDao : SeenItemDao() {
        val rows = mutableListOf<SeenItemEntity>()

        override suspend fun insert(item: SeenItemEntity) {
            if (rows.none { it.id == item.id && it.type == item.type }) {
                rows += item
            }
        }

        override suspend fun seenIds(type: String, since: Long): List<String> =
            rows.filter { it.type == type && it.shownAt >= since }
                .sortedWith(compareBy<SeenItemEntity> { it.shownAt }.thenBy { it.id })
                .map { it.id }

        override suspend fun seenRecords(type: String, since: Long): List<SeenItemEntity> =
            rows.filter { it.type == type && it.shownAt >= since }
                .sortedWith(compareBy<SeenItemEntity> { it.shownAt }.thenBy { it.id })

        override suspend fun deleteIds(type: String, ids: List<String>) {
            rows.removeAll { it.type == type && it.id in ids }
        }
    }

    private val clock = Clock.fixed(Instant.ofEpochMilli(5_000L), ZoneOffset.UTC)

    @Test
    fun markSeen_keepsFirstShownAtAndSeenIdsFiltersByTypeAndSince() = runBlocking {
        val dao = FakeSeenItemDao()
        val repo = SeenRepository(dao, clock)
        repo.markSeen("a", SeenTypes.FACT, 1_000L)
        repo.markSeen("b", SeenTypes.FACT, 2_000L)
        repo.markSeen("a", SeenTypes.FACT, 3_000L)
        repo.markSeen("c", SeenTypes.RECOMMENDATION, 1_500L)

        assertEquals(1_000L, dao.rows.first { it.id == "a" }.shownAt)
        assertEquals(listOf("a", "b"), repo.seenIds(SeenTypes.FACT, 1_000L).toList())
        assertEquals(setOf("b"), repo.seenIds(SeenTypes.FACT, 1_500L))
        assertEquals(emptySet<String>(), repo.seenIds(SeenTypes.FACT, 2_500L))
        assertEquals(listOf("c"), repo.seenIds(SeenTypes.RECOMMENDATION, 1_000L).toList())
    }

    @Test
    fun seenRecords_returnsOrderedRecords_andForgetDeletesSelectedOnly() = runBlocking {
        val dao = FakeSeenItemDao()
        val repo = SeenRepository(dao, clock)
        repo.markSeen("old", SeenTypes.FACT, 100L)
        repo.markSeen("new", SeenTypes.FACT, 300L)
        repo.markSeen("other", SeenTypes.RECOMMENDATION, 200L)

        assertEquals(
            listOf(SeenRecord("old", 100L), SeenRecord("new", 300L)),
            repo.seenRecords(SeenTypes.FACT, 0L),
        )
        repo.forget(SeenTypes.FACT, setOf("old"))
        assertEquals(setOf("new"), repo.seenIds(SeenTypes.FACT, 0L))
        assertEquals(setOf("other"), repo.seenIds(SeenTypes.RECOMMENDATION, 0L))
        assertTrue(dao.rows.any { it.id == "other" })
    }
}
