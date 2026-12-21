package app.reelvocab.core.data.stats

data class StudyStats(
    val dueCount: Int,
    val nextDueAtMs: Long?,
    val totalWords: Int,
    val newToday: Int,
    val reviewedToday: Int,
    val streak: Int,
    val longest: Int,
    val goalProgress: Float,
    val lastReviewAtMs: Long?,
)
