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
    const val MIN_QUALIFIED_WORDS = 1500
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

    fun requireExample(qualifiedWordCount: Int): Boolean =
        qualifiedWordCount >= MIN_QUALIFIED_WORDS

    fun acceptableWotd(candidate: DictionaryCandidate, requireExample: Boolean = true): Boolean {
        if (candidate.isOffensive) return false
        if (candidate.pos?.lowercase()?.contains("proper") == true) return false
        if ((candidate.difficulty ?: 0) < HIGH_DIFFICULTY_MIN) return false
        val rank = candidate.freqRank ?: return false
        if (rank !in RANK_MIN..RANK_MAX) return false
        if (candidate.ipa.isNullOrBlank()) return false
        if (requireExample && !candidate.hasExample) return false
        return true
    }

    fun acceptableWotd(entry: DictionaryEntry, requireExample: Boolean = true): Boolean {
        if ((entry.difficulty ?: 0) < HIGH_DIFFICULTY_MIN) return false
        val rank = entry.frequencyRank ?: return false
        if (rank !in RANK_MIN..RANK_MAX) return false
        if (entry.ipa.isNullOrBlank()) return false
        if (requireExample && entry.senses.none { sense -> sense.allExamples.any { it.isNotBlank() } }) {
            return false
        }
        return true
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
