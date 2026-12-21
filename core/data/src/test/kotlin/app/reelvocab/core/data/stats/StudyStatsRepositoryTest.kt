package app.reelvocab.core.data.stats

import app.reelvocab.core.data.db.CardDao
import app.reelvocab.core.data.db.ReviewDao
import app.reelvocab.core.data.db.CardEntity
import app.reelvocab.core.data.db.ReviewLogEntity
import app.reelvocab.core.data.db.ReviewEntity
import org.junit.Test
import org.junit.Assert.*
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking

class StudyStatsRepositoryTest {

    private class FakeCardDao(private val cards: List<CardEntity>) : CardDao {
        override fun observeAll() = flowOf(cards)
        override fun observeCount() = flowOf(cards.size)
        override suspend fun countByHeadword(headword: String) = 0
        override suspend fun insert(card: CardEntity) = 1L
        override suspend fun updateTags(id: Long, tags: String) {}
        override suspend fun updateFavorite(id: Long, favorite: Boolean) {}
        override suspend fun delete(id: Long) {}
        override suspend fun byId(id: Long) = cards.find { it.id == id }
        override suspend fun getAll() = cards
    }

    private class FakeReviewDao(
        private val logs: List<ReviewLogEntity>,
        private val dueCountVal: Int,
        private val nextDueAtVal: Long? = null,
    ) : ReviewDao {
        override suspend fun due(now: Long, limit: Int) = emptyList<ReviewEntity>()
        override fun observeDueCount(now: Long) = flowOf(dueCountVal)
        override fun observeDueCardIds(now: Long) = flowOf(emptyList<Long>())
        override suspend fun byCard(cardId: Long) = null
        override suspend fun upsert(review: ReviewEntity) {}
        override suspend fun insertLog(log: ReviewLogEntity) {}
        override suspend fun history(cardId: Long, limit: Int) = logs
        override fun observeAllLogs() = flowOf(logs)
        override suspend fun dueCount(now: Long) = dueCountVal
        override suspend fun nextDueAt(now: Long) = nextDueAtVal
        override suspend fun dueAll(now: Long) = emptyList<ReviewEntity>()
        override suspend fun getAllLogs() = logs
    }

    private class FakeClock(var currentInstant: Instant, private val zone: ZoneId) : Clock() {
        override fun getZone(): ZoneId = zone
        override fun withZone(zone: ZoneId): Clock = FakeClock(currentInstant, zone)
        override fun instant(): Instant = currentInstant
    }

    @Test
    fun `no cards returns zeros`() = runBlocking {
        val clock = FakeClock(Instant.parse("2026-12-02T10:00:00Z"), ZoneId.systemDefault())
        val repo = StudyStatsRepository(FakeCardDao(emptyList()), FakeReviewDao(emptyList(), 0), clock)
        val stats = repo.currentStats()
        assertEquals(0, stats.dueCount)
        assertNull(stats.nextDueAtMs)
        assertEquals(0, stats.totalWords)
        assertEquals(0, stats.newToday)
        assertEquals(0, stats.reviewedToday)
        assertEquals(0, stats.streak)
        assertEquals(0, stats.longest)
        assertEquals(0.0f, stats.goalProgress)
        assertNull(stats.lastReviewAtMs)
    }

    @Test
    fun `future next due is returned when nothing is due`() = runBlocking {
        val clock = FakeClock(Instant.parse("2026-12-02T10:00:00Z"), ZoneId.systemDefault())
        val now = clock.millis()
        val nextDueAt = Instant.parse("2026-12-03T08:00:00Z").toEpochMilli()
        val card = CardEntity(
            id = 1L,
            wordId = null,
            headword = "word1",
            ipa = null,
            meaning = "meaning",
            example = null,
            wordClass = null,
            contextLine = null,
            filmId = null,
            sourceTitle = null,
            sourceTimestampMs = null,
            hasAudio = false,
            createdAtEpochMs = now
        )
        val repo = StudyStatsRepository(
            FakeCardDao(listOf(card)),
            FakeReviewDao(emptyList(), 0, nextDueAt),
            clock,
        )
        val stats = repo.currentStats()
        assertEquals(0, stats.dueCount)
        assertEquals(nextDueAt, stats.nextDueAtMs ?: -1L)
    }

    @Test
    fun `5 cards, all due, none reviewed`() = runBlocking {
        val clock = FakeClock(Instant.parse("2026-12-02T10:00:00Z"), ZoneId.systemDefault())
        val cards = (1..5).map { 
            CardEntity(
                id = it.toLong(),
                wordId = null,
                headword = "word$it",
                ipa = null,
                meaning = "meaning",
                example = null,
                wordClass = null,
                contextLine = null,
                filmId = null,
                sourceTitle = null,
                sourceTimestampMs = null,
                hasAudio = false,
                createdAtEpochMs = clock.millis()
            )
        }
        val repo = StudyStatsRepository(FakeCardDao(cards), FakeReviewDao(emptyList(), 5), clock)
        val stats = repo.currentStats()
        assertEquals(5, stats.dueCount)
        assertEquals(5, stats.totalWords)
        assertEquals(0, stats.reviewedToday)
    }

    @Test
    fun `5 cards reviewed today`() = runBlocking {
        val clock = FakeClock(Instant.parse("2026-12-02T10:00:00Z"), ZoneId.systemDefault())
        val now = clock.millis()
        val cards = (1..5).map { 
            CardEntity(
                id = it.toLong(),
                wordId = null,
                headword = "word$it",
                ipa = null,
                meaning = "meaning",
                example = null,
                wordClass = null,
                contextLine = null,
                filmId = null,
                sourceTitle = null,
                sourceTimestampMs = null,
                hasAudio = false,
                createdAtEpochMs = now
            )
        }
        val logs = (1..5).map { 
            ReviewLogEntity(
                id = it.toLong(),
                cardId = it.toLong(),
                grade = "GOOD",
                reviewedAtEpochMs = now,
                repetitions = 1,
                easeFactor = 2.5,
                intervalDays = 1
            )
        }
        val repo = StudyStatsRepository(FakeCardDao(cards), FakeReviewDao(logs, 0), clock)
        val stats = repo.currentStats()
        assertEquals(5, stats.reviewedToday)
        assertEquals(1, stats.streak)
        assertEquals(1, stats.longest)
        assertNotNull(stats.lastReviewAtMs)
    }
}
