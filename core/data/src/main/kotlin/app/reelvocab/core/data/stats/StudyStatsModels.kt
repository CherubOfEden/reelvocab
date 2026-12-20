package app.reelvocab.core.data.stats

const val DEFAULT_STUDY_DAY_START_HOUR: Int = 4

data class StudyCardInput(
    val id: String,
    val createdAtMs: Long,
    val dueAtMs: Long,
    val lastReviewedAtMs: Long?,
)

data class StreakInfo(
    val current: Int,
    val longest: Int,
    val reviewedToday: Boolean,
    val atRisk: Boolean,
)

data class DictionaryCandidate(
    val word: String,
    val pos: String?,
    val ipa: String?,
    val freqRank: Int?,
    val difficulty: Int?,
    val hasExample: Boolean,
    val isIdiomOrPhrase: Boolean,
    val isOffensive: Boolean = false,
)
