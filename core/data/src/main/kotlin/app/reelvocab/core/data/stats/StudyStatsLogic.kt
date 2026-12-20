package app.reelvocab.core.data.stats

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.random.Random

fun studyDayOf(
    instant: Instant,
    zone: ZoneId,
    dayStartHour: Int = DEFAULT_STUDY_DAY_START_HOUR,
): LocalDate {
    val localDateTime = instant.atZone(zone).toLocalDateTime()
    return if (localDateTime.hour < dayStartHour) {
        localDateTime.toLocalDate().minusDays(1)
    } else {
        localDateTime.toLocalDate()
    }
}

fun dueCount(cards: List<StudyCardInput>, nowMs: Long): Int =
    cards.count { it.dueAtMs <= nowMs }

fun newToday(
    cards: List<StudyCardInput>,
    studyDay: LocalDate,
    zone: ZoneId,
    dayStartHour: Int = DEFAULT_STUDY_DAY_START_HOUR,
): Int = cards.count {
    studyDayOf(Instant.ofEpochMilli(it.createdAtMs), zone, dayStartHour) == studyDay
}

fun streakOf(reviewDays: Set<LocalDate>, today: LocalDate): StreakInfo {
    val reviewedToday = today in reviewDays
    val endOfStreak = if (reviewedToday) today else today.minusDays(1)

    var current = 0
    var cursor = endOfStreak
    while (cursor in reviewDays) {
        current++
        cursor = cursor.minusDays(1)
    }

    var longest = 0
    if (reviewDays.isNotEmpty()) {
        val sorted = reviewDays.sorted()
        var run = 0
        for (i in sorted.indices) {
            run = if (i == 0 || sorted[i] == sorted[i - 1].plusDays(1)) run + 1 else 1
            if (run > longest) longest = run
        }
    }

    val atRisk = !reviewedToday && (today.minusDays(1) in reviewDays)
    return StreakInfo(
        current = current,
        longest = longest,
        reviewedToday = reviewedToday,
        atRisk = atRisk,
    )
}

fun goalProgress(reviewedToday: Int, goal: Int): Float {
    if (goal <= 0) return 0f
    return (reviewedToday.toFloat() / goal.toFloat()).coerceIn(0f, 1f)
}

fun pickHighValue(
    candidates: List<DictionaryCandidate>,
    deckWordIds: Set<String>,
    recentIds: Set<String>,
    blocklist: Set<String>,
    studyDay: LocalDate,
    seed: Long,
): DictionaryCandidate? {
    val allowPhrase = ((studyDay.toEpochDay() + seed) % 4L + 4L) % 4L == 0L

    val eligible = candidates.filter { candidate ->
        val normalized = candidate.word.lowercase()
        normalized !in deckWordIds &&
            normalized !in recentIds &&
            normalized !in blocklist &&
            !candidate.isOffensive &&
            candidate.pos?.lowercase()?.contains("proper") != true &&
            (allowPhrase || !candidate.isIdiomOrPhrase)
    }
    if (eligible.isEmpty()) return null

    val scored = eligible.map { candidate ->
        var score = 0
        if (candidate.hasExample) score += 2
        if (candidate.ipa != null) score += 1
        val freq = candidate.freqRank
        if (freq != null) {
            if (freq in 3000..20000) score += 1
        } else if (candidate.word.length in 6..12) {
            score += 1
        }
        if (candidate.isIdiomOrPhrase) score += 1
        candidate to score
    }

    val maxScore = scored.maxOf { it.second }
    val tied = scored
        .filter { it.second == maxScore }
        .map { it.first }
        .sortedBy { it.word }

    if (tied.size == 1) return tied.first()
    val random = Random(seed + studyDay.toEpochDay())
    return tied[random.nextInt(tied.size)]
}
