package app.reelvocab.core.data.stats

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
        freqRank: Int? = 15_000,
        difficulty: Int? = 4,
    ) = DictionaryCandidate(
        word = word,
        pos = pos,
        ipa = null,
        freqRank = freqRank,
        difficulty = difficulty,
        hasExample = true,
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
        val entry = candidate(word = "consider", pos = "verb", freqRank = 15_000, difficulty = 4)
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
    fun highDifficultyQueryMode_usesThresholdAtLeast1500Words() {
        assertTrue(WotdQuality.useHighDifficulty(1_500))
        assertFalse(WotdQuality.useHighDifficulty(1_499))
    }
}
