package app.reelvocab.core.domain.model

enum class WordClass(val storageValue: String) {
    Noun("noun"),
    Verb("verb"),
    Adjective("adjective"),
    Adverb("adverb"),
    ;

    companion object {
        fun fromStorage(value: String?): WordClass? =
            entries.firstOrNull { it.storageValue == value?.lowercase() }
    }
}

data class DictionarySense(
    val definition: String,
    val example: String? = null,
    val examples: List<String> = emptyList(),
) {
    val allExamples: List<String>
        get() = examples.ifEmpty {
            listOfNotNull(example?.trim()?.takeIf { it.isNotEmpty() })
        }
}

data class Thesaurus(
    val synonyms: List<String> = emptyList(),
    val antonyms: List<String> = emptyList(),
) {
    val isEmpty: Boolean get() = synonyms.isEmpty() && antonyms.isEmpty()
}

data class DictionaryEntry(
    val lemma: String,
    val wordClass: WordClass?,
    val ipa: String?,
    val frequencyRank: Int?,
    val difficulty: Int?,
    val senses: List<DictionarySense>,
    val thesaurus: Thesaurus,
    val fallbackWarning: String? = null,
) {
    fun pickBestSense(): DictionarySense? =
        senses.firstOrNull { it.allExamples.isNotEmpty() } ?: senses.firstOrNull()
}

fun Thesaurus.withoutBlockedTerms(blockedTerms: Set<String>): Thesaurus {
    if (blockedTerms.isEmpty()) return this
    val blocked = blockedTerms.mapTo(HashSet()) { it.trim().lowercase() }
    return Thesaurus(
        synonyms = synonyms.filterNot { it.trim().lowercase() in blocked },
        antonyms = antonyms.filterNot { it.trim().lowercase() in blocked },
    )
}

fun DictionaryEntry.displayThesaurus(
    blockedTerms: Set<String> = OffensiveTerms.words,
): Thesaurus =
    if (senses.size == 1) {
        thesaurus.withoutBlockedTerms(blockedTerms)
    } else {
        Thesaurus()
    }

private fun normalizeBlocked(blockedTerms: Set<String>): Set<String> =
    blockedTerms.mapTo(HashSet()) { it.trim().lowercase() }

fun Thesaurus.blockedSynonyms(blockedTerms: Set<String> = OffensiveTerms.words): Set<String> {
    val blocked = normalizeBlocked(blockedTerms)
    return synonyms.filter { it.trim().lowercase() in blocked }.toSet()
}

fun Thesaurus.blockedAntonyms(blockedTerms: Set<String> = OffensiveTerms.words): Set<String> {
    val blocked = normalizeBlocked(blockedTerms)
    return antonyms.filter { it.trim().lowercase() in blocked }.toSet()
}
