package app.reelvocab.core.data.home

import java.time.LocalDate
import kotlin.random.Random

data class SeenRecord(
    val id: String,
    val shownAt: Long,
)

data class DailyPickOutcome(
    val pickedId: String?,
    val releasedIds: Set<String> = emptySet(),
)

object DailyPick {
    const val SEEN_RETENTION_DAYS = 90L
    const val SEEN_RETENTION_MS = SEEN_RETENTION_DAYS * 24L * 60L * 60L * 1000L

    fun retentionCutoff(nowMs: Long): Long = nowMs - SEEN_RETENTION_MS

    fun pickDaily(ids: List<String>, studyDay: LocalDate, seed: Long, recentIds: Set<String>): String? {
        if (ids.isEmpty()) return null
        val unseen = ids.filterNot { it in recentIds }
        val pool = if (unseen.isNotEmpty()) {
            unseen
        } else {
            val ordered = recentIds.filter { it in ids }
            val releaseCount = maxOf(1, ids.size / 2)
            if (ordered.isNotEmpty()) ordered.take(releaseCount) else ids.sorted().take(releaseCount)
        }
        return pickFromPool(pool, studyDay, seed)
    }

    fun pickDaily(
        ids: List<String>,
        studyDay: LocalDate,
        seed: Long,
        seen: List<SeenRecord>,
        nowMs: Long,
    ): DailyPickOutcome {
        if (ids.isEmpty()) return DailyPickOutcome(null)
        val cutoff = retentionCutoff(nowMs)
        val recentById = seen
            .asSequence()
            .filter { it.shownAt >= cutoff }
            .associateBy { it.id }
        val unseen = ids.filterNot { it in recentById }
        if (unseen.isNotEmpty()) {
            return DailyPickOutcome(pickFromPool(unseen, studyDay, seed))
        }

        val orderedSeen = ids.mapNotNull { id ->
            recentById[id]?.let { record -> record }
        }.sortedWith(compareBy<SeenRecord> { it.shownAt }.thenBy { it.id })
        val releaseCount = maxOf(1, ids.size / 2)
        val releasedIds = orderedSeen.take(releaseCount).map { it.id }.toSet()
        val pool = ids.filter { it in releasedIds }
        return DailyPickOutcome(
            pickedId = pickFromPool(pool, studyDay, seed),
            releasedIds = releasedIds,
        )
    }

    private fun pickFromPool(pool: List<String>, studyDay: LocalDate, seed: Long): String? {
        if (pool.isEmpty()) return null
        val sorted = pool.sorted()
        val random = Random(seed + studyDay.toEpochDay())
        return sorted[random.nextInt(sorted.size)]
    }

    fun isFactDay(studyDay: LocalDate): Boolean =
        (studyDay.toEpochDay() % 2L + 2L) % 2L == 0L
}
