package app.reelvocab.core.data.stats

import app.reelvocab.core.domain.model.DictionaryEntry
import app.reelvocab.core.domain.model.WordClass

data class WotdSenseCandidate(
    val wordClass: WordClass?,
    val senseOrder: Int,
    val definition: String,
    val example: String? = null,
)

object WotdQuality {
    const val HIGH_DIFFICULTY_MIN = 4
    const val HIGH_DIFFICULTY_MIN_WORDS = 1500
    const val RANK_MIN = 8000
    const val RANK_MAX = 40000

    private val blockedSenseTerms = listOf(
        "football",
        "baseball",
        "cricket",
        "rugby",
        "basketball",
        "in sports",
        "player who",
    )

    fun useHighDifficulty(highDifficultyWordCount: Int): Boolean =
        highDifficultyWordCount >= HIGH_DIFFICULTY_MIN_WORDS

    fun acceptableWotd(candidate: DictionaryCandidate, useHighDifficulty: Boolean = true): Boolean {
        if (candidate.isOffensive) return false
        if (candidate.pos?.lowercase()?.contains("proper") == true) return false
        return if (useHighDifficulty) {
            (candidate.difficulty ?: 0) >= HIGH_DIFFICULTY_MIN
        } else {
            candidate.freqRank?.let { it in RANK_MIN..RANK_MAX } == true
        }
    }

    fun acceptableWotd(entry: DictionaryEntry, useHighDifficulty: Boolean = true): Boolean =
        if (useHighDifficulty) {
            (entry.difficulty ?: 0) >= HIGH_DIFFICULTY_MIN
        } else {
            entry.frequencyRank?.let { it in RANK_MIN..RANK_MAX } == true
        }

    fun pickSense(senses: List<WotdSenseCandidate>): WotdSenseCandidate? {
        val allowed = senses.filterNot { isBlockedSense(it.definition) }
        if (allowed.isEmpty()) return null
        return allowed.minWithOrNull(
            compareBy<WotdSenseCandidate> { positionRank(it.wordClass) }
                .thenBy { it.senseOrder }
                .thenBy { it.definition },
        )
    }

    fun isBlockedSense(definition: String): Boolean {
        val text = definition.lowercase()
        return blockedSenseTerms.any { text.contains(it) }
    }

    private fun positionRank(wordClass: WordClass?): Int = when (wordClass) {
        WordClass.Verb -> 0
        WordClass.Adjective -> 1
        WordClass.Noun -> 2
        WordClass.Adverb, null -> 3
    }
}
