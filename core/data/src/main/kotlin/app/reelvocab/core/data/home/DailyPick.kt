package app.reelvocab.core.data.home

import java.time.LocalDate
import kotlin.random.Random

object DailyPick {

    fun pickDaily(ids: List<String>, studyDay: LocalDate, seed: Long, recentIds: Set<String>): String? {
        if (ids.isEmpty()) return null
        val pool = if (ids.size <= 30) ids else ids.filter { it !in recentIds }
        if (pool.isEmpty()) return null
        val sorted = pool.sorted()
        val random = Random(seed + studyDay.toEpochDay())
        return sorted[random.nextInt(sorted.size)]
    }

    fun isFactDay(studyDay: LocalDate): Boolean =
        (studyDay.toEpochDay() % 2L + 2L) % 2L == 0L
}
