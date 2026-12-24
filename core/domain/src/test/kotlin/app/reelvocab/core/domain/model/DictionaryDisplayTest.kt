package app.reelvocab.core.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DictionaryDisplayTest {

    private fun entry(lemma: String, senseCount: Int, synonyms: List<String>, antonyms: List<String> = emptyList()) =
        DictionaryEntry(
            lemma = lemma,
            wordClass = WordClass.Adjective,
            ipa = null,
            frequencyRank = null,
            difficulty = null,
            senses = List(senseCount) { index ->
                DictionarySense(definition = "definition $index", example = null)
            },
            thesaurus = Thesaurus(synonyms = synonyms, antonyms = antonyms),
        )

    @Test
    fun stern_showsSynonymsInDictionaryTab_hidesInReminderCard() {
        val stern = entry(
            lemma = "stern",
            senseCount = 2,
            synonyms = listOf("strict", "harsh", "severe"),
        )
        assertEquals(listOf("strict", "harsh", "severe"), stern.thesaurus.synonyms)
        assertTrue(stern.displayThesaurus().synonyms.isEmpty())
        assertTrue(stern.displayThesaurus().isEmpty)
    }

    @Test
    fun oneSenseWord_stillShowsSynonyms() {
        val word = entry(
            lemma = "sparkle",
            senseCount = 1,
            synonyms = listOf("glitter", "shimmer"),
        )
        assertEquals(listOf("glitter", "shimmer"), word.displayThesaurus().synonyms)
    }

    @Test
    fun blockedTerm_isRemoved() {
        val thesaurus = Thesaurus(
            synonyms = listOf("Glitter", "damn", "shimmer"),
            antonyms = listOf("dull"),
        )
        val filtered = thesaurus.withoutBlockedTerms(setOf("damn"))
        assertEquals(listOf("Glitter", "shimmer"), filtered.synonyms)
        assertEquals(listOf("dull"), filtered.antonyms)
    }

    @Test
    fun blockedTerm_labelledInDictionary_absentFromNotification() {
        val word = entry(
            lemma = "sparkle",
            senseCount = 1,
            synonyms = listOf("shimmer", "crap"),
        )
        assertTrue(OffensiveTerms.isBlocked("crap"))
        assertEquals(setOf("crap"), word.thesaurus.blockedSynonyms())
        assertEquals(listOf("shimmer"), word.displayThesaurus().synonyms)
    }

    @Test
    fun blockedTerm_removedFromSingleSenseDisplay() {
        val word = entry(
            lemma = "sparkle",
            senseCount = 1,
            synonyms = listOf("shimmer", "crap"),
        )
        val filtered = word.copy(
            thesaurus = word.thesaurus.withoutBlockedTerms(setOf("crap")),
        )
        assertEquals(listOf("shimmer"), filtered.displayThesaurus().synonyms)
    }
}
