package app.reelvocab.core.data.stats

import app.reelvocab.core.data.db.CardEntity
import app.reelvocab.core.data.db.ReviewEntity
import app.reelvocab.core.data.db.ReviewLogEntity
import app.reelvocab.core.data.db.ReelDatabase
import androidx.room.Room
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

@RunWith(RobolectricTestRunner::class)
class StudyStatsRepositoryTest {

    private lateinit var db: ReelDatabase
    private lateinit var fakeClock: FakeClock
    private lateinit var repository: StudyStatsRepository
    private val context: Context = ApplicationProvider.getApplicationContext()

    class FakeClock(var currentInstant: Instant, private val zone: ZoneId) : Clock() {
        override fun getZone(): ZoneId = zone
        override fun withZone(zone: ZoneId): Clock = FakeClock(currentInstant, zone)
        override fun instant(): Instant = currentInstant
    }

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(context, ReelDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        fakeClock = FakeClock(Instant.parse("2026-12-02T10:00:00Z"), ZoneId.systemDefault())
        repository = StudyStatsRepository(db.cardDao(), db.reviewDao(), fakeClock, context)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `no cards returns zeros`() = runBlocking {
        val stats = repository.currentStats()
        assertEquals(0, stats.dueCount)
        assertEquals(0, stats.totalWords)
        assertEquals(0, stats.newToday)
        assertEquals(0, stats.reviewedToday)
        assertEquals(0, stats.streak)
        assertEquals(0, stats.longest)
        assertEquals(0.0f, stats.goalProgress)
        assertNull(stats.lastReviewAtMs)
    }

    @Test
    fun `5 cards, all due, none reviewed`() = runBlocking {
        for (i in 1..5) {
            val cid = db.cardDao().insert(CardEntity(headword = "word$i", createdAtEpochMs = fakeClock.millis()))
            db.reviewDao().upsert(ReviewEntity(cardId = cid, dueAt = 0L))
        }
        val stats = repository.currentStats()
        assertEquals(5, stats.dueCount)
        assertEquals(5, stats.totalWords)
        assertEquals(0, stats.reviewedToday)
    }

    @Test
    fun `5 cards reviewed today`() = runBlocking {
        val now = fakeClock.millis()
        for (i in 1..5) {
            val cid = db.cardDao().insert(CardEntity(headword = "word$i", createdAtEpochMs = now))
            db.reviewDao().upsert(ReviewEntity(cardId = cid, dueAt = now + 10000))
            db.reviewDao().insertLog(ReviewLogEntity(cardId = cid, grade = "GOOD", reviewedAtEpochMs = now))
        }
        val stats = repository.currentStats()
        assertEquals(5, stats.reviewedToday)
        assertEquals(1, stats.streak)
        assertEquals(1, stats.longest)
        assertNotNull(stats.lastReviewAtMs)
    }
}
