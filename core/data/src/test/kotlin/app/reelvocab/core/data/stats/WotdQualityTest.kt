package app.reelvocab.core.data.stats

import app.reelvocab.core.domain.model.DictionaryEntry
import app.reelvocab.core.domain.model.DictionarySense
import app.reelvocab.core.domain.model.Thesaurus
import app.reelvocab.core.domain.model.WordClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WotdQualityTest {

    private fun candidate(
        word: String,
        pos: String? = "verb",
        ipa: String? = "/\u02C8k\u0252n.s\u026A.d\u0259/",
        freqRank: Int? = 15_000,
        difficulty: Int? = 4,
        hasExample: Boolean = true,
    ) = DictionaryCandidate(
        word = word,
        pos = pos,
        ipa = ipa,
        freqRank = freqRank,
        difficulty = difficulty,
        hasExample = hasExample,
        isIdiomOrPhrase = false,
    )

    @Test
    fun tackle_isNeverAccepted() {
        val tackle = candidate(word = "tackle", pos = "verb", freqRank = 8_215, difficulty = 3)
        assertFalse(WotdQuality.acceptableWotd(tackle))
    }

    @Test
    fun sportOnlySenses_areRejected() {
        val senses = listOf(
            WotdSenseCandidate(
                wordClass = WordClass.Noun,
                senseOrder = 1,
                definition = "the person who plays that position on a football team",
            ),
            WotdSenseCandidate(
                wordClass = WordClass.Noun,
                senseOrder = 2,
                definition = "a baseball hit toward the infield",
            ),
            WotdSenseCandidate(
                wordClass = WordClass.Verb,
                senseOrder = 1,
                definition = "to play rugby in sports",
            ),
        )
        assertNull(WotdQuality.pickSense(senses))
    }

    @Test
    fun wordWithNormalSense_isAccepted() {
        val entry = DictionaryEntry(
            lemma = "consider",
            wordClass = WordClass.Verb,
            ipa = "/k\u0259n\u02C8s\u026A.d\u0259/",
            frequencyRank = 15_000,
            difficulty = 4,
            senses = listOf(
                DictionarySense(
                    definition = "think carefully about something",
                    example = "Consider the options.",
                ),
            ),
            thesaurus = Thesaurus(),
        )
        assertTrue(WotdQuality.acceptableWotd(entry))
        val sense = WotdQuality.pickSense(
            listOf(
                WotdSenseCandidate(
                    wordClass = WordClass.Noun,
                    senseOrder = 1,
                    definition = "a football player who catches the ball",
                ),
                WotdSenseCandidate(
                    wordClass = WordClass.Verb,
                    senseOrder = 2,
                    definition = "think carefully about something",
                ),
            ),
        )
        assertNotNull(sense)
        assertEquals("think carefully about something", sense!!.definition)
    }

    @Test
    fun pickSense_prefersVerbThenAdjectiveThenNoun_andLowestSenseOrder() {
        val sense = WotdQuality.pickSense(
            listOf(
                WotdSenseCandidate(WordClass.Noun, senseOrder = 1, definition = "a normal noun sense"),
                WotdSenseCandidate(WordClass.Adjective, senseOrder = 1, definition = "a normal adjective sense"),
                WotdSenseCandidate(WordClass.Verb, senseOrder = 5, definition = "a later verb sense"),
                WotdSenseCandidate(WordClass.Verb, senseOrder = 2, definition = "an earlier verb sense"),
            ),
        )
        assertEquals("an earlier verb sense", sense?.definition)
    }

    @Test
    fun qualifiedQuery_requiresAtLeast1500WordsForExamples() {
        assertTrue(WotdQuality.requireExample(1_500))
        assertFalse(WotdQuality.requireExample(1_499))
    }

    @Test
    fun acceptableWotd_requiresAllConditions() {
        assertTrue(WotdQuality.acceptableWotd(candidate(word = "reliable")))
        assertFalse(WotdQuality.acceptableWotd(candidate(word = "reliable", difficulty = 3)))
        assertFalse(WotdQuality.acceptableWotd(candidate(word = "reliable", freqRank = null)))
        assertFalse(WotdQuality.acceptableWotd(candidate(word = "reliable", freqRank = 7_999)))
        assertFalse(WotdQuality.acceptableWotd(candidate(word = "reliable", freqRank = 40_001)))
        assertFalse(WotdQuality.acceptableWotd(candidate(word = "reliable", ipa = null)))
        assertFalse(WotdQuality.acceptableWotd(candidate(word = "reliable", hasExample = false)))
        assertTrue(
            WotdQuality.acceptableWotd(
                candidate(word = "reliable", hasExample = false),
                requireExample = false,
            ),
        )
    }
}
