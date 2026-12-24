package app.reelvocab.core.data.reminders

import app.reelvocab.core.domain.model.DictionaryEntry
import app.reelvocab.core.domain.model.DictionarySense
import app.reelvocab.core.domain.model.Thesaurus
import app.reelvocab.core.domain.model.WordClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ReminderNotificationLogicTest {

    @Test
    fun `review minutes round up and cap at twenty`() {
        assertEquals(0, reminderReviewMinutes(0))
        assertEquals(1, reminderReviewMinutes(1))
        assertEquals(1, reminderReviewMinutes(7))
        assertEquals(2, reminderReviewMinutes(8))
        assertEquals(5, reminderReviewMinutes(33))
        assertEquals(20, reminderReviewMinutes(150))
        assertEquals(20, reminderReviewMinutes(500))
    }

    @Test
    fun `daily summary title style cycles over study days`() {
        assertEquals(DailySummaryTitleStyle.Count, dailySummaryTitleStyle(0))
        assertEquals(DailySummaryTitleStyle.Waiting, dailySummaryTitleStyle(1))
        assertEquals(DailySummaryTitleStyle.FewMinutes, dailySummaryTitleStyle(2))
        assertEquals(DailySummaryTitleStyle.Ready, dailySummaryTitleStyle(3))
        assertEquals(DailySummaryTitleStyle.Count, dailySummaryTitleStyle(4))
        assertEquals(DailySummaryTitleStyle.Count, dailySummaryTitleStyle(-4))
    }

    @Test
    fun `suggested word maps local dictionary fields into a deck card`() {
        val entry = DictionaryEntry(
            lemma = "consider",
            wordClass = WordClass.Verb,
            ipa = "/kənˈsɪdə/",
            frequencyRank = 9000,
            difficulty = 5,
            senses = listOf(
                DictionarySense(
                    definition = "think carefully about something",
                    example = "Consider the options.",
                ),
            ),
            thesaurus = Thesaurus(),
        )

        val card = suggestedWordToNewCard(entry)

        assertEquals("consider", card.headword)
        assertEquals("think carefully about something", card.meaning)
        assertEquals("Consider the options.", card.example)
        assertEquals("/kənˈsɪdə/", card.ipa)
        assertEquals(WordClass.Verb, card.wordClass)
        assertEquals("Consider the options.", card.contextLine)
        assertEquals(listOf("reminder"), card.tags)
        assertFalse(card.hasAudio)
    }
}
