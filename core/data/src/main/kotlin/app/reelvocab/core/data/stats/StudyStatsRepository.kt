package app.reelvocab.core.data.stats

import app.reelvocab.core.data.db.CardDao
import app.reelvocab.core.data.db.ReviewDao
import app.reelvocab.core.data.db.CardEntity
import app.reelvocab.core.data.db.ReviewLogEntity
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart

@Singleton
class StudyStatsRepository @Inject constructor(
    private val cardDao: CardDao,
    private val reviewDao: ReviewDao,
    private val clock: Clock,
) {
    private val zone: ZoneId = ZoneId.systemDefault()

    private val refreshTrigger = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    fun triggerRefresh() {
        refreshTrigger.tryEmit(Unit)
    }

    fun flow(): Flow<StudyStats> {
        return combine(
            cardDao.observeAll(),
            reviewDao.observeAllLogs(),
            refreshTrigger.onStart { emit(Unit) },
        ) { cardEntities, logEntities, _ ->
            // Re-fetching dueCount inside the flow mapper is technically blocking
            // but for MVP it's acceptable as per instructions.
            // A more reactive way would be to make ReviewDao.observeDueCount suspend or return something else.
            // But dueCount(nowMs) is what we have.
            val nowMs = clock.millis()
            val dueCountVal = try { reviewDao.dueCount(nowMs) } catch (e: Exception) { 0 }
            val nextDueAtVal = try { reviewDao.nextDueAt(nowMs) } catch (e: Exception) { null }
            computeStats(cardEntities, logEntities, nowMs, dueCountVal, nextDueAtVal)
        }
    }

    suspend fun currentStats(): StudyStats {
        val cards = cardDao.getAll()
        val logs = reviewDao.getAllLogs()
        val nowMs = clock.millis()
        val dueCountVal = reviewDao.dueCount(nowMs)
        val nextDueAtVal = reviewDao.nextDueAt(nowMs)
        return computeStats(cards, logs, nowMs, dueCountVal, nextDueAtVal)
    }

    private fun computeStats(
        cards: List<CardEntity>,
        logs: List<ReviewLogEntity>,
        nowMs: Long,
        dueCountVal: Int,
        nextDueAtVal: Long?,
    ): StudyStats {
        val todayStudyDay = studyDayOf(Instant.ofEpochMilli(nowMs), zone)

        val totalWords = cards.size
        val newTodayVal = cards.count {
            studyDayOf(Instant.ofEpochMilli(it.createdAtEpochMs), zone) == todayStudyDay
        }

        val reviewedTodayVal = logs.count {
            studyDayOf(Instant.ofEpochMilli(it.reviewedAtEpochMs), zone) == todayStudyDay
        }

        val reviewDays = logs.map {
            studyDayOf(Instant.ofEpochMilli(it.reviewedAtEpochMs), zone)
        }.toSet()

        val streakInfo = streakOf(reviewDays, todayStudyDay)
        val progress = goalProgress(reviewedTodayVal, 10)
        val lastReview = logs.maxOfOrNull { it.reviewedAtEpochMs }

        return StudyStats(
            dueCount = dueCountVal,
            nextDueAtMs = nextDueAtVal,
            totalWords = totalWords,
            newToday = newTodayVal,
            reviewedToday = reviewedTodayVal,
            streak = streakInfo.current,
            longest = streakInfo.longest,
            goalProgress = progress,
            lastReviewAtMs = lastReview,
        )
    }
}
